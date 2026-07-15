package com.leo.subtrackbh.feature.payments.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaymentsScreen(
    viewModel: PaymentsViewModel,
    onRecordPayment: () -> Unit,
    onSubscriberClick: (Long) -> Unit
) {
    val groups by viewModel.groups.collectAsState()
    val methodFilter by viewModel.methodFilter.collectAsState()
    val editState by viewModel.editState.collectAsState()
    var expandedSubscriberId by remember { mutableStateOf<Long?>(null) }
    var showEditDatePicker by remember { mutableStateOf(false) }
    var paymentToDeleteId by remember { mutableStateOf<Long?>(null) }
    var voidReason by remember { mutableStateOf("") }

    if (paymentToDeleteId != null) {
        AlertDialog(
            onDismissRequest = { paymentToDeleteId = null; voidReason = "" },
            title = { Text("Void payment") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("The original record will remain in the audit trail and its accounting effect will be reversed.")
                    OutlinedTextField(
                        value = voidReason,
                        onValueChange = { voidReason = it },
                        label = { Text("Reason (required)") },
                        modifier = Modifier.fillMaxWidth(), minLines = 2
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        paymentToDeleteId?.let { viewModel.voidPayment(it, voidReason) }
                        paymentToDeleteId = null
                        voidReason = ""
                    },
                    enabled = voidReason.isNotBlank()
                ) { Text("Void payment", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { paymentToDeleteId = null; voidReason = "" }) { Text("Cancel") } }
        )
    }

    if (showEditDatePicker && editState != null) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = editState?.paidAtMillis)
        DatePickerDialog(
            onDismissRequest = { showEditDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onEditPaymentDateSelected)
                        showEditDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showEditDatePicker = false }) { Text("Cancel") } }
        ) {
            DatePicker(state = pickerState)
        }
    }

    editState?.let { state ->
        PaymentEditDialog(
            state = state,
            onDismiss = viewModel::cancelEdit,
            onAmountChange = viewModel::onEditAmountChange,
            onExpectedChange = viewModel::onEditExpectedAmountChange,
            onDiscountChange = viewModel::onEditDiscountAmountChange,
            onDiscountReasonChange = viewModel::onEditDiscountReasonChange,
            onMethodChange = viewModel::onEditMethodChange,
            onPickDate = { showEditDatePicker = true },
            onClearDate = viewModel::clearEditPaymentDate,
            onReferenceChange = viewModel::onEditReferenceChange,
            onPeriodLabelChange = viewModel::onEditPeriodLabelChange,
            onNotesChange = viewModel::onEditNotesChange,
            onSave = viewModel::savePaymentEdit
        )
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onRecordPayment,
                icon = { Icon(Icons.Default.Add, contentDescription = "Record Payment") },
                text = { Text("Record Payment") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Payments", style = MaterialTheme.typography.headlineMedium)
                    Text("Tap a subscriber to view and edit payment history", style = MaterialTheme.typography.bodyLarge)
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = methodFilter == null,
                        onClick = { viewModel.onMethodFilterChange(null) },
                        label = { Text("All") }
                    )
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = methodFilter == method,
                            onClick = { viewModel.onMethodFilterChange(method) },
                            label = { Text(method.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            if (groups.isEmpty()) {
                item {
                    Card {
                        Text("No payment records yet.", modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(groups, key = { it.subscriber?.id ?: it.hashCode().toLong() }) { group ->
                    val subscriber = group.subscriber
                    val subscriberId = subscriber?.id
                    val isExpanded = expandedSubscriberId == subscriberId
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                expandedSubscriberId = if (isExpanded) null else subscriberId
                            }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    Text(subscriber?.fullName ?: "Unknown subscriber", style = MaterialTheme.typography.titleMedium)
                                    Text("${group.payments.size} records / ${CurrencyUtils.format(group.totalPaid)} paid")
                                    Text("Latest: ${DateUtils.formatDate(group.latestPaidAt)}")
                                }
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (isExpanded) {
                                TextButton(
                                    onClick = { subscriberId?.let(onSubscriberClick) },
                                    enabled = subscriberId != null
                                ) {
                                    Text("Open Subscriber")
                                }
                                group.payments.forEach { payment ->
                                    PaymentHistoryCard(
                                        payment = payment,
                                        onEdit = {
                                            viewModel.beginEdit(
                                                payment = payment,
                                                subscriberName = subscriber?.fullName ?: "Unknown subscriber"
                                            )
                                        },
                                        onDelete = { paymentToDeleteId = payment.id; voidReason = "" }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentHistoryCard(
    payment: PaymentEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${CurrencyUtils.format(payment.amount)} paid by ${payment.method.name}")
                    Text("Expected ${CurrencyUtils.format(payment.expectedAmount)} / discount ${CurrencyUtils.format(payment.discountAmount)} / balance ${CurrencyUtils.format(payment.balanceAfter)}")
                    Text("${payment.periodLabel} / ${DateUtils.formatDate(payment.paidAt)}")
                    if (payment.reference.isNotBlank()) Text("Ref: ${payment.reference}")
                    if (payment.notes.isNotBlank()) Text(payment.notes)
                }
                Column {
                    TextButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Text("Edit")
                    }
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Text("Void", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentEditDialog(
    state: PaymentEditState,
    onDismiss: () -> Unit,
    onAmountChange: (String) -> Unit,
    onExpectedChange: (String) -> Unit,
    onDiscountChange: (String) -> Unit,
    onDiscountReasonChange: (String) -> Unit,
    onMethodChange: (PaymentMethod) -> Unit,
    onPickDate: () -> Unit,
    onClearDate: () -> Unit,
    onReferenceChange: (String) -> Unit,
    onPeriodLabelChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onSave: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit payment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(state.subscriberName, style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = state.amount,
                    onValueChange = onAmountChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Amount paid (ZMW)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.expectedAmount,
                    onValueChange = onExpectedChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Expected amount (ZMW)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.discountAmount,
                    onValueChange = onDiscountChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Discount amount") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.discountReason,
                    onValueChange = onDiscountReasonChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Discount reason") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = state.method == method,
                            onClick = { onMethodChange(method) },
                            label = { Text(method.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
                Text(
                    if (state.paymentDateSpecified) {
                        "Payment date: ${DateUtils.formatDate(state.paidAtMillis)}"
                    } else {
                        "No specific payment date; payment messages omit payment date."
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickDate) { Text("Pick Date") }
                    TextButton(onClick = onClearDate, enabled = state.paymentDateSpecified) { Text("Clear") }
                }
                OutlinedTextField(
                    value = state.periodLabel,
                    onValueChange = onPeriodLabelChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Billing period label") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.reference,
                    onValueChange = onReferenceChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Reference") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotesChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Notes") },
                    minLines = 2
                )
                state.errorMessage?.let { message ->
                    Text(message, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = { Button(onClick = onSave) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
