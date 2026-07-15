package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "downtime_records",
    indices = [
        Index(value = ["startDateMillis"]),
        Index(value = ["endDateMillis"]),
        Index(value = ["isConfirmed"]),
        Index(value = ["isApplied"])
    ]
)
data class DowntimeRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val title: String = "Service outage",
    val startDateMillis: Long,
    val endDateMillis: Long,
    val durationDays: Int,
    val creditHours: Int = 0,
    val reason: String,
    val notes: String = "",
    val appliedBy: String = "",
    val includeSuspended: Boolean = false,
    val isConfirmed: Boolean = true,
    val isApplied: Boolean = false,
    val affectedSubscriberIds: String = "",
    val affectedWindowIds: String = "",
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
