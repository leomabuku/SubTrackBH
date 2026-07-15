package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "accounting_transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["debitAccountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["creditAccountId"],
            onDelete = ForeignKey.NO_ACTION,
            onUpdate = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["transactionNumber"], unique = true),
        Index(value = ["transactionType"]),
        Index(value = ["subscriberId"]),
        Index(value = ["invoiceId"]),
        Index(value = ["paymentId"]),
        Index(value = ["expenseId"]),
        Index(value = ["transactionDate"]),
        Index(value = ["debitAccountId"]),
        Index(value = ["creditAccountId"])
    ]
)
data class AccountingTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionNumber: String,
    val transactionType: AccountingTransactionType,
    val subscriberId: Long? = null,
    val invoiceId: Long? = null,
    val receiptId: Long? = null,
    val paymentId: Long? = null,
    val expenseId: Long? = null,
    val creditNoteId: Long? = null,
    val amount: Double,
    val debitAccountId: Long,
    val creditAccountId: Long,
    val description: String,
    val reference: String = "",
    val transactionDate: Long = System.currentTimeMillis(),
    val createdBy: String = "SYSTEM",
    val isReversed: Boolean = false,
    val reversalOfTransactionId: Long? = null,
    val voidReason: String? = null,
    
    // Sync metadata
    val remoteId: String? = null,
    val ownerId: String? = null,
    val syncStatus: SyncState = SyncState.PENDING_SYNC,
    val lastSyncedAt: Long? = null,
    val deletedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

enum class AccountingTransactionType {
    INVOICE,
    PAYMENT,
    EXPENSE,
    DISCOUNT,
    CREDIT_NOTE,
    REVERSAL,
    REFUND,
    OWNER_CONTRIBUTION,
    OWNER_WITHDRAWAL,
    ADJUSTMENT
}
