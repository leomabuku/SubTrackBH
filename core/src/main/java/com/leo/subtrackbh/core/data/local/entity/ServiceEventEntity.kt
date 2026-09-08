package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "service_events",
    foreignKeys = [
        ForeignKey(
            entity = SubscriberEntity::class,
            parentColumns = ["id"],
            childColumns = ["subscriberId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [Index("subscriberId"), Index("effectiveAt"), Index(value = ["remoteId"], unique = true)]
)
data class ServiceEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriberId: Long,
    val type: ServiceEventType,
    val effectiveAt: Long,
    val reason: String,
    val performedBy: String = "Admin",
    val notes: String = "",
    val remoteId: String,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class ServiceEventType {
    CONNECTED,
    BLOCKED,
    UNBLOCKED,
    ADMIN_DISCONNECTED,
    RECONNECTED,
    TERMINATED,
    ARCHIVED,
    RESTORED
}
