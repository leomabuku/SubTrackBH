package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "reminder_logs",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["createdAt"]),
        Index(value = ["status"])
    ]
)
data class ReminderLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val subscriberId: Long,
    val templateKey: String,
    val channel: ReminderChannel = ReminderChannel.WHATSAPP,
    val status: ReminderStatus = ReminderStatus.PENDING,
    val messagePreview: String,
    val createdAt: Long = System.currentTimeMillis(),
    val sentAt: Long? = null,
    val notes: String = "",
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class ReminderChannel {
    WHATSAPP,
    SMS,
    SHARE,
    WHATSAPP_GROUP,
    BROADCAST,
    IN_APP
}

enum class ReminderStatus {
    PENDING,
    SENT,
    FAILED,
    CANCELLED
}
