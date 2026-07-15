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
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen(
    viewModel: ExpensesViewModel
) {
    val expenses by viewModel.expenses.collectAsState()
    val form by viewModel.form.collectAsState()
    var showExpenseDatePicker by remember { mutableStateOf(false) }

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
            }
        }

        item {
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

        if (expenses.isEmpty()) {
            item { Card { Text("No expense records yet", modifier = Modifier.padding(16.dp)) } }
        } else {
            items(expenses, key = { it.id }) { expense ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(expense.title, style = MaterialTheme.typography.titleMedium)
                        Text("${CurrencyUtils.format(expense.amount)} • ${expense.customCategory.ifBlank { expense.category.name }}")
                        Text(DateUtils.formatDate(expense.spentAt))
                        if (expense.notes.isNotBlank()) Text(expense.notes)
                    }
                }
            }
        }
    }
}
