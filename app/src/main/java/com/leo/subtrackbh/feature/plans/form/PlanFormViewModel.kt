package com.leo.subtrackbh.feature.plans.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.BillingCycle
import com.leo.subtrackbh.core.data.local.entity.PlanEntity
import com.leo.subtrackbh.core.data.repository.PlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class PlanFormState(
    val planId: Long? = null,
    val name: String = "",
    val price: String = "",
    val billingCycle: BillingCycle = BillingCycle.MONTHLY,
    val billingDurationDays: String = "30",
    val speedLabel: String = "",
    val description: String = "",
    val isActive: Boolean = true,
    val isSaving: Boolean = false,
    val isEditing: Boolean = false,
    val errorMessage: String? = null,
    val saveSuccess: Boolean = false
)

class PlanFormViewModel(
    private val planRepository: PlanRepository,
    private val planId: Long?
) : ViewModel() {

    private val _state = MutableStateFlow(PlanFormState())
    val state: StateFlow<PlanFormState> = _state.asStateFlow()

    init {
        if (planId != null) {
            loadPlan(planId)
        }
    }

    private fun loadPlan(planId: Long) {
        viewModelScope.launch {
            val plan = planRepository.getById(planId) ?: return@launch
            _state.value = PlanFormState(
                planId = plan.id,
                name = plan.name,
                price = plan.price.toString(),
                billingCycle = plan.billingCycle,
                billingDurationDays = plan.billingDurationDays.toString(),
                speedLabel = plan.speedLabel,
                description = plan.description,
                isActive = plan.isActive,
                isEditing = true
            )
        }
    }

    fun onNameChange(value: String) {
        _state.value = _state.value.copy(name = value, errorMessage = null)
    }

    fun onPriceChange(value: String) {
        _state.value = _state.value.copy(price = value, errorMessage = null)
    }

    fun onBillingCycleChange(value: BillingCycle) {
        _state.value = _state.value.copy(billingCycle = value, errorMessage = null)
    }

    fun onBillingDurationDaysChange(value: String) {
        _state.value = _state.value.copy(billingDurationDays = value.filter { it.isDigit() }.take(3), errorMessage = null)
    }

    fun onSpeedLabelChange(value: String) {
        _state.value = _state.value.copy(speedLabel = value, errorMessage = null)
    }

    fun onDescriptionChange(value: String) {
        _state.value = _state.value.copy(description = value, errorMessage = null)
    }

    fun onIsActiveChange(value: Boolean) {
        _state.value = _state.value.copy(isActive = value)
    }

    fun savePlan() {
        val state = _state.value

        if (state.name.isBlank()) {
            _state.value = state.copy(errorMessage = "Plan name is required")
            return
        }

        val parsedPrice = state.price.toDoubleOrNull()
        if (parsedPrice == null || parsedPrice < 0) {
            _state.value = state.copy(errorMessage = "Enter a valid price")
            return
        }

        val parsedDays = state.billingDurationDays.toIntOrNull()
        if (parsedDays == null || parsedDays <= 0 || parsedDays > 365) {
            _state.value = state.copy(errorMessage = "Billing duration must be 1 to 365 days")
            return
        }

        viewModelScope.launch {
            try {
                _state.value = state.copy(isSaving = true, errorMessage = null)

                if (state.isEditing && state.planId != null) {
                    val existing = planRepository.getById(state.planId)
                    if (existing != null) {
                        planRepository.update(
                            existing.copy(
                                name = state.name.trim(),
                                price = parsedPrice,
                                billingCycle = state.billingCycle,
                                billingDurationDays = parsedDays,
                                speedLabel = state.speedLabel.trim(),
                                description = state.description.trim(),
                                isActive = state.isActive,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                } else {
                    planRepository.insert(
                        PlanEntity(
                            name = state.name.trim(),
                            price = parsedPrice,
                            billingCycle = state.billingCycle,
                            billingDurationDays = parsedDays,
                            speedLabel = state.speedLabel.trim(),
                            description = state.description.trim(),
                            isActive = state.isActive
                        )
                    )
                }

                _state.value = _state.value.copy(
                    isSaving = false,
                    saveSuccess = true
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isSaving = false,
                    errorMessage = e.message ?: "Failed to save plan"
                )
            }
        }
    }

    fun deletePlan() {
        val state = _state.value
        val id = state.planId ?: return

        viewModelScope.launch {
            try {
                val existing = planRepository.getById(id) ?: return@launch
                planRepository.delete(existing)
                _state.value = _state.value.copy(saveSuccess = true)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    errorMessage = e.message ?: "Failed to delete plan"
                )
            }
        }
    }

    fun consumeSaveSuccess() {
        _state.value = _state.value.copy(saveSuccess = false)
    }

    class Factory(
        private val planRepository: PlanRepository,
        private val planId: Long?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PlanFormViewModel(planRepository, planId) as T
        }
    }
}
