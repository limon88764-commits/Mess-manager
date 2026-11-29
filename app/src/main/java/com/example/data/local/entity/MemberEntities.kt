package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val openingBalance: Double = 0.0,
    val customMealRate: Double? = null,
    val isActive: Boolean = true,
    val joinedDate: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "deposits",
    indices = [Index("memberId"), Index("date")]
)
data class DepositEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val amount: Double,
    val date: String,
    val note: String = "",
    val isReversed: Boolean = false,
    val reversalReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "adjustments",
    indices = [Index("memberId"), Index("date")]
)
data class AdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    /**
     * CREDIT: increases available balance
     * OTHER_CHARGE: decreases available balance
     * ADJUSTMENT: signed amount (+ increases, - decreases)
     */
    val type: String,
    val amount: Double,
    val date: String,
    val description: String,
    val note: String = "",
    val isReversed: Boolean = false,
    val reversalReason: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val TYPE_CREDIT = "CREDIT"
        const val TYPE_OTHER_CHARGE = "OTHER_CHARGE"
        const val TYPE_ADJUSTMENT = "ADJUSTMENT"
    }
}
