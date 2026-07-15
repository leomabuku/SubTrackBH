package com.leo.subtrackbh.core.domain.model

data class DashboardSummary(
    val totalSubscribers: Int,
    val activeSubscribers: Int,
    val overdueSubscribers: Int,
    val disconnectedSubscribers: Int,
    val totalRevenue: Double,
    val totalExpenses: Double,
    val totalOutstanding: Double,
    val pendingReminders: Int
)
