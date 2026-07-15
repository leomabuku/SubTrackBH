package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "support_tickets",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["category"]),
        Index(value = ["priority"]),
        Index(value = ["status"]),
        Index(value = ["createdAt"])
    ]
)
data class SupportTicketEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriberId: Long,
    val category: SupportTicketCategory,
    val priority: SupportTicketPriority = SupportTicketPriority.NORMAL,
    val status: SupportTicketStatus = SupportTicketStatus.OPEN,
    val message: String,
    val adminResponse: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val resolvedAt: Long? = null,
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null
)

enum class SupportTicketCategory {
    INTERNET_DOWN,
    SLOW_SPEED,
    PAYMENT_ISSUE,
    DEVICE_ISSUE,
    CONTACT_REQUEST,
    RECONNECTION_REQUEST,
    PAYMENT_PROOF,
    OTHER
}

enum class SupportTicketPriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT
}

enum class SupportTicketStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED
}
