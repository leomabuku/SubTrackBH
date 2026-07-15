package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "payment_provider_transactions",
    foreignKeys = [
        ForeignKey(
            entity = PaymentIntentEntity::class,
            parentColumns = ["id"],
            childColumns = ["paymentIntentId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["paymentIntentId"]),
        Index(value = ["provider"]),
        Index(value = ["externalTransactionId"])
    ]
)
data class PaymentProviderTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val paymentIntentId: Long,
    val provider: PaymentProvider,
    val externalTransactionId: String,
    val providerReference: String,
    val amount: Double,
    val fees: Double = 0.0,
    val netAmount: Double = amount - fees,
    val status: PaymentIntentStatus,
    val rawProviderResponseJson: String = "",
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)
