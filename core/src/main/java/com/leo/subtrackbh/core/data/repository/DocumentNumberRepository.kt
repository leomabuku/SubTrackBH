package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.DocumentCounterDao
import com.leo.subtrackbh.core.data.local.entity.DocumentCounterEntity
import com.leo.subtrackbh.core.data.local.entity.DocumentNumberType
import java.util.Calendar

class DocumentNumberRepository(private val dao: DocumentCounterDao) {

    suspend fun nextNumber(type: DocumentNumberType): String {
        val year = Calendar.getInstance().get(Calendar.YEAR)
        val counter = dao.getCounter(type, year)
        
        val sequence = if (counter == null) {
            dao.insert(DocumentCounterEntity(documentType = type, year = year, nextSequence = 2))
            1
        } else {
            val seq = counter.nextSequence
            dao.update(counter.copy(nextSequence = seq + 1, updatedAt = System.currentTimeMillis()))
            seq
        }
        
        return "%s-%d-%06d".format(type.name, year, sequence)
    }

    suspend fun nextInvoiceNumber() = nextNumber(DocumentNumberType.INV)
    suspend fun nextReceiptNumber() = nextNumber(DocumentNumberType.RCT)
    suspend fun nextExpenseNumber() = nextNumber(DocumentNumberType.EXP)
    suspend fun nextCreditNoteNumber() = nextNumber(DocumentNumberType.CRN)
    suspend fun nextTransactionNumber() = nextNumber(DocumentNumberType.TXN)
    suspend fun nextReversalNumber() = nextNumber(DocumentNumberType.REV)
}
