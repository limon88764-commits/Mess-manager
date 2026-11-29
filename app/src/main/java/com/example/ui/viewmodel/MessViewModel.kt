package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MessDatabase
import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AppSettingsEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.AuditLogEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.DutyEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.FineCategoryEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.data.repository.AttendanceEntryInput
import com.example.data.repository.MessRepository
import com.example.domain.AccountingCalculator
import com.example.domain.MemberFinancialSummary
import com.example.domain.MessDateUtils
import com.example.domain.RecentTransactionItem
import com.example.export.BackupManager
import com.example.export.BackupPreview
import com.example.export.BackupValidationResult
import com.example.export.CsvDatasetType
import com.example.export.CsvExporter
import com.example.export.PdfReportExporter
import com.example.export.PdfReportType
import com.example.export.XlsxExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class DashboardMetrics(
    val totalMessCashBalance: Double = 0.0,
    val totalMemberBalances: Double = 0.0,
    val totalActiveMembers: Int = 0,
    val todayPresentCount: Int = 0,
    val todayAbsentCount: Int = 0,
    val todayMealCharges: Double = 0.0,
    val todayTotalFines: Double = 0.0,
    val monthlyExpenses: Double = 0.0,
    val recentTransactions: List<RecentTransactionItem> = emptyList(),
    val upcomingDuties: List<DutyEntity> = emptyList()
)

data class MessUiState(
    val isLoading: Boolean = true,
    val settings: AppSettingsEntity = AppSettingsEntity(),
    val members: List<MemberEntity> = emptyList(),
    val memberSummaries: Map<Long, MemberFinancialSummary> = emptyMap(),
    val deposits: List<DepositEntity> = emptyList(),
    val adjustments: List<AdjustmentEntity> = emptyList(),
    val attendance: List<AttendanceEntity> = emptyList(),
    val fineCategories: List<FineCategoryEntity> = emptyList(),
    val fines: List<FineEntity> = emptyList(),
    val duties: List<DutyEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val dashboard: DashboardMetrics = DashboardMetrics()
)

private data class CoreBundle(
    val members: List<MemberEntity>,
    val deposits: List<DepositEntity>,
    val adjustments: List<AdjustmentEntity>,
    val attendance: List<AttendanceEntity>,
    val settings: AppSettingsEntity
)

private data class OpsBundle(
    val categories: List<FineCategoryEntity>,
    val fines: List<FineEntity>,
    val duties: List<DutyEntity>,
    val expenses: List<ExpenseEntity>,
    val logs: List<AuditLogEntity>
)

class MessViewModel(application: Application) : AndroidViewModel(application) {

    private val database: MessDatabase = MessDatabase.getInstance(application)
    val repository: MessRepository = MessRepository(database)

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage = _snackbarMessage.asSharedFlow()

    private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
    val pendingBackupPreview: StateFlow<BackupPreview?> = _pendingBackupPreview

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private val coreFlow = combine(
        repository.membersFlow,
        repository.depositsFlow,
        repository.adjustmentsFlow,
        repository.attendanceFlow,
        repository.settingsFlow
    ) { members, deposits, adjustments, attendance, settings ->
        CoreBundle(members, deposits, adjustments, attendance, settings)
    }

    private val opsFlow = combine(
        repository.fineCategoriesFlow,
        repository.finesFlow,
        repository.dutiesFlow,
        repository.expensesFlow,
        repository.auditLogsFlow
    ) { categories, fines, duties, expenses, logs ->
        OpsBundle(categories, fines, duties, expenses, logs)
    }

    val uiState: StateFlow<MessUiState> = combine(coreFlow, opsFlow) { core, ops ->
        val today = MessDateUtils.todayIso()
        val currentMonth = MessDateUtils.currentMonthPrefix()
        val memberMap = core.members.associateBy { it.id }

        val summaries = core.members.associate { member ->
            member.id to AccountingCalculator.calculateMemberSummary(
                member = member,
                deposits = core.deposits,
                attendance = core.attendance,
                fines = ops.fines,
                adjustments = core.adjustments
            )
        }

        val activeMembersCount = core.members.count { it.isActive }
        val todayAttendance = core.attendance.filter { it.date == today }
        val todayPresent = todayAttendance.count { it.status == AttendanceEntity.STATUS_PRESENT }
        val todayAbsent = todayAttendance.count { it.status == AttendanceEntity.STATUS_ABSENT }
        val todayMeal = todayAttendance.filter { it.status == AttendanceEntity.STATUS_PRESENT }.sumOf { it.mealCharge }
        val todayAbsFines = todayAttendance.filter { it.status == AttendanceEntity.STATUS_ABSENT }.sumOf { it.absenceFine }
        val todayAddFines = ops.fines.filter { !it.isReversed && it.date == today }.sumOf { it.amount }
        val monthlyExpenses = ops.expenses.filter { !it.isReversed && it.date.startsWith(currentMonth) }.sumOf { it.amount }

        val totalOpening = core.members.sumOf { it.openingBalance }
        val totalDepositsAll = core.deposits.filter { !it.isReversed }.sumOf { it.amount }
        val totalExpensesAll = ops.expenses.filter { !it.isReversed }.sumOf { it.amount }
        val totalMessCash = core.settings.initialMessCash + totalOpening + totalDepositsAll - totalExpensesAll
        val totalMemberBal = summaries.values.sumOf { it.availableBalance }

        val txItems = mutableListOf<RecentTransactionItem>()
        core.deposits.filter { !it.isReversed }.take(15).forEach { d ->
            txItems.add(
                RecentTransactionItem(
                    id = "dep_${d.id}",
                    title = "Deposit • ${memberMap[d.memberId]?.name ?: "Member"}",
                    subtitle = d.note.ifBlank { "Money added" },
                    date = d.date,
                    amount = d.amount,
                    isPositive = true,
                    category = "Deposit",
                    timestamp = d.createdAt
                )
            )
        }
        ops.fines.filter { !it.isReversed }.take(15).forEach { f ->
            txItems.add(
                RecentTransactionItem(
                    id = "fine_${f.id}",
                    title = "Fine • ${memberMap[f.memberId]?.name ?: "Member"}",
                    subtitle = "${f.categoryName}${if (f.description.isNotBlank()) ": ${f.description}" else ""}",
                    date = f.date,
                    amount = f.amount,
                    isPositive = false,
                    category = "Fine",
                    timestamp = f.createdAt
                )
            )
        }
        ops.expenses.filter { !it.isReversed }.take(15).forEach { e ->
            txItems.add(
                RecentTransactionItem(
                    id = "exp_${e.id}",
                    title = "Expense • ${e.category}",
                    subtitle = e.description,
                    date = e.date,
                    amount = e.amount,
                    isPositive = false,
                    category = "Expense",
                    timestamp = e.createdAt
                )
            )
        }
        core.adjustments.filter { !it.isReversed }.take(10).forEach { a ->
            val positive = a.type == AdjustmentEntity.TYPE_CREDIT ||
                (a.type == AdjustmentEntity.TYPE_ADJUSTMENT && a.amount >= 0)
            txItems.add(
                RecentTransactionItem(
                    id = "adj_${a.id}",
                    title = "${a.type} • ${memberMap[a.memberId]?.name ?: "Member"}",
                    subtitle = a.description,
                    date = a.date,
                    amount = kotlin.math.abs(a.amount),
                    isPositive = positive,
                    category = "Adjustment",
                    timestamp = a.createdAt
                )
            )
        }

        val upcomingDuties = ops.duties
            .filter { it.status == DutyEntity.STATUS_PENDING && it.date >= today }
            .sortedBy { it.date }
            .take(5)

        MessUiState(
            isLoading = false,
            settings = core.settings,
            members = core.members,
            memberSummaries = summaries,
            deposits = core.deposits,
            adjustments = core.adjustments,
            attendance = core.attendance,
            fineCategories = ops.categories,
            fines = ops.fines,
            duties = ops.duties,
            expenses = ops.expenses,
            auditLogs = ops.logs,
            dashboard = DashboardMetrics(
                totalMessCashBalance = totalMessCash,
                totalMemberBalances = totalMemberBal,
                totalActiveMembers = activeMembersCount,
                todayPresentCount = todayPresent,
                todayAbsentCount = todayAbsent,
                todayMealCharges = todayMeal,
                todayTotalFines = todayAbsFines + todayAddFines,
                monthlyExpenses = monthlyExpenses,
                recentTransactions = txItems.sortedWith(
                    compareByDescending<RecentTransactionItem> { it.date }.thenByDescending { it.timestamp }
                ).take(8),
                upcomingDuties = upcomingDuties
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MessUiState()
    )

    private fun notify(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    // --- Member Operations ---

    fun addMember(name: String, phone: String, openingBalance: Double, customMealRate: Double?) {
        viewModelScope.launch {
            if (name.isBlank()) {
                notify("Member name is required.")
                return@launch
            }
            repository.addMember(name, phone, openingBalance, customMealRate)
            notify("Added member $name.")
        }
    }

    fun updateMember(member: MemberEntity) {
        viewModelScope.launch {
            if (member.name.isBlank()) {
                notify("Member name cannot be empty.")
                return@launch
            }
            repository.updateMember(member)
            notify("Updated ${member.name}.")
        }
    }

    fun setMemberActive(memberId: Long, active: Boolean) {
        viewModelScope.launch {
            repository.setMemberActive(memberId, active)
            notify(if (active) "Member reactivated." else "Member deactivated. History preserved.")
        }
    }

    // --- Deposit Operations ---

    fun addDeposit(memberId: Long, amount: Double, date: String, note: String) {
        viewModelScope.launch {
            if (amount <= 0.0) {
                notify("Deposit amount must be greater than zero.")
                return@launch
            }
            repository.addDeposit(memberId, amount, date, note)
            notify("Added deposit of ${MessDateUtils.formatTaka(amount)}.")
        }
    }

    fun updateDeposit(deposit: DepositEntity) {
        viewModelScope.launch {
            if (deposit.amount <= 0.0) {
                notify("Deposit amount must be greater than zero.")
                return@launch
            }
            repository.updateDeposit(deposit)
            notify("Updated deposit record.")
        }
    }

    fun reverseDeposit(depositId: Long, reason: String) {
        viewModelScope.launch {
            repository.reverseDeposit(depositId, reason)
            notify("Deposit reversed with audit record.")
        }
    }

    // --- Adjustment Operations ---

    fun addAdjustment(memberId: Long, type: String, amount: Double, date: String, description: String, note: String) {
        viewModelScope.launch {
            if (amount == 0.0) {
                notify("Amount cannot be zero.")
                return@launch
            }
            repository.addAdjustment(memberId, type, amount, date, description, note)
            notify("Recorded $type.")
        }
    }

    fun reverseAdjustment(adjustmentId: Long, reason: String) {
        viewModelScope.launch {
            repository.reverseAdjustment(adjustmentId, reason)
            notify("Adjustment reversed.")
        }
    }

    // --- Attendance Operations ---

    fun saveDailyAttendance(date: String, entries: List<AttendanceEntryInput>) {
        viewModelScope.launch {
            repository.saveDailyAttendance(date, entries)
            notify("Saved attendance for ${MessDateUtils.formatDisplayDate(date)}.")
        }
    }

    // --- Fine Category & Fine Operations ---

    fun addFineCategory(name: String, defaultAmount: Double) {
        viewModelScope.launch {
            if (name.isBlank()) {
                notify("Category name is required.")
                return@launch
            }
            repository.addFineCategory(name, defaultAmount)
            notify("Added fine category '$name'.")
        }
    }

    fun updateFineCategory(category: FineCategoryEntity) {
        viewModelScope.launch {
            if (category.name.isBlank()) {
                notify("Category name cannot be empty.")
                return@launch
            }
            repository.updateFineCategory(category)
            notify("Updated fine category '${category.name}'.")
        }
    }

    fun applyFine(
        memberId: Long,
        categoryId: Long?,
        categoryName: String,
        amount: Double,
        date: String,
        description: String,
        relatedDutyId: Long? = null,
        relatedDutyTitle: String? = null,
        note: String = ""
    ) {
        viewModelScope.launch {
            if (amount <= 0.0) {
                notify("Fine amount must be greater than zero.")
                return@launch
            }
            repository.applyFine(memberId, categoryId, categoryName, amount, date, description, relatedDutyId, relatedDutyTitle, note)
            notify("Applied fine of ${MessDateUtils.formatTaka(amount)}.")
        }
    }

    fun updateFine(fine: FineEntity) {
        viewModelScope.launch {
            if (fine.amount <= 0.0) {
                notify("Fine amount must be greater than zero.")
                return@launch
            }
            repository.updateFine(fine)
            notify("Updated fine record.")
        }
    }

    fun reverseFine(fineId: Long, reason: String) {
        viewModelScope.launch {
            repository.reverseFine(fineId, reason)
            notify("Fine reversed with audit record.")
        }
    }

    // --- Duty Operations ---

    fun assignDuty(title: String, dutyType: String, memberId: Long, memberName: String, date: String, note: String) {
        viewModelScope.launch {
            repository.assignDuty(title, dutyType, memberId, memberName, date, note)
            notify("Assigned $dutyType to $memberName.")
        }
    }

    fun rotateDuties(dutyType: String, title: String, startDate: String, daysCount: Int, members: List<MemberEntity>) {
        viewModelScope.launch {
            if (members.isEmpty()) {
                notify("No active members available to rotate.")
                return@launch
            }
            val created = repository.rotateDuties(dutyType, title, startDate, daysCount, members)
            notify("Scheduled $created rotated duties.")
        }
    }

    fun updateDutyStatus(dutyId: Long, status: String) {
        viewModelScope.launch {
            repository.updateDutyStatus(dutyId, status)
        }
    }

    fun deleteDuty(dutyId: Long) {
        viewModelScope.launch {
            repository.deleteDuty(dutyId)
            notify("Duty removed.")
        }
    }

    // --- Expense Operations ---

    fun addExpense(category: String, amount: Double, date: String, description: String, note: String, receiptUri: Uri?) {
        viewModelScope.launch {
            if (amount <= 0.0) {
                notify("Expense amount must be greater than zero.")
                return@launch
            }
            val path = receiptUri?.let { repository.copyReceiptPhotoToInternalStorage(getApplication(), it) }
            repository.addExpense(category, amount, date, description, note, path)
            notify("Recorded expense of ${MessDateUtils.formatTaka(amount)}.")
        }
    }

    fun updateExpense(expense: ExpenseEntity, newReceiptUri: Uri?) {
        viewModelScope.launch {
            if (expense.amount <= 0.0) {
                notify("Expense amount must be greater than zero.")
                return@launch
            }
            val path = if (newReceiptUri != null) {
                repository.copyReceiptPhotoToInternalStorage(getApplication(), newReceiptUri)
            } else {
                expense.receiptPath
            }
            repository.updateExpense(expense.copy(receiptPath = path))
            notify("Updated expense.")
        }
    }

    fun reverseExpense(expenseId: Long, reason: String) {
        viewModelScope.launch {
            repository.reverseExpense(expenseId, reason)
            notify("Expense reversed with audit record.")
        }
    }

    // --- Settings ---

    fun updateSettings(settings: AppSettingsEntity) {
        viewModelScope.launch {
            repository.updateSettings(settings)
            notify("Settings saved.")
        }
    }

    // --- Exports via Storage Access Framework ---

    fun exportExcelToUri(
        uri: Uri,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMemberId: Long?
    ) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { os ->
                        XlsxExporter.exportWorkbook(
                            outputStream = os,
                            periodLabel = periodLabel,
                            startDate = startDate,
                            endDate = endDate,
                            selectedMemberId = selectedMemberId,
                            members = state.members,
                            deposits = state.deposits,
                            attendance = state.attendance,
                            fines = state.fines,
                            duties = state.duties,
                            expenses = state.expenses,
                            adjustments = state.adjustments,
                            settings = state.settings
                        )
                    } ?: error("Cannot open output file.")
                }
                notify("Excel workbook (.xlsx) exported successfully.")
            } catch (e: Exception) {
                notify("Excel export failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun exportPdfToUri(
        uri: Uri,
        reportType: PdfReportType,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMemberId: Long?
    ) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                val member = selectedMemberId?.let { id -> state.members.find { it.id == id } }
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { os ->
                        PdfReportExporter.exportPdf(
                            outputStream = os,
                            reportType = reportType,
                            periodLabel = periodLabel,
                            startDate = startDate,
                            endDate = endDate,
                            selectedMember = member,
                            members = state.members,
                            deposits = state.deposits,
                            attendance = state.attendance,
                            fines = state.fines,
                            expenses = state.expenses,
                            adjustments = state.adjustments,
                            settings = state.settings
                        )
                    } ?: error("Cannot open output file.")
                }
                notify("PDF report exported successfully.")
            } catch (e: Exception) {
                notify("PDF export failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun exportCsvToUri(
        uri: Uri,
        datasetType: CsvDatasetType,
        selectedMemberId: Long?,
        startDate: String?,
        endDate: String?
    ) {
        viewModelScope.launch {
            try {
                val state = uiState.value
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { os ->
                        CsvExporter.exportCsv(
                            outputStream = os,
                            datasetType = datasetType,
                            selectedMemberId = selectedMemberId,
                            startDate = startDate,
                            endDate = endDate,
                            members = state.members,
                            deposits = state.deposits,
                            attendance = state.attendance,
                            fines = state.fines,
                            expenses = state.expenses,
                            adjustments = state.adjustments
                        )
                    } ?: error("Cannot open output file.")
                }
                notify("CSV exported successfully.")
            } catch (e: Exception) {
                notify("CSV export failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun createShareIntentForExport(
        format: String,
        periodLabel: String,
        startDate: String?,
        endDate: String?,
        selectedMemberId: Long?,
        pdfReportType: PdfReportType = PdfReportType.FULL_MESS,
        csvDatasetType: CsvDatasetType = CsvDatasetType.TRANSACTIONS,
        onIntentReady: (Intent) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val app = getApplication<Application>()
                val state = uiState.value
                val dir = File(app.cacheDir, "exports").apply { mkdirs() }
                val stamp = MessDateUtils.todayIso()
                val (file, mime) = withContext(Dispatchers.IO) {
                    when (format) {
                        "xlsx" -> {
                            val f = File(dir, "mess_report_$stamp.xlsx")
                            FileOutputStream(f).use { os ->
                                XlsxExporter.exportWorkbook(
                                    os, periodLabel, startDate, endDate, selectedMemberId,
                                    state.members, state.deposits, state.attendance, state.fines,
                                    state.duties, state.expenses, state.adjustments, state.settings
                                )
                            }
                            f to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        }
                        "pdf" -> {
                            val f = File(dir, "mess_report_$stamp.pdf")
                            val member = selectedMemberId?.let { id -> state.members.find { it.id == id } }
                            FileOutputStream(f).use { os ->
                                PdfReportExporter.exportPdf(
                                    os, pdfReportType, periodLabel, startDate, endDate, member,
                                    state.members, state.deposits, state.attendance, state.fines,
                                    state.expenses, state.adjustments, state.settings
                                )
                            }
                            f to "application/pdf"
                        }
                        else -> {
                            val f = File(dir, "mess_data_$stamp.csv")
                            FileOutputStream(f).use { os ->
                                CsvExporter.exportCsv(
                                    os, csvDatasetType, selectedMemberId, startDate, endDate,
                                    state.members, state.deposits, state.attendance, state.fines,
                                    state.expenses, state.adjustments
                                )
                            }
                            f to "text/csv"
                        }
                    }
                }
                val contentUri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                onIntentReady(Intent.createChooser(shareIntent, "Share Mess Report"))
            } catch (e: Exception) {
                notify("Unable to prepare share file: ${e.message ?: "Unknown error"}")
            }
        }
    }

    // --- Backup & Restore ---

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { os ->
                        BackupManager.exportBackupJson(database, os)
                    } ?: error("Cannot open backup destination.")
                }
                notify("Backup file created successfully.")
            } catch (e: Exception) {
                notify("Backup failed: ${e.message ?: "Unknown error"}")
            }
        }
    }

    fun inspectBackupUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        BackupManager.validateBackup(input)
                    } ?: BackupValidationResult.Invalid("Cannot open selected file.")
                } catch (e: Exception) {
                    BackupValidationResult.Invalid("Error reading file: ${e.message}")
                }
            }
            when (result) {
                is BackupValidationResult.Valid -> _pendingBackupPreview.value = result.preview
                is BackupValidationResult.Invalid -> notify(result.error)
            }
        }
    }

    fun cancelBackupRestore() {
        _pendingBackupPreview.value = null
    }

    fun confirmBackupRestore() {
        val preview = _pendingBackupPreview.value ?: return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    BackupManager.restoreFromValidatedBackup(database, preview)
                }
                _pendingBackupPreview.value = null
                notify("Backup restored (${preview.memberCount} members, ${preview.depositCount} deposits).")
            } catch (e: Exception) {
                _pendingBackupPreview.value = null
                notify("Restore failed safely (existing data preserved): ${e.message ?: "Unknown error"}")
            }
        }
    }
}
