package com.leo.subtrackbh.feature.reports

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel
) {
    val summary by viewModel.summary.collectAsState()
    val context = LocalContext.current
    val sectionPrefs = remember {
        context.getSharedPreferences("subtrack_ui_sections", android.content.Context.MODE_PRIVATE)
    }
    var expandedSection by remember {
        mutableStateOf(sectionPrefs.getString("reports_expanded_section", "Financials") ?: "Financials")
    }
    fun setExpandedSection(value: String) {
        expandedSection = value
        sectionPrefs.edit().putString("reports_expanded_section", value).apply()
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
                Text("Reports", style = MaterialTheme.typography.headlineMedium)
                Text("Tap a section to see the breakdown", style = MaterialTheme.typography.bodyLarge)
            }
        }

        item {
            ReportSection(
                title = "Financials",
                value = CurrencyUtils.format(summary.net),
                summary = "Revenue minus expenses",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                Text("Revenue: ${CurrencyUtils.format(summary.revenue)}")
                Text("Expenses: ${CurrencyUtils.format(summary.expenses)}")
                Text("Net: ${CurrencyUtils.format(summary.net)}")
                Text("Outstanding: ${CurrencyUtils.format(summary.outstanding)}")
            }
        }

        item {
            ReportSection(
                title = "Payments",
                value = "${summary.paidAccounts} paid",
                summary = "${summary.unpaidAccounts} unpaid, ${summary.partialAccounts} partial, ${summary.overdueAccounts} overdue",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                Text("Paid accounts: ${summary.paidAccounts}")
                Text("Unpaid accounts: ${summary.unpaidAccounts}")
                Text("Partially paid accounts: ${summary.partialAccounts}")
                Text("Overdue accounts: ${summary.overdueAccounts}")
                Text("Discounts granted: ${CurrencyUtils.format(summary.discountsGranted)}")
                Text("Paid windows: ${summary.paidWindows}")
                Text("Partially paid windows: ${summary.partialWindows}")
                Text("Unpaid windows: ${summary.unpaidWindows}")
            }
        }

        item {
            ReportSection(
                title = "Revenue by Method",
                value = CurrencyUtils.format(summary.revenue),
                summary = "Cash, mobile money, transfers, and other methods",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                ReportMap(summary.revenueByMethod)
            }
        }

        item {
            ReportSection(
                title = "Revenue by Plan",
                value = "${summary.revenueByPlan.size} plan(s)",
                summary = "Subscription-window revenue by selected plan",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                ReportMap(summary.revenueByPlan)
            }
        }

        item {
            ReportSection(
                title = "Expenses by Category",
                value = CurrencyUtils.format(summary.expenses),
                summary = "Operating cost categories",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                ReportMap(summary.expensesByCategory)
            }
        }

        item {
            ReportSection(
                title = "Operations",
                value = "${summary.expiringSoonAccounts} expiring",
                summary = "${summary.disconnectedAccounts} disconnected",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                Text("Expiring soon: ${summary.expiringSoonAccounts}")
                Text("Disconnected: ${summary.disconnectedAccounts}")
                Text("Outstanding balances: ${CurrencyUtils.format(summary.outstanding)}")
                Text("Active windows: ${summary.activeWindows}")
                Text("Queued windows: ${summary.queuedWindows}")
                Text("Overdue windows: ${summary.overdueWindows}")
            }
        }

        item {
            ReportSection(
                title = "Top Debtors",
                value = "${summary.topDebtors.size} accounts",
                summary = "Highest balances requiring follow-up",
                expandedSection = expandedSection,
                onSelect = ::setExpandedSection
            ) {
                if (summary.topDebtors.isEmpty()) {
                    Text("No outstanding balances.")
                } else {
                    summary.topDebtors.forEach { (name, amount) ->
                        Text("$name: ${CurrencyUtils.format(amount)}")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSection(
    title: String,
    value: String,
    summary: String,
    expandedSection: String,
    onSelect: (String) -> Unit,
    content: @Composable () -> Unit
) {
    val expanded = expandedSection == title
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(if (expanded) "" else title) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(value, style = MaterialTheme.typography.headlineSmall)
                    Text(summary, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun ReportMap(values: Map<String, Double>) {
    if (values.isEmpty()) {
        Text("No records yet.")
    } else {
        values.entries.sortedByDescending { it.value }.forEach { (label, amount) ->
            Text("$label: ${CurrencyUtils.format(amount)}")
        }
    }
}
