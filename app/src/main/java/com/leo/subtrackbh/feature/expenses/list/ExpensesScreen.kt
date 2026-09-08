package com.leo.subtrackbh.feature.expenses.list

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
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
import com.leo.subtrackbh.core.data.local.entity.ExpenseCategory
import com.leo.subtrackbh.core.data.local.entity.PaymentMethod
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    viewModel: ExpensesViewModel
) {
    val expenses by viewModel.expenses.collectAsState()
    val form by viewModel.form.collectAsState()
    var showExpenseDatePicker by remember { mutableStateOf(false) }
    var showForm by remember { mutableStateOf(false) }
    var categoryFilter by remember { mutableStateOf<ExpenseCategory?>(null) }
    var methodFilter by remember { mutableStateOf<PaymentMethod?>(null) }
    var expenseToVoid by remember { mutableStateOf<Long?>(null) }
    var voidReason by remember { mutableStateOf("") }
    val activeExpenses = expenses.filter { !it.isVoided && it.deletedAt == null }
    val now = Calendar.getInstance()
    val monthlyTotal = activeExpenses.filter { expense ->
        Calendar.getInstance().apply { timeInMillis = expense.spentAt }.let { spent ->
            spent.get(Calendar.YEAR) == now.get(Calendar.YEAR) && spent.get(Calendar.MONTH) == now.get(Calendar.MONTH)
        }
    }.sumOf { it.amount }
    val visibleExpenses = activeExpenses.filter {
        (categoryFilter == null || it.category == categoryFilter) &&
            (methodFilter == null || it.paymentMethod == methodFilter)
    }

    if (expenseToVoid != null) {
        AlertDialog(
            onDismissRequest = { expenseToVoid = null; voidReason = "" },
            title = { Text("Void expense") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("The expense remains in audit history and its accounting entry is reversed.")
                    OutlinedTextField(value = voidReason, onValueChange = { voidReason = it }, label = { Text("Reason (required)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { expenseToVoid?.let { viewModel.voidExpense(it, voidReason) }; expenseToVoid = null; voidReason = "" }, enabled = voidReason.isNotBlank()) { Text("Void", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { expenseToVoid = null; voidReason = "" }) { Text("Cancel") } }
        )
    }

    if (showExpenseDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = form.spentAtMillis)
        DatePickerDialog(
            onDismissRequest = { showExpenseDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onSpentAtSelected)
                        showExpenseDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showExpenseDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Expenses", style = MaterialTheme.typography.headlineMedium)
                Text("Track running costs of the service", style = MaterialTheme.typography.bodyLarge)
                Text("This month: ${CurrencyUtils.format(monthlyTotal)}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
        }

        item {
            OutlinedButton(onClick = { showForm = !showForm }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showForm) "Close expense form" else "Record expense")
            }
        }

        if (showForm) item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record expense", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = form.title, onValueChange = viewModel::onTitleChange, label = { Text("Title") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = form.amount, onValueChange = viewModel::onAmountChange, label = { Text("Amount (ZMW)") }, modifier = Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExpenseCategory.entries.forEach { category ->
                            FilterChip(
                                selected = form.category == category,
                                onClick = { viewModel.onCategoryChange(category) },
                                label = { Text(category.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    if (form.category == ExpenseCategory.OTHER) {
                        OutlinedTextField(
                            value = form.customCategory,
                            onValueChange = viewModel::onCustomCategoryChange,
                            label = { Text("Custom category") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(selected = form.paymentMethod == method, onClick = { viewModel.onPaymentMethodChange(method) }, label = { Text(method.name.replace('_', ' ')) })
                        }
                    }
                    Button(onClick = { showExpenseDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Expense date: ${DateUtils.formatDate(form.spentAtMillis)}")
                    }
                    OutlinedTextField(value = form.notes, onValueChange = viewModel::onNotesChange, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
                    if (form.errorMessage != null) {
                        Text(form.errorMessage ?: "", color = MaterialTheme.colorScheme.error)
                    }
                    Button(onClick = viewModel::saveExpense, modifier = Modifier.fillMaxWidth()) {
                        Text("Save Expense")
                    }
                }
            }
        }

        item {
            Text("Expense history", style = MaterialTheme.typography.titleLarge)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All categories") })
                    ExpenseCategory.entries.forEach { category -> FilterChip(selected = categoryFilter == category, onClick = { categoryFilter = category }, label = { Text(category.name.replace('_', ' ')) }) }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = methodFilter == null, onClick = { methodFilter = null }, label = { Text("All methods") })
                    PaymentMethod.entries.forEach { method -> FilterChip(selected = methodFilter == method, onClick = { methodFilter = method }, label = { Text(method.name.replace('_', ' ')) }) }
                }
            }
        }

        if (visibleExpenses.isEmpty()) {
            item { Card { Text("No expense records yet", modifier = Modifier.padding(16.dp)) } }
        } else {
            items(visibleExpenses, key = { it.id }) { expense ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(expense.title, style = MaterialTheme.typography.titleMedium)
                        Text("${CurrencyUtils.format(expense.amount)} • ${expense.customCategory.ifBlank { expense.category.name }}")
                        Text(DateUtils.formatDate(expense.spentAt))
                        if (expense.notes.isNotBlank()) Text(expense.notes)
                        TextButton(onClick = { expenseToVoid = expense.id }) { Text("Void expense", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
}
