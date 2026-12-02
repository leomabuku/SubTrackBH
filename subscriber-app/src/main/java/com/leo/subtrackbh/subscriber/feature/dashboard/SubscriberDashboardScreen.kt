package com.leo.subtrackbh.subscriber.feature.dashboard

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.leo.subtrackbh.subscriber.R
import com.leo.subtrackbh.core.data.local.entity.PaymentProvider
import com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.domain.billing.SubscriptionAccessPolicy

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriberDashboardScreen(viewModel: SubscriberDashboardViewModel, onLogout: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var showTicketDialog by remember { mutableStateOf(false) }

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
                title = { Text("My account") },
                actions = { TextButton(onClick = onLogout) { Text("Log out") } }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { showTicketDialog = true }, icon = { Icon(Icons.Default.AddComment, null) }, text = { Text("Support") })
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
                            Text("${sub.roomLabel} • ${sub.status.name.lowercase().replace('_', ' ')}")
                            Text("Next expiry: ${DateUtils.formatReadableDateWithYear(sub.nextDueDateMillis)}", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                item { AccessStatusCard(state.access) }
            }
            item {
                Text("Pay subscription", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PaymentChannelCard(
                        label = "MTN MoMo",
                        imageRes = R.drawable.payment_mtn_momo,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startPayment(PaymentProvider.MTN_MOMO) }
                    )
                    PaymentChannelCard(
                        label = "Airtel Money",
                        imageRes = R.drawable.payment_airtel_money,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startPayment(PaymentProvider.AIRTEL_MONEY) }
                    )
                    PaymentChannelCard(
                        label = "Zamtel",
                        imageRes = R.drawable.payment_zamtel,
                        modifier = Modifier.weight(1f),
                        onClick = { viewModel.startPayment(PaymentProvider.ZAMTEL) }
                    )
                }
                state.message?.let { Text(it, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary) }
            }
            item { SectionTitle("Invoices", state.invoices.size) }
            if (state.invoices.isEmpty()) item { EmptyPanel("No invoices available") }
            else items(state.invoices.take(5), key = { it.id }) { invoice ->
                RecordRow(Icons.Default.ReceiptLong, invoice.invoiceNumber, CurrencyUtils.format(invoice.netAmount), invoice.status.name.replace('_', ' '))
            }
            item { SectionTitle("Statement and coverage", state.windows.size) }
            if (state.windows.isEmpty()) item { EmptyPanel("No reconciled billing periods available") }
            else items(state.windows, key = { it.id }) { window ->
                RecordRow(
                    Icons.Default.ReceiptLong,
                    DateUtils.billingPeriodLabel(window.startDateMillis, window.endDateMillis),
                    "Balance ${CurrencyUtils.format(window.balance)}",
                    "${window.planName} • charge ${CurrencyUtils.format(window.baseAmount)} • paid ${CurrencyUtils.format(window.amountPaid)}"
                )
            }
            item { SectionTitle("Payments", state.payments.size) }
            if (state.payments.isEmpty()) item { EmptyPanel("No payments recorded yet") }
            else items(state.payments.take(5), key = { it.id }) { payment ->
                RecordRow(Icons.Default.ReceiptLong, DateUtils.formatReadableDateWithYear(payment.paidAt), CurrencyUtils.format(payment.amount), payment.method.name.replace('_', ' '))
            }
            item { SectionTitle("Receipts", state.receipts.size) }
            if (state.receipts.isEmpty()) item { EmptyPanel("No receipts available") }
            else items(state.receipts.take(5), key = { it.id }) { receipt ->
                RecordRow(Icons.Default.ReceiptLong, receipt.receiptNumber, CurrencyUtils.format(receipt.amount), "${DateUtils.formatReadableDateWithYear(receipt.receivedAt)} • ${receipt.reference.ifBlank { receipt.method.name.replace('_', ' ') }}")
            }
            item { SectionTitle("Support history", state.tickets.size) }
            if (state.tickets.isEmpty()) item { EmptyPanel("No support requests") }
            else items(state.tickets.take(5), key = { it.id }) { ticket ->
                Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .2f)), elevation = CardDefaults.cardElevation(0.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(ticket.category.name.replace('_', ' '), fontWeight = FontWeight.SemiBold)
                        Text(ticket.message, style = MaterialTheme.typography.bodyMedium)
                        Text(ticket.status.name.replace('_', ' '), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentChannelCard(
    label: String,
    imageRes: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .2f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Image(
                painter = painterResource(imageRes),
                contentDescription = label,
                modifier = Modifier.fillMaxWidth().height(42.dp),
                contentScale = ContentScale.Fit
            )
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * Internet access status, straight from [SubscriptionAccessPolicy] — the same
 * rules the web app applies and the MikroTik hotspot sync enforces.
 *
 * Green  = window running, full access.
 * Amber  = window ended, 7-day grace, still online but pay now.
 * Red    = grace over, connection cut until the subscriber resubscribes.
 */
@Composable
private fun AccessStatusCard(access: SubscriptionAccessPolicy.AccessInfo) {
    val container = when (access.state) {
        SubscriptionAccessPolicy.Access.ACTIVE -> MaterialTheme.colorScheme.secondaryContainer
        SubscriptionAccessPolicy.Access.GRACE -> MaterialTheme.colorScheme.tertiaryContainer
        SubscriptionAccessPolicy.Access.SUSPENDED -> MaterialTheme.colorScheme.errorContainer
        SubscriptionAccessPolicy.Access.NONE -> MaterialTheme.colorScheme.surfaceVariant
    }
    val onContainer = when (access.state) {
        SubscriptionAccessPolicy.Access.ACTIVE -> MaterialTheme.colorScheme.onSecondaryContainer
        SubscriptionAccessPolicy.Access.GRACE -> MaterialTheme.colorScheme.onTertiaryContainer
        SubscriptionAccessPolicy.Access.SUSPENDED -> MaterialTheme.colorScheme.onErrorContainer
        SubscriptionAccessPolicy.Access.NONE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val internet = when (access.state) {
        SubscriptionAccessPolicy.Access.ACTIVE -> "Internet: connected"
        SubscriptionAccessPolicy.Access.GRACE -> "Internet: connected (grace period)"
        SubscriptionAccessPolicy.Access.SUSPENDED -> "Internet: disconnected"
        SubscriptionAccessPolicy.Access.NONE -> "Internet: not subscribed"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(access.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = onContainer)
            Text(internet, style = MaterialTheme.typography.labelLarge, color = onContainer)
            if (access.state == SubscriptionAccessPolicy.Access.GRACE) {
                Text(
                    "$accessLabelDaysLeft",
                    style = MaterialTheme.typography.bodySmall,
                    color = onContainer
                )
            }
            Text(access.hint, style = MaterialTheme.typography.bodySmall, color = onContainer)
        }
    }
}

private val SubscriptionAccessPolicy.AccessInfo.accessLabelDaysLeft: String
    get() = "Pay within $graceDaysLeft day${if (graceDaysLeft == 1) "" else "s"} to keep the connection"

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
