package com.leo.subtrackbh.feature.platform

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Router
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlatformOperationsScreen(viewModel: PlatformOperationsViewModel) {
    val state by viewModel.state.collectAsState()
    Scaffold(topBar = { TopAppBar(title = { Text("Cloud operations") }) }) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!state.configured) item { Banner("Platform API URL is not configured. Local accounting remains available; cloud commands are disabled.") }
            item {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.Default.Cloud, null); Text("Capability diagnostics", style = MaterialTheme.typography.titleMedium) }
                    Capability("Environment", state.environment)
                    Capability("Payments", state.paymentMode)
                    Capability("Router", state.routerMode)
                    Capability("Apple authentication", state.appleAuth)
                    Text("MOCK and CONFIG REQUIRED are never production capability claims.", style = MaterialTheme.typography.bodySmall)
                } }
            }
            item {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.Default.Router, null); Text("Router and access policy", style = MaterialTheme.typography.titleMedium) }
                    AssistChip(onClick = viewModel::toggleRouter, label = { Text(if (state.routerOnline) "Simulator online" else "Simulator offline") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::failNextRouterCommand, enabled = !state.busy) { Text("Fail next") }
                        Button(onClick = viewModel::evaluateAccessPolicy, enabled = !state.busy) { Text("Evaluate grace policy") }
                    }
                } }
            }
            item {
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Start operating period", style = MaterialTheme.typography.titleMedium)
                    Text("OWNER-only. Upload a verified full backup first; prior history is preserved.")
                    OutlinedTextField(state.periodName, viewModel::setPeriodName, Modifier.fillMaxWidth(), label = { Text("Period name") })
                    OutlinedTextField(state.backupId, viewModel::setBackupId, Modifier.fillMaxWidth(), label = { Text("Completed backup ID") })
                    OutlinedTextField(state.reason, viewModel::setReason, Modifier.fillMaxWidth(), label = { Text("Audit reason") }, minLines = 2)
                    Button(onClick = viewModel::startPeriod, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Start period") }
                } }
            }
            item { Text("Period history", style = MaterialTheme.typography.titleLarge) }
            items(state.periods) { period ->
                ListItem(
                    headlineContent = { Text(period["name"]?.jsonPrimitive?.content ?: "Operating period") },
                    supportingContent = { Text("Backup ${period["backupId"]?.jsonPrimitive?.content ?: "—"}") },
                    trailingContent = { Text(period["status"]?.jsonPrimitive?.content ?: "—") }
                )
            }
            state.message?.let { item { Banner(it) } }
            if (state.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        }
    }
}

@Composable private fun Capability(label: String, value: String) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label); Text(value, color = MaterialTheme.colorScheme.primary) }
@Composable private fun Banner(text: String) = Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) { Text(text, Modifier.padding(14.dp)) }
