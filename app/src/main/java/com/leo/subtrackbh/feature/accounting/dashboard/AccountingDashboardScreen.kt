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
        topBar = { TopAppBar(title = { Text("Accounting & Business") }) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("Financial Controls", style = MaterialTheme.typography.titleLarge)
            }
            
            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onViewJournal) {
                    ListItem(
                        headlineContent = { Text("General Journal") },
                        supportingContent = { Text("View all immutable financial transactions") },
                        leadingContent = { Icon(Icons.Default.List, null) }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onViewAccounts) {
                    ListItem(
                        headlineContent = { Text("Chart of Accounts") },
                        supportingContent = { Text("Manage system and user accounts") },
                        leadingContent = { Icon(Icons.Default.Add, null) }
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth(), onClick = onReconciliation) {
                    ListItem(
                        headlineContent = { Text("Record Reconciliation") },
                        supportingContent = { Text("Review each subscriber, preview every surface, then finalize") },
                        leadingContent = { Icon(Icons.Default.List, null) }
                    )
                }
            }

            item {
                Text("Closings", style = MaterialTheme.typography.titleLarge)
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Card(modifier = Modifier.weight(1f), onClick = onDailyClosing) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Daily Closing", style = MaterialTheme.typography.titleMedium)
                            Text("Reconcile cash/MoMo for the day")
                        }
                    }
                    Card(modifier = Modifier.weight(1f), onClick = onMonthlyClosing) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Monthly Closing", style = MaterialTheme.typography.titleMedium)
                            Text("Generate monthly profit/loss summary")
                        }
                    }
                }
            }
            
            item {
                Text("Asset Tracking", style = MaterialTheme.typography.titleLarge)
            }
            
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    ListItem(
                        headlineContent = { Text("Equipment & Assets") },
                        supportingContent = { Text("Track Starlink dishes, routers, and mesh") }
                    )
                }
            }
        }
    }
}
