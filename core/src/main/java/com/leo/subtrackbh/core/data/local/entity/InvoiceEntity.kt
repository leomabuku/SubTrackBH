package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "invoices",
    indices = [
        Index(value = ["invoiceNumber"], unique = true),
        Index(value = ["subscriberId"]),
        Index(value = ["subscriptionWindowId"]),
        Index(value = ["status"]),
        Index(value = ["dueAt"])
    ]
)
data class InvoiceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val invoiceNumber: String,
    val subscriberId: Long,
    val subscriptionWindowId: Long? = null,
    val billingPeriodStart: Long,
    val billingPeriodEnd: Long,
    val grossAmount: Double,
    val discountAmount: Double = 0.0,
    val creditAmount: Double = 0.0,
    val taxAmount: Double = 0.0,
    val netAmount: Double = (grossAmount - discountAmount - creditAmount + taxAmount).coerceAtLeast(0.0),
    val amountPaid: Double = 0.0,
    val balance: Double = (netAmount - amountPaid).coerceAtLeast(0.0),
    val status: InvoiceStatus = InvoiceStatus.ISSUED,
    val issuedAt: Long = System.currentTimeMillis(),
    val dueAt: Long,
    val notes: String = "",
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

enum class InvoiceStatus {
    DRAFT,
    ISSUED,
    PARTIAL,
    PAID,
    OVERDUE,
    CANCELLED
}
