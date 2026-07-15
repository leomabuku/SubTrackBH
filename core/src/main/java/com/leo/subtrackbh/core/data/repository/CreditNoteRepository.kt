package com.leo.subtrackbh.core.data.repository

import androidx.room.Transaction
import com.leo.subtrackbh.core.data.local.dao.CreditNoteDao
import com.leo.subtrackbh.core.data.local.entity.CreditNoteEntity
import com.leo.subtrackbh.core.data.local.entity.CreditNoteSource
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType
import kotlinx.coroutines.flow.Flow

class CreditNoteRepository(
    private val creditNoteDao: CreditNoteDao,
    private val accountingRepository: AccountingRepository,
    private val numberRepository: DocumentNumberRepository,
    private val invoiceRepository: InvoiceRepository
) {
    fun getAllCreditNotes(): Flow<List<CreditNoteEntity>> = creditNoteDao.getAll()

    fun getBySubscriber(subscriberId: Long): Flow<List<CreditNoteEntity>> = 
        creditNoteDao.getBySubscriber(subscriberId)

    @Transaction
    suspend fun processNewCreditNote(creditNote: CreditNoteEntity): Long {
        val number = numberRepository.nextCreditNoteNumber()
        val id = creditNoteDao.insert(creditNote.copy(creditNoteNumber = number))
        
        // Journal Entry:
        // Debit Downtime Credits (6100) or Discounts Allowed (6000)
        // Credit Accounts Receivable (1100)
        val debitAccount = if (creditNote.source == CreditNoteSource.DOWNTIME) {
            AccountingRepository.AC_DOWNTIME_CREDITS
        } else {
            AccountingRepository.AC_DISCOUNTS_ALLOWED
        }
        
        accountingRepository.recordTransaction(
            type = AccountingTransactionType.CREDIT_NOTE,
            amount = creditNote.amount,
            debitAccountCode = debitAccount,
            creditAccountCode = AccountingRepository.AC_RECEIVABLES,
            description = "Credit Note $number: ${creditNote.reason}",
            subscriberId = creditNote.subscriberId,
            invoiceId = creditNote.invoiceId,
            creditNoteId = id
        )
        
        // Update Invoice if linked
        if (creditNote.invoiceId != null) {
            invoiceRepository.updateInvoicePaidAmount(creditNote.invoiceId, creditNote.amount)
        }
        
        return id
    }
}
