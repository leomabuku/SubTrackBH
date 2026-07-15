package com.leo.subtrackbh

import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.data.sync.toFirestoreDto
import org.junit.Assert.assertEquals
import org.junit.Test

class FirestoreDtoMappingTest {
    @Test fun paymentMappingPreservesRenewalEvidence() {
        val dto = PaymentEntity(
            subscriberId = 7,
            packageId = 3,
            amount = 150.0,
            method = PaymentMethod.MTN_MONEY,
            reference = "MM-12",
            periodLabel = "July",
            oldExpiryDateMillis = 100,
            newExpiryDateMillis = 200
        ).toFirestoreDto()
        assertEquals(7L, dto.subscriberId)
        assertEquals(3L, dto.packageId)
        assertEquals(100L, dto.oldExpiryDateMillis)
        assertEquals(200L, dto.newExpiryDateMillis)
    }
}
