package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "monthly_closings",
    indices = [
        Index(value = ["year", "month"], unique = true),
        Index(value = ["status"])
    ]
)
data class MonthlyClosingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val year: Int,
    val month: Int,
    val totalBilled: Double = 0.0,
    val totalCollected: Double = 0.0,
    val totalExpenses: Double = 0.0,
    val netProfit: Double = totalCollected - totalExpenses,
    val outstandingBalance: Double = 0.0,
    val discountsGranted: Double = 0.0,
    val downtimeCredits: Double = 0.0,
    val newSubscribers: Int = 0,
    val lostSubscribers: Int = 0,
    val closedBy: String = "ADMIN",
    val closedAt: Long = System.currentTimeMillis(),
    val status: ClosingStatus = ClosingStatus.CLOSED,
    val notes: String = ""
)
