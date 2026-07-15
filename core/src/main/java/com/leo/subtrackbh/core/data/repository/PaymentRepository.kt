package com.leo.subtrackbh.core.data.repository

import androidx.room.Transaction
import com.leo.subtrackbh.core.data.local.dao.PaymentDao
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType
import kotlinx.coroutines.flow.Flow
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.util.RecordIds
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.domain.operations.AppMode
import com.leo.subtrackbh.core.data.local.entity.AuditActorType

class PaymentRepository(
    private val paymentDao: PaymentDao,
    private val allocationRepository: SubscriptionLedgerRepository,
    private val accountingRepository: AccountingRepository,
    private val receiptRepository: ReceiptRepository,
    private val invoiceRepository: InvoiceRepository,
    private val auditLogRepository: AuditLogRepository? = null,
    private val settingsRepository: SettingsRepository? = null
) {
    fun observeAllPayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()

    suspend fun getAllPayments(): List<PaymentEntity> = paymentDao.getAll()

    fun observePaymentsBySubscriber(subscriberId: Long): Flow<List<PaymentEntity>> =
        paymentDao.observeBySubscriber(subscriberId)

    suspend fun getPaymentsBySubscriber(subscriberId: Long): List<PaymentEntity> =
        paymentDao.getBySubscriber(subscriberId)

    fun observeTotalRevenue(): Flow<Double> = paymentDao.observeTotalRevenue()

    suspend fun insert(payment: PaymentEntity): Long {
        val id = paymentDao.insert(payment.copy(remoteId = payment.remoteId ?: RecordIds.new("PAY")))
        if (isLiveMode()) {
            auditLogRepository?.log(
                actorType = AuditActorType.ADMIN,
                action = "MANUAL_PAYMENT_RECORDED",
                entityType = "Payment",
                entityId = id,
                newValueJson = "{\"amount\":${payment.amount},\"method\":\"${payment.method.name}\"}",
                reason = payment.notes.takeIf { it.isNotBlank() } ?: "Manual payment confirmed by admin",
                performedBy = payment.receivedBy.ifBlank { "Admin" }
            )
        }
        return id
    }

    @Transaction
    suspend fun processNewPayment(payment: PaymentEntity, invoiceId: Long? = null): Long {
        val id = paymentDao.insert(
            payment.copy(invoiceId = invoiceId, remoteId = payment.remoteId ?: RecordIds.new("PAY"))
        )
        val insertedPayment = paymentDao.getById(id) ?: return id

        // 1. Determine accounts
        val debitAccountCode = when (payment.method) {
            PaymentMethod.CASH -> AccountingRepository.AC_CASH
            PaymentMethod.BANK_TRANSFER -> AccountingRepository.AC_BANK
            else -> AccountingRepository.AC_MOBILE_MONEY
        }

        // 2. Record Journal Entry
        // Debit Cash/Mobile Money/Bank (1000/1010/1020)
        // Credit Accounts Receivable (1100)
        accountingRepository.recordTransaction(
            type = AccountingTransactionType.PAYMENT,
            amount = payment.amount,
            debitAccountCode = debitAccountCode,
            creditAccountCode = AccountingRepository.AC_RECEIVABLES,
            description = "Payment received from subscriber ${payment.subscriberId}. Ref: ${payment.reference}",
            subscriberId = payment.subscriberId,
            paymentId = id,
            invoiceId = invoiceId
        )

        // 3. Update Invoice if provided
        if (invoiceId != null) {
            invoiceRepository.updateInvoicePaidAmount(invoiceId, payment.amount)
        }

        // 4. Generate Receipt
        receiptRepository.createReceiptForPayment(insertedPayment, invoiceId, payment.balanceAfter)

        // 5. Refresh Ledger (existing logic)
        allocationRepository.refreshWindowPaymentTotals(payment.subscriberId, paymentDao.getBySubscriber(payment.subscriberId))

        return id
    }

    suspend fun update(payment: PaymentEntity) = paymentDao.insert(
        payment.copy(
            remoteId = payment.remoteId ?: RecordIds.new("PAY"),
            syncStatus = SyncState.PENDING_SYNC,
            updatedAt = System.currentTimeMillis()
        )
    )

    @Transaction
    suspend fun deletePayment(paymentId: Long) {
        val payment = paymentDao.getById(paymentId) ?: return
        val subscriberId = payment.subscriberId
        
        paymentDao.deleteById(paymentId)
        
        // Refresh ledger windows
        val remainingPayments = paymentDao.getBySubscriber(subscriberId)
        allocationRepository.refreshWindowPaymentTotals(subscriberId, remainingPayments)
    }

    @Transaction
    suspend fun reversePayment(paymentId: Long, reason: String) {
        val payment = paymentDao.getById(paymentId) ?: return
        if (payment.isVoided) return

        val now = System.currentTimeMillis()

        // 1. Mark as voided
        val voidedPayment = payment.copy(
            isVoided = true,
            voidReason = reason,
            reversedAt = now,
            syncStatus = SyncState.PENDING_SYNC,
            updatedAt = now
        )
        paymentDao.insert(voidedPayment)

        // 2. Reverse accounting transaction
        val debitAccountCode = when (payment.method) {
            PaymentMethod.CASH -> AccountingRepository.AC_CASH
            PaymentMethod.BANK_TRANSFER -> AccountingRepository.AC_BANK
            else -> AccountingRepository.AC_MOBILE_MONEY
        }

        // Reverse: Debit Accounts Receivable (1100), Credit Cash/MoMo/Bank (1000/1010/1020)
        accountingRepository.recordTransaction(
            type = AccountingTransactionType.REVERSAL,
            amount = -payment.amount,
            debitAccountCode = AccountingRepository.AC_RECEIVABLES,
            creditAccountCode = debitAccountCode,
            description = "Reversal of payment ${payment.id}. Reason: $reason",
            subscriberId = payment.subscriberId,
            paymentId = payment.id,
            invoiceId = payment.invoiceId,
            reference = "REV-${payment.id}"
        )

        // 3. Update Invoice balance if it was linked
        if (payment.invoiceId != null) {
            invoiceRepository.updateInvoicePaidAmount(payment.invoiceId, -payment.amount)
        }

        // 4. Refresh ledger
        val activePayments = paymentDao.getBySubscriber(payment.subscriberId).filter { !it.isVoided }
        allocationRepository.refreshWindowPaymentTotals(payment.subscriberId, activePayments)
        auditLogRepository?.log(
            actorType = AuditActorType.ADMIN,
            action = "PAYMENT_REVERSED",
            entityType = "Payment",
            entityId = payment.id,
            oldValueJson = "{\"isVoided\":false,\"amount\":${payment.amount}}",
            newValueJson = "{\"isVoided\":true}",
            reason = reason,
            performedBy = "Admin"
        )
    }

    private suspend fun isLiveMode(): Boolean =
        settingsRepository?.getSetting(Constants.APP_MODE_KEY) == AppMode.LIVE_MODE.name
}
