package com.leo.subtrackbh

import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.PaymentState
import org.junit.Assert.assertEquals
import org.junit.Test

class BillingCalculatorTest {

    @Test
    fun underpaymentCarriesVisibleBalanceForward() {
        val summary = BillingCalculator.calculate(
            planPrice = 150.0,
            cycleDays = 30,
            cycleStartMillis = 1_700_000_000_000L,
            payments = listOf(
                PaymentEntity(
                    subscriberId = 1L,
                    amount = 100.0,
                    periodStartMillis = 1_700_000_000_000L,
                    periodEndMillis = 1_702_592_000_000L,
                    periodLabel = "Current"
                )
            ),
            nowMillis = 1_701_000_000_000L
        )

        assertEquals(150.0, summary.amountExpected, 0.0)
        assertEquals(100.0, summary.amountPaid, 0.0)
        assertEquals(50.0, summary.amountOwed, 0.0)
        assertEquals(50.0, summary.carriedBalance, 0.0)
        assertEquals(PaymentState.PARTIAL, summary.paymentState)
    }

    @Test
    fun overdueCycleKeepsOutstandingAmountVisible() {
        val summary = BillingCalculator.calculate(
            planPrice = 200.0,
            cycleDays = 15,
            cycleStartMillis = 1_700_000_000_000L,
            payments = emptyList(),
            nowMillis = 1_704_000_000_000L
        )

        assertEquals(200.0, summary.amountExpected, 0.0)
        assertEquals(0.0, summary.amountPaid, 0.0)
        assertEquals(200.0, summary.amountOwed, 0.0)
        assertEquals(PaymentState.OVERDUE, summary.paymentState)
    }

    @Test
    fun longDurationsPriceAsSeparateThirtyDaySubscriptionsWithCreditDays() {
        val subscriber = SubscriberEntity(
            fullName = "Kuda",
            phoneNumber = "",
            roomLabel = "Saturn",
            planId = 1L,
            subscriptionStartDateMillis = 1_700_000_000_000L,
            installDateMillis = 1_700_000_000_000L,
            billingDurationDays = 60,
            downtimeDaysApplied = 5
        )
        val plan = PlanEntity(id = 1L, name = "Standard", price = 150.0)

        val summary = BillingCalculator.calculateSubscriberAccount(
            subscriber = subscriber,
            plan = plan,
            payments = emptyList(),
            nowMillis = 1_701_000_000_000L
        )

        assertEquals(2, summary.subscriptionUnits)
        assertEquals(65, summary.cycleDays)
        assertEquals(300.0, summary.amountExpected, 0.0)
        assertEquals(300.0, summary.amountOwed, 0.0)
    }

    @Test
    fun fifteenDaySubscriptionsAreProratedToHalfMonth() {
        val price = BillingCalculator.effectivePlanPrice(100.0, 15)

        assertEquals(50.0, price, 0.0)
    }

    @Test
    fun thirtyAndLongerDurationsBillAsFullMonthlyUnits() {
        assertEquals(100.0, BillingCalculator.effectivePlanPrice(100.0, 30), 0.0)
        assertEquals(200.0, BillingCalculator.effectivePlanPrice(100.0, 31), 0.0)
        assertEquals(200.0, BillingCalculator.effectivePlanPrice(100.0, 60), 0.0)
        assertEquals(300.0, BillingCalculator.effectivePlanPrice(100.0, 90), 0.0)
    }

    @Test
    fun unpaidHalfMonthShowsPaymentOverdueAndRemainingDaysSeparately() {
        val start = 1_700_000_000_000L
        val summary = BillingCalculator.calculateAccount(
            planPrice = 50.0,
            cycleDays = 15,
            anchorMillis = start,
            payments = listOf(
                PaymentEntity(
                    subscriberId = 1L,
                    amount = 50.0,
                    periodStartMillis = start,
                    periodEndMillis = start + 15L * 86_400_000L,
                    paidAt = start,
                    periodLabel = "Half month"
                )
            ),
            nowMillis = start + 28L * 86_400_000L
        )

        assertEquals("Payment overdue 13 days / 2 days remaining", BillingCalculator.timelineText(summary, start + 28L * 86_400_000L))
    }

    @Test
    fun explicitDiscountReducesBalanceButKeepsCashPaidSeparate() {
        val summary = BillingCalculator.calculate(
            planPrice = 200.0,
            cycleDays = 60,
            cycleStartMillis = 1_700_000_000_000L,
            payments = listOf(
                PaymentEntity(
                    subscriberId = 1L,
                    amount = 150.0,
                    expectedAmount = 200.0,
                    discountAmount = 50.0,
                    periodStartMillis = 1_700_000_000_000L,
                    periodEndMillis = 1_705_184_000_000L,
                    periodLabel = "Two months"
                )
            ),
            nowMillis = 1_701_000_000_000L
        )

        assertEquals(200.0, summary.amountExpected, 0.0)
        assertEquals(150.0, summary.amountPaid, 0.0)
        assertEquals(50.0, summary.amountDiscounted, 0.0)
        assertEquals(0.0, summary.amountOwed, 0.0)
        assertEquals(PaymentState.PAID, summary.paymentState)
    }
}
