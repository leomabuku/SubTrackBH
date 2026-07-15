package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "credit_notes",
    indices = [
        Index(value = ["creditNoteNumber"], unique = true),
        Index(value = ["subscriberId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["source"]),
        Index(value = ["appliedAt"])
    ]
)
data class CreditNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val creditNoteNumber: String,
    val subscriberId: Long,
    val invoiceId: Long? = null,
    val amount: Double,
    val reason: String,
    val source: CreditNoteSource,
    val appliedAt: Long = System.currentTimeMillis(),
    val isVoided: Boolean = false,
    val voidReason: String? = null,
    val reversedAt: Long? = null,

    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class CreditNoteSource {
    DOWNTIME,
    DISCOUNT,
    BILLING_CORRECTION,
    GOODWILL,
    OTHER
}
