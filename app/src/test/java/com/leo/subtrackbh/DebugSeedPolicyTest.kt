package com.leo.subtrackbh

import com.leo.subtrackbh.data.seed.SeedData
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DebugSeedPolicyTest {
    @Test fun createsWhenPhoneIsAbsent() {
        assertTrue(SeedData.shouldCreateDebugSubscriber(listOf("0955000000")))
    }

    @Test fun doesNotDuplicateLeoMabukuPhone() {
        assertFalse(SeedData.shouldCreateDebugSubscriber(listOf("0770464736")))
    }
}
