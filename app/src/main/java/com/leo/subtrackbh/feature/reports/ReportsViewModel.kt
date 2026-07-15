package com.leo.subtrackbh.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.repository.ReportsRepository
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.WindowDateStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import com.leo.subtrackbh.domain.model.ReportSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class ReportsViewModel(
    reportsRepository: ReportsRepository
) : ViewModel() {
    val summary: StateFlow<ReportSummary> =
        combine(
            reportsRepository.observeSubscribers(),
            reportsRepository.observePayments(),
            reportsRepository.observeExpenses(),
            reportsRepository.observePlans(),
            reportsRepository.observeSubscriptionWindows()
        ) { subscribers, payments, expenses, plans, windows ->
            val activePayments = payments.filterNot { it.isVoided }
            val activeExpenses = expenses.filterNot { it.isVoided }
            val planById = plans.associateBy { it.id }
            val summaries = subscribers.map { subscriber ->
                val plan = planById[subscriber.planId]
                subscriber to BillingCalculator.calculateSubscriberAccount(
                    subscriber = subscriber,
                    plan = plan,
                    payments = activePayments.filter { it.subscriberId == subscriber.id }
                )
            }
            val billing = summaries.map { it.second }
            val currentWindows = windows.map { SubscriptionLedger.withCalculatedStatuses(it) }
            ReportSummary(
                revenue = activePayments.sumOf { it.amount },
                expenses = activeExpenses.sumOf { it.amount },
                net = activePayments.sumOf { it.amount } - activeExpenses.sumOf { it.amount },
                outstanding = billing.sumOf { it.amountOwed },
                paidAccounts = billing.count { it.paymentState == PaymentState.PAID },
                unpaidAccounts = billing.count { it.paymentState == PaymentState.UNPAID },
                partialAccounts = billing.count { it.paymentState == PaymentState.PARTIAL },
                overdueAccounts = billing.count { it.paymentState == PaymentState.OVERDUE },
                expiringSoonAccounts = billing.count { DateUtils.daysUntil(it.nextDueDateMillis) in 0L..7L },
                disconnectedAccounts = subscribers.count { it.status == SubscriberStatus.DISCONNECTED },
                discountsGranted = activePayments.sumOf { it.discountAmount },
                revenueByMethod = activePayments.groupBy { it.method.name }.mapValues { entry -> entry.value.sumOf { it.amount } },
                expensesByCategory = activeExpenses.groupBy { expense -> expense.customCategory.ifBlank { expense.category.name } }
                    .mapValues { entry -> entry.value.sumOf { it.amount } },
                topDebtors = summaries
                    .map { (subscriber, summary) -> subscriber.fullName to summary.amountOwed }
                    .filter { it.second > 0.0 }
                    .sortedByDescending { it.second }
                    .take(5),
                activeWindows = currentWindows.count { it.dateStatus == WindowDateStatus.ACTIVE },
                queuedWindows = currentWindows.count { it.dateStatus == WindowDateStatus.QUEUED },
                overdueWindows = currentWindows.count { it.dateStatus == WindowDateStatus.OVERDUE },
                paidWindows = currentWindows.count { it.paymentStatus == WindowPaymentStatus.PAID },
                partialWindows = currentWindows.count { it.paymentStatus == WindowPaymentStatus.PARTIAL },
                unpaidWindows = currentWindows.count { it.paymentStatus == WindowPaymentStatus.UNPAID },
                revenueByPlan = currentWindows.groupBy { it.planName }
                    .mapValues { entry -> entry.value.sumOf { it.amountPaid } }
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReportSummary(0.0, 0.0, 0.0, 0.0, 0, 0, 0, 0, 0, 0, 0.0)
        )

    class Factory(
        private val reportsRepository: ReportsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ReportsViewModel(reportsRepository) as T
    }
}
