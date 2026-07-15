package com.leo.subtrackbh.core.domain.billing

import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ManualPaymentPolicyTest {
    private val zone = ZoneOffset.UTC
    private fun millis(date: LocalDate) = date.atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun activeRenewalExtendsFromFutureExpiry() {
        val paymentDate = LocalDate.of(2026, 7, 3)
        val oldExpiry = paymentDate.plusDays(10)
        val result = ManualPaymentPolicy.calculateExpiry(millis(oldExpiry), SubscriberStatus.ACTIVE, 30, millis(paymentDate), zone)
        assertEquals(millis(oldExpiry.plusDays(30)), result.newExpiryDateMillis)
    }

    @Test fun expiredRenewalStartsFromPaymentDate() {
        val paymentDate = LocalDate.of(2026, 7, 3)
        val result = ManualPaymentPolicy.calculateExpiry(millis(paymentDate.minusDays(5)), SubscriberStatus.EXPIRED, 30, millis(paymentDate), zone)
        assertEquals(millis(paymentDate.plusDays(30)), result.newExpiryDateMillis)
    }
}
