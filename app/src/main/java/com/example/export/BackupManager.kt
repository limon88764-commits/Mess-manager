package com.example.export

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
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

data class BackupPreview(
    val exportedAt: Long,
    val messName: String,
    val memberCount: Int,
    val depositCount: Int,
    val attendanceCount: Int,
    val fineCount: Int,
    val dutyCount: Int,
    val expenseCount: Int,
    val adjustmentCount: Int,
    val rawJson: String
)

sealed class BackupValidationResult {
    data class Valid(val preview: BackupPreview) : BackupValidationResult()
    data class Invalid(val error: String) : BackupValidationResult()
}

object BackupManager {

    private const val APP_SIGNATURE = "mess_manager_offline_backup"
    private const val SCHEMA_VERSION = 1

    suspend fun exportBackupJson(db: MessDatabase, outputStream: OutputStream) {
        val settings = db.settingsDao().getSettingsOnce() ?: AppSettingsEntity()
        val members = db.memberDao().getAllMembersOnce()
        val deposits = db.depositDao().getAllDepositsOnce()
        val adjustments = db.adjustmentDao().getAllAdjustmentsOnce()
        val attendance = db.attendanceDao().getAllAttendanceOnce()
        val fineCategories = db.fineCategoryDao().getAllCategoriesOnce()
        val fines = db.fineDao().getAllFinesOnce()
        val duties = db.dutyDao().getAllDutiesOnce()
        val expenses = db.expenseDao().getAllExpensesOnce()
        val auditLogs = db.auditLogDao().getAllLogsOnce()

        val root = JSONObject().apply {
            put("app", APP_SIGNATURE)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("settings", JSONObject().apply {
                put("messName", settings.messName)
                put("defaultMealCharge", settings.defaultMealCharge)
                put("defaultAbsenceFine", settings.defaultAbsenceFine)
                put("initialMessCash", settings.initialMessCash)
                put("themeMode", settings.themeMode)
                put("updatedAt", settings.updatedAt)
            })
            put("members", JSONArray().apply {
                members.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("name", m.name)
                        put("phone", m.phone)
                        put("openingBalance", m.openingBalance)
                        if (m.customMealRate != null) put("customMealRate", m.customMealRate) else put("customMealRate", JSONObject.NULL)
                        put("isActive", m.isActive)
                        put("joinedDate", m.joinedDate)
                        put("createdAt", m.createdAt)
                    })
                }
            })
            put("deposits", JSONArray().apply {
                deposits.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("memberId", d.memberId)
                        put("amount", d.amount)
                        put("date", d.date)
                        put("note", d.note)
                        put("isReversed", d.isReversed)
                        put("reversalReason", d.reversalReason ?: JSONObject.NULL)
                        put("createdAt", d.createdAt)
                        put("updatedAt", d.updatedAt)
                    })
                }
            })
            put("adjustments", JSONArray().apply {
                adjustments.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("memberId", a.memberId)
                        put("type", a.type)
                        put("amount", a.amount)
                        put("date", a.date)
                        put("description", a.description)
                        put("note", a.note)
                        put("isReversed", a.isReversed)
                        put("reversalReason", a.reversalReason ?: JSONObject.NULL)
                        put("createdAt", a.createdAt)
                        put("updatedAt", a.updatedAt)
                    })
                }
            })
            put("attendance", JSONArray().apply {
                attendance.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("memberId", a.memberId)
                        put("date", a.date)
                        put("status", a.status)
                        put("mealCharge", a.mealCharge)
                        put("absenceFine", a.absenceFine)
                        put("note", a.note)
                        put("createdAt", a.createdAt)
                        put("updatedAt", a.updatedAt)
                    })
                }
            })
            put("fineCategories", JSONArray().apply {
                fineCategories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("defaultAmount", c.defaultAmount)
                        put("isSystemDefault", c.isSystemDefault)
                        put("isActive", c.isActive)
                    })
                }
            })
            put("fines", JSONArray().apply {
                fines.forEach { f ->
                    put(JSONObject().apply {
                        put("id", f.id)
                        put("memberId", f.memberId)
                        put("categoryId", f.categoryId ?: JSONObject.NULL)
                        put("categoryName", f.categoryName)
                        put("amount", f.amount)
                        put("date", f.date)
                        put("description", f.description)
                        put("relatedDutyId", f.relatedDutyId ?: JSONObject.NULL)
                        put("relatedDutyTitle", f.relatedDutyTitle ?: JSONObject.NULL)
                        put("note", f.note)
                        put("isReversed", f.isReversed)
                        put("reversalReason", f.reversalReason ?: JSONObject.NULL)
                        put("createdAt", f.createdAt)
                        put("updatedAt", f.updatedAt)
                    })
                }
            })
            put("duties", JSONArray().apply {
                duties.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("title", d.title)
                        put("dutyType", d.dutyType)
                        put("assignedMemberId", d.assignedMemberId)
                        put("assignedMemberName", d.assignedMemberName)
                        put("date", d.date)
                        put("status", d.status)
                        put("note", d.note)
                        put("fineAppliedId", d.fineAppliedId ?: JSONObject.NULL)
                        put("createdAt", d.createdAt)
                        put("updatedAt", d.updatedAt)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("date", e.date)
                        put("description", e.description)
                        put("note", e.note)
                        put("receiptPath", e.receiptPath ?: JSONObject.NULL)
                        put("isReversed", e.isReversed)
                        put("reversalReason", e.reversalReason ?: JSONObject.NULL)
                        put("createdAt", e.createdAt)
                        put("updatedAt", e.updatedAt)
                    })
                }
            })
            put("auditLogs", JSONArray().apply {
                auditLogs.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("entityType", l.entityType)
                        put("entityId", l.entityId)
                        put("action", l.action)
                        put("summary", l.summary)
                        put("details", l.details)
                        put("timestamp", l.timestamp)
                    })
                }
            })
        }

        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            writer.write(root.toString(2))
        }
    }

    fun validateBackup(inputStream: InputStream): BackupValidationResult {
        return try {
            val raw = inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            validateBackupString(raw)
        } catch (e: Exception) {
            BackupValidationResult.Invalid("Unable to read backup file: ${e.message ?: "Unknown error"}")
        }
    }

    fun validateBackupString(rawJson: String): BackupValidationResult {
        return try {
            val root = JSONObject(rawJson)
            if (root.optString("app") != APP_SIGNATURE) {
                return BackupValidationResult.Invalid("Invalid backup file: unrecognized Mess Manager signature.")
            }
            val version = root.optInt("schemaVersion", -1)
            if (version <= 0 || version > SCHEMA_VERSION) {
                return BackupValidationResult.Invalid("Unsupported backup schema version: $version.")
            }
            val requiredArrays = listOf("members", "deposits", "attendance", "fineCategories", "fines", "duties", "expenses")
            for (key in requiredArrays) {
                if (!root.has(key) || root.optJSONArray(key) == null) {
                    return BackupValidationResult.Invalid("Corrupted backup: missing '$key' dataset.")
                }
            }
            val settingsObj = root.optJSONObject("settings")
                ?: return BackupValidationResult.Invalid("Corrupted backup: missing settings block.")

            // Parse test to ensure all rows have valid required keys
            parseBackupPayload(root)

            BackupValidationResult.Valid(
                BackupPreview(
                    exportedAt = root.optLong("exportedAt", 0L),
                    messName = settingsObj.optString("messName", "Mess Manager"),
                    memberCount = root.getJSONArray("members").length(),
                    depositCount = root.getJSONArray("deposits").length(),
                    attendanceCount = root.getJSONArray("attendance").length(),
                    fineCount = root.getJSONArray("fines").length(),
                    dutyCount = root.getJSONArray("duties").length(),
                    expenseCount = root.getJSONArray("expenses").length(),
                    adjustmentCount = root.optJSONArray("adjustments")?.length() ?: 0,
                    rawJson = rawJson
                )
            )
        } catch (e: Exception) {
            BackupValidationResult.Invalid("Backup validation failed: ${e.message ?: "Malformed JSON"}")
        }
    }

    suspend fun restoreFromValidatedBackup(db: MessDatabase, preview: BackupPreview) {
        val root = JSONObject(preview.rawJson)
        val payload = parseBackupPayload(root)

        db.withTransaction {
            db.auditLogDao().clearAll()
            db.expenseDao().clearAll()
            db.dutyDao().clearAll()
            db.fineDao().clearAll()
            db.fineCategoryDao().clearAll()
            db.attendanceDao().clearAll()
            db.adjustmentDao().clearAll()
            db.depositDao().clearAll()
            db.memberDao().clearAll()

            db.settingsDao().saveSettings(payload.settings)
            if (payload.members.isNotEmpty()) db.memberDao().insertMembers(payload.members)
            if (payload.deposits.isNotEmpty()) db.depositDao().insertDeposits(payload.deposits)
            if (payload.adjustments.isNotEmpty()) db.adjustmentDao().insertAdjustments(payload.adjustments)
            if (payload.attendance.isNotEmpty()) db.attendanceDao().insertAttendanceList(payload.attendance)
            if (payload.fineCategories.isNotEmpty()) db.fineCategoryDao().insertCategories(payload.fineCategories)
            if (payload.fines.isNotEmpty()) db.fineDao().insertFines(payload.fines)
            if (payload.duties.isNotEmpty()) db.dutyDao().insertDuties(payload.duties)
            if (payload.expenses.isNotEmpty()) db.expenseDao().insertExpenses(payload.expenses)
            if (payload.auditLogs.isNotEmpty()) db.auditLogDao().insertLogs(payload.auditLogs)

            db.auditLogDao().insertLog(
                AuditLogEntity(
                    entityType = "BACKUP",
                    entityId = 0,
                    action = "RESTORE",
                    summary = "Restored database from backup",
                    details = "Members: ${payload.members.size}, Deposits: ${payload.deposits.size}, Attendance: ${payload.attendance.size}"
                )
            )
        }
    }

    private data class ParsedPayload(
        val settings: AppSettingsEntity,
        val members: List<MemberEntity>,
        val deposits: List<DepositEntity>,
        val adjustments: List<AdjustmentEntity>,
        val attendance: List<AttendanceEntity>,
        val fineCategories: List<FineCategoryEntity>,
        val fines: List<FineEntity>,
        val duties: List<DutyEntity>,
        val expenses: List<ExpenseEntity>,
        val auditLogs: List<AuditLogEntity>
    )

    private fun parseBackupPayload(root: JSONObject): ParsedPayload {
        val sObj = root.getJSONObject("settings")
        val settings = AppSettingsEntity(
            id = 1,
            messName = sObj.optString("messName", "Mess Manager"),
            defaultMealCharge = sObj.getDouble("defaultMealCharge"),
            defaultAbsenceFine = sObj.getDouble("defaultAbsenceFine"),
            initialMessCash = sObj.optDouble("initialMessCash", 0.0),
            themeMode = sObj.optString("themeMode", "SYSTEM"),
            updatedAt = sObj.optLong("updatedAt", System.currentTimeMillis())
        )

        val members = root.getJSONArray("members").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                MemberEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    phone = o.optString("phone", ""),
                    openingBalance = o.getDouble("openingBalance"),
                    customMealRate = if (o.isNull("customMealRate")) null else o.getDouble("customMealRate"),
                    isActive = o.optBoolean("isActive", true),
                    joinedDate = o.getString("joinedDate"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        }

        val deposits = root.getJSONArray("deposits").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DepositEntity(
                    id = o.getLong("id"),
                    memberId = o.getLong("memberId"),
                    amount = o.getDouble("amount"),
                    date = o.getString("date"),
                    note = o.optString("note", ""),
                    isReversed = o.optBoolean("isReversed", false),
                    reversalReason = if (o.isNull("reversalReason")) null else o.optString("reversalReason"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val adjustments = (root.optJSONArray("adjustments") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AdjustmentEntity(
                    id = o.getLong("id"),
                    memberId = o.getLong("memberId"),
                    type = o.getString("type"),
                    amount = o.getDouble("amount"),
                    date = o.getString("date"),
                    description = o.getString("description"),
                    note = o.optString("note", ""),
                    isReversed = o.optBoolean("isReversed", false),
                    reversalReason = if (o.isNull("reversalReason")) null else o.optString("reversalReason"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val attendance = root.getJSONArray("attendance").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AttendanceEntity(
                    id = o.getLong("id"),
                    memberId = o.getLong("memberId"),
                    date = o.getString("date"),
                    status = o.getString("status"),
                    mealCharge = o.getDouble("mealCharge"),
                    absenceFine = o.getDouble("absenceFine"),
                    note = o.optString("note", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val fineCategories = root.getJSONArray("fineCategories").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FineCategoryEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    defaultAmount = o.getDouble("defaultAmount"),
                    isSystemDefault = o.optBoolean("isSystemDefault", false),
                    isActive = o.optBoolean("isActive", true)
                )
            }
        }

        val fines = root.getJSONArray("fines").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FineEntity(
                    id = o.getLong("id"),
                    memberId = o.getLong("memberId"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    categoryName = o.getString("categoryName"),
                    amount = o.getDouble("amount"),
                    date = o.getString("date"),
                    description = o.getString("description"),
                    relatedDutyId = if (o.isNull("relatedDutyId")) null else o.getLong("relatedDutyId"),
                    relatedDutyTitle = if (o.isNull("relatedDutyTitle")) null else o.optString("relatedDutyTitle"),
                    note = o.optString("note", ""),
                    isReversed = o.optBoolean("isReversed", false),
                    reversalReason = if (o.isNull("reversalReason")) null else o.optString("reversalReason"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val duties = root.getJSONArray("duties").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DutyEntity(
                    id = o.getLong("id"),
                    title = o.getString("title"),
                    dutyType = o.getString("dutyType"),
                    assignedMemberId = o.getLong("assignedMemberId"),
                    assignedMemberName = o.getString("assignedMemberName"),
                    date = o.getString("date"),
                    status = o.getString("status"),
                    note = o.optString("note", ""),
                    fineAppliedId = if (o.isNull("fineAppliedId")) null else o.getLong("fineAppliedId"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val expenses = root.getJSONArray("expenses").let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ExpenseEntity(
                    id = o.getLong("id"),
                    category = o.getString("category"),
                    amount = o.getDouble("amount"),
                    date = o.getString("date"),
                    description = o.getString("description"),
                    note = o.optString("note", ""),
                    receiptPath = if (o.isNull("receiptPath")) null else o.optString("receiptPath"),
                    isReversed = o.optBoolean("isReversed", false),
                    reversalReason = if (o.isNull("reversalReason")) null else o.optString("reversalReason"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }
        }

        val auditLogs = (root.optJSONArray("auditLogs") ?: JSONArray()).let { arr ->
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AuditLogEntity(
                    id = o.getLong("id"),
                    entityType = o.getString("entityType"),
                    entityId = o.getLong("entityId"),
                    action = o.getString("action"),
                    summary = o.getString("summary"),
                    details = o.optString("details", ""),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        }

        return ParsedPayload(
            settings = settings,
            members = members,
            deposits = deposits,
            adjustments = adjustments,
            attendance = attendance,
            fineCategories = fineCategories,
            fines = fines,
            duties = duties,
            expenses = expenses,
            auditLogs = auditLogs
        )
    }
}
