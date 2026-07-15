package com.leo.subtrackbh.feature.accounting.closing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.DailyClosingEntity
import com.leo.subtrackbh.core.data.local.entity.ClosingStatus
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.repository.ClosingRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DailyClosingUiState(
    val currentClosing: DailyClosingEntity? = null,
    val isLoading: Boolean = false,
    val history: List<DailyClosingEntity> = emptyList(),
    val errorMessage: String? = null
)

class DailyClosingViewModel(
    private val closingRepository: ClosingRepository
) : ViewModel() {
    private val _state = MutableStateFlow(DailyClosingUiState())
    val state: StateFlow<DailyClosingUiState> = _state.asStateFlow()

    init {
        loadHistory()
        loadSummaryForToday()
    }

    private fun loadHistory() {
        closingRepository.getDailyClosings()
            .onEach { _state.value = _state.value.copy(history = it) }
            .launchIn(viewModelScope)
    }

    fun loadSummaryForToday() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            try {
                val summary = closingRepository.getDailySummary(DateUtils.todayStartMillis())
                _state.value = _state.value.copy(currentClosing = summary, isLoading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(errorMessage = e.message, isLoading = false)
            }
        }
    }

    fun saveClosing(actualBalance: Double, notes: String) {
        val current = _state.value.currentClosing ?: return
        viewModelScope.launch {
            val toSave = current.copy(
                actualClosingBalance = actualBalance,
                difference = actualBalance - current.expectedClosingBalance,
                notes = notes,
                closedAt = System.currentTimeMillis(),
                status = ClosingStatus.CLOSED
            )
            closingRepository.saveDailyClosing(toSave)
            loadSummaryForToday()
        }
    }

    class Factory(private val closingRepository: ClosingRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DailyClosingViewModel(closingRepository) as T
    }
}
