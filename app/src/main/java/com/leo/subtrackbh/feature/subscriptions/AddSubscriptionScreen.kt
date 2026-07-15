package com.leo.subtrackbh.feature.subscriptions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.domain.billing.SubscriptionLedger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSubscriptionScreen(
    viewModel: AddSubscriptionViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var planMenuExpanded by remember { mutableStateOf(false) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showPaymentDatePicker by remember { mutableStateOf(false) }
    val plan = state.plans.firstOrNull { it.id == state.selectedPlanId }
    val calculatedStart = remember(state.queueAfterExisting, state.existingWindows, state.startDateMillis) {
        if (state.queueAfterExisting) {
            SubscriptionLedger.nextWindowStart(state.existingWindows, state.startDateMillis)
        } else {
            DateUtils.startOfDayMillis(state.startDateMillis)
        }
    }
    val calculatedEnd = plan?.let { SubscriptionLedger.inclusiveEndDate(calculatedStart, it.billingDurationDays) }

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            viewModel.consumeSaveSuccess()
            onSaved()
        }
    }

    if (showStartPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onStartDateSelected)
                        showStartPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showStartPicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showPaymentDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.paymentDateMillis)
        DatePickerDialog(
            onDismissRequest = { showPaymentDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onPaymentDateSelected)
                        showPaymentDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showPaymentDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Add Subscription") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(state.subscriber?.fullName ?: "Subscriber", style = MaterialTheme.typography.titleLarge)
                    Text("Room: ${state.subscriber?.roomLabel ?: "Not set"}")
                    Text("Existing history: ${state.existingWindows.size} subscription window(s)")
                }
            }

            ExposedDropdownMenuBox(
                expanded = planMenuExpanded,
                onExpandedChange = { planMenuExpanded = !planMenuExpanded }
            ) {
                OutlinedTextField(
                    value = plan?.let { "${it.name} - ${CurrencyUtils.format(it.price)} / ${it.billingDurationDays} days" }
                        ?: "Select plan",
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    label = { Text("Subscription plan") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(planMenuExpanded) }
                )
                ExposedDropdownMenu(expanded = planMenuExpanded, onDismissRequest = { planMenuExpanded = false }) {
                    state.plans.forEach { option ->
                        DropdownMenuItem(
                            text = { Text("${option.name} - ${CurrencyUtils.format(option.price)} / ${option.billingDurationDays} days") },
                            onClick = {
                                viewModel.onPlanSelected(option.id)
                                planMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Subscription window", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Switch(
                            checked = state.queueAfterExisting,
                            onCheckedChange = viewModel::onQueueAfterExistingChange
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Queue after existing subscriptions")
                            Text(
                                "Turn off only when backfilling an exact historical cycle.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    OutlinedButton(onClick = { showStartPicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Event, contentDescription = null)
                        Text("Requested start: ${DateUtils.formatReadableDateWithYear(state.startDateMillis)}")
                    }
                    HorizontalDivider()
                    Text("Stored start: ${DateUtils.formatReadableDateWithYear(calculatedStart)}")
                    Text("Stored end: ${calculatedEnd?.let(DateUtils::formatReadableDateWithYear) ?: "Select a plan"}")
                    Text("Cycle: ${calculatedEnd?.let { "${DateUtils.formatReadableDate(calculatedStart)} - ${DateUtils.formatReadableDate(it)}" } ?: "Not ready"}")
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Payment for this subscription", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = state.amountPaid,
                        onValueChange = viewModel::onAmountPaidChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Amount paid now or historically") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = state.discountAmount,
                        onValueChange = viewModel::onDiscountAmountChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Discount amount") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = state.paymentMethod == method,
                                onClick = { viewModel.onPaymentMethodChange(method) },
                                label = { Text(method.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showPaymentDatePicker = true }) {
                            Text(if (state.paymentDateSpecified) "Change Payment Date" else "Backdate Payment")
                        }
                        TextButton(onClick = viewModel::clearPaymentDate, enabled = state.paymentDateSpecified) {
                            Text("Clear")
                        }
                    }
                    Text(
                        if (state.paymentDateSpecified) {
                            "Payment date: ${DateUtils.formatReadableDateWithYear(state.paymentDateMillis)}"
                        } else {
                            "No explicit payment date. Receipts and messages can omit it."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = state.reference,
                        onValueChange = viewModel::onReferenceChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Reference") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = state.notes,
                        onValueChange = viewModel::onNotesChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Notes") },
                        minLines = 3
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Switch(
                    checked = state.reactivateSubscriber,
                    onCheckedChange = viewModel::onReactivateSubscriberChange
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reactivate if suspended or disconnected")
                    Text("Useful when adding a fresh paid cycle.", style = MaterialTheme.typography.bodySmall)
                }
            }

            state.errorMessage?.let { error ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Button(
                onClick = viewModel::saveSubscription,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 14.dp),
                enabled = plan != null
            ) {
                Text("Save Subscription Window")
            }
        }
    }
}
