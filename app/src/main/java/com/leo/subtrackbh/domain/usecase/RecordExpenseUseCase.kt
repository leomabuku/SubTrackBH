package com.leo.subtrackbh.domain.usecase

import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.repository.ExpenseRepository

class RecordExpenseUseCase(private val repository: ExpenseRepository) {
    suspend operator fun invoke(expense: ExpenseEntity): Long = repository.insert(expense)
}
