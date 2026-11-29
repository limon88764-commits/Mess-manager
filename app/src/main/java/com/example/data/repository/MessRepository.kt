package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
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
import com.example.domain.MessDateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class AttendanceEntryInput(
    val memberId: Long,
    val status: String,
    val mealCharge: Double,
    val absenceFine: Double,
    val note: String = ""
)

class MessRepository(private val db: MessDatabase) {

    val membersFlow: Flow<List<MemberEntity>> = db.memberDao().observeAllMembers()
    val depositsFlow: Flow<List<DepositEntity>> = db.depositDao().observeAllDeposits()
    val adjustmentsFlow: Flow<List<AdjustmentEntity>> = db.adjustmentDao().observeAllAdjustments()
    val attendanceFlow: Flow<List<AttendanceEntity>> = db.attendanceDao().observeAllAttendance()
    val fineCategoriesFlow: Flow<List<FineCategoryEntity>> = db.fineCategoryDao().observeAllCategories()
    val finesFlow: Flow<List<FineEntity>> = db.fineDao().observeAllFines()
    val dutiesFlow: Flow<List<DutyEntity>> = db.dutyDao().observeAllDuties()
    val expensesFlow: Flow<List<ExpenseEntity>> = db.expenseDao().observeAllExpenses()
    val settingsFlow: Flow<AppSettingsEntity> = db.settingsDao().observeSettings().map { it ?: AppSettingsEntity() }
    val auditLogsFlow: Flow<List<AuditLogEntity>> = db.auditLogDao().observeRecentLogs()

    suspend fun ensureSeeded() {
        MessDatabase.seedDefaults(db)
    }

    // --- Members ---

    suspend fun addMember(
        name: String,
        phone: String,
        openingBalance: Double,
        customMealRate: Double?,
        joinedDate: String = MessDateUtils.todayIso()
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = db.memberDao().insertMember(
            MemberEntity(
                name = name.trim(),
                phone = phone.trim(),
                openingBalance = openingBalance,
                customMealRate = customMealRate,
                isActive = true,
                joinedDate = joinedDate,
                createdAt = now
            )
        )
        log(
            entityType = "MEMBER",
            entityId = id,
            action = "CREATE",
            summary = "Added member ${name.trim()}",
            details = "Opening balance: ${MessDateUtils.formatTaka(openingBalance)}"
        )
        id
    }

    suspend fun updateMember(member: MemberEntity) = db.withTransaction {
        db.memberDao().updateMember(member.copy(name = member.name.trim(), phone = member.phone.trim()))
        log(
            entityType = "MEMBER",
            entityId = member.id,
            action = "UPDATE",
            summary = "Updated member ${member.name.trim()}",
            details = "Phone: ${member.phone.ifBlank { "N/A" }}, Opening: ${MessDateUtils.formatTaka(member.openingBalance)}, Active: ${member.isActive}"
        )
    }

    suspend fun setMemberActive(memberId: Long, active: Boolean) = db.withTransaction {
        val existing = db.memberDao().getMemberById(memberId) ?: return@withTransaction
        db.memberDao().updateMember(existing.copy(isActive = active))
        log(
            entityType = "MEMBER",
            entityId = memberId,
            action = if (active) "REACTIVATE" else "DEACTIVATE",
            summary = "${if (active) "Reactivated" else "Deactivated"} ${existing.name}",
            details = "All historical financial records preserved."
        )
    }

    // --- Deposits ---

    suspend fun addDeposit(
        memberId: Long,
        amount: Double,
        date: String,
        note: String
    ): Long = db.withTransaction {
        val member = db.memberDao().getMemberById(memberId)
        val now = System.currentTimeMillis()
        val id = db.depositDao().insertDeposit(
            DepositEntity(
                memberId = memberId,
                amount = amount,
                date = date,
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        log(
            entityType = "DEPOSIT",
            entityId = id,
            action = "CREATE",
            summary = "Deposit ${MessDateUtils.formatTaka(amount)} for ${member?.name ?: "Member #$memberId"}",
            details = "Date: $date${if (note.isNotBlank()) " | Note: ${note.trim()}" else ""}"
        )
        id
    }

    suspend fun updateDeposit(deposit: DepositEntity) = db.withTransaction {
        val old = db.depositDao().getDepositById(deposit.id)
        val updated = deposit.copy(note = deposit.note.trim(), updatedAt = System.currentTimeMillis())
        db.depositDao().updateDeposit(updated)
        log(
            entityType = "DEPOSIT",
            entityId = deposit.id,
            action = "UPDATE",
            summary = "Edited deposit #${deposit.id}",
            details = "Old: ${old?.let { MessDateUtils.formatTaka(it.amount) } ?: "?"} on ${old?.date ?: "?"} -> New: ${MessDateUtils.formatTaka(updated.amount)} on ${updated.date}"
        )
    }

    suspend fun reverseDeposit(depositId: Long, reason: String) = db.withTransaction {
        val existing = db.depositDao().getDepositById(depositId) ?: return@withTransaction
        if (existing.isReversed) return@withTransaction
        db.depositDao().updateDeposit(
            existing.copy(
                isReversed = true,
                reversalReason = reason.trim().ifBlank { "Reversed by manager" },
                updatedAt = System.currentTimeMillis()
            )
        )
        log(
            entityType = "DEPOSIT",
            entityId = depositId,
            action = "REVERSE",
            summary = "Reversed deposit of ${MessDateUtils.formatTaka(existing.amount)}",
            details = "Date: ${existing.date} | Reason: ${reason.ifBlank { "Reversed by manager" }}"
        )
    }

    // --- Adjustments & Other Charges ---

    suspend fun addAdjustment(
        memberId: Long,
        type: String,
        amount: Double,
        date: String,
        description: String,
        note: String = ""
    ): Long = db.withTransaction {
        val member = db.memberDao().getMemberById(memberId)
        val now = System.currentTimeMillis()
        val id = db.adjustmentDao().insertAdjustment(
            AdjustmentEntity(
                memberId = memberId,
                type = type,
                amount = amount,
                date = date,
                description = description.trim(),
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        log(
            entityType = "ADJUSTMENT",
            entityId = id,
            action = "CREATE",
            summary = "$type ${MessDateUtils.formatTaka(amount)} for ${member?.name ?: "Member #$memberId"}",
            details = "Date: $date | ${description.trim()}"
        )
        id
    }

    suspend fun reverseAdjustment(adjustmentId: Long, reason: String) = db.withTransaction {
        val existing = db.adjustmentDao().getAdjustmentById(adjustmentId) ?: return@withTransaction
        if (existing.isReversed) return@withTransaction
        db.adjustmentDao().updateAdjustment(
            existing.copy(
                isReversed = true,
                reversalReason = reason.trim().ifBlank { "Reversed by manager" },
                updatedAt = System.currentTimeMillis()
            )
        )
        log(
            entityType = "ADJUSTMENT",
            entityId = adjustmentId,
            action = "REVERSE",
            summary = "Reversed ${existing.type} of ${MessDateUtils.formatTaka(existing.amount)}",
            details = "Reason: ${reason.ifBlank { "Reversed by manager" }}"
        )
    }

    // --- Attendance (Upsert by unique (memberId, date) prevents duplicates) ---

    suspend fun saveDailyAttendance(
        date: String,
        entries: List<AttendanceEntryInput>
    ) = db.withTransaction {
        val now = System.currentTimeMillis()
        var presentCount = 0
        var absentCount = 0
        entries.forEach { entry ->
            val existing = db.attendanceDao().getByMemberAndDate(entry.memberId, date)
            val isPresent = entry.status == AttendanceEntity.STATUS_PRESENT
            if (isPresent) presentCount++ else absentCount++
            val meal = if (isPresent) entry.mealCharge else 0.0
            val fine = if (isPresent) 0.0 else entry.absenceFine

            val entity = if (existing != null) {
                existing.copy(
                    status = entry.status,
                    mealCharge = meal,
                    absenceFine = fine,
                    note = entry.note.trim(),
                    updatedAt = now
                )
            } else {
                AttendanceEntity(
                    memberId = entry.memberId,
                    date = date,
                    status = entry.status,
                    mealCharge = meal,
                    absenceFine = fine,
                    note = entry.note.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            }
            db.attendanceDao().upsertAttendance(entity)
        }
        log(
            entityType = "ATTENDANCE",
            entityId = 0,
            action = "SAVE_DAY",
            summary = "Saved attendance for $date",
            details = "Present: $presentCount, Absent: $absentCount"
        )
    }

    // --- Fine Categories & Fines ---

    suspend fun addFineCategory(name: String, defaultAmount: Double): Long = db.withTransaction {
        val id = db.fineCategoryDao().insertCategory(
            FineCategoryEntity(
                name = name.trim(),
                defaultAmount = defaultAmount,
                isSystemDefault = false,
                isActive = true
            )
        )
        log(
            entityType = "FINE_CATEGORY",
            entityId = id,
            action = "CREATE",
            summary = "Added fine category '${name.trim()}'",
            details = "Default amount: ${MessDateUtils.formatTaka(defaultAmount)}"
        )
        id
    }

    suspend fun updateFineCategory(category: FineCategoryEntity) = db.withTransaction {
        db.fineCategoryDao().updateCategory(category.copy(name = category.name.trim()))
        log(
            entityType = "FINE_CATEGORY",
            entityId = category.id,
            action = "UPDATE",
            summary = "Updated fine category '${category.name.trim()}'",
            details = "Default amount: ${MessDateUtils.formatTaka(category.defaultAmount)}"
        )
    }

    suspend fun applyFine(
        memberId: Long,
        categoryId: Long?,
        categoryName: String,
        amount: Double,
        date: String,
        description: String,
        relatedDutyId: Long? = null,
        relatedDutyTitle: String? = null,
        note: String = ""
    ): Long = db.withTransaction {
        val member = db.memberDao().getMemberById(memberId)
        val now = System.currentTimeMillis()
        val fineId = db.fineDao().insertFine(
            FineEntity(
                memberId = memberId,
                categoryId = categoryId,
                categoryName = categoryName.trim(),
                amount = amount,
                date = date,
                description = description.trim().ifBlank { categoryName.trim() },
                relatedDutyId = relatedDutyId,
                relatedDutyTitle = relatedDutyTitle,
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        if (relatedDutyId != null) {
            val duty = db.dutyDao().getDutyById(relatedDutyId)
            if (duty != null) {
                db.dutyDao().updateDuty(duty.copy(fineAppliedId = fineId, updatedAt = now))
            }
        }
        log(
            entityType = "FINE",
            entityId = fineId,
            action = "CREATE",
            summary = "Applied fine ${MessDateUtils.formatTaka(amount)} to ${member?.name ?: "Member #$memberId"}",
            details = "Category: ${categoryName.trim()} | Date: $date | ${description.trim()}"
        )
        fineId
    }

    suspend fun updateFine(fine: FineEntity) = db.withTransaction {
        val old = db.fineDao().getFineById(fine.id)
        val updated = fine.copy(
            categoryName = fine.categoryName.trim(),
            description = fine.description.trim(),
            note = fine.note.trim(),
            updatedAt = System.currentTimeMillis()
        )
        db.fineDao().updateFine(updated)
        log(
            entityType = "FINE",
            entityId = fine.id,
            action = "UPDATE",
            summary = "Edited fine #${fine.id}",
            details = "Old: ${old?.let { MessDateUtils.formatTaka(it.amount) } ?: "?"} -> New: ${MessDateUtils.formatTaka(updated.amount)} (${updated.categoryName})"
        )
    }

    suspend fun reverseFine(fineId: Long, reason: String) = db.withTransaction {
        val existing = db.fineDao().getFineById(fineId) ?: return@withTransaction
        if (existing.isReversed) return@withTransaction
        db.fineDao().updateFine(
            existing.copy(
                isReversed = true,
                reversalReason = reason.trim().ifBlank { "Reversed by manager" },
                updatedAt = System.currentTimeMillis()
            )
        )
        log(
            entityType = "FINE",
            entityId = fineId,
            action = "REVERSE",
            summary = "Reversed fine of ${MessDateUtils.formatTaka(existing.amount)} (${existing.categoryName})",
            details = "Date: ${existing.date} | Reason: ${reason.ifBlank { "Reversed by manager" }}"
        )
    }

    // --- Duties ---

    suspend fun assignDuty(
        title: String,
        dutyType: String,
        memberId: Long,
        memberName: String,
        date: String,
        note: String = ""
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = db.dutyDao().insertDuty(
            DutyEntity(
                title = title.trim().ifBlank { dutyType },
                dutyType = dutyType,
                assignedMemberId = memberId,
                assignedMemberName = memberName,
                date = date,
                status = DutyEntity.STATUS_PENDING,
                note = note.trim(),
                createdAt = now,
                updatedAt = now
            )
        )
        log(
            entityType = "DUTY",
            entityId = id,
            action = "CREATE",
            summary = "Assigned $dutyType to $memberName",
            details = "Date: $date"
        )
        id
    }

    suspend fun rotateDuties(
        dutyType: String,
        title: String,
        startDate: String,
        daysCount: Int,
        activeMembers: List<MemberEntity>
    ): Int = db.withTransaction {
        if (activeMembers.isEmpty() || daysCount <= 0) return@withTransaction 0
        val now = System.currentTimeMillis()
        val duties = (0 until daysCount).map { offset ->
            val member = activeMembers[offset % activeMembers.size]
            val date = MessDateUtils.addDays(startDate, offset)
            DutyEntity(
                title = title.trim().ifBlank { dutyType },
                dutyType = dutyType,
                assignedMemberId = member.id,
                assignedMemberName = member.name,
                date = date,
                status = DutyEntity.STATUS_PENDING,
                note = "Rotated schedule",
                createdAt = now,
                updatedAt = now
            )
        }
        db.dutyDao().insertDuties(duties)
        log(
            entityType = "DUTY",
            entityId = 0,
            action = "ROTATE",
            summary = "Rotated $dutyType for $daysCount days starting $startDate",
            details = "Members in rotation: ${activeMembers.joinToString { it.name }}"
        )
        duties.size
    }

    suspend fun updateDutyStatus(dutyId: Long, newStatus: String) = db.withTransaction {
        val existing = db.dutyDao().getDutyById(dutyId) ?: return@withTransaction
        db.dutyDao().updateDuty(
            existing.copy(status = newStatus, updatedAt = System.currentTimeMillis())
        )
        log(
            entityType = "DUTY",
            entityId = dutyId,
            action = "STATUS",
            summary = "Marked '${existing.title}' (${existing.assignedMemberName}) as $newStatus",
            details = "Date: ${existing.date}"
        )
    }

    suspend fun deleteDuty(dutyId: Long) = db.withTransaction {
        val existing = db.dutyDao().getDutyById(dutyId) ?: return@withTransaction
        db.dutyDao().deleteDutyById(dutyId)
        log(
            entityType = "DUTY",
            entityId = dutyId,
            action = "DELETE",
            summary = "Deleted duty '${existing.title}' for ${existing.assignedMemberName}",
            details = "Date: ${existing.date}"
        )
    }

    // --- Expenses ---

    suspend fun addExpense(
        category: String,
        amount: Double,
        date: String,
        description: String,
        note: String = "",
        receiptPath: String? = null
    ): Long = db.withTransaction {
        val now = System.currentTimeMillis()
        val id = db.expenseDao().insertExpense(
            ExpenseEntity(
                category = category,
                amount = amount,
                date = date,
                description = description.trim().ifBlank { category },
                note = note.trim(),
                receiptPath = receiptPath,
                createdAt = now,
                updatedAt = now
            )
        )
        log(
            entityType = "EXPENSE",
            entityId = id,
            action = "CREATE",
            summary = "Expense ${MessDateUtils.formatTaka(amount)} ($category)",
            details = "Date: $date | ${description.trim()}"
        )
        id
    }

    suspend fun updateExpense(expense: ExpenseEntity) = db.withTransaction {
        val old = db.expenseDao().getExpenseById(expense.id)
        val updated = expense.copy(
            description = expense.description.trim().ifBlank { expense.category },
            note = expense.note.trim(),
            updatedAt = System.currentTimeMillis()
        )
        db.expenseDao().updateExpense(updated)
        log(
            entityType = "EXPENSE",
            entityId = expense.id,
            action = "UPDATE",
            summary = "Edited expense #${expense.id}",
            details = "Old: ${old?.let { MessDateUtils.formatTaka(it.amount) } ?: "?"} -> New: ${MessDateUtils.formatTaka(updated.amount)} (${updated.category})"
        )
    }

    suspend fun reverseExpense(expenseId: Long, reason: String) = db.withTransaction {
        val existing = db.expenseDao().getExpenseById(expenseId) ?: return@withTransaction
        if (existing.isReversed) return@withTransaction
        db.expenseDao().updateExpense(
            existing.copy(
                isReversed = true,
                reversalReason = reason.trim().ifBlank { "Reversed by manager" },
                updatedAt = System.currentTimeMillis()
            )
        )
        log(
            entityType = "EXPENSE",
            entityId = expenseId,
            action = "REVERSE",
            summary = "Reversed expense of ${MessDateUtils.formatTaka(existing.amount)} (${existing.category})",
            details = "Date: ${existing.date} | Reason: ${reason.ifBlank { "Reversed by manager" }}"
        )
    }

    suspend fun copyReceiptPhotoToInternalStorage(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        return@withContext try {
            val dir = File(context.filesDir, "receipts").apply { mkdirs() }
            val dest = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            dest.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    // --- Settings ---

    suspend fun updateSettings(settings: AppSettingsEntity) = db.withTransaction {
        db.settingsDao().saveSettings(settings.copy(id = 1, updatedAt = System.currentTimeMillis()))
        log(
            entityType = "SETTINGS",
            entityId = 1,
            action = "UPDATE",
            summary = "Updated mess settings",
            details = "Meal: ${MessDateUtils.formatTaka(settings.defaultMealCharge)}, Absence fine: ${MessDateUtils.formatTaka(settings.defaultAbsenceFine)}, Theme: ${settings.themeMode}"
        )
    }

    // --- Full Snapshot Access for Exports & Backup ---

    suspend fun getAllMembersOnce() = db.memberDao().getAllMembersOnce()
    suspend fun getAllDepositsOnce() = db.depositDao().getAllDepositsOnce()
    suspend fun getAllAdjustmentsOnce() = db.adjustmentDao().getAllAdjustmentsOnce()
    suspend fun getAllAttendanceOnce() = db.attendanceDao().getAllAttendanceOnce()
    suspend fun getAllFineCategoriesOnce() = db.fineCategoryDao().getAllCategoriesOnce()
    suspend fun getAllFinesOnce() = db.fineDao().getAllFinesOnce()
    suspend fun getAllDutiesOnce() = db.dutyDao().getAllDutiesOnce()
    suspend fun getAllExpensesOnce() = db.expenseDao().getAllExpensesOnce()
    suspend fun getSettingsOnce() = db.settingsDao().getSettingsOnce() ?: AppSettingsEntity()
    suspend fun getAllAuditLogsOnce() = db.auditLogDao().getAllLogsOnce()

    private suspend fun log(
        entityType: String,
        entityId: Long,
        action: String,
        summary: String,
        details: String = ""
    ) {
        db.auditLogDao().insertLog(
            AuditLogEntity(
                entityType = entityType,
                entityId = entityId,
                action = action,
                summary = summary,
                details = details,
                timestamp = System.currentTimeMillis()
            )
        )
    }
}
