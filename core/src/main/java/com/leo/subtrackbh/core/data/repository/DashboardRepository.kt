package com.leo.subtrackbh.core.data.repository

import com.leo.subtrackbh.core.data.local.dao.ExpenseDao
import com.leo.subtrackbh.core.data.local.dao.PaymentDao
import com.leo.subtrackbh.core.data.local.dao.PlanDao
import com.leo.subtrackbh.core.data.local.dao.ReminderLogDao
import com.leo.subtrackbh.core.data.local.dao.SubscriberDao
import com.leo.subtrackbh.core.data.local.dao.SubscriptionWindowDao
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.ReminderLogEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class DashboardRepository(
    private val subscriberDao: SubscriberDao,
    private val paymentDao: PaymentDao,
    private val planDao: PlanDao,
    private val reminderLogDao: ReminderLogDao,
    private val expenseDao: ExpenseDao,
    private val subscriptionWindowDao: SubscriptionWindowDao
) {
    fun observeSubscribers(): Flow<List<SubscriberEntity>> = subscriberDao.observeAll()

    fun observePayments(): Flow<List<PaymentEntity>> = paymentDao.observeAll()

    fun observePlans(): Flow<List<PlanEntity>> = planDao.observeAll()

    fun observeReminderLogs(): Flow<List<ReminderLogEntity>> = reminderLogDao.observeAll()

    fun observeExpenses(): Flow<List<ExpenseEntity>> = expenseDao.observeAll()

    fun observeSubscriptionWindows(): Flow<List<SubscriptionWindowEntity>> = subscriptionWindowDao.observeAll()

    fun observeDashboardMetrics() = combine(
        observeSubscribers(),
        observePayments(),
        observeExpenses(),
        observeSubscriptionWindows()
    ) { subscribers, payments, expenses, windows ->
        val activeSubscribers = subscribers.filter { it.status == SubscriberStatus.ACTIVE }
        
        // Monthly Recurring Revenue (approximate from active plans)
        val mrr = windows.filter { it.dateStatus == WindowDateStatus.ACTIVE }.sumOf { it.baseAmount }
        
        val totalBilled = windows.sumOf { it.baseAmount }
        val totalCollected = payments.filter { !it.isVoided }.sumOf { it.amount }
        val collectionRate = if (totalBilled > 0) (totalCollected / totalBilled) * 100 else 0.0
        
        val outstandingDebt = windows.sumOf { it.balance }
        
        val totalExpenses = expenses.filter { !it.isVoided }.sumOf { it.amount }
        val netProfit = totalCollected - totalExpenses
        val profitMargin = if (totalCollected > 0) (netProfit / totalCollected) * 100 else 0.0
        
        DashboardMetrics(
            mrr = mrr,
            collectionRate = collectionRate,
            outstandingDebt = outstandingDebt,
            netProfit = netProfit,
            profitMargin = profitMargin,
            activeSubscribersCount = activeSubscribers.size,
            totalSubscribersCount = subscribers.size
        )
    }
}

data class DashboardMetrics(
    val mrr: Double,
    val collectionRate: Double,
    val outstandingDebt: Double,
    val netProfit: Double,
    val profitMargin: Double,
    val activeSubscribersCount: Int,
    val totalSubscribersCount: Int
)
