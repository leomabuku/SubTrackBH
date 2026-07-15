package com.leo.subtrackbh.feature.accounting.journal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity
import com.leo.subtrackbh.core.data.repository.AccountingRepository
import kotlinx.coroutines.flow.*

data class JournalUiState(
    val transactions: List<AccountingTransactionEntity> = emptyList(),
    val isLoading: Boolean = false
)

class JournalViewModel(
    private val accountingRepository: AccountingRepository
) : ViewModel() {
    val state: StateFlow<JournalUiState> = accountingRepository.getAllTransactions()
        .map { JournalUiState(transactions = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), JournalUiState())

    class Factory(private val accountingRepository: AccountingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            JournalViewModel(accountingRepository) as T
    }
}
