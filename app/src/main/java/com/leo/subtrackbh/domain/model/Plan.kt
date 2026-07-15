package com.leo.subtrackbh.domain.model

import com.leo.subtrackbh.core.data.local.entity.BillingCycle

data class Plan(
    val id: Long,
    val name: String,
    val price: Double,
    val billingCycle: BillingCycle,
    val billingDurationDays: Int,
    val speedLabel: String,
    val description: String,
    val isActive: Boolean
)
