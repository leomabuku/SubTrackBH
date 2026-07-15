package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.reminder.ReminderMessageComposer

class GenerateReminderMessageUseCase {
    operator fun invoke(
        template: String,
        subscriberName: String,
        roomLabel: String,
        phoneNumber: String,
        planName: String,
        summary: BillingSummary
    ): String = ReminderMessageComposer.compose(template, subscriberName, roomLabel, phoneNumber, planName, summary)
}
