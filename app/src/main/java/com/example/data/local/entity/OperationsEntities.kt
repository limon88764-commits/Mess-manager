package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "duties",
    indices = [Index("assignedMemberId"), Index("date")]
)
data class DutyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dutyType: String,
    val assignedMemberId: Long,
    val assignedMemberName: String,
    val date: String,
    /** "PENDING", "COMPLETED", "MISSED" */
    val status: String = STATUS_PENDING,
    val note: String = "",
    val fineAppliedId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_MISSED = "MISSED"

        val DEFAULT_DUTY_TYPES = listOf(
            "Bazar duty",
            "Toilet cleaning",
            "Kitchen cleaning",
            "Room cleaning",
            "Garbage disposal"
        )
    }
}

@Entity(
    tableName = "expenses",
    indices = [Index("date"), Index("category")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val amount: Double,
    val date: String,
    val description: String,
    val note: String = "",
    val receiptPath: String? = null,
    val isReversed: Boolean = false,
    val reversalReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            "Rice",
            "Vegetables",
            "Fish",
            "Meat",
            "Oil",
            "Spices",
            "Other bazar",
            "Electricity",
            "Water",
            "Gas",
            "Cleaning supplies",
            "Other expenses"
        )
    }
}

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val messName: String = "Mess Manager",
    val defaultMealCharge: Double = 35.0,
    val defaultAbsenceFine: Double = 10.0,
    val initialMessCash: Double = 0.0,
    /** "SYSTEM", "LIGHT", "DARK" */
    val themeMode: String = "SYSTEM",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "audit_logs",
    indices = [Index("timestamp"), Index("entityType")]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: Long,
    val action: String,
    val summary: String,
    val details: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
