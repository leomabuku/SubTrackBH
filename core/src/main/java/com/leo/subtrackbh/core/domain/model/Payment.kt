package com.leo.subtrackbh.core.domain.model

import com.leo.subtrackbh.core.data.local.entity.PaymentMethod

data class Payment(
    val id: Long,
    val subscriberId: Long,
    val amount: Double,
    val expectedAmount: Double,
    val balanceAfter: Double,
    val periodLabel: String,
    val method: PaymentMethod,
    val paidAt: Long
)
