package com.leo.subtrackbh.feature.platform

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.data.platform.PlatformApiClient
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive

data class PlatformOperationsState(
    val configured: Boolean = false,
    val environment: String = "CONFIG REQUIRED",
    val paymentMode: String = "CONFIG REQUIRED",
    val routerMode: String = "CONFIG REQUIRED",
    val appleAuth: String = "CONFIG REQUIRED",
    val routerOnline: Boolean = false,
    val periods: List<JsonObject> = emptyList(),
    val periodName: String = "",
    val backupId: String = "",
    val reason: String = "",
    val busy: Boolean = false,
    val message: String? = null
)

class PlatformOperationsViewModel(
    private val api: PlatformApiClient = PlatformApiClient()
) : ViewModel() {
    private val form = MutableStateFlow(PlatformOperationsState(configured = api.isConfigured))
    val state: StateFlow<PlatformOperationsState> = form.asStateFlow()

    init { refresh() }

    fun refresh() = runCommand {
        val businessId = businessId()
        val config = api.configuration()
        val router = api.routerState(businessId)
        form.value = form.value.copy(
            configured = true,
            environment = config.text("environment"),
            paymentMode = config.text("paymentMode"),
            routerMode = config.text("routerMode"),
            appleAuth = config.text("appleAuth"),
            routerOnline = router["online"]?.jsonPrimitive?.booleanOrNull == true,
            periods = api.operatingPeriods(businessId),
            message = null
        )
    }

    fun setPeriodName(value: String) { form.value = form.value.copy(periodName = value, message = null) }
    fun setBackupId(value: String) { form.value = form.value.copy(backupId = value, message = null) }
    fun setReason(value: String) { form.value = form.value.copy(reason = value, message = null) }

    fun toggleRouter() = runCommand {
        val next = api.configureRouter(businessId(), !form.value.routerOnline)
        form.value = form.value.copy(routerOnline = next["online"]?.jsonPrimitive?.booleanOrNull == true, message = "Router simulator updated")
    }

    fun failNextRouterCommand() = runCommand {
        api.configureRouter(businessId(), form.value.routerOnline, failNext = true)
        form.value = form.value.copy(message = "The next simulated router command will fail")
    }

    fun evaluateAccessPolicy() = runCommand {
        val result = api.evaluateAccess(businessId())
        form.value = form.value.copy(message = "Access policy evaluated: ${result.text("active")} active, ${result.text("grace")} grace, ${result.text("pendingBlock")} pending block")
    }

    fun startPeriod() {
        val current = form.value
        if (current.periodName.isBlank() || current.backupId.isBlank() || current.reason.isBlank()) {
            form.value = current.copy(message = "Period name, completed backup ID and audit reason are required")
            return
        }
        runCommand {
            api.startPeriod(businessId(), current.periodName.trim(), current.backupId.trim(), current.reason.trim())
            form.value = form.value.copy(periodName = "", backupId = "", reason = "", periods = api.operatingPeriods(businessId()), message = "Operating period started")
        }
    }

    private fun runCommand(block: suspend () -> Unit) {
        if (form.value.busy) return
        viewModelScope.launch {
            form.value = form.value.copy(busy = true)
            try { block() } catch (error: Exception) {
                form.value = form.value.copy(message = error.message ?: "Cloud command failed")
            } finally { form.value = form.value.copy(busy = false) }
        }
    }

    private suspend fun businessId(): String = api.currentBusinessId()
    private fun JsonObject.text(key: String): String = get(key)?.jsonPrimitive?.content ?: "—"

    class Factory : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = PlatformOperationsViewModel() as T
    }
}
