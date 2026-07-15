package com.leo.subtrackbh

import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.domain.reminder.ReminderMessageComposer
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderMessageComposerTest {

    @Test
    fun replacesSubscriberPlanAndBillingTokens() {
        val message = ReminderMessageComposer.compose(
            template = "Hi {name}, room {room} owes {amountOwed} for {plan}. Due {nextDueDate}.",
            subscriberName = "Neo M.",
            roomLabel = "B4",
            phoneNumber = "+26771234567",
            planName = "Premium",
            summary = BillingSummary(
                amountExpected = 200.0,
                amountPaid = 75.0,
                amountOwed = 125.0,
                carriedBalance = 125.0,
                paymentState = PaymentState.PARTIAL,
                nextDueDateMillis = 1_702_592_000_000L,
                cycleStartMillis = 1_700_000_000_000L,
                cycleEndMillis = 1_702_592_000_000L,
                cycleDays = 30
            )
        )

        assertEquals("Hi Neo M., room B4 owes ZMW 125.00 for Premium. Due 15 December.", message)
    }

    @Test
    fun removesPaymentDateLineWhenPaymentDateWasNotSpecified() {
        val message = ReminderMessageComposer.compose(
            template = "Hello {name}\nPayment date: {paymentDate}\nThank you",
            subscriberName = "Neo M.",
            roomLabel = "B4",
            phoneNumber = "+26771234567",
            planName = "Premium",
            summary = BillingSummary(
                amountExpected = 100.0,
                amountPaid = 100.0,
                amountOwed = 0.0,
                carriedBalance = 0.0,
                paymentState = PaymentState.PAID,
                nextDueDateMillis = 1_702_592_000_000L,
                cycleStartMillis = 1_700_000_000_000L,
                cycleEndMillis = 1_702_592_000_000L,
                cycleDays = 30
            ),
            paymentDateMillis = null,
            includePaymentDate = false
        )

        assertEquals("Hello Neo M.\nThank you", message)
    }
}
