package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "push_device_tokens",
    indices = [
        Index(value = ["token"], unique = true),
        Index(value = ["targetRole"]),
        Index(value = ["subscriberId"])
    ]
)
data class PushDeviceTokenEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subscriberId: Long? = null,
    val targetRole: NotificationTargetRole = NotificationTargetRole.ADMIN,
    val token: String,
    val deviceName: String = "",
    val platform: String = "android",
    val lastSeenAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
