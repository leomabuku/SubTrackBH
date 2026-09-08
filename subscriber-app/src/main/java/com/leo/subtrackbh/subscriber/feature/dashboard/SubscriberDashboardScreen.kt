package com.leo.subtrackbh.subscriber.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.PaymentProvider
import com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.ui.components.AccountStatusBadges

private enum class SubscriberDestination(val label: String) { HOME("Home"), BILLING("Billing"), MESSAGES("Messages"), RECEIPTS("Receipts"), ACCOUNT("Account") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriberDashboardScreen(viewModel: SubscriberDashboardViewModel, onLogout: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var showTicketDialog by remember { mutableStateOf(false) }
    var destination by remember { mutableStateOf(SubscriberDestination.HOME) }

    if (showTicketDialog) {
        AlertDialog(
            onDismissRequest = { showTicketDialog = false },
            icon = { Icon(Icons.Default.SupportAgent, null) },
            title = { Text("Create support request") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Choose the closest category and describe what is happening.")
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(SupportTicketCategory.INTERNET_DOWN, SupportTicketCategory.SLOW_SPEED, SupportTicketCategory.PAYMENT_ISSUE).forEach { category ->
                            FilterChip(
                                selected = state.ticketCategory == category,
                                onClick = { viewModel.onTicketCategoryChange(category) },
                                label = { Text(category.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = state.ticketMessage,
                        onValueChange = viewModel::onTicketMessageChange,
                        label = { Text("Message") },
                        modifier = Modifier.fillMaxWidth(), minLines = 3
                    )
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.submitTicket(); if (state.ticketMessage.isNotBlank()) showTicketDialog = false }) { Text("Send request") }
            },
            dismissButton = { TextButton(onClick = { showTicketDialog = false }) { Text("Cancel") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(destination.label) },
                actions = { TextButton(onClick = onLogout) { Text("Log out") } }
            )
        },
        floatingActionButton = {
            if (destination == SubscriberDestination.MESSAGES) {
                ExtendedFloatingActionButton(onClick = { showTicketDialog = true }, icon = { Icon(Icons.Default.AddComment, null) }, text = { Text("Support") })
            }
        },
        bottomBar = {
            NavigationBar {
                SubscriberDestination.entries.forEach { item ->
                    val icon = when (item) {
                        SubscriberDestination.HOME -> Icons.Default.Home
                        SubscriberDestination.BILLING -> Icons.Default.Payments
                        SubscriberDestination.MESSAGES -> Icons.Default.SupportAgent
                        SubscriberDestination.RECEIPTS -> Icons.Default.ReceiptLong
                        SubscriberDestination.ACCOUNT -> Icons.Default.Person
                    }
                    NavigationBarItem(
                        selected = destination == item,
                        onClick = { destination = item },
                        icon = { Icon(icon, contentDescription = item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            state.subscriber?.let { sub ->
                item {
                    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(sub.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            state.accountState?.let { account ->
                                AccountStatusBadges(account)
                                Text("Service paid through: ${DateUtils.formatReadableDateWithYear(account.paidThroughMillis)}", style = MaterialTheme.typography.bodyLarge)
                                if (account.accessStatus in setOf(ServiceAccessStatus.BLOCKED, ServiceAccessStatus.BLOCK_PENDING)) {
                                    Text("Internet access is blocked. Billing records, receipts, and support remain available.", color = MaterialTheme.colorScheme.error)
                                }
                                if (account.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED) {
                                    Text("This service account is terminated. New payments are disabled; historical records remain available.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text(sub.roomLabel)
                        }
                    }
                }
            }
            if (destination == SubscriberDestination.HOME) item {
                Text("Settle account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            if (destination == SubscriberDestination.HOME) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaymentChannelCard(
                        label = "MTN MoMo",
                        modifier = Modifier.weight(1f),
                        enabled = !state.isPaymentProcessing,
                        onClick = { viewModel.startPayment(PaymentProvider.MTN_MOMO) }
                    )
                    PaymentChannelCard(
                        label = "Airtel Money",
                        modifier = Modifier.weight(1f),
                        enabled = !state.isPaymentProcessing,
                        onClick = { viewModel.startPayment(PaymentProvider.AIRTEL_MONEY) }
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaymentChannelCard(
                        label = "Zamtel Money",
                        modifier = Modifier.weight(1f),
                        enabled = !state.isPaymentProcessing,
                        onClick = { viewModel.startPayment(PaymentProvider.ZAMTEL) }
                    )
                    PaymentChannelCard(
                        label = "Bank card",
                        modifier = Modifier.weight(1f),
                        enabled = !state.isPaymentProcessing,
                        onClick = { viewModel.startPayment(PaymentProvider.BANK_CARD) }
                    )
                }
                if (state.isPaymentProcessing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 10.dp))
                    Text(
                        "Payment status: ${state.activePaymentStatus ?: "STARTING"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.message?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary) }
            }
            if (destination == SubscriberDestination.BILLING) item { SectionTitle("Sales invoices", state.invoices.size) }
            if (destination == SubscriberDestination.BILLING && state.invoices.isEmpty()) item { EmptyPanel("No sales invoices available") }
            else if (destination == SubscriberDestination.BILLING) items(state.invoices, key = { it.id }) { invoice ->
                RecordRow(Icons.Default.ReceiptLong, invoice.invoiceNumber, CurrencyUtils.format(invoice.netAmount), invoice.status.name.replace('_', ' '))
            }
            if (destination == SubscriberDestination.BILLING) item { SectionTitle("Account statement", state.windows.size) }
            if (destination == SubscriberDestination.BILLING && state.windows.isEmpty()) item { EmptyPanel("No subscription charges are available") }
            else if (destination == SubscriberDestination.BILLING) items(state.windows, key = { it.id }) { window ->
                RecordRow(
                    Icons.Default.ReceiptLong,
                    DateUtils.billingPeriodLabel(window.startDateMillis, window.endDateMillis),
                    "Amount due ${CurrencyUtils.format(window.balance)}",
                    "${window.planName} • gross charge ${CurrencyUtils.format(window.baseAmount)} • cash applied ${CurrencyUtils.format(window.amountPaid)}"
                )
            }
            if (destination == SubscriberDestination.RECEIPTS) item { SectionTitle("Payment history", state.payments.size) }
            if (destination == SubscriberDestination.RECEIPTS && state.payments.isEmpty()) item { EmptyPanel("No confirmed payments recorded") }
            else if (destination == SubscriberDestination.RECEIPTS) items(state.payments, key = { it.id }) { payment ->
                RecordRow(Icons.Default.ReceiptLong, DateUtils.formatReadableDateWithYear(payment.paidAt), CurrencyUtils.format(payment.amount), payment.method.name.replace('_', ' '))
            }
            if (destination == SubscriberDestination.RECEIPTS) item { SectionTitle("Official receipts", state.receipts.size) }
            if (destination == SubscriberDestination.RECEIPTS && state.receipts.isEmpty()) item { EmptyPanel("No official receipts available") }
            else if (destination == SubscriberDestination.RECEIPTS) items(state.receipts, key = { it.id }) { receipt ->
                RecordRow(Icons.Default.ReceiptLong, receipt.receiptNumber, CurrencyUtils.format(receipt.amount), "${DateUtils.formatReadableDateWithYear(receipt.receivedAt)} • ${receipt.reference.ifBlank { receipt.method.name.replace('_', ' ') }}")
            }
            if (destination == SubscriberDestination.MESSAGES) item { SectionTitle("Messages and support", state.tickets.size) }
            if (destination == SubscriberDestination.MESSAGES && state.tickets.isEmpty()) item { EmptyPanel("No support conversations") }
            else if (destination == SubscriberDestination.MESSAGES) items(state.tickets, key = { it.id }) { ticket ->
                Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .2f)), elevation = CardDefaults.cardElevation(0.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(ticket.category.name.replace('_', ' '), fontWeight = FontWeight.SemiBold)
                        Text(ticket.message, style = MaterialTheme.typography.bodyMedium)
                        Text(ticket.status.name.replace('_', ' '), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (destination == SubscriberDestination.ACCOUNT) item {
                state.subscriber?.let { subscriber ->
                    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .2f))) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Account profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(subscriber.fullName)
                            Text(subscriber.subscriberEmail.ifBlank { "No verified email on file" })
                            Text("Room: ${subscriber.roomLabel}")
                            Text("Account and network devices are managed separately. Revoking a sign-in device does not disconnect internet equipment.", style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(onClick = onLogout) { Text("Sign out of this device") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentChannelCard(
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .2f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.Payments, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable private fun SectionTitle(title: String, count: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(count.toString(), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable private fun EmptyPanel(message: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)) {
        Text(message, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun RecordRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, supporting: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .18f))) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(supporting, style = MaterialTheme.typography.bodySmall) }
            Text(value, fontWeight = FontWeight.Bold)
        }
    }
}
