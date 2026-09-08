package com.leo.subtrackbh.core.domain.subscriber

import com.leo.subtrackbh.core.data.local.entity.ServicePolicyState
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class AccessPolicyEngineTest {
    private val zone = ZoneId.of("Africa/Lusaka")
    private fun day(value: String) = LocalDate.parse(value).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun `days one through seven remain in grace`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-05-01"), WindowPaymentStatus.UNPAID,
            ServicePolicyState.ACTIVE, day("2027-05-06"), 7
        )
        assertEquals(ServicePolicyState.GRACE_PERIOD, decision.state)
        assertEquals(2, decision.graceDaysRemaining)
        assertNull(decision.routerAction)
    }

    @Test fun `after grace requests router block`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-05-01"), WindowPaymentStatus.UNPAID,
            ServicePolicyState.GRACE_PERIOD, day("2027-05-09"), 7
        )
        assertEquals(ServicePolicyState.BLOCK_PENDING, decision.state)
        assertEquals(RouterAction.BLOCK, decision.routerAction)
    }

    @Test fun `full payment restores blocked covered subscriber`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-06-01"), WindowPaymentStatus.PAID,
            ServicePolicyState.BLOCKED, day("2027-05-10"), 7
        )
        assertEquals(ServicePolicyState.RESTORE_PENDING, decision.state)
        assertEquals(RouterAction.RESTORE, decision.routerAction)
    }

    @Test fun `partial payment does not restore by default`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-06-01"), WindowPaymentStatus.PARTIAL,
            ServicePolicyState.BLOCKED, day("2027-05-10"), 7
        )
        assertEquals(ServicePolicyState.BLOCKED, decision.state)
        assertNull(decision.routerAction)
    }

    @Test fun `blocked late renewal begins on payment day`() {
        assertEquals(day("2027-05-12"), AccessPolicyEngine.renewalStart(day("2027-05-01"), day("2027-05-12"), wasBlocked = true))
    }

    @Test fun `authorized partial override can restore service`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-06-01"), WindowPaymentStatus.PARTIAL,
            ServicePolicyState.BLOCKED, day("2027-05-10"), 7,
            PartialPaymentActivationPolicy.ADMIN_OVERRIDE_ALLOWED, partialOverride = true
        )
        assertEquals(ServicePolicyState.RESTORE_PENDING, decision.state)
        assertEquals(RouterAction.RESTORE, decision.routerAction)
    }

    @Test fun `zero day grace blocks on the day after coverage`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.CURRENT, day("2027-05-01"), WindowPaymentStatus.UNPAID,
            ServicePolicyState.ACTIVE, day("2027-05-02"), 0
        )
        assertEquals(ServicePolicyState.BLOCK_PENDING, decision.state)
    }

    @Test fun `terminated account already blocked does not duplicate router command`() {
        val decision = AccessPolicyEngine.evaluate(
            SubscriberLifecycleStatus.TERMINATED, null, WindowPaymentStatus.UNPAID,
            ServicePolicyState.BLOCKED, day("2027-05-02"), 7
        )
        assertEquals(ServicePolicyState.BLOCKED, decision.state)
        assertNull(decision.routerAction)
    }

    @Test fun `unblocked renewal begins after prior expiry`() {
        assertEquals(day("2027-05-02"), AccessPolicyEngine.renewalStart(day("2027-05-01"), day("2027-05-10"), wasBlocked = false))
    }
}
