package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AdjustmentEntity
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.DepositEntity
import com.example.data.local.entity.FineEntity
import com.example.data.local.entity.MemberEntity
import com.example.domain.AccountingCalculator
import com.example.domain.MessDateUtils
import com.example.export.CsvDatasetType
import com.example.export.PdfReportType
import com.example.ui.components.AddEditDepositDialog
import com.example.ui.components.AddEditMemberDialog
import com.example.ui.components.ApplyEditFineDialog
import com.example.ui.components.DatePickerField
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MemberAdjustmentDialog
import com.example.ui.components.MessCard
import com.example.ui.components.MonthNavigatorBar
import com.example.ui.components.PurpleHeroBanner
import com.example.ui.components.ReversalReasonDialog
import com.example.ui.components.StatusPill
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PurpleSoft
import com.example.ui.viewmodel.MessUiState

private enum class ProfileFilterMode { ALL_TIME, MONTHLY, CUSTOM }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberDetailScreen(
    memberId: Long,
    uiState: MessUiState,
    onBack: () -> Unit,
    onUpdateMember: (MemberEntity) -> Unit,
    onToggleActive: (Long, Boolean) -> Unit,
    onAddDeposit: (memberId: Long, amount: Double, date: String, note: String) -> Unit,
    onUpdateDeposit: (DepositEntity) -> Unit,
    onReverseDeposit: (Long, String) -> Unit,
    onApplyFine: (Long, Long?, String, Double, String, String, String) -> Unit,
    onUpdateFine: (FineEntity) -> Unit,
    onReverseFine: (Long, String) -> Unit,
    onAddAdjustment: (Long, String, Double, String, String, String) -> Unit,
    onReverseAdjustment: (Long, String) -> Unit,
    onExportPdf: (Uri, PdfReportType, String, String?, String?, Long?) -> Unit,
    onExportCsv: (Uri, CsvDatasetType, Long?, String?, String?) -> Unit,
    onExportExcel: (Uri, String, String?, String?, Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val member = uiState.members.find { it.id == memberId }
    if (member == null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Member Not Found") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                )
            }
        ) { inner ->
            Box(Modifier.fillMaxSize().padding(inner), contentAlignment = Alignment.Center) {
                Text("This member record could not be found.")
            }
        }
        return
    }

    var filterMode by remember { mutableStateOf(ProfileFilterMode.ALL_TIME) }
    var selectedMonth by remember { mutableStateOf(MessDateUtils.currentMonthPrefix()) }
    var customStart by remember { mutableStateOf(MessDateUtils.monthRange().first) }
    var customEnd by remember { mutableStateOf(MessDateUtils.todayIso()) }

    val (startDate, endDate, periodLabel) = remember(filterMode, selectedMonth, customStart, customEnd) {
        when (filterMode) {
            ProfileFilterMode.ALL_TIME -> Triple(null, null, "All-Time History")
            ProfileFilterMode.MONTHLY -> {
                val range = MessDateUtils.monthRange(selectedMonth)
                Triple(range.first, range.second, MessDateUtils.formatMonthLabel(selectedMonth))
            }
            ProfileFilterMode.CUSTOM -> {
                val s = minOf(customStart, customEnd)
                val e = maxOf(customStart, customEnd)
                Triple(s, e, "$s to $e")
            }
        }
    }

    val summary = remember(member, uiState.deposits, uiState.attendance, uiState.fines, uiState.adjustments, startDate, endDate) {
        AccountingCalculator.calculateMemberSummary(
            member = member,
            deposits = uiState.deposits,
            attendance = uiState.attendance,
            fines = uiState.fines,
            adjustments = uiState.adjustments,
            startDate = startDate,
            endDate = endDate
        )
    }

    val allTimeSummary = remember(member, uiState.deposits, uiState.attendance, uiState.fines, uiState.adjustments) {
        AccountingCalculator.calculateMemberSummary(
            member = member,
            deposits = uiState.deposits,
            attendance = uiState.attendance,
            fines = uiState.fines,
            adjustments = uiState.adjustments
        )
    }

    val dailyRecords = remember(member.id, uiState.attendance, uiState.fines, startDate, endDate) {
        AccountingCalculator.buildDailyMemberRecords(
            memberId = member.id,
            attendance = uiState.attendance,
            fines = uiState.fines,
            startDate = startDate,
            endDate = endDate
        )
    }

    val depositHistory = remember(member, uiState.deposits, uiState.attendance, uiState.fines, uiState.adjustments, startDate, endDate) {
        AccountingCalculator.buildDepositHistoryWithRunningBalance(
            member = member,
            deposits = uiState.deposits,
            attendance = uiState.attendance,
            fines = uiState.fines,
            adjustments = uiState.adjustments
        ).filter { MessDateUtils.isWithinRange(it.deposit.date, startDate, endDate) }
    }

    val fineHistory = remember(member.id, uiState.fines, startDate, endDate) {
        uiState.fines.filter {
            it.memberId == member.id && MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
    }

    val adjustmentHistory = remember(member.id, uiState.adjustments, startDate, endDate) {
        uiState.adjustments.filter {
            it.memberId == member.id && MessDateUtils.isWithinRange(it.date, startDate, endDate)
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditMember by remember { mutableStateOf(false) }
    var showAddDeposit by remember { mutableStateOf(false) }
    var editingDeposit by remember { mutableStateOf<DepositEntity?>(null) }
    var reversingDeposit by remember { mutableStateOf<DepositEntity?>(null) }
    var showApplyFine by remember { mutableStateOf(false) }
    var editingFine by remember { mutableStateOf<FineEntity?>(null) }
    var reversingFine by remember { mutableStateOf<FineEntity?>(null) }
    var showAdjustmentDialog by remember { mutableStateOf(false) }
    var reversingAdjustment by remember { mutableStateOf<AdjustmentEntity?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showDeactivateConfirm by remember { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let { onExportPdf(it, PdfReportType.INDIVIDUAL_MEMBER, periodLabel, startDate, endDate, member.id) }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { onExportCsv(it, CsvDatasetType.TRANSACTIONS, member.id, startDate, endDate) }
    }
    val xlsxLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri ->
        uri?.let { onExportExcel(it, periodLabel, startDate, endDate, member.id) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(member.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = member.phone.ifBlank { if (member.isActive) "Active Member" else "Deactivated Member" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("member_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showEditMember = true }, modifier = Modifier.testTag("edit_member_button")) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Member")
                    }
                    IconButton(onClick = { showExportDialog = true }, modifier = Modifier.testTag("export_member_button")) {
                        Icon(Icons.Default.FileDownload, contentDescription = "Export Individual Report")
                    }
                    IconButton(onClick = { showDeactivateConfirm = true }) {
                        Icon(
                            if (member.isActive) Icons.Default.PersonOff else Icons.Default.PersonOutline,
                            contentDescription = if (member.isActive) "Deactivate Member" else "Reactivate Member"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Summary") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Daily") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Money") })
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Fines") })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Period Filter Controls
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = filterMode == ProfileFilterMode.ALL_TIME,
                                onClick = { filterMode = ProfileFilterMode.ALL_TIME },
                                label = { Text("All-Time") }
                            )
                            FilterChip(
                                selected = filterMode == ProfileFilterMode.MONTHLY,
                                onClick = { filterMode = ProfileFilterMode.MONTHLY },
                                label = { Text("Monthly") }
                            )
                            FilterChip(
                                selected = filterMode == ProfileFilterMode.CUSTOM,
                                onClick = { filterMode = ProfileFilterMode.CUSTOM },
                                label = { Text("Custom Range") }
                            )
                        }
                        if (filterMode == ProfileFilterMode.MONTHLY) {
                            MonthNavigatorBar(yearMonth = selectedMonth, onMonthChange = { selectedMonth = it })
                        } else if (filterMode == ProfileFilterMode.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DatePickerField(
                                    label = "From",
                                    isoDate = customStart,
                                    onDateSelected = { customStart = it },
                                    modifier = Modifier.weight(1f)
                                )
                                DatePickerField(
                                    label = "To",
                                    isoDate = customEnd,
                                    onDateSelected = { customEnd = it },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                when (selectedTab) {
                    0 -> {
                        // Hero Current Balance + Quick Profile Actions
                        item {
                            PurpleHeroBanner {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Current Available Balance",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                        StatusPill(
                                            text = if (member.isActive) "Active" else "Deactivated",
                                            containerColor = Color.White.copy(alpha = 0.2f),
                                            contentColor = Color.White
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = MessDateUtils.formatTaka(allTimeSummary.availableBalance),
                                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = Color.White,
                                        modifier = Modifier.testTag("member_available_balance")
                                    )
                                    if (filterMode != ProfileFilterMode.ALL_TIME) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Period Closing ($periodLabel): ${MessDateUtils.formatTaka(summary.availableBalance)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                            }
                        }

                        // Profile Action Buttons
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showAddDeposit = true },
                                    modifier = Modifier.weight(1f).testTag("profile_add_money_button")
                                ) {
                                    Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Money")
                                }
                                OutlinedButton(
                                    onClick = { showApplyFine = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Fine")
                                }
                                OutlinedButton(
                                    onClick = { showAdjustmentDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Adjust")
                                }
                            }
                        }

                        // Financial Summary Card
                        item {
                            MessCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Financial Summary ($periodLabel)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    HorizontalDivider()
                                    LedgerRow("Opening Balance", summary.openingBalance)
                                    LedgerRow("Total Money Added (Deposits)", summary.totalDeposits, EmeraldSuccess)
                                    if (summary.totalCredits != 0.0) {
                                        LedgerRow("Credits", summary.totalCredits, EmeraldSuccess)
                                    }
                                    LedgerRow("Total Meal Charges", -summary.totalMealCharges, CrimsonError)
                                    LedgerRow("Total Absence Fines", -summary.totalAbsenceFines, CrimsonError)
                                    LedgerRow("Total Additional Fines", -summary.totalAdditionalFines, CrimsonError)
                                    LedgerRow("Total Other Charges", -summary.totalOtherCharges, CrimsonError)
                                    LedgerRow("Total Adjustments", summary.totalAdjustments)
                                    HorizontalDivider()
                                    LedgerRow(
                                        label = if (filterMode == ProfileFilterMode.ALL_TIME) "Available Balance" else "Closing Balance",
                                        amount = summary.availableBalance,
                                        valueColor = if (summary.availableBalance >= 0) EmeraldSuccess else CrimsonError,
                                        bold = true
                                    )
                                }
                            }
                        }

                        // Attendance Summary + Monthly Attendance Calendar
                        item {
                            val calMonth = if (filterMode == ProfileFilterMode.MONTHLY) selectedMonth else MessDateUtils.currentMonthPrefix()
                            MessCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Attendance Summary", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${summary.totalPresentDays} Present • ${summary.totalAbsentDays} Absent",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Text(
                                        text = "Monthly Calendar (${MessDateUtils.formatMonthLabel(calMonth)})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    MonthlyAttendanceCalendar(
                                        yearMonth = calMonth,
                                        attendance = uiState.attendance.filter { it.memberId == member.id },
                                        fines = uiState.fines.filter { it.memberId == member.id && !it.isReversed }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        // Daily Records (Compact P35, A10, P35 + F10)
                        if (dailyRecords.isEmpty()) {
                            item {
                                MessCard {
                                    EmptyStateView(
                                        icon = Icons.Default.History,
                                        title = "No daily records",
                                        message = "Attendance and daily fines for $periodLabel will appear here."
                                    )
                                }
                            }
                        } else {
                            items(dailyRecords, key = { it.date }) { record ->
                                MessCard {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = MessDateUtils.formatDisplayDate(record.date),
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = record.date,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            StatusPill(
                                                text = record.compactCode,
                                                containerColor = when {
                                                    record.attendance?.status == AttendanceEntity.STATUS_PRESENT && record.fines.isEmpty() -> EmeraldContainer
                                                    record.attendance?.status == AttendanceEntity.STATUS_ABSENT -> CrimsonContainer
                                                    else -> PurpleSoft
                                                },
                                                contentColor = when {
                                                    record.attendance?.status == AttendanceEntity.STATUS_PRESENT && record.fines.isEmpty() -> EmeraldSuccess
                                                    record.attendance?.status == AttendanceEntity.STATUS_ABSENT -> CrimsonError
                                                    else -> MaterialTheme.colorScheme.primary
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        if (record.attendance != null) {
                                            val label = if (record.attendance.status == AttendanceEntity.STATUS_PRESENT) {
                                                "Present • Meal charge: ${MessDateUtils.formatTaka(record.mealCharge)}"
                                            } else {
                                                "Absent • Absence fine: ${MessDateUtils.formatTaka(record.absenceFine)}"
                                            }
                                            Text(label, style = MaterialTheme.typography.bodySmall)
                                        }
                                        record.fines.forEach { f ->
                                            Text(
                                                text = "+ Fine (${f.categoryName}): ${MessDateUtils.formatTaka(f.amount)} — ${f.description}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = CrimsonError
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Day Total: ${MessDateUtils.formatTaka(record.totalDayCharge)}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        // Money / Deposit History
                        item {
                            MessCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Total Deposits ($periodLabel)", style = MaterialTheme.typography.bodySmall)
                                        Text(
                                            text = MessDateUtils.formatTaka(summary.totalDeposits),
                                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = EmeraldSuccess
                                        )
                                    }
                                    Button(onClick = { showAddDeposit = true }) {
                                        Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Money")
                                    }
                                }
                            }
                        }
                        if (depositHistory.isEmpty()) {
                            item {
                                MessCard {
                                    EmptyStateView(
                                        icon = Icons.Default.AddCard,
                                        title = "No deposits recorded",
                                        message = "Tap Add Money to record a deposit for ${member.name}."
                                    )
                                }
                            }
                        } else {
                            items(depositHistory, key = { it.deposit.id }) { item ->
                                val dep = item.deposit
                                MessCard {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = MessDateUtils.formatDisplayDate(dep.date),
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = dep.note.ifBlank { "Member deposit" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = "+${MessDateUtils.formatTaka(dep.amount)}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    textDecoration = if (dep.isReversed) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = if (dep.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else EmeraldSuccess
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (dep.isReversed) {
                                                    "REVERSED: ${dep.reversalReason.orEmpty()}"
                                                } else {
                                                    "Balance after: ${MessDateUtils.formatTaka(item.balanceAfterTransaction)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (dep.isReversed) CrimsonError else MaterialTheme.colorScheme.primary
                                            )
                                            if (!dep.isReversed) {
                                                Row {
                                                    IconButton(onClick = { editingDeposit = dep }, modifier = Modifier.size(36.dp)) {
                                                        Icon(Icons.Default.Edit, contentDescription = "Edit deposit", modifier = Modifier.size(18.dp))
                                                    }
                                                    IconButton(onClick = { reversingDeposit = dep }, modifier = Modifier.size(36.dp)) {
                                                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Reverse deposit", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        // Fines & Adjustments History
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showApplyFine = true }, modifier = Modifier.weight(1f)) {
                                    Text("Apply Fine")
                                }
                                OutlinedButton(onClick = { showAdjustmentDialog = true }, modifier = Modifier.weight(1f)) {
                                    Text("Add Charge / Credit")
                                }
                            }
                        }
                        if (fineHistory.isEmpty() && adjustmentHistory.isEmpty()) {
                            item {
                                MessCard {
                                    EmptyStateView(
                                        icon = Icons.Default.Gavel,
                                        title = "No additional fines or adjustments",
                                        message = "Custom fines, duty fines, and manual adjustments appear here."
                                    )
                                }
                            }
                        } else {
                            items(fineHistory, key = { "fine_${it.id}" }) { fine ->
                                MessCard {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(fine.categoryName, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "${MessDateUtils.formatDisplayDate(fine.date)} • ${fine.description}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (!fine.relatedDutyTitle.isNullOrBlank()) {
                                                    Text(
                                                        text = "Related duty: ${fine.relatedDutyTitle}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                if (fine.note.isNotBlank()) {
                                                    Text("Note: ${fine.note}", style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                            Text(
                                                text = "-${MessDateUtils.formatTaka(fine.amount)}",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    textDecoration = if (fine.isReversed) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = if (fine.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else CrimsonError
                                            )
                                        }
                                        if (fine.isReversed) {
                                            Text(
                                                text = "REVERSED: ${fine.reversalReason.orEmpty()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonError
                                            )
                                        } else {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                TextButton(onClick = { editingFine = fine }) { Text("Edit") }
                                                TextButton(onClick = { reversingFine = fine }) { Text("Reverse") }
                                            }
                                        }
                                    }
                                }
                            }
                            items(adjustmentHistory, key = { "adj_${it.id}" }) { adj ->
                                val isPositive = adj.type == AdjustmentEntity.TYPE_CREDIT ||
                                    (adj.type == AdjustmentEntity.TYPE_ADJUSTMENT && adj.amount >= 0)
                                MessCard {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("${adj.type} • ${adj.description}", style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = MessDateUtils.formatDisplayDate(adj.date),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                text = (if (isPositive) "+" else "-") + MessDateUtils.formatTaka(kotlin.math.abs(adj.amount)),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    textDecoration = if (adj.isReversed) TextDecoration.LineThrough else TextDecoration.None
                                                ),
                                                color = if (adj.isReversed) MaterialTheme.colorScheme.onSurfaceVariant else if (isPositive) EmeraldSuccess else CrimsonError
                                            )
                                        }
                                        if (!adj.isReversed) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                                TextButton(onClick = { reversingAdjustment = adj }) { Text("Reverse") }
                                            }
                                        } else {
                                            Text(
                                                text = "REVERSED: ${adj.reversalReason.orEmpty()}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = CrimsonError
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditMember) {
        AddEditMemberDialog(
            initialMember = member,
            defaultMealCharge = uiState.settings.defaultMealCharge,
            onDismiss = { showEditMember = false },
            onSave = { name, phone, opening, customRate ->
                onUpdateMember(
                    member.copy(
                        name = name,
                        phone = phone,
                        openingBalance = opening,
                        customMealRate = customRate
                    )
                )
                showEditMember = false
            }
        )
    }

    if (showAddDeposit) {
        AddEditDepositDialog(
            members = uiState.members,
            fixedMember = member,
            onDismiss = { showAddDeposit = false },
            onSave = { mId, amt, date, note ->
                onAddDeposit(mId, amt, date, note)
                showAddDeposit = false
            }
        )
    }

    editingDeposit?.let { dep ->
        AddEditDepositDialog(
            members = uiState.members,
            fixedMember = member,
            initialDeposit = dep,
            onDismiss = { editingDeposit = null },
            onSave = { _, amt, date, note ->
                onUpdateDeposit(dep.copy(amount = amt, date = date, note = note))
                editingDeposit = null
            }
        )
    }

    reversingDeposit?.let { dep ->
        ReversalReasonDialog(
            title = "Reverse Deposit",
            summary = "Reverse ${MessDateUtils.formatTaka(dep.amount)} deposit from ${dep.date}? An audit trail record will be kept.",
            onDismiss = { reversingDeposit = null },
            onConfirm = { reason ->
                onReverseDeposit(dep.id, reason)
                reversingDeposit = null
            }
        )
    }

    if (showApplyFine) {
        ApplyEditFineDialog(
            members = uiState.members,
            categories = uiState.fineCategories,
            fixedMemberId = member.id,
            onDismiss = { showApplyFine = false },
            onSave = { mId, catId, catName, amt, date, desc, note ->
                onApplyFine(mId, catId, catName, amt, date, desc, note)
                showApplyFine = false
            }
        )
    }

    editingFine?.let { fine ->
        ApplyEditFineDialog(
            members = uiState.members,
            categories = uiState.fineCategories,
            fixedMemberId = member.id,
            initialFine = fine,
            onDismiss = { editingFine = null },
            onSave = { _, catId, catName, amt, date, desc, note ->
                onUpdateFine(fine.copy(categoryId = catId, categoryName = catName, amount = amt, date = date, description = desc, note = note))
                editingFine = null
            }
        )
    }

    reversingFine?.let { fine ->
        ReversalReasonDialog(
            title = "Reverse Fine",
            summary = "Reverse fine '${fine.categoryName}' (${MessDateUtils.formatTaka(fine.amount)})?",
            onDismiss = { reversingFine = null },
            onConfirm = { reason ->
                onReverseFine(fine.id, reason)
                reversingFine = null
            }
        )
    }

    if (showAdjustmentDialog) {
        MemberAdjustmentDialog(
            memberName = member.name,
            onDismiss = { showAdjustmentDialog = false },
            onSave = { type, amt, date, desc, note ->
                onAddAdjustment(member.id, type, amt, date, desc, note)
                showAdjustmentDialog = false
            }
        )
    }

    reversingAdjustment?.let { adj ->
        ReversalReasonDialog(
            title = "Reverse Adjustment",
            summary = "Reverse ${adj.type} (${MessDateUtils.formatTaka(adj.amount)})?",
            onDismiss = { reversingAdjustment = null },
            onConfirm = { reason ->
                onReverseAdjustment(adj.id, reason)
                reversingAdjustment = null
            }
        )
    }

    if (showExportDialog) {
        val safeName = member.name.replace(Regex("[^A-Za-z0-9_]"), "_")
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export ${member.name}'s Report") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Period: $periodLabel", style = MaterialTheme.typography.bodySmall)
                    Button(
                        onClick = {
                            showExportDialog = false
                            pdfLauncher.launch("${safeName}_statement.pdf")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export Individual PDF Statement") }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            xlsxLauncher.launch("${safeName}_workbook.xlsx")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export Excel (.xlsx)") }
                    OutlinedButton(
                        onClick = {
                            showExportDialog = false
                            csvLauncher.launch("${safeName}_transactions.csv")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Export CSV Ledger") }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeactivateConfirm) {
        AlertDialog(
            onDismissRequest = { showDeactivateConfirm = false },
            title = { Text(if (member.isActive) "Deactivate ${member.name}?" else "Reactivate ${member.name}?") },
            text = {
                Text(
                    if (member.isActive) {
                        "Deactivating removes ${member.name} from daily active attendance, while permanently preserving all historical deposits, meals, and fines."
                    } else {
                        "Reactivating restores ${member.name} to active attendance and duty rotation."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    onToggleActive(member.id, !member.isActive)
                    showDeactivateConfirm = false
                }) {
                    Text(if (member.isActive) "Deactivate" else "Reactivate")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LedgerRow(
    label: String,
    amount: Double,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = MessDateUtils.formatTaka(amount),
            style = (if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                .copy(fontFamily = JetBrainsMonoFontFamily),
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor
        )
    }
}

@Composable
private fun MonthlyAttendanceCalendar(
    yearMonth: String,
    attendance: List<AttendanceEntity>,
    fines: List<FineEntity>
) {
    val days = remember(yearMonth) { MessDateUtils.daysInMonth(yearMonth) }
    val offset = remember(yearMonth) { MessDateUtils.firstDayOfMonthOffset(yearMonth) }
    val attByDate = remember(attendance, yearMonth) {
        attendance.filter { it.date.startsWith(yearMonth) }.associateBy { it.date }
    }
    val fineDates = remember(fines, yearMonth) {
        fines.filter { it.date.startsWith(yearMonth) }.map { it.date }.toSet()
    }

    val headers = listOf("S", "M", "T", "W", "T", "F", "S")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        val cells = List(offset) { null } + days
        cells.chunked(7).forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (col in 0 until 7) {
                    val date = week.getOrNull(col)
                    if (date == null) {
                        Spacer(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val att = attByDate[date]
                        val hasFine = fineDates.contains(date)
                        val dayNum = date.takeLast(2).toIntOrNull()?.toString() ?: date
                        val bg = when (att?.status) {
                            AttendanceEntity.STATUS_PRESENT -> EmeraldContainer
                            AttendanceEntity.STATUS_ABSENT -> CrimsonContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        }
                        val fg = when (att?.status) {
                            AttendanceEntity.STATUS_PRESENT -> EmeraldSuccess
                            AttendanceEntity.STATUS_ABSENT -> CrimsonError
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg)
                                .then(
                                    if (hasFine) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                                    else Modifier
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = dayNum,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = fg
                                )
                                val tag = when (att?.status) {
                                    AttendanceEntity.STATUS_PRESENT -> if (hasFine) "P+F" else "P"
                                    AttendanceEntity.STATUS_ABSENT -> if (hasFine) "A+F" else "A"
                                    else -> if (hasFine) "F" else ""
                                }
                                if (tag.isNotEmpty()) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
