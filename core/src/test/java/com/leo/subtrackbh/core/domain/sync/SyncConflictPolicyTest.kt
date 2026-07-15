package com.leo.subtrackbh.core.domain.sync

import org.junit.Assert.assertEquals
import org.junit.Test

class SyncConflictPolicyTest {
    @Test fun newRemoteRecordIsApplied() = assertEquals(
        SyncDecision.APPLY_REMOTE,
        SyncConflictPolicy.decide(false, 0, false, 10, false)
    )

    @Test fun newerLocalProfileIsPreserved() = assertEquals(
        SyncDecision.KEEP_LOCAL,
        SyncConflictPolicy.decide(true, 20, true, 10, false)
    )

    @Test fun financialConcurrentEditIsMarkedConflict() = assertEquals(
        SyncDecision.CONFLICT,
        SyncConflictPolicy.decide(true, 20, true, 30, true)
    )
}
