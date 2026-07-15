package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "audit_logs",
    indices = [
        Index(value = ["actorType"]),
        Index(value = ["entityType", "entityId"]),
        Index(value = ["createdAt"])
    ]
)
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorType: AuditActorType,
    val actorId: Long? = null,
    val action: String,
    val entityType: String,
    val entityId: Long,
    val oldValueJson: String? = null,
    val newValueJson: String? = null,
    val reason: String? = null,
    val performedBy: String = "Admin",
    val deviceInfo: String? = null,
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AuditActorType {
    ADMIN,
    SYSTEM,
    SUBSCRIBER
}
