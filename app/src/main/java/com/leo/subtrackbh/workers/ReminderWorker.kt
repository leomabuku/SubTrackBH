package com.leo.subtrackbh.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.leo.subtrackbh.core.data.local.db.DatabaseProvider
import com.leo.subtrackbh.core.data.local.entity.AppNotificationEntity
import com.leo.subtrackbh.core.data.local.entity.NotificationType
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.util.NotificationHelper

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val database = DatabaseProvider.getDatabase(applicationContext)
        val subscribers = database.subscriberDao().getAll()
        val payments = database.paymentDao().getAll()
        val plans = database.planDao().getAll().associateBy { it.id }
        val summaries = subscribers.map { subscriber ->
            subscriber to BillingCalculator.calculateSubscriberAccount(
                subscriber = subscriber,
                plan = plans[subscriber.planId],
                payments = payments.filter { it.subscriberId == subscriber.id }
            )
        }
        val unpaid = summaries.count { (_, summary) -> summary.paymentState == PaymentState.UNPAID || summary.paymentState == PaymentState.PARTIAL }
        val overdue = summaries.count { (_, summary) -> summary.paymentState == PaymentState.OVERDUE }
        val expiring = summaries.count { (_, summary) ->
            DateUtils.daysUntil(summary.nextDueDateMillis) in 0L..7L
        }
        val disconnected = subscribers.count { it.status == SubscriberStatus.DISCONNECTED }
        val parts = listOf(
            "$unpaid unpaid/partial",
            "$overdue overdue",
            "$expiring expiring soon",
            "$disconnected disconnected"
        )
        val message = parts.joinToString(", ")
        if (unpaid + overdue + expiring + disconnected > 0) {
            database.appNotificationDao().insert(
                AppNotificationEntity(
                    title = "SubTrack BH action needed",
                    message = message,
                    type = when {
                        overdue > 0 -> NotificationType.PAYMENT_OVERDUE
                        unpaid > 0 -> NotificationType.PAYMENT_UNPAID
                        expiring > 0 -> NotificationType.EXPIRING_SOON
                        else -> NotificationType.DISCONNECTED
                    }
                )
            )
            NotificationHelper.showAdminNotification(
                context = applicationContext,
                title = "SubTrack BH action needed",
                message = message,
                id = 1001
            )
        }
        return Result.success()
    }
}
