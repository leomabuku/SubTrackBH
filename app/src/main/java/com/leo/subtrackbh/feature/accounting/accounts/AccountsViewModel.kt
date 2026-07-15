package com.leo.subtrackbh.feature.accounting.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.AccountEntity
import com.leo.subtrackbh.core.data.repository.AccountingRepository
import kotlinx.coroutines.flow.*

data class AccountsUiState(
    val accounts: List<AccountEntity> = emptyList(),
    val isLoading: Boolean = false
)

class AccountsViewModel(
    private val accountingRepository: AccountingRepository
) : ViewModel() {
    val state: StateFlow<AccountsUiState> = accountingRepository.getAllAccounts()
        .map { AccountsUiState(accounts = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsUiState())

    class Factory(private val accountingRepository: AccountingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AccountsViewModel(accountingRepository) as T
    }
}
