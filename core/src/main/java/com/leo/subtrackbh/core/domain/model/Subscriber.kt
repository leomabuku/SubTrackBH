package com.leo.subtrackbh.core.domain.model

import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus

data class Subscriber(
    val id: Long,
    val fullName: String,
    val phoneNumber: String,
    val roomLabel: String,
    val planId: Long?,
    val status: SubscriberStatus,
    val subscriptionStartDateMillis: Long,
    val originalExpiryDateMillis: Long?,
    val nextDueDateMillis: Long?,
    val billingDurationDays: Int,
    val downtimeDaysApplied: Int,
    val extraCreditDays: Int,
    val importedStatusLabel: String,
    val notes: String
)
