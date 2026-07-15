package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "receipts",
    indices = [
        Index(value = ["receiptNumber"], unique = true),
        Index(value = ["subscriberId"]),
        Index(value = ["paymentId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["receivedAt"])
    ]
)
data class ReceiptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val subscriberId: Long,
    val paymentId: Long,
    val invoiceId: Long? = null,
    val amount: Double,
    val method: PaymentMethod,
    val reference: String = "",
    val receivedBy: String = "ADMIN",
    val receivedAt: Long = System.currentTimeMillis(),
    val balanceAfterPayment: Double = 0.0,
    val notes: String = "",
    val pdfPath: String? = null,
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
