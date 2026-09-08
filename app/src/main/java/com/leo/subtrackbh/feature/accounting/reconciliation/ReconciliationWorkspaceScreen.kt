package com.leo.subtrackbh.feature.accounting.reconciliation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.data.repository.ReconciliationImpact
import com.leo.subtrackbh.core.data.repository.SubscriberRecordSnapshot
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.workers.WorkerScheduler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReconciliationWorkspaceScreen(
    viewModel: ReconciliationWorkspaceViewModel,
    onBack: () -> Unit,
    onAddSubscriber: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var search by remember { mutableStateOf("") }
    var previewTab by remember { mutableIntStateOf(0) }
    var showApply by remember { mutableStateOf(false) }
    val context = LocalContext.current
    LaunchedEffect(state.syncRequestId) {
        if (state.syncRequestId > 0L) WorkerScheduler.scheduleImmediateSync(context.applicationContext)
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Subscriber Ledger Reconciliation") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }
    ) { padding ->
        if (state.selectedSubscriberId == null) {
            SubscriberPicker(state.subscribers, search, { search = it }, viewModel::selectSubscriber, onAddSubscriber, Modifier.padding(padding))
        } else {
            val draft = state.draft
            if (draft == null || state.isLoading) {
                Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) { CircularProgressIndicator() }
            } else {
                ReconciliationEditor(
                    state = state,
                    previewTab = previewTab,
                    onPreviewTab = { previewTab = it },
                    onChangeSubscriber = viewModel::clearSubscriber,
                    onSection = viewModel::selectSection,
                    onSubscriber = viewModel::updateSubscriber,
                    onPayment = viewModel::updatePayment,
                    onWindow = viewModel::updateWindow,
                    onDeleteWindow = viewModel::deleteWindow,
                    onAllocation = viewModel::updateAllocation,
                    onRemoveAllocation = viewModel::removeAllocation,
                    onInvoice = viewModel::updateInvoice,
                    onReceipt = viewModel::updateReceipt,
                    onAddPayment = viewModel::addPayment,
                    onAddWindow = viewModel::addWindow,
                    onAddAllocation = viewModel::addAllocation,
                    onAddInvoice = viewModel::addInvoice,
                    onAddReceipt = viewModel::addReceipt,
                    onReason = viewModel::setReason,
                    onAcknowledge = viewModel::acknowledgePreview,
                    onReset = viewModel::resetDraft,
                    onApply = { showApply = true },
                    onUndo = viewModel::undoLastBatch,
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }

    if (showApply) {
        ApplyConfirmationDialog(
            subscriberName = state.subscriber?.fullName.orEmpty(),
            onDismiss = { showApply = false },
            onConfirm = { showApply = false; viewModel.applyChanges() }
        )
    }
}

@Composable
private fun SubscriberPicker(
    subscribers: List<SubscriberEntity>, search: String, onSearch: (String) -> Unit,
    onSelect: (Long) -> Unit, onAdd: () -> Unit, modifier: Modifier
) {
    val filtered = subscribers.filter { search.isBlank() || it.fullName.contains(search, true) || it.phoneNumber.contains(search) || it.roomLabel.contains(search, true) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Select a subscriber account", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Reconcile one subsidiary-ledger account at a time. No posting occurs until the adjustment batch is reviewed and authorised.")
        }
        item { OutlinedTextField(search, onSearch, Modifier.fillMaxWidth(), label = { Text("Search name, phone or room") }, leadingIcon = { Icon(Icons.Default.Search, null) }) }
        item { OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PersonAdd, null); Spacer(Modifier.width(8.dp)); Text("Add missing subscriber") } }
        items(filtered, key = { it.id }) { subscriber ->
            Card(onClick = { onSelect(subscriber.id) }, modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(subscriber.fullName, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text("${subscriber.roomLabel} • ${subscriber.phoneNumber.ifBlank { "No phone" }}") },
                    leadingContent = { Icon(Icons.Default.Person, null) },
                    trailingContent = { AssistChip(onClick = {}, label = { Text(subscriber.status.name.replace('_', ' ')) }) }
                )
            }
        }
    }
}

@Composable
private fun ReconciliationEditor(
    state: ReconciliationWorkspaceState,
    previewTab: Int,
    onPreviewTab: (Int) -> Unit,
    onChangeSubscriber: () -> Unit,
    onSection: (RecordSection?) -> Unit,
    onSubscriber: (SubscriberEntity) -> Unit,
    onPayment: (PaymentEntity) -> Unit,
    onWindow: (SubscriptionWindowEntity) -> Unit,
    onDeleteWindow: (Long, String) -> Unit,
    onAllocation: (PaymentAllocationEntity) -> Unit,
    onRemoveAllocation: (Long) -> Unit,
    onInvoice: (InvoiceEntity) -> Unit,
    onReceipt: (ReceiptEntity) -> Unit,
    onAddPayment: () -> Unit,
    onAddWindow: () -> Unit,
    onAddAllocation: () -> Unit,
    onAddInvoice: () -> Unit,
    onAddReceipt: () -> Unit,
    onReason: (String) -> Unit,
    onAcknowledge: (Boolean) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier
) {
    val draft = state.draft ?: return
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(draft.subscriber.fullName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("${draft.subscriber.roomLabel} • ${draft.subscriber.phoneNumber.ifBlank { "No phone" }} • ${draft.subscriber.status}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onChangeSubscriber) { Text("Change subscriber") }
                        if (state.hasChanges) AssistChip(onClick = {}, label = { Text("Unsaved changes") }, leadingIcon = { Icon(Icons.Default.Edit, null) })
                    }
                }
            }
        }

        item { Text("Source records and accounting documents", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        items(RecordSection.entries) { section ->
            val count = when (section) {
                RecordSection.PROFILE -> 1; RecordSection.PAYMENTS -> draft.payments.size; RecordSection.BILLING -> draft.windows.size
                RecordSection.ALLOCATIONS -> draft.allocations.size; RecordSection.INVOICES -> draft.invoices.size
                RecordSection.RECEIPTS -> draft.receipts.size; RecordSection.ACCOUNTING -> draft.accounting.size
            }
            Card(onClick = { onSection(if (state.selectedSection == section) null else section) }, modifier = Modifier.fillMaxWidth(), border = if (state.selectedSection == section) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null) {
                ListItem(
                    headlineContent = { Text(section.label, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(sectionSummary(section, draft)) },
                    leadingContent = { Icon(sectionIcon(section), null) },
                    trailingContent = { Badge { Text(count.toString()) } }
                )
            }
            if (state.selectedSection == section) {
                SectionEditor(section, draft, onSubscriber, onPayment, onWindow, onDeleteWindow, onAllocation, onRemoveAllocation, onInvoice, onReceipt, onAddPayment, onAddWindow, onAddAllocation, onAddInvoice, onAddReceipt)
            }
        }

        item { Text("Posting impact and document preview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            TabRow(previewTab) {
                listOf("Control totals", "Subscriber", "Documents", "Journal").forEachIndexed { index, text -> Tab(previewTab == index, { onPreviewTab(index) }, text = { Text(text) }) }
            }
        }
        item { SystemPreview(previewTab, state.original, draft, state.originalImpact, state.proposedImpact) }
        item {
            OutlinedTextField(state.reason, onReason, Modifier.fillMaxWidth(), label = { Text("Adjustment narrative (required)") }, minLines = 2)
        }
        item {
            Row {
                Checkbox(state.previewAcknowledged, onAcknowledge)
                Text("I reviewed the control totals, subsidiary ledger, source documents and journal posting.", Modifier.padding(top = 12.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onReset, enabled = state.hasChanges, modifier = Modifier.weight(1f)) { Text("Discard adjustments") }
                Button(onClick = onApply, enabled = state.canApply, modifier = Modifier.weight(1f)) { Text(if (state.isSaving) "Posting…" else "Post adjustment batch") }
            }
        }
        if (state.lastBatchId != null) item { OutlinedButton(onClick = onUndo, Modifier.fillMaxWidth()) { Icon(Icons.Default.Undo, null); Spacer(Modifier.width(8.dp)); Text("Reverse last adjustment batch") } }
        state.message?.let { item { Text(it, color = if (state.lastBatchId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) } }
    }
}

@Composable
private fun SectionEditor(
    section: RecordSection, draft: SubscriberRecordSnapshot,
    onSubscriber: (SubscriberEntity) -> Unit, onPayment: (PaymentEntity) -> Unit,
    onWindow: (SubscriptionWindowEntity) -> Unit, onDeleteWindow: (Long, String) -> Unit, onAllocation: (PaymentAllocationEntity) -> Unit,
    onRemoveAllocation: (Long) -> Unit, onInvoice: (InvoiceEntity) -> Unit, onReceipt: (ReceiptEntity) -> Unit,
    onAddPayment: () -> Unit, onAddWindow: () -> Unit, onAddAllocation: () -> Unit,
    onAddInvoice: () -> Unit, onAddReceipt: () -> Unit
) {
    when (section) {
        RecordSection.PROFILE -> ProfileEditor(draft.subscriber, onSubscriber)
        RecordSection.PAYMENTS -> { AddRecordButton("Record omitted cash receipt", onAddPayment); draft.payments.forEach { PaymentEditor(it, draft.invoices, onPayment) } }
        RecordSection.BILLING -> { AddRecordButton("Record omitted subscription charge", onAddWindow); draft.windows.forEach { WindowEditor(it, onWindow, onDeleteWindow) } }
        RecordSection.ALLOCATIONS -> { AddRecordButton("Apply cash to an open item", onAddAllocation); draft.allocations.forEach { AllocationEditor(it, draft.windows, onAllocation, onRemoveAllocation) } }
        RecordSection.INVOICES -> { AddRecordButton("Record omitted sales invoice", onAddInvoice); draft.invoices.forEach { InvoiceEditor(it, draft.windows, onInvoice) } }
        RecordSection.RECEIPTS -> { AddRecordButton("Issue omitted official receipt", onAddReceipt); draft.receipts.forEach { ReceiptEditor(it, draft.payments, draft.invoices, onReceipt) } }
        RecordSection.ACCOUNTING -> draft.accounting.forEach { entry -> ReadOnlyRecord("${entry.transactionNumber} • ${accountingLabel(entry.transactionType.name)}", "${CurrencyUtils.format(entry.amount)} • Dr account #${entry.debitAccountId} / Cr account #${entry.creditAccountId}\n${entry.description}${if (entry.isReversed) " • REVERSED" else ""}") }
    }
}

@Composable private fun AddRecordButton(label:String,onClick:()->Unit){OutlinedButton(onClick=onClick,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text(label)}}

@Composable private fun ProfileEditor(value: SubscriberEntity, onSave: (SubscriberEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Subscriber master record", "${value.fullName}\n${value.phoneNumber}\n${value.subscriberEmail.ifBlank { "No linked email" }}\n${value.roomLabel} • ${accountingLabel(value.status.name)}", { editing = true })
    if (editing) {
        var name by remember(value) { mutableStateOf(value.fullName) }; var phone by remember(value) { mutableStateOf(value.phoneNumber) }
        var email by remember(value) { mutableStateOf(value.subscriberEmail) }; var room by remember(value) { mutableStateOf(value.roomLabel) }
        var status by remember(value) { mutableStateOf(value.status.name) }; var start by remember(value) { mutableStateOf(value.subscriptionStartDateMillis.toString()) }
        var billingDays by remember(value) { mutableStateOf(value.billingDurationDays.toString()) }; var notes by remember(value) { mutableStateOf(value.notes) }; var inactiveReason by remember(value) { mutableStateOf(value.inactiveReason) }; var archiveNote by remember(value) { mutableStateOf(value.archiveNote) }
        EditDialog("Amend subscriber master record", { editing = false }, {
            onSave(value.copy(fullName = name.trim(), phoneNumber = phone.trim(), subscriberEmail = email.trim(), roomLabel = room.trim(), status = runCatching { SubscriberStatus.valueOf(status.trim().uppercase()) }.getOrDefault(value.status), subscriptionStartDateMillis = start.toLongOrNull() ?: value.subscriptionStartDateMillis, billingDurationDays = billingDays.toIntOrNull() ?: value.billingDurationDays, notes = notes.trim(), inactiveReason = inactiveReason.trim(), archiveNote = archiveNote.trim())); editing = false
        }) {
            Field(name, { name = it }, "Account name"); Field(phone, { phone = it }, "Telephone"); Field(email, { email = it }, "Linked Google identity"); Field(room, { room = it }, "Service location")
            EnumPicker("Service status", status, SubscriberStatus.entries.map { it.name }, { status = it })
            DateValueField("Service commencement date", start, { start = it }); Field(billingDays, { billingDays = it }, "Standard service period (days)"); Field(notes, { notes = it }, "Internal account narrative", 2)
            if (status == SubscriberStatus.INACTIVE.name) { Field(inactiveReason, { inactiveReason = it }, "Archive / termination reason"); Field(archiveNote, { archiveNote = it }, "Archive note", 2) }
        }
    }
}

@Composable private fun PaymentEditor(value: PaymentEntity, invoices: List<InvoiceEntity>, onSave: (PaymentEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Cash receipt ${CurrencyUtils.format(value.amount)} • ${accountingLabel(value.method.name)}", "${DateUtils.formatReadableDateWithYear(value.paidAt)} • ${value.reference.ifBlank { "Reference not recorded" }}${if (value.isVoided) " • VOID" else ""}", { editing = true })
    if (editing) {
        var amount by remember(value) { mutableStateOf(value.amount.toString()) }; var date by remember(value) { mutableStateOf(value.paidAt.toString()) }
        var method by remember(value) { mutableStateOf(value.method.name) }; var ref by remember(value) { mutableStateOf(value.reference) }; var notes by remember(value) { mutableStateOf(value.notes) }
        var invoiceId by remember(value) { mutableStateOf(value.invoiceId?.toString().orEmpty()) }; var confirmed by remember(value) { mutableStateOf(value.isConfirmed) }; var voided by remember(value) { mutableStateOf(value.isVoided) }; var voidReason by remember(value) { mutableStateOf(value.voidReason.orEmpty()) }
        var expected by remember(value) { mutableStateOf(value.expectedAmount.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var discountReason by remember(value) { mutableStateOf(value.discountReason) }
        var periodStart by remember(value) { mutableStateOf(value.periodStartMillis.toString()) }; var periodEnd by remember(value) { mutableStateOf(value.periodEndMillis.toString()) }; var cycleDays by remember(value) { mutableStateOf(value.cycleDays.toString()) }
        var carried by remember(value) { mutableStateOf(value.carriedBalanceBefore.toString()) }; var balanceAfter by remember(value) { mutableStateOf(value.balanceAfter.toString()) }
        EditDialog("Amend cash receipt #${value.id}", { editing = false }, {
            val expectedAmount = expected.toDoubleOrNull() ?: value.expectedAmount
            val discountAmount = discount.toDoubleOrNull() ?: value.discountAmount
            onSave(value.copy(amount = amount.toDoubleOrNull() ?: value.amount, expectedAmount = expectedAmount, grossExpectedAmount = expectedAmount, discountAmount = discountAmount, discountReason = discountReason.trim(), netExpectedAmount = (expectedAmount - discountAmount).coerceAtLeast(0.0), paidAt = date.toLongOrNull() ?: value.paidAt, periodStartMillis = periodStart.toLongOrNull() ?: value.periodStartMillis, periodEndMillis = periodEnd.toLongOrNull() ?: value.periodEndMillis, cycleDays = cycleDays.toIntOrNull() ?: value.cycleDays, carriedBalanceBefore = carried.toDoubleOrNull() ?: value.carriedBalanceBefore, balanceAfter = balanceAfter.toDoubleOrNull() ?: value.balanceAfter, method = PaymentMethod.valueOf(method), reference = ref.trim(), notes = notes.trim(), invoiceId = invoiceId.toLongOrNull(), isConfirmed = confirmed, isVoided = voided, voidReason = voidReason.takeIf { voided }, reversedAt = if (voided) value.reversedAt ?: System.currentTimeMillis() else null)); editing = false
        }) {
            Field(amount, { amount = it }, "Cash received (ZMW)"); Field(expected, { expected = it }, "Gross amount receivable"); Field(discount, { discount = it }, "Discount allowed"); if ((discount.toDoubleOrNull() ?: 0.0) > 0) Field(discountReason, { discountReason = it }, "Discount authorisation / reason")
            DateValueField("Receipt date", date, { date = it }); DateValueField("Service period start", periodStart, { periodStart = it }); DateValueField("Service period end", periodEnd, { periodEnd = it }); Field(cycleDays, { cycleDays = it }, "Service days"); Field(carried, { carried = it }, "Opening balance"); Field(balanceAfter, { balanceAfter = it }, "Closing balance")
            EnumPicker("Payment channel", method, PaymentMethod.entries.map { it.name }, { method = it }); Field(ref, { ref = it }, "Transaction reference"); LabeledPicker("Sales invoice settled", invoiceId, listOf("" to "Unapplied / no invoice") + invoices.map { it.id.toString() to "${it.invoiceNumber} — ${CurrencyUtils.format(it.netAmount)}" }, { invoiceId = it }); Field(notes, { notes = it }, "Receipt narrative", 2)
            ToggleRow("Verified and eligible for posting", confirmed) { confirmed = it }; ToggleRow("Void this cash receipt", voided) { voided = it }; if (voided) Field(voidReason, { voidReason = it }, "Void reason (required)")
        }
    }
}

@Composable private fun WindowEditor(value: SubscriptionWindowEntity, onSave: (SubscriptionWindowEntity) -> Unit, onDelete: (Long, String) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    ReadOnlyRecord("${DateUtils.billingPeriodLabel(value.startDateMillis, value.endDateMillis)}", "Subscription charge ${CurrencyUtils.format(value.baseAmount)} • cash applied ${CurrencyUtils.format(value.amountPaid)} • amount due ${CurrencyUtils.format(value.balance)} • ${accountingLabel(value.source.name)}${if (value.deletedAt != null) " • DELETION STAGED — discard adjustments to restore linked records" else ""}", if (value.deletedAt == null) {{ editing = true }} else null)
    if (editing) {
        var start by remember(value) { mutableStateOf(value.startDateMillis.toString()) }; var end by remember(value) { mutableStateOf(value.endDateMillis.toString()) }; var planName by remember(value) { mutableStateOf(value.planName) }; var duration by remember(value) { mutableStateOf(value.durationDays.toString()) }
        var base by remember(value) { mutableStateOf(value.baseAmount.toString()) }; var paid by remember(value) { mutableStateOf(value.amountPaid.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var source by remember(value) { mutableStateOf(value.source.name) }; var notes by remember(value) { mutableStateOf(value.sourceNotes) }
        EditDialog("Amend subscription charge #${value.id}", { editing = false }, {
            onSave(value.copy(planName = planName.trim(), startDateMillis = start.toLongOrNull() ?: value.startDateMillis, endDateMillis = end.toLongOrNull() ?: value.endDateMillis, durationDays = duration.toIntOrNull() ?: value.durationDays, baseAmount = base.toDoubleOrNull() ?: value.baseAmount, amountPaid = paid.toDoubleOrNull() ?: value.amountPaid, discountAmount = discount.toDoubleOrNull() ?: value.discountAmount, source = SubscriptionWindowSource.valueOf(source), sourceNotes = notes.trim())); editing = false
        }, destructive = if (value.deletedAt == null) {{ editing = false; deleting = true }} else null, destructiveLabel = "Delete service period") {
            Field(planName, { planName = it }, "Subscription plan"); DateValueField("Service period start", start, { start = it }); DateValueField("Service period end", end, { end = it }); Field(duration, { duration = it }, "Service days"); Field(base, { base = it }, "Gross charge"); Field(paid, { paid = it }, "Cash applied"); Field(discount, { discount = it }, "Discount allowed"); EnumPicker("Record origin", source, SubscriptionWindowSource.entries.map { it.name }, { source = it }); Field(notes, { notes = it }, "Adjustment narrative / source note", 2)
        }
    }
    if (deleting) {
        var reason by remember(value) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete this subscription service period?") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("The charge will be excluded from the subscriber ledger and statement; linked sales invoices will be cancelled; applied cash will be reclassified as customer credit; and official receipts will remain as proof of money received. The original records remain in the audit trail.")
                Field(reason, { reason = it }, "Deletion reason (required)", 2)
            } },
            confirmButton = { Button(
                onClick = {
                    onDelete(value.id, reason)
                    deleting = false
                },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Stage deletion") } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text("Keep service period") } }
        )
    }
}

@Composable private fun AllocationEditor(value: PaymentAllocationEntity, windows: List<SubscriptionWindowEntity>, onSave: (PaymentAllocationEntity) -> Unit, onRemove: (Long) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Cash applied ${CurrencyUtils.format(value.amount)} • ${accountingLabel(value.allocationType.name)}", "Cash receipt #${value.paymentId} → ${value.subscriptionWindowId?.let { "subscription charge #$it" } ?: "customer credit balance"}", { editing = true })
    if (editing) {
        var amount by remember(value) { mutableStateOf(value.amount.toString()) }; var type by remember(value) { mutableStateOf(value.allocationType.name) }; var window by remember(value) { mutableStateOf(value.subscriptionWindowId?.toString().orEmpty()) }; var notes by remember(value) { mutableStateOf(value.notes) }
        EditDialog("Amend cash application #${value.id}", { editing = false }, { onSave(value.copy(amount = amount.toDoubleOrNull() ?: value.amount, allocationType = PaymentAllocationType.valueOf(type), subscriptionWindowId = window.toLongOrNull(), notes = notes.trim())); editing = false }, destructive = { onRemove(value.id); editing = false }, destructiveLabel = "Remove application") {
            Field(amount, { amount = it }, "Amount applied"); EnumPicker("Application classification", type, PaymentAllocationType.entries.map { it.name }, { type = it }); LabeledPicker("Open subscription charge", window, listOf("" to "Customer credit / unapplied cash") + windows.map { it.id.toString() to "${DateUtils.billingPeriodLabel(it.startDateMillis, it.endDateMillis)} — ${CurrencyUtils.format(it.baseAmount)}" }, { window = it }); Field(notes, { notes = it }, "Application narrative", 2)
        }
    }
}

@Composable private fun InvoiceEditor(value: InvoiceEntity, windows: List<SubscriptionWindowEntity>, onSave: (InvoiceEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Sales invoice ${value.invoiceNumber} • ${accountingLabel(value.status.name)}", "Invoice total ${CurrencyUtils.format(value.netAmount)} • amount due ${CurrencyUtils.format(value.balance)} • ${DateUtils.billingPeriodLabel(value.billingPeriodStart, value.billingPeriodEnd)}${if (value.isVoided) " • VOID" else ""}", { editing = true })
    if (editing) {
        var gross by remember(value) { mutableStateOf(value.grossAmount.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var credit by remember(value) { mutableStateOf(value.creditAmount.toString()) }; var tax by remember(value) { mutableStateOf(value.taxAmount.toString()) }; var start by remember(value) { mutableStateOf(value.billingPeriodStart.toString()) }; var end by remember(value) { mutableStateOf(value.billingPeriodEnd.toString()) }; var due by remember(value) { mutableStateOf(value.dueAt.toString()) }; var notes by remember(value) { mutableStateOf(value.notes) }; var voided by remember(value) { mutableStateOf(value.isVoided) }; var reason by remember(value) { mutableStateOf(value.voidReason.orEmpty()) }; var windowId by remember(value) { mutableStateOf(value.subscriptionWindowId?.toString().orEmpty()) }
        EditDialog("Amend sales invoice ${value.invoiceNumber}", { editing = false }, {
            val g = gross.toDoubleOrNull() ?: value.grossAmount; val d = discount.toDoubleOrNull() ?: value.discountAmount; val c = credit.toDoubleOrNull() ?: value.creditAmount; val t = tax.toDoubleOrNull() ?: value.taxAmount; val net = (g-d-c+t).coerceAtLeast(0.0)
            onSave(value.copy(subscriptionWindowId=windowId.toLongOrNull(), grossAmount=g, discountAmount=d, creditAmount=c, taxAmount=t, netAmount=net, billingPeriodStart=start.toLongOrNull()?:value.billingPeriodStart, billingPeriodEnd=end.toLongOrNull()?:value.billingPeriodEnd, dueAt=due.toLongOrNull()?:value.dueAt, notes=notes.trim(), isVoided=voided, voidReason=reason.takeIf { voided }, reversedAt=if(voided) value.reversedAt?:System.currentTimeMillis() else null)); editing=false
        }) {
            LabeledPicker("Source subscription charge", windowId, listOf("" to "No linked service period") + windows.map { it.id.toString() to DateUtils.billingPeriodLabel(it.startDateMillis, it.endDateMillis) }, { windowId = it }); Field(gross,{gross=it},"Gross invoice amount"); Field(discount,{discount=it},"Discount allowed"); Field(credit,{credit=it},"Customer credit applied"); Field(tax,{tax=it},"Output tax"); DateValueField("Billing period start",start,{start=it}); DateValueField("Billing period end",end,{end=it}); DateValueField("Payment due date",due,{due=it}); Field(notes,{notes=it},"Invoice narrative",2); ToggleRow("Void sales invoice",voided){voided=it}; if(voided) Field(reason,{reason=it},"Void reason (required)")
        }
    }
}

@Composable private fun ReceiptEditor(value: ReceiptEntity, payments: List<PaymentEntity>, invoices: List<InvoiceEntity>, onSave: (ReceiptEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Official receipt ${value.receiptNumber} • ${CurrencyUtils.format(value.amount)}", "Cash receipt #${value.paymentId} • ${DateUtils.formatReadableDateWithYear(value.receivedAt)}${if(value.isVoided) " • VOID" else ""}", { editing=true })
    if(editing){ var paymentId by remember(value){mutableStateOf(value.paymentId.toString())}; var invoiceId by remember(value){mutableStateOf(value.invoiceId?.toString().orEmpty())}; var notes by remember(value){mutableStateOf(value.notes)}; var voided by remember(value){mutableStateOf(value.isVoided)}; var reason by remember(value){mutableStateOf(value.voidReason.orEmpty())}
        EditDialog("Amend official receipt ${value.receiptNumber}",{editing=false},{ onSave(value.copy(paymentId=paymentId.toLongOrNull()?:value.paymentId,invoiceId=invoiceId.toLongOrNull(),notes=notes.trim(),isVoided=voided,voidReason=reason.takeIf{voided},reversedAt=if(voided)value.reversedAt?:System.currentTimeMillis() else null)); editing=false }){
            LabeledPicker("Source cash receipt",paymentId,payments.map{it.id.toString() to "${DateUtils.formatReadableDateWithYear(it.paidAt)} — ${CurrencyUtils.format(it.amount)} — ${it.reference.ifBlank { accountingLabel(it.method.name) }}"},{paymentId=it}); LabeledPicker("Sales invoice settled",invoiceId,listOf("" to "No linked sales invoice")+invoices.map{it.id.toString() to "${it.invoiceNumber} — ${CurrencyUtils.format(it.netAmount)}"},{invoiceId=it}); Field(notes,{notes=it},"Receipt narrative",2); ToggleRow("Void official receipt",voided){voided=it}; if(voided) Field(reason,{reason=it},"Void reason (required)")
        }
    }
}

@Composable private fun SystemPreview(tab: Int, original: SubscriberRecordSnapshot?, draft: SubscriberRecordSnapshot, before: ReconciliationImpact?, after: ReconciliationImpact?) {
    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when(tab){
            0 -> { ImpactComparison(before,after); if(original!=null){HorizontalDivider(); ChangeSummary(original,draft)} }
            1 -> { Text("Subscriber account activity",fontWeight=FontWeight.Bold); Text(draft.windows.filter{it.deletedAt==null}.sortedBy{it.startDateMillis}.joinToString("\n"){"${DateUtils.billingPeriodLabel(it.startDateMillis,it.endDateMillis)}  Charge ${CurrencyUtils.format(it.baseAmount)}  Applied ${CurrencyUtils.format(it.amountPaid)}  Due ${CurrencyUtils.format(it.balance)}"}.ifBlank{"No subscription charges"}); HorizontalDivider(); Text(draft.payments.filter{it.isConfirmed&&!it.isVoided}.sortedByDescending{it.paidAt}.joinToString("\n"){"${DateUtils.formatReadableDateWithYear(it.paidAt)}  Cash receipt ${CurrencyUtils.format(it.amount)}  ${accountingLabel(it.method.name)}"}.ifBlank{"No confirmed cash receipts"}) }
            2 -> AccountingDocumentPreviewGallery(original, draft, before, after)
            else -> { Text("General journal posting preview",fontWeight=FontWeight.Bold); draft.accounting.forEach{ Text("${it.transactionNumber}  ${accountingLabel(it.transactionType.name)}  ${CurrencyUtils.format(it.amount)}${if(it.isReversed)"  REVERSED" else ""}\nDr account #${it.debitAccountId} · Cr account #${it.creditAccountId}\n${it.description}"); HorizontalDivider() }; if(draft.accounting.isEmpty()) Text("No journal entries linked to this subscriber account") }
        }
    } }
}

@Composable private fun ChangeSummary(before:SubscriberRecordSnapshot,after:SubscriberRecordSnapshot){
    Text("Staged source-record amendments",fontWeight=FontWeight.Bold)
    val changes=buildList{
        if(before.subscriber!=after.subscriber)add("Subscriber master record or service status amended")
        addEntityChanges("cash receipt",before.payments,after.payments){it.id}
        addEntityChanges("subscription charge",before.windows,after.windows){it.id}
        addEntityChanges("cash application",before.allocations,after.allocations){it.id}
        addEntityChanges("sales invoice",before.invoices,after.invoices){it.id}
        addEntityChanges("official receipt",before.receipts,after.receipts){it.id}
    }
    if(changes.isEmpty())Text("No amendments staged") else changes.forEach{Text("• $it")}
}
private fun <T> MutableList<String>.addEntityChanges(label:String,before:List<T>,after:List<T>,id:(T)->Long){
    val old=before.associateBy(id);val next=after.associateBy(id)
    next.forEach{(key,value)->when{key !in old->add("Recorded omitted $label");old[key]!=value->add("Amended $label #$key")}}
    old.keys.filter{it !in next}.forEach{add("Deleted $label #$it")}
}

@Composable private fun ImpactComparison(before:ReconciliationImpact?,after:ReconciliationImpact?){ Text("Proposed control totals",fontWeight=FontWeight.Bold); if(before==null||after==null)return; listOf("Recognised cash receipts" to (before.confirmedPayments to after.confirmedPayments),"Subscriber ledger balance" to (before.storedWindowBalance to after.storedWindowBalance),"Accounts receivable" to (before.invoiceBalance to after.invoiceBalance),"Official receipts issued" to (before.receiptTotal to after.receiptTotal)).forEach{(label,v)-> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label); Text("${CurrencyUtils.format(v.first)} → ${CurrencyUtils.format(v.second)}",fontWeight=FontWeight.SemiBold)} }; Text("Service paid through: ${before.nextCoverageEnd?.let(DateUtils::formatReadableDateWithYear)?:"None"} → ${after.nextCoverageEnd?.let(DateUtils::formatReadableDateWithYear)?:"None"}") }

@Composable private fun ReadOnlyRecord(title:String,body:String,onEdit:(()->Unit)?=null){ Card(Modifier.fillMaxWidth(),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){ Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){ Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(title,fontWeight=FontWeight.SemiBold); if(onEdit!=null)TextButton(onClick=onEdit){Text("Edit")}}; Text(body,style=MaterialTheme.typography.bodySmall) } } }

@Composable private fun EditDialog(title:String,onDismiss:()->Unit,onSave:()->Unit,destructive:(()->Unit)?=null,destructiveLabel:String="Remove",content:@Composable ColumnScope.()->Unit){ AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={Column(Modifier.heightIn(max=560.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){content()}},confirmButton={Button(onClick=onSave){Text("Stage amendment")}},dismissButton={Row{if(destructive!=null)TextButton(onClick=destructive){Text(destructiveLabel,color=MaterialTheme.colorScheme.error)};TextButton(onClick=onDismiss){Text("Cancel")}}}) }
@Composable private fun Field(value:String,onChange:(String)->Unit,label:String,minLines:Int=1){OutlinedTextField(value,onChange,Modifier.fillMaxWidth(),label={Text(label)},minLines=minLines)}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun EnumPicker(label:String,value:String,options:List<String>,onChange:(String)->Unit){var open by remember{mutableStateOf(false)};ExposedDropdownMenuBox(open,{open=!open}){OutlinedTextField(accountingLabel(value),{},Modifier.menuAnchor().fillMaxWidth(),readOnly=true,label={Text(label)},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(open)});ExposedDropdownMenu(open,{open=false}){options.forEach{DropdownMenuItem({Text(if(it.isBlank())"None" else accountingLabel(it))},{onChange(it);open=false})}}}}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun LabeledPicker(label:String,value:String,options:List<Pair<String,String>>,onChange:(String)->Unit){var open by remember{mutableStateOf(false)};val shown=options.firstOrNull{it.first==value}?.second?:"Select";ExposedDropdownMenuBox(open,{open=!open}){OutlinedTextField(shown,{},Modifier.menuAnchor().fillMaxWidth(),readOnly=true,label={Text(label)},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(open)});ExposedDropdownMenu(open,{open=false}){options.forEach{option->DropdownMenuItem({Text(option.second)},{onChange(option.first);open=false})}}}}
@Composable private fun ToggleRow(label:String,value:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,Modifier.padding(top=12.dp));Switch(value,onChange)}}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun DateValueField(label:String,value:String,onChange:(String)->Unit){var show by remember{mutableStateOf(false)};val millis=value.toLongOrNull();OutlinedButton(onClick={show=true},Modifier.fillMaxWidth()){Text("$label: ${millis?.let(DateUtils::formatReadableDateWithYear)?:"Not set"}")};if(show){val picker=rememberDatePickerState(initialSelectedDateMillis=millis);DatePickerDialog({show=false},{TextButton(onClick={picker.selectedDateMillis?.let{onChange(it.toString())};show=false}){Text("Use date")}}){DatePicker(picker)}}}
@Composable private fun ApplyConfirmationDialog(subscriberName:String,onDismiss:()->Unit,onConfirm:()->Unit){var typed by remember{mutableStateOf("")};AlertDialog(onDismissRequest=onDismiss,title={Text("Post reconciliation adjustment batch?")},text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("This posts the authorised amendments for $subscriberName to the subscriber master record, subsidiary ledger, sales invoices, official receipts, account statement and general journal. A complete reversal snapshot will be retained.");Text("Type POST to authorise the posting.");Field(typed,{typed=it},"Posting authorisation")}},confirmButton={Button(onClick=onConfirm,enabled=typed=="POST"){Text("Post adjustment batch")}},dismissButton={TextButton(onClick=onDismiss){Text("Return to review")}})}

private fun sectionSummary(section:RecordSection,d:SubscriberRecordSnapshot)=when(section){RecordSection.PROFILE->"Account holder, contact details and service status";RecordSection.PAYMENTS->"${d.payments.count{!it.isVoided}} valid cash receipts • ${CurrencyUtils.format(d.payments.filter{!it.isVoided}.sumOf{it.amount})}";RecordSection.BILLING->"${d.windows.count{it.deletedAt==null}} open service periods • ${CurrencyUtils.format(d.windows.filter{it.deletedAt==null}.sumOf{it.balance})} subsidiary-ledger balance";RecordSection.ALLOCATIONS->"${d.allocations.size} cash applications against open items or customer credit";RecordSection.INVOICES->"${d.invoices.count{!it.isVoided}} valid sales invoices • ${CurrencyUtils.format(d.invoices.filter{!it.isVoided}.sumOf{it.balance})} accounts receivable";RecordSection.RECEIPTS->"${d.receipts.count{!it.isVoided}} valid official proof-of-payment documents";RecordSection.ACCOUNTING->"${d.accounting.count{!it.isReversed}} posted journal entries derived from source documents"}
private fun sectionIcon(section:RecordSection)=when(section){RecordSection.PROFILE->Icons.Default.Person;RecordSection.PAYMENTS->Icons.Default.Payments;RecordSection.BILLING->Icons.Default.DateRange;RecordSection.ALLOCATIONS->Icons.Default.AccountTree;RecordSection.INVOICES->Icons.Default.RequestQuote;RecordSection.RECEIPTS->Icons.Default.ReceiptLong;RecordSection.ACCOUNTING->Icons.Default.Balance}
