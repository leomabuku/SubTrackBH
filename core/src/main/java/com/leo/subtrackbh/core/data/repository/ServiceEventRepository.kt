package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ServiceEventDao
import com.leo.subtrackbh.core.data.local.entity.ServiceEventEntity
import com.leo.subtrackbh.core.data.local.entity.ServiceEventType
import com.leo.subtrackbh.core.util.RecordIds

class ServiceEventRepository(private val dao: ServiceEventDao) {
    fun observeBySubscriber(subscriberId: Long) = dao.observeBySubscriber(subscriberId)

    suspend fun latest(subscriberId: Long) = dao.getLatest(subscriberId)

    suspend fun record(
        subscriberId: Long,
        type: ServiceEventType,
        effectiveAt: Long,
        reason: String,
        performedBy: String = "Admin",
        notes: String = ""
    ): ServiceEventEntity {
        require(reason.isNotBlank()) { "A service event reason is required" }
        val event = ServiceEventEntity(
            subscriberId = subscriberId,
            type = type,
            effectiveAt = effectiveAt,
            reason = reason.trim(),
            performedBy = performedBy.trim().ifBlank { "Admin" },
            notes = notes.trim(),
            remoteId = RecordIds.new("SVC")
        )
        return event.copy(id = dao.insert(event))
    }
}
