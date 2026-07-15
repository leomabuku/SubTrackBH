package com.leo.subtrackbh.feature.accounting.closing

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyClosingScreen(
    viewModel: DailyClosingViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var actualBalanceStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Daily Closing") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null) }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            state.currentClosing?.let { closing ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Today's Summary (${DateUtils.formatDate(closing.closingDate)})", style = MaterialTheme.typography.titleMedium)
                        Divider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opening Cash:")
                            Text(CurrencyUtils.format(closing.openingCash))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cash Received:")
                            Text(CurrencyUtils.format(closing.cashReceived))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("MoMo Received:")
                            Text(CurrencyUtils.format(closing.mobileMoneyReceived))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Expenses Paid:")
                            Text(CurrencyUtils.format(closing.expensesPaid))
                        }
                        Divider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Expected Closing Balance:", style = MaterialTheme.typography.titleSmall)
                            Text(CurrencyUtils.format(closing.expectedClosingBalance), style = MaterialTheme.typography.titleSmall)
                        }
                        
                        OutlinedTextField(
                            value = actualBalanceStr,
                            onValueChange = { actualBalanceStr = it },
                            label = { Text("Actual Counted Balance") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes / Discrepancy Reason") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        
                        Button(
                            onClick = { viewModel.saveClosing(actualBalanceStr.toDoubleOrNull() ?: 0.0, notes) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = actualBalanceStr.isNotBlank()
                        ) {
                            Text("Complete Daily Closing")
                        }
                    }
                }
            }
            
            Spacer(Modifier.height(24.dp))
            Text("Closing History", style = MaterialTheme.typography.titleLarge)
            
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.history) { historyItem ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        ListItem(
                            headlineContent = { Text(DateUtils.formatDate(historyItem.closingDate)) },
                            supportingContent = { Text("Diff: ${CurrencyUtils.format(historyItem.difference)}") },
                            trailingContent = { Text(CurrencyUtils.format(historyItem.actualClosingBalance)) }
                        )
                    }
                }
            }
        }
    }
}
