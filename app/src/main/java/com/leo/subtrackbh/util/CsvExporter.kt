package com.leo.subtrackbh.util

import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity

object CsvExporter {
    fun subscribers(subscribers: List<SubscriberEntity>, plans: List<PlanEntity>): String {
        val planById = plans.associateBy { it.id }
        return buildString {
            appendLine("id,name,phone,room,status,imported_status,plan,subscription_start,billing_days,original_expiry,downtime_days,extra_credit_days,adjusted_expiry,notes")
            subscribers.forEach { subscriber ->
                appendLine(
                    listOf(
                        subscriber.id,
                        csv(subscriber.fullName),
                        csv(subscriber.phoneNumber),
                        csv(subscriber.roomLabel),
                        subscriber.status.name,
                        csv(subscriber.importedStatusLabel),
                        csv(planById[subscriber.planId]?.name ?: "No plan"),
                        DateUtils.formatIsoDate(subscriber.subscriptionStartDateMillis),
                        subscriber.billingDurationDays,
                        DateUtils.formatIsoDate(subscriber.originalExpiryDateMillis),
                        subscriber.downtimeDaysApplied,
                        subscriber.extraCreditDays,
                        DateUtils.formatIsoDate(subscriber.nextDueDateMillis),
                        csv(subscriber.notes)
                    ).joinToString(",")
                )
            }
        }
    }

    fun payments(payments: List<PaymentEntity>): String {
        return buildString {
            appendLine("id,subscriber_id,amount,expected,balance_after,period,method,paid_at,notes")
            payments.forEach { payment ->
                appendLine(
                    listOf(
                        payment.id,
                        payment.subscriberId,
                        payment.amount,
                        payment.expectedAmount,
                        payment.balanceAfter,
                        csv(payment.periodLabel),
                        payment.method.name,
                        DateUtils.formatIsoDate(payment.paidAt),
                        csv(payment.notes)
                    ).joinToString(",")
                )
            }
        }
    }

    fun expenses(expenses: List<ExpenseEntity>): String {
        return buildString {
            appendLine("id,title,amount,category,spent_at,notes")
            expenses.forEach { expense ->
                appendLine(
                    listOf(
                        expense.id,
                        csv(expense.title),
                        expense.amount,
                        expense.category.name,
                        DateUtils.formatIsoDate(expense.spentAt),
                        csv(expense.notes)
                    ).joinToString(",")
                )
            }
        }
    }

    private fun csv(value: String): String =
        "\"${value.replace("\"", "\"\"")}\""
}
