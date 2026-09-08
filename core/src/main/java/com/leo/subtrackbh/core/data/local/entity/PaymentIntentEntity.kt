package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "payment_intents",
    indices = [
        Index(value = ["subscriberId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["status"]),
        Index(value = ["checkoutReference"], unique = true)
    ]
)
data class PaymentIntentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subscriberId: Long,
    val invoiceId: Long? = null,
    val amount: Double,
    val currency: String = "ZMW",
    val provider: PaymentProvider = PaymentProvider.MANUAL,
    val status: PaymentIntentStatus = PaymentIntentStatus.DRAFT,
    val checkoutReference: String,
    val providerReference: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val completedAt: Long? = null,
    val failureReason: String? = null,
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class PaymentProvider {
    MTN_MOMO,
    AIRTEL_MONEY,
    ZAMTEL,
    BANK_CARD,
    FLUTTERWAVE,
    DPO,
    PESAPAL,
    MANUAL,
    OTHER
}

enum class PaymentIntentStatus {
    DRAFT,
    PENDING,
    SUCCESSFUL,
    FAILED,
    EXPIRED,
    CANCELLED
}
