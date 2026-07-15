package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.core.data.local.entity.SyncState
import org.junit.Assert.assertEquals
import org.junit.Test

class BillingCalculatorTest {

    @Test
    fun testCalculate_FullyPaid() {
        val cycleStart = 1000L
        val payments = listOf(
            PaymentEntity(
                subscriberId = 1,
                amount = 100.0,
                periodStartMillis = cycleStart,
                method = PaymentMethod.CASH,
                periodLabel = "Test",
                paidAt = cycleStart,
                syncStatus = SyncState.SYNCED
            )
        )
        
        val result = BillingCalculator.calculate(
            planPrice = 100.0,
            cycleDays = 30,
            cycleStartMillis = cycleStart,
            payments = payments,
            nowMillis = 2000L
        )
        
        assertEquals(100.0, result.amountExpected, 0.0)
        assertEquals(100.0, result.amountPaid, 0.0)
        assertEquals(0.0, result.amountOwed, 0.0)
        assertEquals(PaymentState.PAID, result.paymentState)
    }

    @Test
    fun testCalculate_Unpaid() {
        val cycleStart = 1000L
        val result = BillingCalculator.calculate(
            planPrice = 100.0,
            cycleDays = 30,
            cycleStartMillis = cycleStart,
            payments = emptyList(),
            nowMillis = 2000L
        )
        
        assertEquals(100.0, result.amountExpected, 0.0)
        assertEquals(0.0, result.amountPaid, 0.0)
        assertEquals(100.0, result.amountOwed, 0.0)
        assertEquals(PaymentState.UNPAID, result.paymentState)
    }
}
