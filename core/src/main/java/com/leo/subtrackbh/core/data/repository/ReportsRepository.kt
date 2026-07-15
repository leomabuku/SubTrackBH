package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ExpenseDao
import com.leo.subtrackbh.core.data.local.dao.PaymentDao
import com.leo.subtrackbh.core.data.local.dao.PlanDao
import com.leo.subtrackbh.core.data.local.dao.SubscriberDao
import com.leo.subtrackbh.core.data.local.dao.SubscriptionWindowDao
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.concurrent.TimeUnit

class ReportsRepository(
    private val subscriberDao: SubscriberDao,
    private val paymentDao: PaymentDao,
    private val expenseDao: ExpenseDao,
    private val planDao: PlanDao,
    private val subscriptionWindowDao: SubscriptionWindowDao
) {
    fun observeSubscribers(): Flow<List<SubscriberEntity>> = subscriberDao.observeAll()

    fun observePayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()

    fun observeExpenses(): Flow<List<ExpenseEntity>> = expenseDao.observeAll()

    fun observePlans(): Flow<List<PlanEntity>> = planDao.observeAll()

    fun observeSubscriptionWindows(): Flow<List<SubscriptionWindowEntity>> = subscriptionWindowDao.observeAll()

    fun observeAgingReport() = combine(
        observeSubscribers(),
        observeSubscriptionWindows()
    ) { subscribers, windows ->
        val now = System.currentTimeMillis()
        val subscriberMap = subscribers.associateBy { it.id }
        
        windows.filter { it.balance > 0 }
            .groupBy { it.subscriberId }
            .map { (subscriberId, subWindows) ->
                val subscriber = subscriberMap[subscriberId]
                val totalBalance = subWindows.sumOf { it.balance }
                
                val agingBuckets = AgingBuckets()
                subWindows.forEach { window ->
                    if (window.endDateMillis >= now) {
                        agingBuckets.current += window.balance
                    } else {
                        val diffDays = TimeUnit.MILLISECONDS.toDays(now - window.endDateMillis)
                        when {
                            diffDays <= 7 -> agingBuckets.days1_7 += window.balance
                            diffDays <= 14 -> agingBuckets.days8_14 += window.balance
                            diffDays <= 30 -> agingBuckets.days15_30 += window.balance
                            else -> agingBuckets.daysOver30 += window.balance
                        }
                    }
                }
                
                AgingReportItem(
                    subscriberName = subscriber?.fullName ?: "Unknown",
                    roomLabel = subscriber?.roomLabel ?: "-",
                    totalBalance = totalBalance,
                    buckets = agingBuckets
                )
            }
            .sortedByDescending { it.totalBalance }
    }
}

data class AgingReportItem(
    val subscriberName: String,
    val roomLabel: String,
    val totalBalance: Double,
    val buckets: AgingBuckets
)

data class AgingBuckets(
    var current: Double = 0.0,
    var days1_7: Double = 0.0,
    var days8_14: Double = 0.0,
    var days15_30: Double = 0.0,
    var daysOver30: Double = 0.0
)
