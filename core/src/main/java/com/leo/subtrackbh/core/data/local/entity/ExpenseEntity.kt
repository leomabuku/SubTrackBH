package com.leo.subtrackbh.core.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["spentAt"]),
        Index(value = ["category"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val expenseNumber: String = "",
    val title: String,
    val amount: Double,
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val accountId: Long? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val supplier: String = "",
    val receiptPhotoUri: String? = null,
    val recurringExpense: Boolean = false,
    val recurrenceType: RecurrenceType = RecurrenceType.NONE,
    val approvedBy: String = "",
    val paidBy: String = "",
    val status: ExpenseStatus = ExpenseStatus.PAID,
    val customCategory: String = "",
    val spentAt: Long = System.currentTimeMillis(),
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

enum class ExpenseCategory {
    INTERNET_BILL,
    ROUTER,
    CABLE,
    POWER,
    MAINTENANCE,
    TRANSPORT,
    OTHER
}

enum class RecurrenceType {
    NONE,
    WEEKLY,
    MONTHLY,
    QUARTERLY,
    YEARLY
}

enum class ExpenseStatus {
    DRAFT,
    APPROVED,
    PAID,
    VOIDED,
    REVERSED
}
