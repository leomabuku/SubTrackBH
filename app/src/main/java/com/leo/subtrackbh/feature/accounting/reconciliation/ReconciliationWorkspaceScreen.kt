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
        topBar = { TopAppBar(title = { Text("Full record reconciliation") }, navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }) }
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
            Text("Choose one subscriber", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Their complete record set opens as editable cards. Nothing is saved until the final before/after preview is confirmed.")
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

        item { Text("Editable record cards", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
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
                SectionEditor(section, draft, onSubscriber, onPayment, onWindow, onAllocation, onRemoveAllocation, onInvoice, onReceipt, onAddPayment, onAddWindow, onAddAllocation, onAddInvoice, onAddReceipt)
            }
        }

        item { Text("Whole-system before / after preview", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        item {
            TabRow(previewTab) {
                listOf("Admin", "Subscriber", "Documents", "Ledger").forEachIndexed { index, text -> Tab(previewTab == index, { onPreviewTab(index) }, text = { Text(text) }) }
            }
        }
        item { SystemPreview(previewTab, state.original, draft, state.originalImpact, state.proposedImpact) }
        item {
            OutlinedTextField(state.reason, onReason, Modifier.fillMaxWidth(), label = { Text("Required reason for these corrections") }, minLines = 2)
        }
        item {
            Row {
                Checkbox(state.previewAcknowledged, onAcknowledge)
                Text("I checked the admin dashboard, subscriber statement, receipts and accounting preview.", Modifier.padding(top = 12.dp))
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onReset, enabled = state.hasChanges, modifier = Modifier.weight(1f)) { Text("Discard draft") }
                Button(onClick = onApply, enabled = state.canApply, modifier = Modifier.weight(1f)) { Text(if (state.isSaving) "Saving…" else "Apply everywhere") }
            }
        }
        if (state.lastBatchId != null) item { OutlinedButton(onClick = onUndo, Modifier.fillMaxWidth()) { Icon(Icons.Default.Undo, null); Spacer(Modifier.width(8.dp)); Text("Undo last reconciliation") } }
        state.message?.let { item { Text(it, color = if (state.lastBatchId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error) } }
    }
}

@Composable
private fun SectionEditor(
    section: RecordSection, draft: SubscriberRecordSnapshot,
    onSubscriber: (SubscriberEntity) -> Unit, onPayment: (PaymentEntity) -> Unit,
    onWindow: (SubscriptionWindowEntity) -> Unit, onAllocation: (PaymentAllocationEntity) -> Unit,
    onRemoveAllocation: (Long) -> Unit, onInvoice: (InvoiceEntity) -> Unit, onReceipt: (ReceiptEntity) -> Unit,
    onAddPayment: () -> Unit, onAddWindow: () -> Unit, onAddAllocation: () -> Unit,
    onAddInvoice: () -> Unit, onAddReceipt: () -> Unit
) {
    when (section) {
        RecordSection.PROFILE -> ProfileEditor(draft.subscriber, onSubscriber)
        RecordSection.PAYMENTS -> { AddRecordButton("Add missing payment", onAddPayment); draft.payments.forEach { PaymentEditor(it, draft.invoices, onPayment) } }
        RecordSection.BILLING -> { AddRecordButton("Add missing billing window", onAddWindow); draft.windows.forEach { WindowEditor(it, onWindow) } }
        RecordSection.ALLOCATIONS -> { AddRecordButton("Add payment allocation", onAddAllocation); draft.allocations.forEach { AllocationEditor(it, draft.windows, onAllocation, onRemoveAllocation) } }
        RecordSection.INVOICES -> { AddRecordButton("Add missing invoice", onAddInvoice); draft.invoices.forEach { InvoiceEditor(it, draft.windows, onInvoice) } }
        RecordSection.RECEIPTS -> { AddRecordButton("Add missing receipt", onAddReceipt); draft.receipts.forEach { ReceiptEditor(it, draft.payments, draft.invoices, onReceipt) } }
        RecordSection.ACCOUNTING -> draft.accounting.forEach { entry -> ReadOnlyRecord("${entry.transactionNumber} • ${entry.transactionType}", "${CurrencyUtils.format(entry.amount)} • ${entry.description}${if (entry.isReversed) " • REVERSED" else ""}") }
    }
}

@Composable private fun AddRecordButton(label:String,onClick:()->Unit){OutlinedButton(onClick=onClick,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Add,null);Spacer(Modifier.width(8.dp));Text(label)}}

@Composable private fun ProfileEditor(value: SubscriberEntity, onSave: (SubscriberEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("Identity and service", "${value.fullName}\n${value.phoneNumber}\n${value.subscriberEmail.ifBlank { "No linked email" }}\n${value.roomLabel} • ${value.status}", { editing = true })
    if (editing) {
        var name by remember(value) { mutableStateOf(value.fullName) }; var phone by remember(value) { mutableStateOf(value.phoneNumber) }
        var email by remember(value) { mutableStateOf(value.subscriberEmail) }; var room by remember(value) { mutableStateOf(value.roomLabel) }
        var status by remember(value) { mutableStateOf(value.status.name) }; var start by remember(value) { mutableStateOf(value.subscriptionStartDateMillis.toString()) }
        var billingDays by remember(value) { mutableStateOf(value.billingDurationDays.toString()) }; var notes by remember(value) { mutableStateOf(value.notes) }; var inactiveReason by remember(value) { mutableStateOf(value.inactiveReason) }; var archiveNote by remember(value) { mutableStateOf(value.archiveNote) }
        EditDialog("Edit subscriber and service", { editing = false }, {
            onSave(value.copy(fullName = name.trim(), phoneNumber = phone.trim(), subscriberEmail = email.trim(), roomLabel = room.trim(), status = runCatching { SubscriberStatus.valueOf(status.trim().uppercase()) }.getOrDefault(value.status), subscriptionStartDateMillis = start.toLongOrNull() ?: value.subscriptionStartDateMillis, billingDurationDays = billingDays.toIntOrNull() ?: value.billingDurationDays, notes = notes.trim(), inactiveReason = inactiveReason.trim(), archiveNote = archiveNote.trim())); editing = false
        }) {
            Field(name, { name = it }, "Full name"); Field(phone, { phone = it }, "Phone"); Field(email, { email = it }, "Google email"); Field(room, { room = it }, "Room/location")
            EnumPicker("Service status", status, SubscriberStatus.entries.map { it.name }, { status = it })
            DateValueField("Subscription start", start, { start = it }); Field(billingDays, { billingDays = it }, "Default subscription days"); Field(notes, { notes = it }, "Profile notes", 2)
            if (status == SubscriberStatus.INACTIVE.name) { Field(inactiveReason, { inactiveReason = it }, "Archive / termination reason"); Field(archiveNote, { archiveNote = it }, "Archive note", 2) }
        }
    }
}

@Composable private fun PaymentEditor(value: PaymentEntity, invoices: List<InvoiceEntity>, onSave: (PaymentEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("${CurrencyUtils.format(value.amount)} • ${value.method}", "${DateUtils.formatReadableDateWithYear(value.paidAt)} • ${value.reference.ifBlank { "No reference" }}${if (value.isVoided) " • VOID" else ""}", { editing = true })
    if (editing) {
        var amount by remember(value) { mutableStateOf(value.amount.toString()) }; var date by remember(value) { mutableStateOf(value.paidAt.toString()) }
        var method by remember(value) { mutableStateOf(value.method.name) }; var ref by remember(value) { mutableStateOf(value.reference) }; var notes by remember(value) { mutableStateOf(value.notes) }
        var invoiceId by remember(value) { mutableStateOf(value.invoiceId?.toString().orEmpty()) }; var confirmed by remember(value) { mutableStateOf(value.isConfirmed) }; var voided by remember(value) { mutableStateOf(value.isVoided) }; var voidReason by remember(value) { mutableStateOf(value.voidReason.orEmpty()) }
        var expected by remember(value) { mutableStateOf(value.expectedAmount.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var discountReason by remember(value) { mutableStateOf(value.discountReason) }
        var periodStart by remember(value) { mutableStateOf(value.periodStartMillis.toString()) }; var periodEnd by remember(value) { mutableStateOf(value.periodEndMillis.toString()) }; var cycleDays by remember(value) { mutableStateOf(value.cycleDays.toString()) }
        var carried by remember(value) { mutableStateOf(value.carriedBalanceBefore.toString()) }; var balanceAfter by remember(value) { mutableStateOf(value.balanceAfter.toString()) }
        EditDialog("Edit payment #${value.id}", { editing = false }, {
            val expectedAmount = expected.toDoubleOrNull() ?: value.expectedAmount
            val discountAmount = discount.toDoubleOrNull() ?: value.discountAmount
            onSave(value.copy(amount = amount.toDoubleOrNull() ?: value.amount, expectedAmount = expectedAmount, grossExpectedAmount = expectedAmount, discountAmount = discountAmount, discountReason = discountReason.trim(), netExpectedAmount = (expectedAmount - discountAmount).coerceAtLeast(0.0), paidAt = date.toLongOrNull() ?: value.paidAt, periodStartMillis = periodStart.toLongOrNull() ?: value.periodStartMillis, periodEndMillis = periodEnd.toLongOrNull() ?: value.periodEndMillis, cycleDays = cycleDays.toIntOrNull() ?: value.cycleDays, carriedBalanceBefore = carried.toDoubleOrNull() ?: value.carriedBalanceBefore, balanceAfter = balanceAfter.toDoubleOrNull() ?: value.balanceAfter, method = PaymentMethod.valueOf(method), reference = ref.trim(), notes = notes.trim(), invoiceId = invoiceId.toLongOrNull(), isConfirmed = confirmed, isVoided = voided, voidReason = voidReason.takeIf { voided }, reversedAt = if (voided) value.reversedAt ?: System.currentTimeMillis() else null)); editing = false
        }) {
            Field(amount, { amount = it }, "Amount received (ZMW)"); Field(expected, { expected = it }, "Expected charge"); Field(discount, { discount = it }, "Discount"); if ((discount.toDoubleOrNull() ?: 0.0) > 0) Field(discountReason, { discountReason = it }, "Discount reason")
            DateValueField("Payment date", date, { date = it }); DateValueField("Coverage start", periodStart, { periodStart = it }); DateValueField("Coverage end", periodEnd, { periodEnd = it }); Field(cycleDays, { cycleDays = it }, "Coverage days"); Field(carried, { carried = it }, "Balance before payment"); Field(balanceAfter, { balanceAfter = it }, "Balance after payment")
            EnumPicker("Method", method, PaymentMethod.entries.map { it.name }, { method = it }); Field(ref, { ref = it }, "Reference"); LabeledPicker("Linked invoice", invoiceId, listOf("" to "No invoice") + invoices.map { it.id.toString() to "${it.invoiceNumber} — ${CurrencyUtils.format(it.netAmount)}" }, { invoiceId = it }); Field(notes, { notes = it }, "Notes", 2)
            ToggleRow("Confirmed", confirmed) { confirmed = it }; ToggleRow("Void this payment", voided) { voided = it }; if (voided) Field(voidReason, { voidReason = it }, "Required void reason")
        }
    }
}

@Composable private fun WindowEditor(value: SubscriptionWindowEntity, onSave: (SubscriptionWindowEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("${DateUtils.billingPeriodLabel(value.startDateMillis, value.endDateMillis)}", "Charge ${CurrencyUtils.format(value.baseAmount)} • paid ${CurrencyUtils.format(value.amountPaid)} • balance ${CurrencyUtils.format(value.balance)} • ${value.source}${if (value.deletedAt != null) " • REMOVED" else ""}", { editing = true })
    if (editing) {
        var start by remember(value) { mutableStateOf(value.startDateMillis.toString()) }; var end by remember(value) { mutableStateOf(value.endDateMillis.toString()) }; var planName by remember(value) { mutableStateOf(value.planName) }; var duration by remember(value) { mutableStateOf(value.durationDays.toString()) }
        var base by remember(value) { mutableStateOf(value.baseAmount.toString()) }; var paid by remember(value) { mutableStateOf(value.amountPaid.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var source by remember(value) { mutableStateOf(value.source.name) }; var notes by remember(value) { mutableStateOf(value.sourceNotes) }; var removed by remember(value) { mutableStateOf(value.deletedAt != null) }
        EditDialog("Edit billing window #${value.id}", { editing = false }, {
            onSave(value.copy(planName = planName.trim(), startDateMillis = start.toLongOrNull() ?: value.startDateMillis, endDateMillis = end.toLongOrNull() ?: value.endDateMillis, durationDays = duration.toIntOrNull() ?: value.durationDays, baseAmount = base.toDoubleOrNull() ?: value.baseAmount, amountPaid = paid.toDoubleOrNull() ?: value.amountPaid, discountAmount = discount.toDoubleOrNull() ?: value.discountAmount, source = SubscriptionWindowSource.valueOf(source), sourceNotes = notes.trim(), deletedAt = if (removed) value.deletedAt ?: System.currentTimeMillis() else null)); editing = false
        }) {
            Field(planName, { planName = it }, "Plan / subscription name"); DateValueField("Coverage start", start, { start = it }); DateValueField("Coverage end", end, { end = it }); Field(duration, { duration = it }, "Duration days"); Field(base, { base = it }, "Charge amount"); Field(paid, { paid = it }, "Amount paid / covered"); Field(discount, { discount = it }, "Discount"); EnumPicker("Source", source, SubscriptionWindowSource.entries.map { it.name }, { source = it }); Field(notes, { notes = it }, "Reason / notes", 2); ToggleRow("Remove this window from balances and statements", removed) { removed = it }
        }
    }
}

@Composable private fun AllocationEditor(value: PaymentAllocationEntity, windows: List<SubscriptionWindowEntity>, onSave: (PaymentAllocationEntity) -> Unit, onRemove: (Long) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("${CurrencyUtils.format(value.amount)} • ${value.allocationType}", "Payment #${value.paymentId} → ${value.subscriptionWindowId?.let { "window #$it" } ?: "account credit"}", { editing = true })
    if (editing) {
        var amount by remember(value) { mutableStateOf(value.amount.toString()) }; var type by remember(value) { mutableStateOf(value.allocationType.name) }; var window by remember(value) { mutableStateOf(value.subscriptionWindowId?.toString().orEmpty()) }; var notes by remember(value) { mutableStateOf(value.notes) }
        EditDialog("Edit allocation #${value.id}", { editing = false }, { onSave(value.copy(amount = amount.toDoubleOrNull() ?: value.amount, allocationType = PaymentAllocationType.valueOf(type), subscriptionWindowId = window.toLongOrNull(), notes = notes.trim())); editing = false }, destructive = { onRemove(value.id); editing = false }) {
            Field(amount, { amount = it }, "Allocated amount"); EnumPicker("Allocation type", type, PaymentAllocationType.entries.map { it.name }, { type = it }); LabeledPicker("Billing window", window, listOf("" to "Account credit / no window") + windows.map { it.id.toString() to "${DateUtils.billingPeriodLabel(it.startDateMillis, it.endDateMillis)} — ${CurrencyUtils.format(it.baseAmount)}" }, { window = it }); Field(notes, { notes = it }, "Notes", 2)
        }
    }
}

@Composable private fun InvoiceEditor(value: InvoiceEntity, windows: List<SubscriptionWindowEntity>, onSave: (InvoiceEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("${value.invoiceNumber} • ${value.status}", "${CurrencyUtils.format(value.netAmount)} • balance ${CurrencyUtils.format(value.balance)} • ${DateUtils.billingPeriodLabel(value.billingPeriodStart, value.billingPeriodEnd)}${if (value.isVoided) " • VOID" else ""}", { editing = true })
    if (editing) {
        var gross by remember(value) { mutableStateOf(value.grossAmount.toString()) }; var discount by remember(value) { mutableStateOf(value.discountAmount.toString()) }; var credit by remember(value) { mutableStateOf(value.creditAmount.toString()) }; var tax by remember(value) { mutableStateOf(value.taxAmount.toString()) }; var start by remember(value) { mutableStateOf(value.billingPeriodStart.toString()) }; var end by remember(value) { mutableStateOf(value.billingPeriodEnd.toString()) }; var due by remember(value) { mutableStateOf(value.dueAt.toString()) }; var notes by remember(value) { mutableStateOf(value.notes) }; var voided by remember(value) { mutableStateOf(value.isVoided) }; var reason by remember(value) { mutableStateOf(value.voidReason.orEmpty()) }; var windowId by remember(value) { mutableStateOf(value.subscriptionWindowId?.toString().orEmpty()) }
        EditDialog("Edit ${value.invoiceNumber}", { editing = false }, {
            val g = gross.toDoubleOrNull() ?: value.grossAmount; val d = discount.toDoubleOrNull() ?: value.discountAmount; val c = credit.toDoubleOrNull() ?: value.creditAmount; val t = tax.toDoubleOrNull() ?: value.taxAmount; val net = (g-d-c+t).coerceAtLeast(0.0)
            onSave(value.copy(subscriptionWindowId=windowId.toLongOrNull(), grossAmount=g, discountAmount=d, creditAmount=c, taxAmount=t, netAmount=net, billingPeriodStart=start.toLongOrNull()?:value.billingPeriodStart, billingPeriodEnd=end.toLongOrNull()?:value.billingPeriodEnd, dueAt=due.toLongOrNull()?:value.dueAt, notes=notes.trim(), isVoided=voided, voidReason=reason.takeIf { voided }, reversedAt=if(voided) value.reversedAt?:System.currentTimeMillis() else null)); editing=false
        }) {
            LabeledPicker("Linked billing window", windowId, listOf("" to "No billing window") + windows.map { it.id.toString() to DateUtils.billingPeriodLabel(it.startDateMillis, it.endDateMillis) }, { windowId = it }); Field(gross,{gross=it},"Gross amount"); Field(discount,{discount=it},"Discount"); Field(credit,{credit=it},"Credit"); Field(tax,{tax=it},"Tax"); DateValueField("Period start",start,{start=it}); DateValueField("Period end",end,{end=it}); DateValueField("Due date",due,{due=it}); Field(notes,{notes=it},"Notes",2); ToggleRow("Void invoice",voided){voided=it}; if(voided) Field(reason,{reason=it},"Required void reason")
        }
    }
}

@Composable private fun ReceiptEditor(value: ReceiptEntity, payments: List<PaymentEntity>, invoices: List<InvoiceEntity>, onSave: (ReceiptEntity) -> Unit) {
    var editing by remember { mutableStateOf(false) }
    ReadOnlyRecord("${value.receiptNumber} • ${CurrencyUtils.format(value.amount)}", "Payment #${value.paymentId} • ${DateUtils.formatReadableDateWithYear(value.receivedAt)}${if(value.isVoided) " • VOID" else ""}", { editing=true })
    if(editing){ var paymentId by remember(value){mutableStateOf(value.paymentId.toString())}; var invoiceId by remember(value){mutableStateOf(value.invoiceId?.toString().orEmpty())}; var notes by remember(value){mutableStateOf(value.notes)}; var voided by remember(value){mutableStateOf(value.isVoided)}; var reason by remember(value){mutableStateOf(value.voidReason.orEmpty())}
        EditDialog("Edit ${value.receiptNumber}",{editing=false},{ onSave(value.copy(paymentId=paymentId.toLongOrNull()?:value.paymentId,invoiceId=invoiceId.toLongOrNull(),notes=notes.trim(),isVoided=voided,voidReason=reason.takeIf{voided},reversedAt=if(voided)value.reversedAt?:System.currentTimeMillis() else null)); editing=false }){
            LabeledPicker("Linked payment",paymentId,payments.map{it.id.toString() to "${DateUtils.formatReadableDateWithYear(it.paidAt)} — ${CurrencyUtils.format(it.amount)} — ${it.reference.ifBlank { it.method.name }}"},{paymentId=it}); LabeledPicker("Linked invoice",invoiceId,listOf("" to "No invoice")+invoices.map{it.id.toString() to "${it.invoiceNumber} — ${CurrencyUtils.format(it.netAmount)}"},{invoiceId=it}); Field(notes,{notes=it},"Receipt-only notes",2); ToggleRow("Void receipt",voided){voided=it}; if(voided) Field(reason,{reason=it},"Required void reason")
        }
    }
}

@Composable private fun SystemPreview(tab: Int, original: SubscriberRecordSnapshot?, draft: SubscriberRecordSnapshot, before: ReconciliationImpact?, after: ReconciliationImpact?) {
    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when(tab){
            0 -> { ImpactComparison(before,after); if(original!=null){HorizontalDivider(); ChangeSummary(original,draft)} }
            1 -> { Text("Subscriber statement preview",fontWeight=FontWeight.Bold); Text(draft.windows.filter{it.deletedAt==null}.sortedBy{it.startDateMillis}.joinToString("\n"){"${DateUtils.billingPeriodLabel(it.startDateMillis,it.endDateMillis)}  Charge ${CurrencyUtils.format(it.baseAmount)}  Paid ${CurrencyUtils.format(it.amountPaid)}  Balance ${CurrencyUtils.format(it.balance)}"}.ifBlank{"No billing periods"}); HorizontalDivider(); Text(draft.payments.filter{!it.isVoided}.sortedByDescending{it.paidAt}.joinToString("\n"){"${DateUtils.formatReadableDateWithYear(it.paidAt)}  Payment ${CurrencyUtils.format(it.amount)}  ${it.method}"}.ifBlank{"No payments"}) }
            2 -> { Text("Receipt and document preview",fontWeight=FontWeight.Bold); draft.receipts.filter{!it.isVoided}.forEach{ Text("${it.receiptNumber}\n${draft.subscriber.fullName} • ${CurrencyUtils.format(it.amount)} • ${it.method}\n${DateUtils.formatReadableDateWithYear(it.receivedAt)} • Ref ${it.reference.ifBlank{"—"}}",fontFamily=FontFamily.Monospace); HorizontalDivider() }; if(draft.receipts.none{!it.isVoided})Text("No valid receipts") }
            else -> { Text("Internal ledger preview",fontWeight=FontWeight.Bold); draft.accounting.forEach{ Text("${it.transactionNumber}  ${it.transactionType}  ${CurrencyUtils.format(it.amount)}${if(it.isReversed)"  REVERSED" else ""}\n${it.description}"); HorizontalDivider() } }
        }
    } }
}

@Composable private fun ChangeSummary(before:SubscriberRecordSnapshot,after:SubscriberRecordSnapshot){
    Text("Staged record changes",fontWeight=FontWeight.Bold)
    val changes=buildList{
        if(before.subscriber!=after.subscriber)add("Profile or service details changed")
        addEntityChanges("payment",before.payments,after.payments){it.id}
        addEntityChanges("billing window",before.windows,after.windows){it.id}
        addEntityChanges("allocation",before.allocations,after.allocations){it.id}
        addEntityChanges("invoice",before.invoices,after.invoices){it.id}
        addEntityChanges("receipt",before.receipts,after.receipts){it.id}
    }
    if(changes.isEmpty())Text("No changes staged") else changes.forEach{Text("• $it")}
}
private fun <T> MutableList<String>.addEntityChanges(label:String,before:List<T>,after:List<T>,id:(T)->Long){
    val old=before.associateBy(id);val next=after.associateBy(id)
    next.forEach{(key,value)->when{key !in old->add("Added $label");old[key]!=value->add("Changed $label #$key")}}
    old.keys.filter{it !in next}.forEach{add("Removed $label #$it")}
}

@Composable private fun ImpactComparison(before:ReconciliationImpact?,after:ReconciliationImpact?){ Text("Admin dashboard impact",fontWeight=FontWeight.Bold); if(before==null||after==null)return; listOf("Confirmed income" to (before.confirmedPayments to after.confirmedPayments),"Billing balance" to (before.storedWindowBalance to after.storedWindowBalance),"Invoice balance" to (before.invoiceBalance to after.invoiceBalance),"Receipts total" to (before.receiptTotal to after.receiptTotal)).forEach{(label,v)-> Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label); Text("${CurrencyUtils.format(v.first)} → ${CurrencyUtils.format(v.second)}",fontWeight=FontWeight.SemiBold)} }; Text("Coverage end: ${before.nextCoverageEnd?.let(DateUtils::formatReadableDateWithYear)?:"None"} → ${after.nextCoverageEnd?.let(DateUtils::formatReadableDateWithYear)?:"None"}") }

@Composable private fun ReadOnlyRecord(title:String,body:String,onEdit:(()->Unit)?=null){ Card(Modifier.fillMaxWidth(),border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)){ Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){ Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(title,fontWeight=FontWeight.SemiBold); if(onEdit!=null)TextButton(onClick=onEdit){Text("Edit")}}; Text(body,style=MaterialTheme.typography.bodySmall) } } }

@Composable private fun EditDialog(title:String,onDismiss:()->Unit,onSave:()->Unit,destructive:(()->Unit)?=null,content:@Composable ColumnScope.()->Unit){ AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={Column(Modifier.heightIn(max=560.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){content()}},confirmButton={Button(onClick=onSave){Text("Stage change")}},dismissButton={Row{if(destructive!=null)TextButton(onClick=destructive){Text("Remove",color=MaterialTheme.colorScheme.error)};TextButton(onClick=onDismiss){Text("Cancel")}}}) }
@Composable private fun Field(value:String,onChange:(String)->Unit,label:String,minLines:Int=1){OutlinedTextField(value,onChange,Modifier.fillMaxWidth(),label={Text(label)},minLines=minLines)}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun EnumPicker(label:String,value:String,options:List<String>,onChange:(String)->Unit){var open by remember{mutableStateOf(false)};ExposedDropdownMenuBox(open,{open=!open}){OutlinedTextField(value,{},Modifier.menuAnchor().fillMaxWidth(),readOnly=true,label={Text(label)},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(open)});ExposedDropdownMenu(open,{open=false}){options.forEach{DropdownMenuItem({Text(it.ifBlank{"None"})},{onChange(it);open=false})}}}}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun LabeledPicker(label:String,value:String,options:List<Pair<String,String>>,onChange:(String)->Unit){var open by remember{mutableStateOf(false)};val shown=options.firstOrNull{it.first==value}?.second?:"Select";ExposedDropdownMenuBox(open,{open=!open}){OutlinedTextField(shown,{},Modifier.menuAnchor().fillMaxWidth(),readOnly=true,label={Text(label)},trailingIcon={ExposedDropdownMenuDefaults.TrailingIcon(open)});ExposedDropdownMenu(open,{open=false}){options.forEach{option->DropdownMenuItem({Text(option.second)},{onChange(option.first);open=false})}}}}
@Composable private fun ToggleRow(label:String,value:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label,Modifier.padding(top=12.dp));Switch(value,onChange)}}
@OptIn(ExperimentalMaterial3Api::class) @Composable private fun DateValueField(label:String,value:String,onChange:(String)->Unit){var show by remember{mutableStateOf(false)};val millis=value.toLongOrNull();OutlinedButton(onClick={show=true},Modifier.fillMaxWidth()){Text("$label: ${millis?.let(DateUtils::formatReadableDateWithYear)?:"Not set"}")};if(show){val picker=rememberDatePickerState(initialSelectedDateMillis=millis);DatePickerDialog({show=false},{TextButton(onClick={picker.selectedDateMillis?.let{onChange(it.toString())};show=false}){Text("Use date")}}){DatePicker(picker)}}}
@Composable private fun ApplyConfirmationDialog(subscriberName:String,onDismiss:()->Unit,onConfirm:()->Unit){var typed by remember{mutableStateOf("")};AlertDialog(onDismissRequest=onDismiss,title={Text("Apply reconciliation everywhere?")},text={Column(verticalArrangement=Arrangement.spacedBy(10.dp)){Text("This atomically updates $subscriberName across admin records, subscriber sync, statements, receipts, balances and the accounting ledger. A complete undo snapshot will be retained.");Text("Type APPLY to continue.");Field(typed,{typed=it},"Confirmation")}},confirmButton={Button(onClick=onConfirm,enabled=typed=="APPLY"){Text("Apply all changes")}},dismissButton={TextButton(onClick=onDismiss){Text("Cancel")}})}

private fun sectionSummary(section:RecordSection,d:SubscriberRecordSnapshot)=when(section){RecordSection.PROFILE->"Identity, contacts, service status and start date";RecordSection.PAYMENTS->"${d.payments.count{!it.isVoided}} active • ${CurrencyUtils.format(d.payments.filter{!it.isVoided}.sumOf{it.amount})}";RecordSection.BILLING->"${d.windows.count{it.deletedAt==null}} active • ${CurrencyUtils.format(d.windows.filter{it.deletedAt==null}.sumOf{it.balance})} balance";RecordSection.ALLOCATIONS->"${d.allocations.size} links between money and coverage";RecordSection.INVOICES->"${d.invoices.count{!it.isVoided}} active • ${CurrencyUtils.format(d.invoices.filter{!it.isVoided}.sumOf{it.balance})} outstanding";RecordSection.RECEIPTS->"${d.receipts.count{!it.isVoided}} valid proof-of-payment documents";RecordSection.ACCOUNTING->"${d.accounting.count{!it.isReversed}} active journal entries; derived automatically"}
private fun sectionIcon(section:RecordSection)=when(section){RecordSection.PROFILE->Icons.Default.Person;RecordSection.PAYMENTS->Icons.Default.Payments;RecordSection.BILLING->Icons.Default.DateRange;RecordSection.ALLOCATIONS->Icons.Default.AccountTree;RecordSection.INVOICES->Icons.Default.RequestQuote;RecordSection.RECEIPTS->Icons.Default.ReceiptLong;RecordSection.ACCOUNTING->Icons.Default.Balance}
