package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "daily_closings",
    indices = [
        Index(value = ["closingDate"], unique = true),
        Index(value = ["status"])
    ]
)
data class DailyClosingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val closingDate: Long,
    val openingCash: Double = 0.0,
    val cashReceived: Double = 0.0,
    val mobileMoneyReceived: Double = 0.0,
    val bankReceived: Double = 0.0,
    val expensesPaid: Double = 0.0,
    val expectedClosingBalance: Double = openingCash + cashReceived + mobileMoneyReceived + bankReceived - expensesPaid,
    val actualClosingBalance: Double = expectedClosingBalance,
    val difference: Double = actualClosingBalance - expectedClosingBalance,
    val notes: String = "",
    val closedBy: String = "ADMIN",
    val closedAt: Long = System.currentTimeMillis(),
    val status: ClosingStatus = ClosingStatus.CLOSED
)

enum class ClosingStatus {
    OPEN,
    CLOSED,
    REOPENED
}
