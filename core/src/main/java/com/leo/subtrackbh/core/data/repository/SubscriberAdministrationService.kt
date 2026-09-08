package com.leo.subtrackbh.core.data.repository

import androidx.room.withTransaction
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.AuditActorType
import com.leo.subtrackbh.core.data.local.entity.AuditLogEntity
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.ServiceEventEntity
import com.leo.subtrackbh.core.data.local.entity.ServiceEventType
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.RecordIds
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class SubscriberAdministrationService(private val db: AppDatabase) {
    suspend fun renameRoom(roomId: Long, newLabel: String, performedBy: String = "Admin") {
        val label = newLabel.trim()
        require(label.isNotBlank()) { "Room name is required" }
        db.withTransaction {
            val room = db.roomDao().getById(roomId) ?: error("Room not found")
            val duplicate = db.roomDao().getByLabel(label)
            require(duplicate == null || duplicate.id == roomId) { "A room with that name already exists" }
            val now = System.currentTimeMillis()
            db.roomDao().update(room.copy(label = label, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
            db.subscriberDao().getAll()
                .filter { it.roomId == roomId || it.roomLabel.equals(room.label, ignoreCase = true) }
                .forEach { subscriber ->
                    db.subscriberDao().update(
                        subscriber.copy(
                            roomId = roomId,
                            roomLabel = label,
                            syncStatus = SyncState.PENDING_SYNC,
                            updatedAt = now
                        )
                    )
                }
            db.assetDao().getAllForSync()
                .filter { it.assignedRoom.equals(room.label, ignoreCase = true) }
                .forEach { asset ->
                    db.assetDao().update(
                        asset.copy(assignedRoom = label, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
                    )
                }
            audit(
                action = "ROOM_RENAMED",
                entityType = "Room",
                entityId = roomId,
                oldValue = room.label,
                newValue = label,
                reason = "Room master record renamed",
                performedBy = performedBy,
                now = now
            )
        }
    }

    suspend fun blockAccess(
        subscriberId: Long,
        reason: String,
        pauseBilling: Boolean = false,
        effectiveAt: Long = System.currentTimeMillis(),
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A block reason is required" }
        db.withTransaction {
            val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
            require(subscriber.lifecycleStatus == SubscriberLifecycleStatus.CURRENT && !subscriber.isBillingLocked) {
                "Terminated subscribers cannot be blocked"
            }
            val updated = subscriber.copy(
                accessStatus = ServiceAccessStatus.BLOCKED,
                accessChangedAtMillis = effectiveAt,
                accessReason = reason.trim(),
                accessChangedBy = performedBy,
                accessPausesBilling = pauseBilling,
                status = if (pauseBilling) SubscriberStatus.SUSPENDED else SubscriberStatus.DISCONNECTED_MANUALLY,
                suspensionPausesCountdown = pauseBilling,
                suspendedAtMillis = effectiveAt,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis()
            )
            db.subscriberDao().update(updated)
            event(updated.id, ServiceEventType.BLOCKED, effectiveAt, reason, performedBy, if (pauseBilling) "Billing paused" else "Billing continues")
            audit("SUBSCRIBER_ACCESS_BLOCKED", "Subscriber", subscriberId, subscriber.accessStatus.name, updated.accessStatus.name, reason, performedBy)
        }
    }

    suspend fun unblockAccess(
        subscriberId: Long,
        reason: String,
        effectiveAt: Long = System.currentTimeMillis(),
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "An unblock reason is required" }
        db.withTransaction {
            val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
            require(subscriber.lifecycleStatus == SubscriberLifecycleStatus.CURRENT && !subscriber.isBillingLocked) {
                "Reactivate the terminated subscriber before restoring access"
            }
            val blockedAt = subscriber.accessChangedAtMillis ?: subscriber.suspendedAtMillis
            val pausedDays = if (subscriber.accessPausesBilling && blockedAt != null) {
                daysBetween(blockedAt, effectiveAt)
            } else 0
            if (pausedDays > 0) shiftCoverageAfterPause(subscriberId, blockedAt!!, pausedDays, effectiveAt)
            val latestEnd = db.subscriptionWindowDao().getBySubscriber(subscriberId)
                .filter { !it.isVoided && it.deletedAt == null }
                .maxOfOrNull { it.endDateMillis }
            val updated = subscriber.copy(
                accessStatus = ServiceAccessStatus.CONNECTED,
                accessChangedAtMillis = effectiveAt,
                accessReason = reason.trim(),
                accessChangedBy = performedBy,
                accessPausesBilling = false,
                status = SubscriberStatus.PENDING,
                suspensionPausesCountdown = false,
                suspendedAtMillis = null,
                suspendedRemainingDays = null,
                nextDueDateMillis = latestEnd ?: subscriber.nextDueDateMillis,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis()
            )
            db.subscriberDao().update(updated)
            event(updated.id, ServiceEventType.UNBLOCKED, effectiveAt, reason, performedBy, if (pausedDays > 0) "Coverage extended by $pausedDays day(s)" else "Billing was not paused")
            audit("SUBSCRIBER_ACCESS_RESTORED", "Subscriber", subscriberId, subscriber.accessStatus.name, updated.accessStatus.name, reason, performedBy)
        }
    }

    suspend fun terminateSubscriber(
        subscriberId: Long,
        reason: String,
        note: String = "",
        effectiveAt: Long = System.currentTimeMillis(),
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A termination reason is required" }
        db.withTransaction {
            val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
            val updated = subscriber.copy(
                lifecycleStatus = SubscriberLifecycleStatus.TERMINATED,
                accessStatus = ServiceAccessStatus.BLOCKED,
                terminatedAtMillis = effectiveAt,
                terminationReason = reason.trim(),
                terminatedBy = performedBy,
                terminationNote = note.trim(),
                status = SubscriberStatus.INACTIVE,
                inactiveAt = effectiveAt,
                inactiveReason = reason.trim(),
                archivedBy = performedBy,
                archiveNote = note.trim(),
                accessChangedAtMillis = effectiveAt,
                accessReason = "Account terminated: ${reason.trim()}",
                accessChangedBy = performedBy,
                accessPausesBilling = false,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis()
            )
            db.subscriberDao().update(updated)
            event(subscriberId, ServiceEventType.TERMINATED, effectiveAt, reason, performedBy, note)
            audit("SUBSCRIBER_TERMINATED", "Subscriber", subscriberId, subscriber.lifecycleStatus.name, updated.lifecycleStatus.name, reason, performedBy)
        }
    }

    suspend fun reactivateSubscriber(
        subscriberId: Long,
        reason: String,
        newServiceStartMillis: Long,
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A reactivation reason is required" }
        db.withTransaction {
            val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
            require(subscriber.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED || subscriber.isBillingLocked) {
                "Subscriber is already current"
            }
            val now = System.currentTimeMillis()
            val updated = subscriber.copy(
                lifecycleStatus = SubscriberLifecycleStatus.CURRENT,
                accessStatus = ServiceAccessStatus.CONNECTED,
                status = SubscriberStatus.PENDING,
                subscriptionStartDateMillis = DateUtils.startOfDayMillis(newServiceStartMillis),
                terminatedAtMillis = null,
                terminationReason = "",
                terminatedBy = "",
                terminationNote = "",
                inactiveAt = null,
                inactiveReason = "",
                archivedBy = "",
                archiveNote = "",
                accessChangedAtMillis = now,
                accessReason = reason.trim(),
                accessChangedBy = performedBy,
                accessPausesBilling = false,
                suspendedAtMillis = null,
                suspensionPausesCountdown = false,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
            db.subscriberDao().update(updated)
            event(subscriberId, ServiceEventType.RESTORED, now, reason, performedBy, "New service start: ${DateUtils.formatIsoDate(newServiceStartMillis)}")
            audit("SUBSCRIBER_REACTIVATED", "Subscriber", subscriberId, subscriber.lifecycleStatus.name, updated.lifecycleStatus.name, reason, performedBy)
        }
    }

    private suspend fun shiftCoverageAfterPause(subscriberId: Long, blockedAt: Long, days: Int, now: Long) {
        db.subscriptionWindowDao().getBySubscriber(subscriberId)
            .filter { !it.isVoided && it.deletedAt == null && it.endDateMillis >= DateUtils.startOfDayMillis(blockedAt) }
            .forEach { window ->
                val queuedAtBlock = window.startDateMillis > DateUtils.startOfDayMillis(blockedAt)
                db.subscriptionWindowDao().update(
                    window.copy(
                        startDateMillis = if (queuedAtBlock) DateUtils.addDays(window.startDateMillis, days) else window.startDateMillis,
                        endDateMillis = DateUtils.addDays(window.endDateMillis, days),
                        durationDays = window.durationDays + if (queuedAtBlock) 0 else days,
                        sourceNotes = listOf(window.sourceNotes, "Extended $days day(s) after paused access.").filter { it.isNotBlank() }.joinToString("\n"),
                        syncStatus = SyncState.PENDING_SYNC,
                        updatedAt = now
                    )
                )
            }
    }

    private fun daysBetween(start: Long, end: Long, zoneId: ZoneId = ZoneId.systemDefault()): Int {
        val startDate = Instant.ofEpochMilli(start).atZone(zoneId).toLocalDate()
        val endDate = Instant.ofEpochMilli(end).atZone(zoneId).toLocalDate()
        return ChronoUnit.DAYS.between(startDate, endDate).toInt().coerceAtLeast(0)
    }

    private suspend fun event(subscriberId: Long, type: ServiceEventType, at: Long, reason: String, by: String, notes: String) {
        db.serviceEventDao().insert(
            ServiceEventEntity(
                subscriberId = subscriberId,
                type = type,
                effectiveAt = at,
                reason = reason.trim(),
                performedBy = by,
                notes = notes,
                remoteId = RecordIds.new("SVC")
            )
        )
    }

    private suspend fun audit(
        action: String,
        entityType: String,
        entityId: Long,
        oldValue: String,
        newValue: String,
        reason: String,
        performedBy: String,
        now: Long = System.currentTimeMillis()
    ) {
        db.auditLogDao().insert(
            AuditLogEntity(
                actorType = AuditActorType.ADMIN,
                action = action,
                entityType = entityType,
                entityId = entityId,
                oldValueJson = oldValue,
                newValueJson = newValue,
                reason = reason.trim(),
                performedBy = performedBy,
                remoteId = RecordIds.new("AUDIT"),
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
