package com.leo.subtrackbh.feature.reminders.list

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.domain.reminder.ReminderMessageComposer
import com.leo.subtrackbh.util.PhoneIntentUtils
import com.leo.subtrackbh.util.WhatsAppIntentBuilder

private enum class ReminderView(val label: String) { ACTION_NEEDED("Action needed"), UPCOMING("Upcoming"), BLOCKED("Blocked"), HISTORY("History") }

@Composable
fun RemindersScreen(
    viewModel: RemindersViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val groupMessage = buildGroupMessage(uiState)
    val selectedSubscriberIds = remember { mutableStateListOf<Long>() }
    val allCandidates = (uiState.overdue + uiState.endingSoon + uiState.expired + uiState.disconnected)
        .distinctBy { it.subscriber.id }
    val selectedCandidates = allCandidates.filter { it.subscriber.id in selectedSubscriberIds }
    var selectedView by remember { mutableStateOf(ReminderView.ACTION_NEEDED) }
    var showComposer by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Reminders", style = MaterialTheme.typography.headlineMedium)
                Text("Prioritized account communication", style = MaterialTheme.typography.bodyLarge)
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReminderView.entries.forEach { view ->
                    val count = when (view) {
                        ReminderView.ACTION_NEEDED -> (uiState.overdue + uiState.expired).distinctBy { it.subscriber.id }.size
                        ReminderView.UPCOMING -> uiState.endingSoon.size
                        ReminderView.BLOCKED -> uiState.disconnected.size
                        ReminderView.HISTORY -> uiState.logs.size
                    }
                    FilterChip(selected = selectedView == view, onClick = { selectedView = view }, label = { Text("${view.label} $count") })
                }
            }
        }

        item {
            OutlinedButton(onClick = { showComposer = !showComposer }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showComposer) "Hide broadcast tools" else "Open broadcast tools (${selectedCandidates.size} selected)")
            }
        }

        if (showComposer) item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WhatsApp group message", style = MaterialTheme.typography.titleMedium)
                    Text(groupMessage)
                    if (uiState.groupLink.isBlank()) {
                        Text("Add a WhatsApp group link in Settings before opening the group.")
                    }
                    Button(
                        onClick = {
                            context.copyToClipboard("SubTrack BH group message", groupMessage)
                            viewModel.logGroupMessage(groupMessage)
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uiState.groupLink)))
                        },
                        enabled = uiState.groupLink.isNotBlank()
                    ) {
                        Text("Copy Message and Open Group")
                    }
                }
            }
        }

        if (showComposer) item {
            BroadcastSelectionCard(
                selectedCandidates = selectedCandidates,
                viewModel = viewModel,
                context = context,
                onSent = { selectedSubscriberIds.remove(it) }
            )
        }

        if (selectedView == ReminderView.ACTION_NEEDED) {
            reminderSection("Overdue balances", uiState.overdue, selectedSubscriberIds, viewModel, context)
            reminderSection("Expired coverage", uiState.expired, selectedSubscriberIds, viewModel, context)
        }
        if (selectedView == ReminderView.UPCOMING) reminderSection("Upcoming and expiring", uiState.endingSoon, selectedSubscriberIds, viewModel, context)
        if (selectedView == ReminderView.BLOCKED) reminderSection("Internet blocked", uiState.disconnected, selectedSubscriberIds, viewModel, context)

        if (selectedView == ReminderView.HISTORY && uiState.logs.isEmpty()) {
            item { Card { Text("No reminders logged yet", modifier = Modifier.padding(16.dp)) } }
        } else if (selectedView == ReminderView.HISTORY) {
            items(uiState.logs.take(30), key = { it.id }) { log ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${log.channel.name} / ${log.status.name}", style = MaterialTheme.typography.titleMedium)
                        Text(DateUtils.formatDate(log.sentAt ?: log.createdAt))
                        Text(log.messagePreview)
                    }
                }
            }
        }
    }
}

private fun LazyListScope.reminderSection(
    title: String,
    candidates: List<ReminderCandidate>,
    selectedSubscriberIds: MutableList<Long>,
    viewModel: RemindersViewModel,
    context: Context
) {
    item { Text(title, style = MaterialTheme.typography.titleLarge) }
    if (candidates.isEmpty()) {
        item { Card { Text("No accounts in this section.", modifier = Modifier.padding(16.dp)) } }
    } else {
        items(candidates, key = { "${title}-${it.subscriber.id}" }) { candidate ->
            ReminderCard(
                candidate = candidate,
                selected = candidate.subscriber.id in selectedSubscriberIds,
                onSelectedChange = { selected ->
                    if (selected) {
                        if (candidate.subscriber.id !in selectedSubscriberIds) selectedSubscriberIds.add(candidate.subscriber.id)
                    } else {
                        selectedSubscriberIds.remove(candidate.subscriber.id)
                    }
                },
                viewModel = viewModel,
                context = context
            )
        }
    }
}

@Composable
private fun BroadcastSelectionCard(
    selectedCandidates: List<ReminderCandidate>,
    viewModel: RemindersViewModel,
    context: Context,
    onSent: (Long) -> Unit
) {
    val nextCandidate = selectedCandidates.firstOrNull { it.subscriber.phoneNumber.isNotBlank() && it.template != null }
    val nextMessage = nextCandidate?.let(::candidateMessage).orEmpty()
    val batchMessage = selectedCandidates
        .mapNotNull { candidate ->
            val message = candidateMessage(candidate)
            message.takeIf { it.isNotBlank() }?.let { "${candidate.subscriber.fullName}\n$it" }
        }
        .joinToString(separator = "\n\n")

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Broadcast to selected subscribers", style = MaterialTheme.typography.titleMedium)
            Text("${selectedCandidates.size} selected")
            Text("WhatsApp opens one selected subscriber at a time so each message can be reviewed before sending.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (nextCandidate != null) {
                            viewModel.logReminder(
                                nextCandidate.subscriber.id,
                                nextCandidate.template?.key.orEmpty(),
                                ReminderChannel.BROADCAST,
                                nextMessage
                            )
                            onSent(nextCandidate.subscriber.id)
                            context.startActivity(WhatsAppIntentBuilder.build(nextCandidate.subscriber.phoneNumber, nextMessage))
                        }
                    },
                    enabled = nextCandidate != null && nextMessage.isNotBlank()
                ) { Text("Open Next WhatsApp") }
                TextButton(
                    onClick = {
                        selectedCandidates.forEach { candidate ->
                            val message = candidateMessage(candidate)
                            if (message.isNotBlank()) {
                                viewModel.logReminder(
                                    candidate.subscriber.id,
                                    candidate.template?.key.orEmpty(),
                                    ReminderChannel.BROADCAST,
                                    message
                                )
                            }
                        }
                        context.startActivity(
                            Intent.createChooser(
                                PhoneIntentUtils.shareTextIntent("SubTrack BH broadcast", batchMessage),
                                "Share broadcast"
                            )
                        )
                    },
                    enabled = batchMessage.isNotBlank()
                ) { Text("Share Batch") }
            }
        }
    }
}

@Composable
private fun ReminderCard(
    candidate: ReminderCandidate,
    selected: Boolean,
    onSelectedChange: (Boolean) -> Unit,
    viewModel: RemindersViewModel,
    context: Context
) {
    val template = candidate.template
    val message = candidateMessage(candidate)
    val hasPhoneNumber = candidate.subscriber.phoneNumber.isNotBlank()
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(candidate.subscriber.fullName, style = MaterialTheme.typography.titleMedium)
                Checkbox(checked = selected, onCheckedChange = onSelectedChange)
            }
            Text("${candidate.subscriber.roomLabel} / ${candidate.planName}")
            PaymentBadge(candidate.summary.paymentState)
            Text("Owed: ${CurrencyUtils.format(candidate.summary.amountOwed)}")
            Text("Expiry: ${expiryText(candidate.summary.nextDueDateMillis)}")
            Text(BillingCalculator.timelineText(candidate.summary))
            Text(message.ifBlank { "Create a reminder template first." })
            if (!hasPhoneNumber) {
                Text("Add a phone number before launching WhatsApp or SMS.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (template != null) {
                            viewModel.logReminder(candidate.subscriber.id, template.key, ReminderChannel.WHATSAPP, message)
                            context.startActivity(WhatsAppIntentBuilder.build(candidate.subscriber.phoneNumber, message))
                        }
                    },
                    enabled = message.isNotBlank() && hasPhoneNumber
                ) { Text("WhatsApp") }
                Button(
                    onClick = {
                        if (template != null) {
                            viewModel.logReminder(candidate.subscriber.id, template.key, ReminderChannel.SMS, message)
                            context.startActivity(PhoneIntentUtils.smsIntent(candidate.subscriber.phoneNumber, message))
                        }
                    },
                    enabled = message.isNotBlank() && hasPhoneNumber
                ) { Text("SMS") }
                TextButton(
                    onClick = {
                        if (template != null) {
                            viewModel.logReminder(candidate.subscriber.id, template.key, ReminderChannel.SHARE, message)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                PhoneIntentUtils.shareTextIntent("SubTrack BH reminder", message),
                                "Share reminder"
                            )
                        )
                    },
                    enabled = message.isNotBlank()
                ) { Text("Share") }
            }
        }
    }
}

@Composable
private fun PaymentBadge(state: PaymentState) {
    Card(colors = CardDefaults.cardColors(containerColor = paymentColor(state))) {
        Text(
            text = state.name,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private fun paymentColor(state: PaymentState): Color = when (state) {
    PaymentState.PAID -> Color(0xFF0E9F6E)
    PaymentState.PARTIAL -> Color(0xFFF59E0B)
    PaymentState.UNPAID -> Color(0xFF2563EB)
    PaymentState.OVERDUE -> Color(0xFFDC2626)
}

private fun expiryText(nextDueDateMillis: Long): String {
    val days = DateUtils.daysUntil(nextDueDateMillis)
    return when {
        days > 1 -> "${DateUtils.formatDate(nextDueDateMillis)} ($days days remaining)"
        days == 1L -> "${DateUtils.formatDate(nextDueDateMillis)} (1 day remaining)"
        days == 0L -> "${DateUtils.formatDate(nextDueDateMillis)} (today)"
        days == -1L -> "${DateUtils.formatDate(nextDueDateMillis)} (1 day overdue)"
        else -> "${DateUtils.formatDate(nextDueDateMillis)} (${kotlin.math.abs(days)} days overdue)"
    }
}

private fun buildGroupMessage(state: RemindersUiState): String =
    "SubTrack BH admin update: ${state.overdue.size} overdue, ${state.endingSoon.size} ending soon, ${state.expired.size} expired, ${state.disconnected.size} disconnected."

private fun candidateMessage(candidate: ReminderCandidate): String {
    val template = candidate.template ?: return ""
    return ReminderMessageComposer.compose(
        template = template.body,
        subscriberName = candidate.subscriber.fullName,
        roomLabel = candidate.subscriber.roomLabel,
        phoneNumber = candidate.subscriber.phoneNumber,
        planName = candidate.planName,
        summary = candidate.summary
    )
}

private fun Context.copyToClipboard(label: String, text: String) {
    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
