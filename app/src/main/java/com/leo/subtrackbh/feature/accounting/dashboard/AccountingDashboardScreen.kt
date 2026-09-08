package com.leo.subtrackbh.feature.accounting.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountingDashboardScreen(
    onViewJournal: () -> Unit,
    onViewAccounts: () -> Unit,
    onReconciliation: () -> Unit,
    onDailyClosing: () -> Unit,
    onMonthlyClosing: () -> Unit
) {
    Scaffold(
        topBar = { TopAppBar(title = { Text("Accounting") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Books and financial controls", style = MaterialTheme.typography.titleLarge)
            }
            
            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onViewJournal) {
                    ListItem(
                        headlineContent = { Text("General Journal") },
                        supportingContent = { Text("Review debit-and-credit entries in posting-date order") },
                        leadingContent = { Icon(Icons.Default.List, null) }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onViewAccounts) {
                    ListItem(
                        headlineContent = { Text("Chart of Accounts") },
                        supportingContent = { Text("Maintain the account codes used for assets, liabilities, equity, income and expenses") },
                        leadingContent = { Icon(Icons.Default.Add, null) }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onReconciliation) {
                    ListItem(
                        headlineContent = { Text("Subscriber Ledger Reconciliation") },
                        supportingContent = { Text("Amend source documents, preview control totals and post an audited adjustment batch") },
                        leadingContent = { Icon(Icons.Default.List, null) }
                    )
                }
            }

            item {
                Text("Period close", style = MaterialTheme.typography.titleLarge)
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(modifier = Modifier.weight(1f), onClick = onDailyClosing) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Daily cash-up", style = MaterialTheme.typography.titleMedium)
                            Text("Reconcile recorded cash, bank and mobile-money receipts to actual funds")
                        }
                    }
                    Card(modifier = Modifier.weight(1f), onClick = onMonthlyClosing) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Month-end close", style = MaterialTheme.typography.titleMedium)
                            Text("Lock the accounting period and prepare the profit and loss statement")
                        }
                    }
                }
            }
            
            item {
                Text("Non-current assets", style = MaterialTheme.typography.titleLarge)
            }
            
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text("Fixed Asset Register") },
                        supportingContent = { Text("Record cost, custodian, location and status of dishes, routers and network equipment") }
                    )
                }
            }
        }
    }
}
