package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.InvoiceDao
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.InvoiceStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType
import kotlinx.coroutines.flow.Flow

class InvoiceRepository(
    private val invoiceDao: InvoiceDao,
    private val accountingRepository: AccountingRepository,
    private val numberRepository: DocumentNumberRepository
) {
    fun getAllInvoices(): Flow<List<InvoiceEntity>> = invoiceDao.getAll()
    
    fun getInvoicesBySubscriber(subscriberId: Long): Flow<List<InvoiceEntity>> = 
        invoiceDao.getBySubscriber(subscriberId)

    suspend fun getInvoiceById(id: Long) = invoiceDao.getById(id)

    suspend fun createInvoiceFromWindow(
        window: SubscriptionWindowEntity,
        taxAmount: Double = 0.0,
        dueAtMillis: Long = System.currentTimeMillis()
    ): Long {
        val invoiceNumber = numberRepository.nextInvoiceNumber()
        val netAmount = window.baseAmount - window.discountAmount + taxAmount
        val invoice = InvoiceEntity(
            invoiceNumber = invoiceNumber,
            subscriberId = window.subscriberId,
            subscriptionWindowId = window.id,
            billingPeriodStart = window.startDateMillis,
            billingPeriodEnd = window.endDateMillis,
            grossAmount = window.baseAmount,
            discountAmount = window.discountAmount,
            taxAmount = taxAmount,
            netAmount = netAmount,
            amountPaid = 0.0,
            balance = netAmount,
            status = InvoiceStatus.ISSUED,
            dueAt = dueAtMillis
        )
        
        val invoiceId = invoiceDao.insert(invoice)
        
        // Record Journal Entry
        // Debit Accounts Receivable (1100)
        // Credit Subscription Revenue (4000)
        accountingRepository.recordTransaction(
            type = AccountingTransactionType.INVOICE,
            amount = netAmount,
            debitAccountCode = AccountingRepository.AC_RECEIVABLES,
            creditAccountCode = AccountingRepository.AC_SUBSCRIPTION_REVENUE,
            description = "Invoice $invoiceNumber for period ${window.startDateMillis} to ${window.endDateMillis}",
            subscriberId = window.subscriberId,
            invoiceId = invoiceId
        )
        
        return invoiceId
    }

    suspend fun updateInvoicePaidAmount(invoiceId: Long, additionalPaid: Double) {
        val invoice = invoiceDao.getById(invoiceId) ?: return
        val newAmountPaid = invoice.amountPaid + additionalPaid
        val newBalance = (invoice.netAmount - newAmountPaid).coerceAtLeast(0.0)
        val newStatus = when {
            newBalance <= 0.0 -> InvoiceStatus.PAID
            newAmountPaid > 0.0 -> InvoiceStatus.PARTIAL
            else -> InvoiceStatus.ISSUED
        }
        invoiceDao.update(invoice.copy(
            amountPaid = newAmountPaid,
            balance = newBalance,
            status = newStatus,
            updatedAt = System.currentTimeMillis()
        ))
    }
}
