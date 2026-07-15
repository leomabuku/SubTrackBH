package com.leo.subtrackbh.core.domain.model

import com.leo.subtrackbh.core.data.local.entity.ExpenseCategory

data class Expense(
    val id: Long,
    val title: String,
    val amount: Double,
    val category: ExpenseCategory,
    val spentAt: Long,
    val notes: String
)
