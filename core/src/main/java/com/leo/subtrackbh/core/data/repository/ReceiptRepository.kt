package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ReceiptDao
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.ReceiptEntity
import kotlinx.coroutines.flow.Flow

class ReceiptRepository(
    private val receiptDao: ReceiptDao,
    private val numberRepository: DocumentNumberRepository
) {
    fun getAllReceipts(): Flow<List<ReceiptEntity>> = receiptDao.getAll()
    
    fun getReceiptsBySubscriber(subscriberId: Long): Flow<List<ReceiptEntity>> = 
        receiptDao.getBySubscriber(subscriberId)

    suspend fun getReceiptById(id: Long) = receiptDao.getById(id)

    suspend fun createReceiptForPayment(
        payment: PaymentEntity,
        invoiceId: Long? = null,
        balanceAfter: Double = 0.0
    ): Long {
        val receiptNumber = numberRepository.nextReceiptNumber()
        val receipt = ReceiptEntity(
            receiptNumber = receiptNumber,
            subscriberId = payment.subscriberId,
            paymentId = payment.id,
            invoiceId = invoiceId,
            amount = payment.amount,
            method = payment.method,
            reference = payment.reference,
            receivedAt = payment.paidAt,
            balanceAfterPayment = balanceAfter,
            notes = payment.notes
        )
        return receiptDao.insert(receipt)
    }
}
