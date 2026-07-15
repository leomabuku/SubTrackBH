package com.leo.subtrackbh.feature.expenses.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.entity.ExpenseCategory
import com.leo.subtrackbh.core.data.local.entity.ExpenseEntity
import com.leo.subtrackbh.core.data.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpenseFormState(
    val title: String = "",
    val amount: String = "",
    val category: ExpenseCategory = ExpenseCategory.INTERNET_BILL,
    val customCategory: String = "",
    val spentAtMillis: Long = DateUtils.todayStartMillis(),
    val notes: String = "",
    val errorMessage: String? = null
)

class ExpensesViewModel(
    private val expenseRepository: ExpenseRepository
) : ViewModel() {
    val expenses: StateFlow<List<ExpenseEntity>> =
        expenseRepository.observeAllExpenses().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _form = MutableStateFlow(ExpenseFormState())
    val form: StateFlow<ExpenseFormState> = _form.asStateFlow()

    fun onTitleChange(value: String) {
        _form.value = _form.value.copy(title = value, errorMessage = null)
    }

    fun onAmountChange(value: String) {
        _form.value = _form.value.copy(amount = value, errorMessage = null)
    }

    fun onCategoryChange(value: ExpenseCategory) {
        _form.value = _form.value.copy(category = value, errorMessage = null)
    }

    fun onCustomCategoryChange(value: String) {
        _form.value = _form.value.copy(customCategory = value, errorMessage = null)
    }

    fun onSpentAtSelected(value: Long) {
        _form.value = _form.value.copy(spentAtMillis = DateUtils.startOfDayMillis(value), errorMessage = null)
    }

    fun onNotesChange(value: String) {
        _form.value = _form.value.copy(notes = value, errorMessage = null)
    }

    fun saveExpense() {
        val state = _form.value
        val error = ValidationUtils.required(state.title, "Expense title")
            ?: ValidationUtils.money(state.amount, "Amount")
        if (error != null) {
            _form.value = state.copy(errorMessage = error)
            return
        }
        viewModelScope.launch {
            expenseRepository.insert(
                ExpenseEntity(
                    title = state.title.trim(),
                    amount = state.amount.toDouble(),
                    category = state.category,
                    customCategory = state.customCategory.trim(),
                    spentAt = state.spentAtMillis,
                    notes = state.notes.trim()
                )
            )
            _form.value = ExpenseFormState()
        }
    }

    class Factory(
        private val expenseRepository: ExpenseRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExpensesViewModel(expenseRepository) as T
    }
}
