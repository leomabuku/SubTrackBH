package com.leo.subtrackbh.feature.subscriberportal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.NotificationType

@Composable
fun SubscriberPortalScreen(
    viewModel: SubscriberPortalViewModel,
    onExit: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val subscriber = state.subscriber

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("My Internet Account", style = MaterialTheme.typography.headlineMedium)
                TextButton(onClick = onExit) { Text("Exit") }
            }
        }
        if (subscriber == null) {
            item { Card { Text("Account not found.", modifier = Modifier.padding(16.dp)) } }
            return@LazyColumn
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(subscriber.fullName, style = MaterialTheme.typography.titleLarge)
                    Text("Phone: ${subscriber.phoneNumber}")
                    Text("Room: ${subscriber.roomLabel}")
                    Text("Plan: ${state.planName}")
                    Text("Operational status: ${subscriber.status.name}")
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Billing", style = MaterialTheme.typography.titleMedium)
                    val summary = state.summary
                    if (summary == null) {
                        Text("Billing is not available yet.")
                    } else {
                        Text("Payment status: ${summary.paymentState.name}")
                        Text("Period: ${DateUtils.billingPeriodLabel(summary.cycleStartMillis, summary.cycleEndMillis)}")
                        Text("Next due: ${DateUtils.formatDate(summary.nextDueDateMillis)}")
                        Text("Expected: ${CurrencyUtils.format(summary.amountExpected)}")
                        Text("Paid: ${CurrencyUtils.format(summary.amountPaid)}")
                        Text("Discount: ${CurrencyUtils.format(summary.amountDiscounted)}")
                        Text("Carried balance: ${CurrencyUtils.format(summary.carriedBalance)}")
                        Text("Owed: ${CurrencyUtils.format(summary.amountOwed)}")
                    }
                }
            }
        }
        item { Text("Recent payments", style = MaterialTheme.typography.titleLarge) }
        if (state.payments.isEmpty()) {
            item { Card { Text("No payments recorded yet.", modifier = Modifier.padding(16.dp)) } }
        } else {
            items(state.payments.take(10), key = { it.id }) { payment ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${CurrencyUtils.format(payment.amount)} paid")
                        Text("Discount: ${CurrencyUtils.format(payment.discountAmount)}")
                        Text("Balance after: ${CurrencyUtils.format(payment.balanceAfter)}")
                        Text(payment.periodLabel)
                    }
                }
            }
        }
        item { Text("Recent messages", style = MaterialTheme.typography.titleLarge) }
        if (state.reminders.isEmpty() && state.notifications.isEmpty()) {
            item { Card { Text("No messages yet.", modifier = Modifier.padding(16.dp)) } }
        } else {
            items(state.notifications.take(10), key = { "n-${it.id}" }) { notification ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(notification.title, style = MaterialTheme.typography.titleMedium)
                        Text(DateUtils.formatDate(notification.createdAt))
                        Text(notification.message)
                    }
                }
            }
            items(state.reminders.take(10), key = { it.id }) { reminder ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${reminder.channel.name} / ${reminder.status.name}")
                        Text(DateUtils.formatDate(reminder.sentAt ?: reminder.createdAt))
                        Text(reminder.messagePreview)
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Contact admin", style = MaterialTheme.typography.titleMedium)
                    Button(
                        onClick = { viewModel.sendFeedback(NotificationType.FEEDBACK, "I have no internet") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("I have no internet") }
                    Button(
                        onClick = { viewModel.sendFeedback(NotificationType.FEEDBACK, "I want to make payment") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("I want to make payment") }
                    Button(
                        onClick = { viewModel.sendFeedback(NotificationType.FEEDBACK, "Please contact me") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Contact admin") }
                }
            }
        }
    }
}
