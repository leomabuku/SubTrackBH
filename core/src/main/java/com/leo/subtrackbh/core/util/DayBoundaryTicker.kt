package com.leo.subtrackbh.core.util

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId

/** Emits immediately and after every local midnight so date-derived statuses cannot become stale. */
object DayBoundaryTicker {
    fun flow(
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowProvider: () -> Long = System::currentTimeMillis
    ): Flow<Long> = kotlinx.coroutines.flow.flow {
        while (true) {
            val now = nowProvider()
            emit(now)
            val zonedNow = Instant.ofEpochMilli(now).atZone(zoneId)
            val nextMidnight = zonedNow.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            delay((nextMidnight - now).coerceAtLeast(1_000L))
        }
    }
}
