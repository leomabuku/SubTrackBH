package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.dao.DowntimeRecordDao
import com.leo.subtrackbh.core.data.local.dao.SubscriberDao
import com.leo.subtrackbh.core.data.local.dao.SubscriptionWindowDao
import com.leo.subtrackbh.core.data.local.entity.DowntimeRecordEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.Flow
import com.leo.subtrackbh.core.util.RecordIds

class DowntimeRepository(
    private val downtimeRecordDao: DowntimeRecordDao,
    private val subscriptionWindowDao: SubscriptionWindowDao,
    private val subscriberDao: SubscriberDao
) {
    fun observeDowntimeRecords(): Flow<List<DowntimeRecordEntity>> = downtimeRecordDao.observeAll()

    suspend fun getDowntimeRecords(): List<DowntimeRecordEntity> = downtimeRecordDao.getAll()

    suspend fun importDowntimeRecords(records: List<DowntimeRecordEntity>) {
        records.forEach { downtimeRecordDao.insert(it) }
    }

    suspend fun applyGlobalDowntime(
        startMillis: Long,
        endMillis: Long,
        reason: String,
        notes: String,
        includeSuspended: Boolean,
        appliedBy: String
    ): DowntimeRecordEntity {
        val days = DateUtils.daysBetweenInclusive(startMillis, endMillis)
        require(days > 0) { "Downtime end date must be on or after start date" }
        val subscribers = subscriberDao.getAll()
        val suspendedIds = subscribers
            .filter { it.status == SubscriberStatus.SUSPENDED }
            .map { it.id }
            .toSet()
        val before = subscriptionWindowDao.getAll()
        val after = SubscriptionLedger.applyDowntime(
            windows = before,
            downtimeStartMillis = startMillis,
            downtimeEndMillis = endMillis,
            includeSuspended = includeSuspended,
            suspendedSubscriberIds = suspendedIds
        )
        val beforeById = before.associateBy { it.id }
        val affected = after.filter { updated ->
            val original = beforeById[updated.id]
            original != null && original.endDateMillis != updated.endDateMillis
        }
        affected.forEach { subscriptionWindowDao.insert(it) }
        val affectedSubscriberIds = affected.map { it.subscriberId }.distinct()
        affectedSubscriberIds.forEach { subscriberId ->
            val subscriber = subscriberDao.getById(subscriberId) ?: return@forEach
            val latestEnd = subscriptionWindowDao.getBySubscriber(subscriberId).maxOfOrNull { it.endDateMillis }
            if (latestEnd != null) {
                subscriberDao.update(subscriber.copy(nextDueDateMillis = latestEnd, updatedAt = System.currentTimeMillis()))
            }
        }
        val record = DowntimeRecordEntity(
            remoteId = RecordIds.new("OUTAGE"),
            startDateMillis = startMillis,
            endDateMillis = endMillis,
            durationDays = days,
            reason = reason.ifBlank { "Global service downtime" },
            notes = notes,
            appliedBy = appliedBy,
            includeSuspended = includeSuspended,
            isConfirmed = true,
            isApplied = true,
            affectedSubscriberIds = affectedSubscriberIds.joinToString(","),
            affectedWindowIds = affected.map { it.id }.joinToString(",")
        )
        val id = downtimeRecordDao.insert(record)
        return record.copy(id = id)
    }
}
