package com.leo.subtrackbh.feature.subscribers.detail

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import com.leo.subtrackbh.feature.subscriptions.SubscriptionLedgerScreen
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.ui.components.PersistentCollapsibleSection
import com.leo.subtrackbh.core.data.local.entity.DeviceType
import com.leo.subtrackbh.core.data.local.entity.ReminderChannel
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState
import com.leo.subtrackbh.core.ui.components.AccountStatusBadges
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import com.leo.subtrackbh.domain.reminder.ReminderMessageComposer
import com.leo.subtrackbh.util.AccountDocumentGenerator
import com.leo.subtrackbh.util.PhoneIntentUtils
import com.leo.subtrackbh.util.WhatsAppIntentBuilder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriberDetailScreen(
    viewModel: SubscriberDetailViewModel,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onRecordPayment: (Long) -> Unit,
    onAddSubscription: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val subscriber = uiState.subscriber
    val context = LocalContext.current

    LaunchedEffect(uiState.message) {
        uiState.message?.let { viewModel.consumeMessage() }
    }

    var selectedTabIndex by remember { mutableStateOf(0) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column {
                TopAppBar(
                    title = { Text("Subscriber Detail") },
                    navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                    actions = {
                        if (subscriber != null) {
                            TextButton(onClick = { onEdit(subscriber.id) }) { Text("Edit") }
                        }
                    }
                )
                TabRow(selectedTabIndex = selectedTabIndex) {
                    Tab(selected = selectedTabIndex == 0, onClick = { selectedTabIndex = 0 }, text = { Text("Overview") })
                    Tab(selected = selectedTabIndex == 1, onClick = { selectedTabIndex = 1 }, text = { Text("Billing") })
                    Tab(selected = selectedTabIndex == 2, onClick = { selectedTabIndex = 2 }, text = { Text("Activity") })
                }
            }
        }
    ) { innerPadding ->
        if (selectedTabIndex == 1) {
            Box(modifier = Modifier.padding(innerPadding)) {
                SubscriptionLedgerScreen(
                    windows = uiState.subscriptionWindows,
                    allocations = uiState.paymentAllocations
                )
            }
            return@Scaffold
        }

        if (subscriber == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("Subscriber not found.", modifier = Modifier.padding(16.dp))
                }
            }
            return@Scaffold
        }

        if (selectedTabIndex == 2) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 12.dp,
                    bottom = 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { ContactSection(uiState.contacts, viewModel::addContact) }
                item { DeviceInputSection(viewModel::addDevice) }
                if (uiState.devices.isEmpty()) item { DetailCard("Devices", listOf("No device records yet")) }
                else items(uiState.devices, key = { it.id }) { device ->
                    DetailCard(device.deviceName, listOf(device.macAddress, "${device.deviceType.name} · ${device.status.name}", device.notes.ifBlank { "No notes" }))
                }
                item {
                    DetailCard(
                        "Reminder history",
                        uiState.reminders.take(12).map { "${it.channel.name} · ${it.status.name} · ${DateUtils.formatDate(it.sentAt ?: it.createdAt)}" }
                            .ifEmpty { listOf("No reminders logged yet") }
                    )
                }
            }
            return@Scaffold
        }

        val summary = uiState.billingSummary
        var selectedTemplateKey by remember(uiState.templates) {
            mutableStateOf(uiState.templates.firstOrNull { it.key == "PAYMENT_REMINDER" }?.key ?: uiState.templates.firstOrNull()?.key.orEmpty())
        }
        val template = uiState.templates.firstOrNull { it.key == selectedTemplateKey }
            ?: uiState.templates.firstOrNull()
        val receiptPdfTemplate = uiState.templates.firstOrNull { it.key == "RECEIPT_PDF_DETAILS" }?.body
        val invoicePdfTemplate = uiState.templates.firstOrNull { it.key == "INVOICE_PDF_DETAILS" }?.body
        val reminderMessage = if (summary != null && template != null) {
            ReminderMessageComposer.compose(
                template = template.body,
                subscriberName = subscriber.fullName,
                roomLabel = subscriber.roomLabel,
                phoneNumber = subscriber.phoneNumber,
                planName = uiState.planName,
                summary = summary
            )
        } else {
            ""
        }
        val daysUntilDue = summary?.nextDueDateMillis?.let { DateUtils.daysUntil(it) }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PersistentCollapsibleSection(
                    key = "subscriber_detail_basic_${subscriber.id}",
                    title = subscriber.fullName,
                    initiallyExpanded = true,
                    summary = "${subscriber.roomLabel} / ${uiState.accountState?.billingStatus?.name ?: "NO SUBSCRIPTION"}"
                ) {
                    uiState.accountState?.let { state ->
                        AccountStatusBadges(state)
                    }
                    listOf(
                        "Phone: ${subscriber.phoneNumber}",
                        "Room/location: ${subscriber.roomLabel}",
                        "Plan: ${uiState.planName} (${CurrencyUtils.format(uiState.planPrice)})",
                        "Billing duration: ${subscriber.billingDurationDays} days",
                        "Subscription start: ${DateUtils.formatReadableDate(subscriber.subscriptionStartDateMillis)}",
                        "Original expiry: ${DateUtils.formatReadableDate(subscriber.originalExpiryDateMillis)}",
                        "Adjusted expiry: ${DateUtils.formatReadableDate(summary?.nextDueDateMillis ?: subscriber.nextDueDateMillis)}",
                        "Expiry: ${expiryText(daysUntilDue)}",
                        summary?.let { "Payment timing: ${BillingCalculator.timelineText(it)}" }.orEmpty(),
                        "Imported downtime for review: ${subscriber.downtimeDaysApplied} day(s) / extra credit: ${subscriber.extraCreditDays} days",
                        "Imported status: ${subscriber.importedStatusLabel.ifBlank { "None" }}",
                        "Notes: ${subscriber.notes.ifBlank { "None" }}"
                    ).filter { it.isNotBlank() }.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            item {
                ContactSection(
                    contacts = uiState.contacts,
                    onAddContact = viewModel::addContact
                )
            }

            item {
                PersistentCollapsibleSection(
                    key = "subscriber_detail_current_subscription_${subscriber.id}",
                    title = "Current Subscription",
                    initiallyExpanded = true,
                    summary = summary?.let { "${it.paymentState.name} / ${CurrencyUtils.format(it.amountOwed)} owed" }
                ) {
                    if (summary == null) {
                        Text("Select a plan to calculate billing.")
                    } else {
                        Text("Expected: ${CurrencyUtils.format(summary.amountExpected)}")
                        Text("Paid this cycle: ${CurrencyUtils.format(summary.amountPaid)}")
                        Text("Owed now: ${CurrencyUtils.format(summary.amountOwed)}")
                        Text("Subscription units: ${summary.subscriptionUnits}")
                        PaymentBadge(summary.paymentState)
                        Text("Period: ${DateUtils.billingPeriodLabel(summary.cycleStartMillis, summary.cycleEndMillis)}")
                    }
                    Button(onClick = { onRecordPayment(subscriber.id) }, enabled = !subscriber.isBillingLocked) {
                        Text("Record Payment")
                    }
                    OutlinedButton(onClick = { onAddSubscription(subscriber.id) }, enabled = !subscriber.isBillingLocked) {
                        Text("Add Subscription")
                    }
                    if (subscriber.isBillingLocked) {
                        Text("Archived account: history is retained, while billing and account changes are disabled.")
                    }
                    if (summary != null) {
                        Button(
                            onClick = {
                                val uri = AccountDocumentGenerator.createInvoice(
                                    context = context,
                                    subscriber = subscriber,
                                    planName = uiState.planName,
                                    summary = summary,
                                    payments = uiState.payments,
                                    windows = uiState.subscriptionWindows,
                                    invoice = uiState.invoices.maxByOrNull { it.issuedAt },
                                    templateBody = invoicePdfTemplate
                                )
                                context.startActivity(
                                    Intent.createChooser(
                                        AccountDocumentGenerator.shareIntent(uri, "SubTrack BH invoice"),
                                        "Share invoice"
                                    )
                                )
                            }
                        ) {
                            Text("Share Statement PDF")
                        }
                        val latestPayment = uiState.payments.firstOrNull()
                        val latestReceipt = latestPayment?.let { payment -> uiState.receipts.firstOrNull { it.paymentId == payment.id } }
                        Button(
                            onClick = {
                                if (latestPayment != null) {
                                    val uri = AccountDocumentGenerator.createReceipt(
                                        context = context,
                                        subscriber = subscriber,
                                        planName = uiState.planName,
                                        summary = summary,
                                        payment = latestPayment,
                                        receipt = latestReceipt,
                                        templateBody = receiptPdfTemplate
                                    )
                                    context.startActivity(
                                        Intent.createChooser(
                                            AccountDocumentGenerator.shareIntent(uri, "SubTrack BH receipt"),
                                            "Share receipt"
                                        )
                                    )
                                }
                            },
                            enabled = latestPayment != null
                        ) {
                            Text("Share Latest Receipt PDF")
                        }
                    }
                }
            }

            item {
                ExtraDaysSection(onAward = viewModel::awardExtraDays)
            }

            item {
                PersistentCollapsibleSection(
                    key = "subscriber_detail_windows_${subscriber.id}",
                    title = "Subscription Windows",
                    summary = "${uiState.subscriptionWindows.size} stored cycle(s)",
                    initiallyExpanded = false
                ) {
                    if (uiState.subscriptionWindows.isEmpty()) {
                        Text("No stored subscription windows yet.")
                    } else {
                        uiState.subscriptionWindows.forEach { window ->
                            Text("${SubscriptionLedger.humanCycle(window)} / ${window.planName}")
                            Text("${window.dateStatus.name} + ${window.paymentStatus.name} / paid ${CurrencyUtils.format(window.amountPaid)} / balance ${CurrencyUtils.format(window.balance)}")
                        }
                    }
                }
            }

            item {
                AccountControlSection(
                    accountState = uiState.accountState,
                    onBlock = viewModel::blockAccess,
                    onUnblock = viewModel::unblockAccess,
                    onTerminate = viewModel::terminateSubscriber,
                    onReactivate = viewModel::reactivateSubscriber
                )
            }

            item {
                ReminderSection(
                    message = reminderMessage,
                    templates = uiState.templates,
                    selectedTemplateKey = template?.key.orEmpty(),
                    onTemplateSelected = { selectedTemplateKey = it },
                    hasPhoneNumber = subscriber.phoneNumber.isNotBlank(),
                    onWhatsApp = { draft ->
                        if (template != null && draft.isNotBlank()) {
                            viewModel.logReminder(ReminderChannel.WHATSAPP, template.key, draft)
                            context.startActivity(WhatsAppIntentBuilder.build(subscriber.phoneNumber, draft))
                        }
                    },
                    onSms = { draft ->
                        if (template != null && draft.isNotBlank()) {
                            viewModel.logReminder(ReminderChannel.SMS, template.key, draft)
                            context.startActivity(PhoneIntentUtils.smsIntent(subscriber.phoneNumber, draft))
                        }
                    },
                    onShare = { draft ->
                        if (draft.isNotBlank()) {
                            val intent = Intent.createChooser(
                                PhoneIntentUtils.shareTextIntent("SubTrack BH reminder", draft),
                                "Share reminder"
                            )
                            context.startActivity(intent)
                        }
                    }
                )
            }

            item {
                DeviceInputSection(onAddDevice = viewModel::addDevice)
            }

            if (uiState.devices.isEmpty()) {
                item { DetailCard("Devices", listOf("No device records yet")) }
            } else {
                items(uiState.devices, key = { it.id }) { device ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(device.deviceName, style = MaterialTheme.typography.titleMedium)
                            Text("${device.macAddress} • ${device.deviceType.name} • ${device.status.name}")
                            Text(device.notes.ifBlank { "No notes" })
                            TextButton(onClick = { viewModel.deleteDevice(device.id) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }

            item {
                DetailCard(
                    title = "Recent payments",
                    lines = if (uiState.payments.isEmpty()) {
                        listOf("No payments recorded yet")
                    } else {
                        uiState.payments.take(6).map {
                            "${CurrencyUtils.format(it.amount)} • ${it.periodLabel} • balance ${CurrencyUtils.format(it.balanceAfter)}"
                        }
                    }
                )
            }

            item {
                DetailCard(
                    title = "Reminder history",
                    lines = if (uiState.reminders.isEmpty()) {
                        listOf("No reminders logged yet")
                    } else {
                        uiState.reminders.take(6).map {
                            "${it.channel.name} • ${it.status.name} • ${DateUtils.formatDate(it.sentAt ?: it.createdAt)}"
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AccountControlSection(
    accountState: SubscriberAccountState?,
    onBlock: (String, Boolean) -> Unit,
    onUnblock: (String) -> Unit,
    onTerminate: (String, String) -> Unit,
    onReactivate: (String, Long) -> Unit
) {
    var action by remember { mutableStateOf<String?>(null) }
    var reason by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pauseBilling by remember { mutableStateOf(false) }

    if (action != null) {
        val currentAction = action!!
        AlertDialog(
            onDismissRequest = { action = null },
            title = { Text(currentAction) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        when (currentAction) {
                            "Block internet" -> "This mirrors a manual network block. It does not contact the router."
                            "Terminate subscriber" -> "The subscriber leaves active workflows; payments, receipts, and the final statement are retained."
                            "Reactivate subscriber" -> "A new service period starts today. The terminated gap is not billed."
                            else -> "This action is recorded in the account audit history."
                        }
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason (required)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (currentAction == "Terminate subscriber") {
                        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Internal note") }, modifier = Modifier.fillMaxWidth())
                    }
                    if (currentAction == "Block internet") {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Checkbox(checked = pauseBilling, onCheckedChange = { pauseBilling = it })
                            Text("Pause billing while blocked")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when (currentAction) {
                            "Block internet" -> onBlock(reason, pauseBilling)
                            "Restore internet" -> onUnblock(reason)
                            "Terminate subscriber" -> onTerminate(reason, note)
                            "Reactivate subscriber" -> onReactivate(reason, System.currentTimeMillis())
                        }
                        action = null
                        reason = ""
                        note = ""
                        pauseBilling = false
                    },
                    enabled = reason.isNotBlank()
                ) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { action = null }) { Text("Cancel") } }
        )
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Service administration", style = MaterialTheme.typography.titleMedium)
            Text("Billing status is calculated automatically from non-voided coverage and balances.")
            if (accountState?.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED) {
                Button(onClick = { action = "Reactivate subscriber" }, modifier = Modifier.fillMaxWidth()) { Text("Reactivate subscriber") }
            } else {
                if (accountState?.accessStatus == ServiceAccessStatus.BLOCKED) {
                    Button(onClick = { action = "Restore internet" }, modifier = Modifier.fillMaxWidth()) { Text("Restore internet") }
                } else {
                    OutlinedButton(onClick = { action = "Block internet" }, modifier = Modifier.fillMaxWidth()) { Text("Block internet") }
                }
                TextButton(onClick = { action = "Terminate subscriber" }, modifier = Modifier.fillMaxWidth()) {
                    Text("Terminate subscriber", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ContactSection(
    contacts: List<com.leo.subtrackbh.core.data.local.entity.SubscriberContactEntity>,
    onAddContact: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("Other") }
    val context = LocalContext.current
    val contactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { selected ->
                readPhoneNumberFromPickedPhone(context, selected)?.let { picked ->
                    name = name.ifBlank { picked.displayName }
                    phone = picked.phoneNumber
                }
            }
        }
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Contacts", style = MaterialTheme.typography.titleMedium)
            if (contacts.isEmpty()) {
                Text("No extra contacts yet.")
            } else {
                contacts.forEach { contact ->
                    Text("${contact.displayName.ifBlank { contact.label }}: ${contact.normalizedPhone}")
                }
            }
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Contact name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label") }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(
                onClick = {
                    contactLauncher.launch(
                        Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Pick From Contacts")
            }
            Button(
                onClick = {
                    onAddContact(name, phone, label)
                    name = ""
                    phone = ""
                    label = "Other"
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Add Contact") }
        }
    }
}

private data class PickedPhone(val displayName: String, val phoneNumber: String)

private fun readPhoneNumberFromPickedPhone(context: Context, phoneUri: Uri): PickedPhone? =
    try {
        context.contentResolver.query(
            phoneUri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val displayName = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
            val phoneNumber = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
            PickedPhone(displayName = displayName, phoneNumber = phoneNumber)
        }
    } catch (_: SecurityException) {
        null
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSection(
    message: String,
    templates: List<com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity>,
    selectedTemplateKey: String,
    onTemplateSelected: (String) -> Unit,
    hasPhoneNumber: Boolean,
    onWhatsApp: (String) -> Unit,
    onSms: (String) -> Unit,
    onShare: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var draft by remember(message) { mutableStateOf(message) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Prepared message", style = MaterialTheme.typography.titleMedium)
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = templates.firstOrNull { it.key == selectedTemplateKey }?.title ?: "Select template",
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    label = { Text("Message type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    templates.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.title) },
                            onClick = {
                                onTemplateSelected(option.key)
                                expanded = false
                            }
                        )
                    }
                }
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Message") },
                minLines = 4
            )
            if (!hasPhoneNumber) {
                Text("Add a phone number before launching WhatsApp or SMS.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { onWhatsApp(draft) }, enabled = draft.isNotBlank() && hasPhoneNumber) { Text("WhatsApp") }
                Button(onClick = { onSms(draft) }, enabled = draft.isNotBlank() && hasPhoneNumber) { Text("SMS") }
                TextButton(onClick = { onShare(draft) }, enabled = draft.isNotBlank()) { Text("Share") }
            }
        }
    }
}

@Composable
private fun ExtraDaysSection(
    onAward: (String) -> Unit
) {
    var days by remember { mutableStateOf("") }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Award extra days", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = days,
                    onValueChange = { days = it.filter { char -> char.isDigit() }.take(3) },
                    modifier = Modifier.weight(1f),
                    label = { Text("Days") },
                    singleLine = true
                )
                Button(
                    onClick = {
                        onAward(days)
                        days = ""
                    }
                ) {
                    Text("Add")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceInputSection(
    onAddDevice: (String, String, DeviceType, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(DeviceType.PHONE) }
    var expanded by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Add device record", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC address") }, modifier = Modifier.fillMaxWidth())
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                OutlinedTextField(
                    value = type.name,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    label = { Text("Device type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) }
                )
                ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DeviceType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            onClick = {
                                type = option
                                expanded = false
                            }
                        )
                    }
                }
            }
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            Button(
                onClick = {
                    onAddDevice(name, mac, type, notes)
                    name = ""
                    mac = ""
                    notes = ""
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Device")
            }
        }
    }
}

@Composable
private fun DetailCard(
    title: String,
    lines: List<String>,
    status: SubscriberStatus? = null
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            status?.let { StatusBadge(it) }
            lines.filter { it.isNotBlank() }.forEach { line -> Text(line, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun StatusBadge(status: SubscriberStatus) {
    Card(
        colors = CardDefaults.cardColors(containerColor = statusColor(status)),
        modifier = Modifier.padding(vertical = 2.dp)
    ) {
        Text(
            text = "Operational status: ${status.name}",
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun PaymentBadge(state: PaymentState) {
    Card(colors = CardDefaults.cardColors(containerColor = paymentColor(state))) {
        Text(
            text = "Payment state: ${state.name}",
            color = Color.White,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge
        )
    }
}

private fun statusColor(status: SubscriberStatus): Color = when (status) {
    SubscriberStatus.ACTIVE -> Color(0xFF0E9F6E)
    SubscriberStatus.EXPIRING_SOON -> Color(0xFFF59E0B)
    SubscriberStatus.EXPIRED -> Color(0xFFDC2626)
    SubscriberStatus.INACTIVE -> Color(0xFF64748B)
    SubscriberStatus.PENDING -> Color(0xFF2563EB)
    SubscriberStatus.OVERDUE -> Color(0xFFDC2626)
    SubscriberStatus.SUSPENDED -> Color(0xFFC2410C)
    SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY -> Color(0xFF4B5563)
}

private fun paymentColor(state: PaymentState): Color = when (state) {
    PaymentState.PAID -> Color(0xFF0E9F6E)
    PaymentState.PARTIAL -> Color(0xFFF59E0B)
    PaymentState.UNPAID -> Color(0xFF2563EB)
    PaymentState.OVERDUE -> Color(0xFFDC2626)
}

private fun expiryText(daysUntilDue: Long?): String = when {
    daysUntilDue == null -> "Not set"
    daysUntilDue > 1 -> "$daysUntilDue days remaining"
    daysUntilDue == 1L -> "1 day remaining"
    daysUntilDue == 0L -> "Expires today"
    daysUntilDue == -1L -> "Expired yesterday"
    else -> "Expired ${kotlin.math.abs(daysUntilDue)} days ago"
}
