package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.PaymentAllocationDao
import com.leo.subtrackbh.core.data.local.dao.SubscriptionWindowDao
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.domain.billing.LedgerPaymentResult
import com.leo.subtrackbh.core.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.Flow

class SubscriptionLedgerRepository(
    private val windowDao: SubscriptionWindowDao,
    private val allocationDao: PaymentAllocationDao
) {
    fun observeAllWindows(): Flow<List<SubscriptionWindowEntity>> = windowDao.observeAll()

    fun observeWindowsBySubscriber(subscriberId: Long): Flow<List<SubscriptionWindowEntity>> =
        windowDao.observeBySubscriber(subscriberId)

    fun observeAllocationsBySubscriber(subscriberId: Long): Flow<List<PaymentAllocationEntity>> =
        allocationDao.observeBySubscriber(subscriberId)

    suspend fun getAllWindows(): List<SubscriptionWindowEntity> = windowDao.getAll()

    suspend fun getAllAllocations(): List<PaymentAllocationEntity> = allocationDao.getAll()

    suspend fun getWindowsBySubscriber(subscriberId: Long): List<SubscriptionWindowEntity> =
        windowDao.getBySubscriber(subscriberId)

    suspend fun getAllocationsBySubscriber(subscriberId: Long): List<PaymentAllocationEntity> =
        allocationDao.getBySubscriber(subscriberId)

    suspend fun saveWindow(window: SubscriptionWindowEntity): Long = windowDao.insert(window)

    suspend fun createManualWindow(
        subscriber: SubscriberEntity,
        plan: PlanEntity,
        requestedStartMillis: Long,
        queueAfterExisting: Boolean,
        amountPaid: Double,
        discountAmount: Double,
        notes: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SubscriptionWindowEntity {
        val existing = windowDao.getBySubscriber(subscriber.id)
        val window = SubscriptionLedger.createManualWindow(
            subscriberId = subscriber.id,
            existingWindows = existing,
            planId = plan.id,
            planName = plan.name,
            planPrice = plan.price,
            durationDays = plan.billingDurationDays,
            requestedStartMillis = requestedStartMillis,
            queueAfterExisting = queueAfterExisting,
            amountPaid = amountPaid,
            discountAmount = discountAmount,
            sourceNotes = notes,
            nowMillis = nowMillis
        )
        val windowId = windowDao.insert(window)
        return window.copy(id = windowId)
    }

    suspend fun saveWindows(windows: List<SubscriptionWindowEntity>) {
        windows.forEach { windowDao.insert(it) }
    }

    suspend fun saveAllocations(allocations: List<PaymentAllocationEntity>) {
        allocationDao.insertAll(allocations)
    }

    suspend fun ensureCyclesUpToDate(
        subscriber: SubscriberEntity,
        plan: PlanEntity?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val existing = windowDao.getBySubscriber(subscriber.id)
        val planName = plan?.name ?: "Monthly"
        val planPrice = plan?.price ?: 0.0
        val durationDays = plan?.billingDurationDays ?: subscriber.billingDurationDays
        val anchorMillis = subscriber.subscriptionStartDateMillis.takeIf { it > 0L }
            ?: subscriber.installDateMillis
            ?: subscriber.joinDateMillis
            ?: nowMillis

        val newWindows = SubscriptionLedger.generateMissingWindows(
            subscriberId = subscriber.id,
            existingWindows = existing,
            planId = plan?.id,
            planName = planName,
            planPrice = planPrice,
            durationDays = durationDays,
            anchorMillis = anchorMillis,
            isMonthly = true,
            nowMillis = nowMillis
        )

        if (newWindows.isNotEmpty()) {
            newWindows.forEach { windowDao.insert(it) }
        }
    }

    suspend fun recordPaymentAllocation(
        subscriber: SubscriberEntity,
        plan: PlanEntity?,
        payment: PaymentEntity,
        paymentId: Long,
        requestedStartMillis: Long = payment.periodStartMillis,
        resumeFromPaymentDate: Boolean = subscriber.status in setOf(
            com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.DISCONNECTED,
            com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.DISCONNECTED_MANUALLY,
            com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.SUSPENDED
        )
    ): LedgerPaymentResult {
        val existing = windowDao.getBySubscriber(subscriber.id)
        val planName = plan?.name ?: "Monthly"
        val planPrice = payment.grossExpectedAmount.takeIf { it > 0.0 }
            ?: plan?.price
            ?: payment.expectedAmount
        val result = SubscriptionLedger.allocatePayment(
            subscriberId = subscriber.id,
            paymentId = paymentId,
            amount = payment.amount,
            discountAmount = payment.discountAmount,
            existingWindows = existing,
            planId = plan?.id,
            planName = planName,
            planPrice = planPrice,
            durationDays = payment.cycleDays.takeIf { it > 0 } ?: plan?.billingDurationDays ?: subscriber.billingDurationDays,
            requestedStartMillis = requestedStartMillis,
            resumeFromPaymentDate = resumeFromPaymentDate,
            nowMillis = payment.paidAt
        )

        val insertedWindowIds = mutableMapOf<Long, Long>()
        result.windows.forEach { window ->
            val id = windowDao.insert(window)
            if (window.id == 0L) insertedWindowIds[0L] = id
        }
        result.allocations.forEach { allocation ->
            val allocationWindowId = when {
                allocation.subscriptionWindowId != null -> allocation.subscriptionWindowId
                allocation.allocationType == PaymentAllocationType.NEW_SUBSCRIPTION -> insertedWindowIds[0L]
                else -> null
            }
            allocationDao.insert(allocation.copy(subscriptionWindowId = allocationWindowId))
        }
        return result
    }

    suspend fun refreshWindowPaymentTotals(
        subscriberId: Long,
        payments: List<PaymentEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        windowDao.getBySubscriber(subscriberId).forEach { window ->
            val matchingPayments = payments.filter { payment ->
                payment.periodStartMillis == window.startDateMillis ||
                    payment.periodLabel == SubscriptionLedger.humanCycle(window)
            }
            if (matchingPayments.isNotEmpty()) {
                val refreshed = SubscriptionLedger.withCalculatedStatuses(
                    window.copy(
                        amountPaid = matchingPayments.sumOf { it.amount },
                        discountAmount = matchingPayments.sumOf { it.discountAmount },
                        updatedAt = nowMillis
                    ),
                    nowMillis = nowMillis
                )
                windowDao.insert(refreshed)
            }
        }
    }
}
