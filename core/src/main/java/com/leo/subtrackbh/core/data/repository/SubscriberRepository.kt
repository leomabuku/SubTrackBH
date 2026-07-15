package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.dao.SubscriberDao
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.util.RecordIds
import kotlinx.coroutines.flow.Flow

class SubscriberRepository(
    private val subscriberDao: SubscriberDao,
    private val serviceEvents: ServiceEventRepository? = null
) {
    fun observeAllSubscribers(): Flow<List<SubscriberEntity>> = subscriberDao.observeAll()

    suspend fun getAllSubscribers(): List<SubscriberEntity> = subscriberDao.getAll()

    fun searchSubscribers(query: String): Flow<List<SubscriberEntity>> = subscriberDao.search(query)

    fun observeSubscriber(subscriberId: Long): Flow<SubscriberEntity?> =
        subscriberDao.observeById(subscriberId)

    suspend fun getSubscriberById(subscriberId: Long): SubscriberEntity? =
        subscriberDao.getById(subscriberId)

    suspend fun getSubscriberByPhone(phoneNumber: String): SubscriberEntity? =
        subscriberDao.getByPhone(phoneNumber)

    suspend fun insertSubscriber(subscriber: SubscriberEntity): Long =
        subscriberDao.insert(
            subscriber.copy(
                remoteId = subscriber.remoteId ?: RecordIds.new("SUB"),
                syncStatus = if (subscriber.remoteId == null) SyncState.PENDING_SYNC else subscriber.syncStatus
            )
        )

    suspend fun updateSubscriber(subscriber: SubscriberEntity) {
        val existing = subscriberDao.getById(subscriber.id)
        require(existing?.isBillingLocked != true) { "Inactive subscribers are archived and read-only" }
        subscriberDao.update(
            subscriber.copy(
                remoteId = subscriber.remoteId ?: RecordIds.new("SUB"),
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun disconnectSubscriber(
        subscriberId: Long,
        reason: String,
        effectiveAt: Long = System.currentTimeMillis(),
        performedBy: String = "Admin",
        notes: String = ""
    ) {
        require(reason.isNotBlank()) { "A disconnection reason is required" }
        val subscriber = subscriberDao.getById(subscriberId) ?: error("Subscriber not found")
        require(!subscriber.isBillingLocked) { "Archived subscribers cannot be disconnected" }
        subscriberDao.update(
            subscriber.copy(
                status = com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.DISCONNECTED_MANUALLY,
                suspendedAtMillis = effectiveAt,
                suspensionPausesCountdown = true,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis()
            )
        )
        serviceEvents?.record(
            subscriberId,
            com.leo.subtrackbh.core.data.local.entity.ServiceEventType.ADMIN_DISCONNECTED,
            effectiveAt,
            reason,
            performedBy,
            notes
        )
    }

    suspend fun restoreSubscriber(
        subscriberId: Long,
        reason: String,
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A restore reason is required" }
        val subscriber = subscriberDao.getById(subscriberId) ?: error("Subscriber not found")
        val now = System.currentTimeMillis()
        subscriberDao.update(
            subscriber.copy(
                status = com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.PENDING,
                inactiveAt = null,
                inactiveReason = "",
                archivedBy = "",
                archiveNote = "",
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        serviceEvents?.record(
            subscriberId,
            com.leo.subtrackbh.core.data.local.entity.ServiceEventType.RESTORED,
            now,
            reason,
            performedBy
        )
    }

    suspend fun deleteSubscriber(subscriber: SubscriberEntity) =
        archiveSubscriber(subscriber.id, "Subscriber moved or service ended")

    suspend fun archiveSubscriber(
        subscriberId: Long,
        reason: String,
        note: String = "",
        archivedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "An archive reason is required" }
        val subscriber = subscriberDao.getById(subscriberId) ?: error("Subscriber not found")
        val now = System.currentTimeMillis()
        subscriberDao.update(
            subscriber.copy(
                status = com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.INACTIVE,
                inactiveAt = subscriber.inactiveAt ?: now,
                inactiveReason = reason.trim(),
                archivedBy = archivedBy.trim().ifBlank { "Admin" },
                archiveNote = note.trim(),
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        serviceEvents?.record(
            subscriberId = subscriberId,
            type = com.leo.subtrackbh.core.data.local.entity.ServiceEventType.ARCHIVED,
            effectiveAt = now,
            reason = reason,
            performedBy = archivedBy,
            notes = note
        )
    }

    suspend fun awardExtraDays(subscriberId: Long, days: Int) {
        if (days <= 0) return
        val subscriber = subscriberDao.getById(subscriberId) ?: return
        if (subscriber.isBillingLocked) return
        subscriberDao.update(subscriber.withAddedDays(extraDays = days, downtimeDays = 0))
    }

    suspend fun awardExtraDaysToAll(days: Int) {
        if (days <= 0) return
        subscriberDao.getAll().filterNot { it.isBillingLocked }.forEach { subscriber ->
            subscriberDao.update(subscriber.withAddedDays(extraDays = days, downtimeDays = 0))
        }
    }

    suspend fun applyDowntimeDaysToAll(days: Int) {
        if (days <= 0) return
        subscriberDao.getAll().filterNot { it.isBillingLocked }.forEach { subscriber ->
            subscriberDao.update(subscriber.withAddedDays(extraDays = 0, downtimeDays = days))
        }
    }

    private fun SubscriberEntity.withAddedDays(extraDays: Int, downtimeDays: Int): SubscriberEntity {
        val totalAdded = extraDays + downtimeDays
        val currentDue = nextDueDateMillis
            ?: originalExpiryDateMillis
            ?: DateUtils.addDays(subscriptionStartDateMillis, billingDurationDays)
        return copy(
            nextDueDateMillis = DateUtils.addDays(currentDue, totalAdded),
            downtimeDaysApplied = downtimeDaysApplied + downtimeDays,
            extraCreditDays = extraCreditDays + extraDays,
            updatedAt = System.currentTimeMillis()
        )
    }
}
