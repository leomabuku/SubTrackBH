package com.leo.subtrackbh.data.mapper

import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.domain.model.Plan
import com.leo.subtrackbh.domain.model.Subscriber

object EntityMappers {
    fun SubscriberEntity.toDomain(): Subscriber =
        Subscriber(
            id = id,
            fullName = fullName,
            phoneNumber = phoneNumber,
            roomLabel = roomLabel,
            planId = planId,
            status = status,
            subscriptionStartDateMillis = subscriptionStartDateMillis,
            originalExpiryDateMillis = originalExpiryDateMillis,
            nextDueDateMillis = nextDueDateMillis,
            billingDurationDays = billingDurationDays,
            downtimeDaysApplied = downtimeDaysApplied,
            extraCreditDays = extraCreditDays,
            importedStatusLabel = importedStatusLabel,
            notes = notes
        )

    fun PlanEntity.toDomain(): Plan =
        Plan(id, name, price, billingCycle, billingDurationDays, speedLabel, description, isActive)
}
