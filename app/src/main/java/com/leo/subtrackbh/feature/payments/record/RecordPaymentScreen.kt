package com.leo.subtrackbh.feature.payments.record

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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import com.leo.subtrackbh.domain.billing.BillingCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordPaymentScreen(
    viewModel: RecordPaymentViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    var showPaymentDatePicker by remember { mutableStateOf(false) }
    val selectedSubscriber = state.subscribers.firstOrNull { it.id == state.selectedSubscriberId }

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            viewModel.consumeSaveSuccess()
            onSaved()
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
            dismissButton = {
                TextButton(onClick = { showPaymentDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Record Payment") },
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
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = selectedSubscriber?.let { "${it.fullName} (${it.roomLabel})" } ?: "Select subscriber",
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    label = { Text("Subscriber") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    state.subscribers.forEach { subscriber ->
                        DropdownMenuItem(
                            text = { Text("${subscriber.fullName} • ${subscriber.roomLabel}") },
                            onClick = {
                                viewModel.onSubscriberSelected(subscriber.id)
                                expanded = false
                            }
                        )
                    }
                }
            }

            val plan = state.plans.firstOrNull { it.id == selectedSubscriber?.planId }
            if (selectedSubscriber != null) {
                val subscriptionUnits = BillingCalculator.subscriptionUnits(selectedSubscriber.billingDurationDays)
                val expectedAmount = BillingCalculator.effectivePlanPrice(plan?.price ?: 0.0, selectedSubscriber.billingDurationDays)
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Account context", style = MaterialTheme.typography.titleMedium)
                        Text("Plan: ${plan?.name ?: "No plan"}")
                        Text("Expected amount: ${CurrencyUtils.format(expectedAmount)}")
                        Text("Billing duration: ${selectedSubscriber.billingDurationDays} days")
                        Text("Subscription units: $subscriptionUnits")
                        val discount = state.discountAmount.toDoubleOrNull() ?: 0.0
                        if (discount > 0.0) {
                            Text("After discount: ${CurrencyUtils.format((expectedAmount - discount).coerceAtLeast(0.0))}")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = state.amount,
                onValueChange = viewModel::onAmountChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Amount paid (ZMW)") },
                singleLine = true
            )

            OutlinedTextField(
                value = state.discountAmount,
                onValueChange = viewModel::onDiscountAmountChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Discount amount (optional)") },
                singleLine = true
            )

            OutlinedTextField(
                value = state.discountReason,
                onValueChange = viewModel::onDiscountReasonChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Discount reason") },
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = state.method == method,
                        onClick = { viewModel.onMethodChange(method) },
                        label = { Text(method.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Payment date", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (state.paymentDateSpecified) {
                            "Recorded as paid on ${DateUtils.formatDate(state.paymentDateMillis)}"
                        } else {
                            "No specific payment date selected; messages will not mention a payment date."
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showPaymentDatePicker = true }) {
                            Text(if (state.paymentDateSpecified) "Change Date" else "Backdate Payment")
                        }
                        TextButton(onClick = viewModel::clearPaymentDate, enabled = state.paymentDateSpecified) {
                            Text("Clear")
                        }
                    }
                }
            }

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

            if (state.errorMessage != null) {
                Card {
                    Text(
                        text = state.errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Button(
                onClick = viewModel::savePayment,
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 14.dp),
                enabled = !state.isSaving
            ) {
                Text(if (state.isSaving) "Saving..." else "Save Payment")
            }
        }
    }
}
