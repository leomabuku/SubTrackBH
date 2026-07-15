package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "app_notifications",
    indices = [
        Index(value = ["targetRole"]),
        Index(value = ["subscriberId"]),
        Index(value = ["type"]),
        Index(value = ["createdAt"])
    ]
)
data class AppNotificationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val subscriberId: Long? = null,
    val targetRole: NotificationTargetRole = NotificationTargetRole.ADMIN,
    val type: NotificationType = NotificationType.ADMIN_ACTION,
    val title: String,
    val message: String,
    val actionRoute: String = "",
    val readAt: Long? = null,
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class NotificationTargetRole {
    ADMIN,
    SUBSCRIBER
}

enum class NotificationType {
    ADMIN_ACTION,
    PAYMENT_UNPAID,
    PAYMENT_OVERDUE,
    EXPIRING_SOON,
    DISCONNECTED,
    FEEDBACK,
    MESSAGE,
    REMINDER
}
