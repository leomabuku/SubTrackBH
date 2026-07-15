package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "settlements",
    indices = [
        Index(value = ["provider"]),
        Index(value = ["settlementDate"]),
        Index(value = ["status"])
    ]
)
data class SettlementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val provider: PaymentProvider,
    val grossAmount: Double,
    val fees: Double = 0.0,
    val netSettledAmount: Double = grossAmount - fees,
    val settlementDate: Long,
    val reference: String,
    val status: SettlementStatus = SettlementStatus.PENDING,
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class SettlementStatus {
    PENDING,
    SETTLED,
    FAILED,
    RECONCILED
}
