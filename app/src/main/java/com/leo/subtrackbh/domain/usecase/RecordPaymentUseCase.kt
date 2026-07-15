package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.repository.PaymentRepository

class RecordPaymentUseCase(private val repository: PaymentRepository) {
    suspend operator fun invoke(payment: PaymentEntity): Long = repository.insert(payment)
}
