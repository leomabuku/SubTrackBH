package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "payments",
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
        Index(value = ["paidAt"]),
        Index(value = ["periodLabel"])
    ]
)
data class PaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val subscriberId: Long,
    val packageId: Long? = null,
    val invoiceId: Long? = null,
    val amount: Double,
    val expectedAmount: Double = amount,
    val grossExpectedAmount: Double = expectedAmount,
    val discountAmount: Double = 0.0,
    val discountReason: String = "",
    val netExpectedAmount: Double = (expectedAmount - discountAmount).coerceAtLeast(0.0),
    val periodStartMillis: Long = System.currentTimeMillis(),
    val periodEndMillis: Long = System.currentTimeMillis(),
    val cycleDays: Int = 30,
    val carriedBalanceBefore: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val method: PaymentMethod = PaymentMethod.CASH,
    val reference: String = "",
    val receivedBy: String = "",
    val oldExpiryDateMillis: Long? = null,
    val newExpiryDateMillis: Long? = null,
    val periodLabel: String,
    val paidAt: Long = System.currentTimeMillis(),
    val paymentDateSpecified: Boolean = false,
    val isConfirmed: Boolean = true,
    val isVoided: Boolean = false,
    val voidReason: String? = null,
    val reversedAt: Long? = null,
    val reversalTransactionId: Long? = null,
    val notes: String = "",
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class PaymentMethod {
    CASH,
    MOBILE_MONEY,
    AIRTEL_MONEY,
    MTN_MONEY,
    ZAMTEL_MONEY,
    BANK_TRANSFER,
    OTHER
}
