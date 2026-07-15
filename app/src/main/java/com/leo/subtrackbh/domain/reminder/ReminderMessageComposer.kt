package com.leo.subtrackbh.domain.reminder

import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.domain.billing.BillingSummary

object ReminderMessageComposer {
    fun compose(
        template: String,
        subscriberName: String,
        roomLabel: String,
        phoneNumber: String,
        planName: String,
        summary: BillingSummary,
        paymentDateMillis: Long? = null,
        includePaymentDate: Boolean = false
    ): String {
        return template
            .replace("{name}", subscriberName)
            .replace("{subscriberName}", subscriberName)
            .replace("{room}", roomLabel)
            .replace("{phone}", phoneNumber)
            .replace("{plan}", planName)
            .replace("{planName}", planName)
            .replace("{amountExpected}", CurrencyUtils.format(summary.amountExpected))
            .replace("{amountDue}", CurrencyUtils.format(summary.amountOwed))
            .replace("{amountPaid}", CurrencyUtils.format(summary.amountPaid))
            .replace("{amountOwed}", CurrencyUtils.format(summary.amountOwed))
            .replace("{balance}", CurrencyUtils.format(summary.amountOwed))
            .replace("{carriedBalance}", CurrencyUtils.format(summary.carriedBalance))
            .replace("{paymentState}", summary.paymentState.name.lowercase().replaceFirstChar { it.uppercase() })
            .replace("{paymentStatus}", summary.paymentState.name.lowercase().replaceFirstChar { it.uppercase() })
            .replace("{nextDueDate}", DateUtils.formatReadableDate(summary.nextDueDateMillis))
            .replace("{daysUntilDue}", dueText(DateUtils.daysUntil(summary.nextDueDateMillis)))
            .replace("{daysRemaining}", dueText(DateUtils.daysUntil(summary.nextDueDateMillis)))
            .replace("{periodStart}", DateUtils.formatReadableDate(summary.cycleStartMillis))
            .replace("{periodEnd}", DateUtils.formatReadableDate(summary.cycleEndMillis))
            .replace("{subscriptionStart}", DateUtils.formatReadableDate(summary.cycleStartMillis))
            .replace("{subscriptionEnd}", DateUtils.formatReadableDate(summary.cycleEndMillis))
            .replace("{expiryDate}", DateUtils.formatReadableDate(summary.cycleEndMillis))
            .replace("{billingCycle}", DateUtils.billingPeriodLabel(summary.cycleStartMillis, summary.cycleEndMillis))
            .replace("{businessName}", Constants.BUSINESS_NAME)
            .replace("{adminPhone}", "0770464736 / 0768849651")
            .replace("{paymentMethod}", "")
            .replace("{currentStatus}", summary.paymentState.name.lowercase().replaceFirstChar { it.uppercase() })
            .replace("{paymentDate}", if (includePaymentDate && paymentDateMillis != null) DateUtils.formatReadableDate(paymentDateMillis) else "")
            .removeBlankTokenLines()
    }

    private fun dueText(days: Long): String = when {
        days > 1 -> "$days days remaining"
        days == 1L -> "1 day remaining"
        days == 0L -> "expires today"
        days == -1L -> "1 day overdue"
        else -> "${kotlin.math.abs(days)} days overdue"
    }

    private fun String.removeBlankTokenLines(): String =
        lineSequence()
            .filterNot { line ->
                val trimmed = line.trim()
                trimmed.endsWith(":") || trimmed.endsWith("-") || trimmed.endsWith("=.")
            }
            .joinToString("\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
}
