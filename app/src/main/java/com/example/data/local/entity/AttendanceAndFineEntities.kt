package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "attendance",
    indices = [
        Index(value = ["memberId", "date"], unique = true),
        Index(value = ["date"])
    ]
)
data class AttendanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val date: String,
    /** "PRESENT" or "ABSENT" */
    val status: String,
    val mealCharge: Double,
    val absenceFine: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_PRESENT = "PRESENT"
        const val STATUS_ABSENT = "ABSENT"
    }
}

@Entity(tableName = "fine_categories")
data class FineCategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val defaultAmount: Double,
    val isSystemDefault: Boolean = false,
    val isActive: Boolean = true
)

@Entity(
    tableName = "fines",
    indices = [Index("memberId"), Index("date"), Index("categoryId")]
)
data class FineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val categoryId: Long? = null,
    val categoryName: String,
    val amount: Double,
    val date: String,
    val description: String,
    val relatedDutyId: Long? = null,
    val relatedDutyTitle: String? = null,
    val note: String = "",
    val isReversed: Boolean = false,
    val reversalReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
