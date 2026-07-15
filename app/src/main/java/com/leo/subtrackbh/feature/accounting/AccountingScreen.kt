package com.leo.subtrackbh.feature.accounting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.AccountEntity
import com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity
import com.leo.subtrackbh.core.data.local.entity.AssetEntity
import com.leo.subtrackbh.core.data.local.entity.CreditNoteEntity
import com.leo.subtrackbh.core.data.local.entity.InvoiceEntity
import com.leo.subtrackbh.core.data.local.entity.PaymentIntentEntity
import com.leo.subtrackbh.core.data.local.entity.ReceiptEntity
import com.leo.subtrackbh.core.data.local.entity.SupportTicketEntity

@Composable
fun AccountingScreen(
    viewModel: AccountingViewModel
) {
    val state by viewModel.state.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeMessage()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SnackbarHost(snackbarHostState)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Accounting", style = MaterialTheme.typography.headlineMedium)
                    Text("Chart, journal, invoices, receipts, closings, reconciliation, assets, and tickets.")
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = viewModel::closeToday) {
                        Text("Close Today")
                    }
                    OutlinedButton(onClick = viewModel::closeCurrentMonth) {
                        Text("Close Month")
                    }
                    OutlinedButton(onClick = viewModel::reconcileToday) {
                        Text("Reconcile")
                    }
                }
            }

            item {
                SummaryGrid(state)
            }

            item { SectionTitle("Chart of Accounts") }
            items(state.accounts.take(12), key = { it.id }) { account ->
                CompactCard(
                    title = "${account.code} - ${account.name}",
                    body = "${account.category.name} / ${if (account.isActive) "Active" else "Inactive"}"
                )
            }

            item { SectionTitle("Journal") }
            items(state.transactions.take(12), key = { it.id }) { transaction ->
                CompactCard(
                    title = "${transaction.transactionNumber} / ${transaction.transactionType.name}",
                    body = "${CurrencyUtils.format(transaction.amount)} - ${transaction.description}"
                )
            }

            item { SectionTitle("Invoices") }
            items(state.invoices.take(8), key = { it.id }) { invoice ->
                CompactCard(
                    title = "${invoice.invoiceNumber} / ${invoice.status.name}",
                    body = "Balance ${CurrencyUtils.format(invoice.balance)} due ${DateUtils.formatReadableDateWithYear(invoice.dueAt)}"
                )
            }

            item { SectionTitle("Receipts") }
            items(state.receipts.take(8), key = { it.id }) { receipt ->
                CompactCard(
                    title = "${receipt.receiptNumber} / ${receipt.method.name}",
                    body = "${CurrencyUtils.format(receipt.amount)} received ${DateUtils.formatReadableDateWithYear(receipt.receivedAt)}"
                )
            }

            item { SectionTitle("Credit Notes") }
            items(state.creditNotes.take(8), key = { it.id }) { note ->
                CompactCard(
                    title = "${note.creditNoteNumber} / ${note.source.name}",
                    body = "${CurrencyUtils.format(note.amount)} - ${note.reason}"
                )
            }

            item { SectionTitle("Closings And Reconciliation") }
            item {
                CompactCard(
                    title = "Daily closings: ${state.dailyClosings.size}",
                    body = "Monthly closings: ${state.monthlyClosings.size} / Reconciliations: ${state.reconciliations.size}"
                )
            }

            item { SectionTitle("Assets") }
            items(state.assets.take(8), key = { it.id }) { asset ->
                CompactCard(
                    title = asset.assetName,
                    body = "${asset.category} / ${asset.status.name} / ${CurrencyUtils.format(asset.purchasePrice)}"
                )
            }

            item { SectionTitle("Support Tickets") }
            items(state.tickets.take(8), key = { it.id }) { ticket ->
                CompactCard(
                    title = "${ticket.category.name} / ${ticket.status.name}",
                    body = ticket.message
                )
            }

            item { SectionTitle("Payment Integration Readiness") }
            item {
                CompactCard(
                    title = "Payment intents: ${state.paymentIntents.size}",
                    body = "Provider calls are intentionally disabled until backend secret-key handling is implemented."
                )
            }
        }
    }
}

@Composable
private fun SummaryGrid(state: AccountingUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryCard("Invoices", state.invoices.size.toString(), Modifier.weight(1f))
            SummaryCard("Receipts", state.receipts.size.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SummaryCard("Journal", state.transactions.size.toString(), Modifier.weight(1f))
            SummaryCard("Open Tickets", state.tickets.count { it.status.name == "OPEN" }.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineSmall)
        }
    }
}

@Composable
private fun SectionTitle(value: String) {
    Text(value, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun CompactCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
