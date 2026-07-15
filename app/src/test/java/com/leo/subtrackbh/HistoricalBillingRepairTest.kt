package com.leo.subtrackbh

import com.leo.subtrackbh.data.seed.HistoricalBillingRepair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class HistoricalBillingRepairTest {

    @Test
    fun foundersSubscribersAreRepairedAsK100SixtyDaySubscriptions() {
        val kuda = HistoricalBillingRepair.ruleFor("Kuda")
        val mapalo = HistoricalBillingRepair.ruleFor("mapalo")
        val mbalendo = HistoricalBillingRepair.ruleFor("mbalendo")

        listOf(kuda, mapalo, mbalendo).forEach { rule ->
            assertNotNull(rule)
            assertEquals(60, rule!!.durationDays)
            assertEquals(100.0, rule.expectedAmount, 0.0)
            assertEquals(100.0, rule.amountPaid, 0.0)
            assertEquals(0.0, rule.discountAmount, 0.0)
        }
    }

    @Test
    fun charlesIsRepairedAsTwoMonthK150Promo() {
        val rule = HistoricalBillingRepair.ruleFor("charles")

        assertNotNull(rule)
        assertEquals(60, rule!!.durationDays)
        assertEquals(200.0, rule.expectedAmount, 0.0)
        assertEquals(150.0, rule.amountPaid, 0.0)
        assertEquals(50.0, rule.discountAmount, 0.0)
    }

    @Test
    fun halfMonthSubscribersAreRepairedAsFiftyKwachaFifteenDayPayments() {
        val joshua = HistoricalBillingRepair.ruleFor("joshua")
        val lenard = HistoricalBillingRepair.ruleFor("Lenard")

        listOf(joshua, lenard).forEach { rule ->
            assertNotNull(rule)
            assertEquals(15, rule!!.durationDays)
            assertEquals(50.0, rule.expectedAmount, 0.0)
            assertEquals(50.0, rule.amountPaid, 0.0)
            assertEquals(0.0, rule.discountAmount, 0.0)
        }
    }
}
