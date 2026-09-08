package com.leo.subtrackbh.feature.accounting.reconciliation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.data.repository.ReconciliationImpact
import com.leo.subtrackbh.core.data.repository.SubscriberRecordSnapshot
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils

private enum class PreviewDocument(val title: String) {
    ADJUSTMENT_MEMO("Adjustment memo"),
    ACCOUNT_STATEMENT("Account statement"),
    SALES_INVOICE("Sales invoice"),
    OFFICIAL_RECEIPT("Official receipt"),
    JOURNAL_VOUCHER("Journal voucher")
}

private data class StatementLine(
    val date: Long,
    val particulars: String,
    val debit: Double = 0.0,
    val credit: Double = 0.0,
    val balance: Double = 0.0
)

@Composable
internal fun AccountingDocumentPreviewGallery(
    original: SubscriberRecordSnapshot?,
    draft: SubscriberRecordSnapshot,
    before: ReconciliationImpact?,
    after: ReconciliationImpact?
) {
    var selected by remember { mutableStateOf(PreviewDocument.ADJUSTMENT_MEMO) }
    var invoiceId by remember(draft.invoices) { mutableStateOf(draft.invoices.firstOrNull { !it.isVoided }?.id) }
    var receiptId by remember(draft.receipts) { mutableStateOf(draft.receipts.firstOrNull { !it.isVoided }?.id) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Accounting document previews", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text("These are formatted proofs of the staged posting. They remain marked DRAFT until the reconciliation batch is posted.", style = MaterialTheme.typography.bodySmall)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PreviewDocument.entries.forEach { document ->
                FilterChip(
                    selected = selected == document,
                    onClick = { selected = document },
                    label = { Text(document.title) }
                )
            }
        }

        when (selected) {
            PreviewDocument.ADJUSTMENT_MEMO -> ReconciliationAdjustmentMemo(original, draft, before, after)
            PreviewDocument.ACCOUNT_STATEMENT -> AccountStatementDocument(draft)
            PreviewDocument.SALES_INVOICE -> {
                val invoices = draft.invoices.filter { !it.isVoided && it.deletedAt == null }.sortedByDescending { it.issuedAt }
                DocumentSelector(
                    records = invoices.map { it.id to "${it.invoiceNumber} · ${CurrencyUtils.format(it.netAmount)}" },
                    selectedId = invoiceId,
                    onSelect = { invoiceId = it }
                )
                invoices.firstOrNull { it.id == invoiceId }?.let { SalesInvoiceDocument(draft, it) }
                    ?: EmptyDocument("No valid sales invoice is staged for this subscriber.")
            }
            PreviewDocument.OFFICIAL_RECEIPT -> {
                val receipts = draft.receipts.filter { !it.isVoided && it.deletedAt == null }.sortedByDescending { it.receivedAt }
                DocumentSelector(
                    records = receipts.map { it.id to "${it.receiptNumber} · ${CurrencyUtils.format(it.amount)}" },
                    selectedId = receiptId,
                    onSelect = { receiptId = it }
                )
                receipts.firstOrNull { it.id == receiptId }?.let { OfficialReceiptDocument(draft, it) }
                    ?: EmptyDocument("No valid official receipt is staged for this subscriber.")
            }
            PreviewDocument.JOURNAL_VOUCHER -> JournalVoucherDocument(draft)
        }
    }
}

@Composable
private fun DocumentSelector(records: List<Pair<Long, String>>, selectedId: Long?, onSelect: (Long) -> Unit) {
    if (records.size <= 1) return
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        records.forEach { (id, label) ->
            AssistChip(onClick = { onSelect(id) }, label = { Text(label) }, leadingIcon = {
                if (id == selectedId) Text("✓")
            })
        }
    }
}

@Composable
private fun DocumentPage(
    title: String,
    documentNumber: String,
    documentDate: Long = System.currentTimeMillis(),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White, contentColor = Color(0xFF17212B)),
        border = BorderStroke(1.dp, Color(0xFFB7C0C8)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text("SUBTRACK BH", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text("Lusaka, Zambia", style = MaterialTheme.typography.bodySmall)
                    Text("Currency: Zambian Kwacha (ZMW)", style = MaterialTheme.typography.bodySmall)
                }
                Surface(color = Color(0xFFFFE6A6), contentColor = Color(0xFF6B4E00)) {
                    Text("DRAFT PREVIEW", Modifier.padding(horizontal = 8.dp, vertical = 5.dp), fontWeight = FontWeight.Bold)
                }
            }
            HorizontalDivider(color = Color(0xFF17212B))
            Text(title.uppercase(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            KeyValue("Document no.", documentNumber)
            KeyValue("Document date", DateUtils.formatReadableDateWithYear(documentDate))
            HorizontalDivider(color = Color(0xFFCDD3D8))
            content()
            Spacer(Modifier.height(6.dp))
            HorizontalDivider(color = Color(0xFFCDD3D8))
            Text("Computer-generated preview · Not valid until the reconciliation batch is posted", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ReconciliationAdjustmentMemo(
    original: SubscriberRecordSnapshot?,
    draft: SubscriberRecordSnapshot,
    before: ReconciliationImpact?,
    after: ReconciliationImpact?
) = DocumentPage("Reconciliation adjustment memo", "RECON-DRAFT-${draft.subscriber.id}") {
    KeyValue("Subscriber account", draft.subscriber.fullName)
    KeyValue("Account reference", draft.subscriber.remoteId ?: "Local subscriber ${draft.subscriber.id}")
    KeyValue("Service location", draft.subscriber.roomLabel)
    KeyValue("Posting status", "UNPOSTED")
    Spacer(Modifier.height(4.dp))
    Text("PROPOSED CONTROL TOTALS", fontWeight = FontWeight.Bold)
    DocumentAmountRow("Cash receipts recognised", before?.confirmedPayments, after?.confirmedPayments)
    DocumentAmountRow("Subscriber ledger balance", before?.storedWindowBalance, after?.storedWindowBalance)
    DocumentAmountRow("Accounts receivable", before?.invoiceBalance, after?.invoiceBalance)
    DocumentAmountRow("Official receipts issued", before?.receiptTotal, after?.receiptTotal)
    Spacer(Modifier.height(4.dp))
    Text("SOURCE RECORD MOVEMENT", fontWeight = FontWeight.Bold)
    val changes = accountingChangeLines(original, draft)
    if (changes.isEmpty()) Text("No source-record adjustments staged.") else changes.forEach { Text("• $it") }
    Spacer(Modifier.height(8.dp))
    SignatureLines("Prepared by", "Reviewed and posted by")
}

@Composable
private fun AccountStatementDocument(draft: SubscriberRecordSnapshot) {
    val lines = statementLines(draft)
    DocumentPage("Subscriber account statement", "STMT-DRAFT-${draft.subscriber.id}") {
        KeyValue("Account holder", draft.subscriber.fullName)
        KeyValue("Telephone", draft.subscriber.phoneNumber.ifBlank { "Not recorded" })
        KeyValue("Service location", draft.subscriber.roomLabel)
        KeyValue("Service status", accountingLabel(draft.subscriber.status.name))
        Spacer(Modifier.height(4.dp))
        StatementHeader()
        lines.forEach { StatementRowView(it) }
        HorizontalDivider(color = Color(0xFF17212B))
        val closing = lines.lastOrNull()?.balance ?: 0.0
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("CLOSING BALANCE", fontWeight = FontWeight.Black)
            Text(CurrencyUtils.format(closing), fontWeight = FontWeight.Black)
        }
        KeyValue("Service paid through", draft.windows.filter { it.deletedAt == null }.maxOfOrNull { it.endDateMillis }?.let(DateUtils::formatReadableDateWithYear) ?: "No active service period")
    }
}

@Composable
private fun SalesInvoiceDocument(draft: SubscriberRecordSnapshot, invoice: InvoiceEntity) =
    DocumentPage("Sales invoice", invoice.invoiceNumber, invoice.issuedAt) {
        KeyValue("Bill to", draft.subscriber.fullName)
        KeyValue("Service location", draft.subscriber.roomLabel)
        KeyValue("Billing period", DateUtils.billingPeriodLabel(invoice.billingPeriodStart, invoice.billingPeriodEnd))
        KeyValue("Payment due", DateUtils.formatReadableDateWithYear(invoice.dueAt))
        KeyValue("Invoice status", accountingLabel(invoice.status.name))
        Spacer(Modifier.height(4.dp))
        InvoiceLine("Subscription service", invoice.grossAmount)
        if (invoice.discountAmount > 0) InvoiceLine("Less: discount", -invoice.discountAmount)
        if (invoice.creditAmount > 0) InvoiceLine("Less: credit applied", -invoice.creditAmount)
        if (invoice.taxAmount > 0) InvoiceLine("Tax", invoice.taxAmount)
        HorizontalDivider(color = Color(0xFF17212B))
        InvoiceLine("INVOICE TOTAL", invoice.netAmount, true)
        InvoiceLine("Payments applied", -invoice.amountPaid)
        InvoiceLine("AMOUNT DUE", invoice.balance, true)
        if (invoice.notes.isNotBlank()) KeyValue("Narration", invoice.notes)
    }

@Composable
private fun OfficialReceiptDocument(draft: SubscriberRecordSnapshot, receipt: ReceiptEntity) {
    val payment = draft.payments.firstOrNull { it.id == receipt.paymentId }
    val coverage = draft.allocations.filter { it.paymentId == receipt.paymentId }.mapNotNull { allocation ->
        allocation.subscriptionWindowId?.let { id -> draft.windows.firstOrNull { it.id == id && it.deletedAt == null } }
    }.distinctBy { it.id }
    DocumentPage("Official receipt", receipt.receiptNumber, receipt.receivedAt) {
        KeyValue("Received from", draft.subscriber.fullName)
        KeyValue("Amount received", CurrencyUtils.format(receipt.amount))
        KeyValue("Payment channel", accountingLabel(receipt.method.name))
        KeyValue("Transaction reference", receipt.reference.ifBlank { "Not recorded" })
        KeyValue("Received by", receipt.receivedBy)
        KeyValue("Verification status", if (payment?.isConfirmed == true) "CONFIRMED" else "PENDING VERIFICATION")
        if (coverage.isNotEmpty()) {
            KeyValue("Applied to", coverage.joinToString { DateUtils.billingPeriodLabel(it.startDateMillis, it.endDateMillis) })
        }
        receipt.invoiceId?.let { id -> draft.invoices.firstOrNull { it.id == id && !it.isVoided }?.let { KeyValue("Invoice settled", it.invoiceNumber) } }
        if (receipt.notes.isNotBlank()) KeyValue("Narration", receipt.notes)
        Spacer(Modifier.height(8.dp))
        SignatureLines("Received by", "Authorised by")
    }
}

@Composable
private fun JournalVoucherDocument(draft: SubscriberRecordSnapshot) =
    DocumentPage("General journal posting voucher", "JV-DRAFT-${draft.subscriber.id}") {
        KeyValue("Subscriber account", draft.subscriber.fullName)
        KeyValue("Posting status", "UNPOSTED")
        Spacer(Modifier.height(4.dp))
        JournalHeader()
        draft.accounting.forEach { entry ->
            JournalRow(entry)
        }
        if (draft.accounting.isEmpty()) Text("No journal entries are currently linked to this subscriber.")
        HorizontalDivider(color = Color(0xFF17212B))
        val total = draft.accounting.filter { !it.isReversed }.sumOf { it.amount }
        Row(Modifier.fillMaxWidth()) {
            Text("TOTALS", Modifier.weight(2.2f), fontWeight = FontWeight.Black)
            Text(CurrencyUtils.format(total), Modifier.weight(1f), fontWeight = FontWeight.Black)
            Text(CurrencyUtils.format(total), Modifier.weight(1f), fontWeight = FontWeight.Black)
        }
        Text("Debits and credits must agree before posting.", style = MaterialTheme.typography.bodySmall)
        SignatureLines("Prepared by", "Approved by")
    }

@Composable
private fun EmptyDocument(message: String) = DocumentPage("Accounting document", "NOT-AVAILABLE") { Text(message) }

@Composable private fun KeyValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(0.9f), fontWeight = FontWeight.SemiBold)
        Text(value, Modifier.weight(1.4f))
    }
}

@Composable private fun DocumentAmountRow(label: String, before: Double?, after: Double?) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1.5f))
        Text(before?.let(CurrencyUtils::format) ?: "—", Modifier.weight(0.8f))
        Text("→", Modifier.width(24.dp), fontWeight = FontWeight.Bold)
        Text(after?.let(CurrencyUtils::format) ?: "—", Modifier.weight(0.8f), fontWeight = FontWeight.Bold)
    }
}

@Composable private fun InvoiceLine(label: String, amount: Double, strong: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (strong) FontWeight.Black else FontWeight.Normal)
        Text(CurrencyUtils.format(amount), fontWeight = if (strong) FontWeight.Black else FontWeight.Normal)
    }
}

@Composable private fun StatementHeader() {
    Row(Modifier.fillMaxWidth()) {
        Text("DATE", Modifier.weight(0.8f), fontWeight = FontWeight.Bold)
        Text("PARTICULARS", Modifier.weight(1.5f), fontWeight = FontWeight.Bold)
        Text("DEBIT", Modifier.weight(0.8f), fontWeight = FontWeight.Bold)
        Text("CREDIT", Modifier.weight(0.8f), fontWeight = FontWeight.Bold)
        Text("BALANCE", Modifier.weight(0.9f), fontWeight = FontWeight.Bold)
    }
    HorizontalDivider(color = Color(0xFF17212B))
}

@Composable private fun StatementRowView(line: StatementLine) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(DateUtils.formatDate(line.date), Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall)
        Text(line.particulars, Modifier.weight(1.5f), style = MaterialTheme.typography.bodySmall)
        Text(if (line.debit > 0) CurrencyUtils.format(line.debit) else "—", Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall)
        Text(if (line.credit > 0) CurrencyUtils.format(line.credit) else "—", Modifier.weight(0.8f), style = MaterialTheme.typography.bodySmall)
        Text(CurrencyUtils.format(line.balance), Modifier.weight(0.9f), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun JournalHeader() {
    Row(Modifier.fillMaxWidth()) {
        Text("ACCOUNT / NARRATION", Modifier.weight(2.2f), fontWeight = FontWeight.Bold)
        Text("DEBIT", Modifier.weight(1f), fontWeight = FontWeight.Bold)
        Text("CREDIT", Modifier.weight(1f), fontWeight = FontWeight.Bold)
    }
    HorizontalDivider(color = Color(0xFF17212B))
}

@Composable private fun JournalRow(entry: AccountingTransactionEntity) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text("Account #${entry.debitAccountId}", Modifier.weight(2.2f))
            Text(if (!entry.isReversed) CurrencyUtils.format(entry.amount) else "—", Modifier.weight(1f))
            Text("—", Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth()) {
            Text("    Account #${entry.creditAccountId}", Modifier.weight(2.2f))
            Text("—", Modifier.weight(1f))
            Text(if (!entry.isReversed) CurrencyUtils.format(entry.amount) else "—", Modifier.weight(1f))
        }
        Text("${entry.transactionNumber} · ${entry.description}${if (entry.isReversed) " · REVERSED" else ""}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable private fun SignatureLines(left: String, right: String) {
    Spacer(Modifier.height(18.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Text("____________________\n$left", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text("____________________\n$right", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    }
}

private fun statementLines(snapshot: SubscriberRecordSnapshot): List<StatementLine> {
    data class Raw(val date: Long, val order: Int, val text: String, val debit: Double, val credit: Double)
    val raw = buildList {
        snapshot.windows.filter { it.deletedAt == null }.forEach {
            add(Raw(it.startDateMillis, 0, "Subscription charge · ${it.planName}", (it.baseAmount - it.discountAmount).coerceAtLeast(0.0), 0.0))
        }
        snapshot.payments.filter { it.isConfirmed && !it.isVoided && it.deletedAt == null }.forEach {
            add(Raw(it.paidAt, 1, "Cash receipt · ${accountingLabel(it.method.name)}", 0.0, it.amount))
        }
    }.sortedWith(compareBy<Raw> { it.date }.thenBy { it.order })
    var balance = 0.0
    return raw.map {
        balance += it.debit - it.credit
        StatementLine(it.date, it.text, it.debit, it.credit, balance)
    }
}

private fun accountingChangeLines(before: SubscriberRecordSnapshot?, after: SubscriberRecordSnapshot): List<String> {
    if (before == null) return listOf("Loaded proposed subscriber record set")
    return buildList {
        if (before.subscriber != after.subscriber) add("Subscriber master record or service status amended")
        entityMovement("cash receipt", before.payments, after.payments) { it.id }
        entityMovement("subscription charge", before.windows, after.windows) { it.id }
        entityMovement("cash application", before.allocations, after.allocations) { it.id }
        entityMovement("sales invoice", before.invoices, after.invoices) { it.id }
        entityMovement("official receipt", before.receipts, after.receipts) { it.id }
    }
}

private fun <T> MutableList<String>.entityMovement(label: String, before: List<T>, after: List<T>, id: (T) -> Long) {
    val old = before.associateBy(id)
    val next = after.associateBy(id)
    next.forEach { (key, value) ->
        when {
            key !in old -> add("Added $label")
            old[key] != value -> add("Amended $label #$key")
        }
    }
    old.keys.filter { it !in next }.forEach { add("Deleted $label #$it") }
}

internal fun accountingLabel(value: String): String = value
    .replace('_', ' ')
    .lowercase()
    .replaceFirstChar { it.uppercase() }
