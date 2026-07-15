package com.leo.subtrackbh.core.domain.model

data class ReportSummary(
    val revenue: Double,
    val expenses: Double,
    val net: Double,
    val outstanding: Double,
    val paidAccounts: Int,
    val unpaidAccounts: Int,
    val partialAccounts: Int,
    val overdueAccounts: Int,
    val expiringSoonAccounts: Int,
    val disconnectedAccounts: Int,
    val discountsGranted: Double,
    val revenueByMethod: Map<String, Double> = emptyMap(),
    val expensesByCategory: Map<String, Double> = emptyMap(),
    val topDebtors: List<Pair<String, Double>> = emptyList(),
    val activeWindows: Int = 0,
    val queuedWindows: Int = 0,
    val overdueWindows: Int = 0,
    val paidWindows: Int = 0,
    val partialWindows: Int = 0,
    val unpaidWindows: Int = 0,
    val revenueByPlan: Map<String, Double> = emptyMap()
)
