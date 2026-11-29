package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AdjustmentDao
import com.example.data.local.dao.AttendanceDao
import com.example.data.local.dao.AuditLogDao
import com.example.data.local.dao.DepositDao
import com.example.data.local.dao.DutyDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.FineCategoryDao
import com.example.data.local.dao.FineDao
import com.example.data.local.dao.MemberDao
import com.example.data.local.dao.SettingsDao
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        MemberEntity::class,
        DepositEntity::class,
        AdjustmentEntity::class,
        AttendanceEntity::class,
        FineCategoryEntity::class,
        FineEntity::class,
        DutyEntity::class,
        ExpenseEntity::class,
        AppSettingsEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MessDatabase : RoomDatabase() {
    abstract fun memberDao(): MemberDao
    abstract fun depositDao(): DepositDao
    abstract fun adjustmentDao(): AdjustmentDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun fineCategoryDao(): FineCategoryDao
    abstract fun fineDao(): FineDao
    abstract fun dutyDao(): DutyDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun settingsDao(): SettingsDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: MessDatabase? = null

        val DEFAULT_FINE_CATEGORIES = listOf(
            FineCategoryEntity(name = "Absence fine", defaultAmount = 10.0, isSystemDefault = true),
            FineCategoryEntity(name = "Didn't do bazar", defaultAmount = 50.0, isSystemDefault = true),
            FineCategoryEntity(name = "Didn't clean toilet", defaultAmount = 50.0, isSystemDefault = true),
            FineCategoryEntity(name = "Didn't clean kitchen", defaultAmount = 50.0, isSystemDefault = true),
            FineCategoryEntity(name = "Didn't clean common room", defaultAmount = 30.0, isSystemDefault = true),
            FineCategoryEntity(name = "Didn't dispose of garbage", defaultAmount = 20.0, isSystemDefault = true),
            FineCategoryEntity(name = "Other violations", defaultAmount = 20.0, isSystemDefault = true)
        )

        /**
         * Example non-destructive migration scaffold for future schema increments.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Schema v1 -> v2 migration placeholder preserving all existing data.
            }
        }

        fun getInstance(context: Context): MessDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MessDatabase::class.java,
                    "mess_manager.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { seedDefaults(it) }
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }

        suspend fun seedDefaults(database: MessDatabase) {
            val settingsDao = database.settingsDao()
            if (settingsDao.getSettingsOnce() == null) {
                settingsDao.saveSettings(AppSettingsEntity())
            }
            val categoryDao = database.fineCategoryDao()
            if (categoryDao.getAllCategoriesOnce().isEmpty()) {
                categoryDao.insertCategories(DEFAULT_FINE_CATEGORIES)
            }
        }
    }
}
