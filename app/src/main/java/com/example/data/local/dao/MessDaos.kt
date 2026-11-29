package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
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
import kotlinx.coroutines.flow.Flow

@Dao
interface MemberDao {
    @Query("SELECT * FROM members ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY isActive DESC, name COLLATE NOCASE ASC")
    suspend fun getAllMembersOnce(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE id = :id")
    suspend fun getMemberById(id: Long): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Query("DELETE FROM members")
    suspend fun clearAll()
}

@Dao
interface DepositDao {
    @Query("SELECT * FROM deposits ORDER BY date DESC, createdAt DESC")
    fun observeAllDeposits(): Flow<List<DepositEntity>>

    @Query("SELECT * FROM deposits ORDER BY date DESC, createdAt DESC")
    suspend fun getAllDepositsOnce(): List<DepositEntity>

    @Query("SELECT * FROM deposits WHERE id = :id")
    suspend fun getDepositById(id: Long): DepositEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeposit(deposit: DepositEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeposits(deposits: List<DepositEntity>)

    @Update
    suspend fun updateDeposit(deposit: DepositEntity)

    @Query("DELETE FROM deposits")
    suspend fun clearAll()
}

@Dao
interface AdjustmentDao {
    @Query("SELECT * FROM adjustments ORDER BY date DESC, createdAt DESC")
    fun observeAllAdjustments(): Flow<List<AdjustmentEntity>>

    @Query("SELECT * FROM adjustments ORDER BY date DESC, createdAt DESC")
    suspend fun getAllAdjustmentsOnce(): List<AdjustmentEntity>

    @Query("SELECT * FROM adjustments WHERE id = :id")
    suspend fun getAdjustmentById(id: Long): AdjustmentEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAdjustment(adjustment: AdjustmentEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAdjustments(adjustments: List<AdjustmentEntity>)

    @Update
    suspend fun updateAdjustment(adjustment: AdjustmentEntity)

    @Query("DELETE FROM adjustments")
    suspend fun clearAll()
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance ORDER BY date DESC, memberId ASC")
    fun observeAllAttendance(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance ORDER BY date DESC, memberId ASC")
    suspend fun getAllAttendanceOnce(): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE memberId = :memberId AND date = :date LIMIT 1")
    suspend fun getByMemberAndDate(memberId: Long, date: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttendance(record: AttendanceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendanceList(records: List<AttendanceEntity>)

    @Update
    suspend fun updateAttendance(record: AttendanceEntity)

    @Query("DELETE FROM attendance WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM attendance")
    suspend fun clearAll()
}

@Dao
interface FineCategoryDao {
    @Query("SELECT * FROM fine_categories ORDER BY isSystemDefault DESC, name COLLATE NOCASE ASC")
    fun observeAllCategories(): Flow<List<FineCategoryEntity>>

    @Query("SELECT * FROM fine_categories ORDER BY isSystemDefault DESC, name COLLATE NOCASE ASC")
    suspend fun getAllCategoriesOnce(): List<FineCategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: FineCategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<FineCategoryEntity>)

    @Update
    suspend fun updateCategory(category: FineCategoryEntity)

    @Query("DELETE FROM fine_categories")
    suspend fun clearAll()
}

@Dao
interface FineDao {
    @Query("SELECT * FROM fines ORDER BY date DESC, createdAt DESC")
    fun observeAllFines(): Flow<List<FineEntity>>

    @Query("SELECT * FROM fines ORDER BY date DESC, createdAt DESC")
    suspend fun getAllFinesOnce(): List<FineEntity>

    @Query("SELECT * FROM fines WHERE id = :id")
    suspend fun getFineById(id: Long): FineEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFine(fine: FineEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFines(fines: List<FineEntity>)

    @Update
    suspend fun updateFine(fine: FineEntity)

    @Query("DELETE FROM fines")
    suspend fun clearAll()
}

@Dao
interface DutyDao {
    @Query("SELECT * FROM duties ORDER BY date DESC, createdAt DESC")
    fun observeAllDuties(): Flow<List<DutyEntity>>

    @Query("SELECT * FROM duties ORDER BY date DESC, createdAt DESC")
    suspend fun getAllDutiesOnce(): List<DutyEntity>

    @Query("SELECT * FROM duties WHERE id = :id")
    suspend fun getDutyById(id: Long): DutyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDuty(duty: DutyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDuties(duties: List<DutyEntity>)

    @Update
    suspend fun updateDuty(duty: DutyEntity)

    @Query("DELETE FROM duties WHERE id = :id")
    suspend fun deleteDutyById(id: Long)

    @Query("DELETE FROM duties")
    suspend fun clearAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY date DESC, createdAt DESC")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSettings(settings: AppSettingsEntity)
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC")
    suspend fun getAllLogsOnce(): List<AuditLogEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertLog(log: AuditLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<AuditLogEntity>)

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}
