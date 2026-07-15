package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "reconciliation_sessions",
    indices = [
        Index(value = ["startDate", "endDate"]),
        Index(value = ["status"])
    ]
)
data class ReconciliationSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDate: Long,
    val endDate: Long,
    val status: ReconciliationStatus = ReconciliationStatus.OPEN,
    val notes: String = "",
    val createdBy: String = "ADMIN",
    val createdAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null
)

enum class ReconciliationStatus {
    OPEN,
    BALANCED,
    DIFFERENCE_FOUND,
    CLOSED
}
