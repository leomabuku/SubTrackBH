package com.leo.subtrackbh.core.data.repository

import androidx.room.withTransaction
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.domain.billing.SubscriptionLedger
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.RecordIds
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SubscriberRecordSnapshot(
    val subscriber: SubscriberEntity,
    val payments: List<PaymentEntity>,
    val windows: List<SubscriptionWindowEntity>,
    val allocations: List<PaymentAllocationEntity>,
    val invoices: List<InvoiceEntity>,
    val receipts: List<ReceiptEntity>,
    val accounting: List<AccountingTransactionEntity>
)

@Serializable
data class ReconciliationImpact(
    val confirmedPayments: Double,
    val storedWindowBalance: Double,
    val invoiceBalance: Double,
    val receiptTotal: Double,
    val nextCoverageEnd: Long?,
    val activePaymentCount: Int,
    val activeWindowCount: Int,
    val statementLines: Int,
    val ledgerEntries: Int
)

class RecordReconciliationRepository(private val db: AppDatabase) {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    suspend fun load(subscriberId: Long): SubscriberRecordSnapshot {
        val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
        return SubscriberRecordSnapshot(
            subscriber = subscriber,
            payments = db.paymentDao().getBySubscriber(subscriberId).filter { it.deletedAt == null },
            windows = db.subscriptionWindowDao().getBySubscriber(subscriberId).filter { it.deletedAt == null },
            allocations = db.paymentAllocationDao().getBySubscriber(subscriberId).filter { it.deletedAt == null },
            invoices = db.invoiceDao().getBySubscriber(subscriberId).first().filter { it.deletedAt == null },
            receipts = db.receiptDao().getBySubscriber(subscriberId).first().filter { it.deletedAt == null },
            accounting = db.accountingTransactionDao().getBySubscriber(subscriberId).first().filter { it.deletedAt == null }
        )
    }

    fun impact(snapshot: SubscriberRecordSnapshot): ReconciliationImpact {
        val payments = snapshot.payments.filter { it.isConfirmed && !it.isVoided && it.deletedAt == null }
        val windows = snapshot.windows.filter { it.deletedAt == null }
        val invoices = snapshot.invoices.filter { !it.isVoided && it.deletedAt == null }
        val receipts = snapshot.receipts.filter { !it.isVoided && it.deletedAt == null }
        return ReconciliationImpact(
            confirmedPayments = payments.sumOf { it.amount },
            storedWindowBalance = windows.sumOf { it.balance },
            invoiceBalance = invoices.sumOf { it.balance },
            receiptTotal = receipts.sumOf { it.amount },
            nextCoverageEnd = windows.maxOfOrNull { it.endDateMillis },
            activePaymentCount = payments.size,
            activeWindowCount = windows.size,
            statementLines = windows.size + payments.size,
            ledgerEntries = snapshot.accounting.count { !it.isReversed && it.deletedAt == null }
        )
    }

    /** Recalculates every derived record shown by admin/subscriber previews before applying. */
    fun normalize(draft: SubscriberRecordSnapshot, now: Long = System.currentTimeMillis()): SubscriberRecordSnapshot {
        require(draft.payments.all { it.subscriberId == draft.subscriber.id })
        require(draft.windows.all { it.subscriberId == draft.subscriber.id })
        require(draft.allocations.all { it.subscriberId == draft.subscriber.id })
        require(draft.invoices.all { it.subscriberId == draft.subscriber.id })
        require(draft.receipts.all { it.subscriberId == draft.subscriber.id })
        require(draft.payments.all { it.amount >= 0.0 }) { "Payment amounts cannot be negative" }
        require(draft.payments.all { it.expectedAmount >= 0.0 && it.discountAmount >= 0.0 && it.discountAmount <= it.expectedAmount }) { "Payment charge or discount is invalid" }
        require(draft.payments.all { it.periodEndMillis >= it.periodStartMillis && it.cycleDays > 0 }) { "Payment coverage dates or duration are invalid" }
        require(draft.payments.filter { it.isVoided }.all { !it.voidReason.isNullOrBlank() }) { "Every voided payment needs a reason" }
        require(draft.windows.all { it.baseAmount >= 0.0 && it.endDateMillis >= it.startDateMillis }) { "Billing window dates or amount are invalid" }
        require(draft.windows.filter { it.deletedAt != null }.all { it.sourceNotes.isNotBlank() }) { "Every removed billing window needs a reason in its notes" }
        require(draft.allocations.all { it.amount >= 0.0 }) { "Allocation amounts cannot be negative" }
        require(draft.invoices.filter { it.isVoided }.all { !it.voidReason.isNullOrBlank() }) { "Every voided invoice needs a reason" }
        require(draft.receipts.filter { it.isVoided }.all { !it.voidReason.isNullOrBlank() }) { "Every voided receipt needs a reason" }
        require(draft.subscriber.billingDurationDays > 0) { "Default subscription days must be greater than zero" }
        require(draft.subscriber.status != SubscriberStatus.INACTIVE || draft.subscriber.inactiveReason.isNotBlank()) { "Archived subscribers need a reason" }

        val paymentIds = draft.payments.map { it.id }.toSet()
        val windowIds = draft.windows.map { it.id }.toSet()
        val invoiceIds = draft.invoices.map { it.id }.toSet()
        require(draft.allocations.all { it.paymentId in paymentIds }) { "Every allocation must refer to a payment" }
        require(draft.allocations.all { it.subscriptionWindowId == null || it.subscriptionWindowId in windowIds }) { "Allocation refers to a missing billing window" }
        require(draft.payments.all { it.invoiceId == null || it.invoiceId in invoiceIds }) { "Payment refers to a missing invoice" }
        require(draft.invoices.all { it.subscriptionWindowId == null || it.subscriptionWindowId in windowIds }) { "Invoice refers to a missing billing window" }
        require(draft.receipts.all { it.paymentId in paymentIds }) { "Every receipt must refer to an existing payment" }
        require(draft.receipts.all { it.invoiceId == null || it.invoiceId in invoiceIds }) { "Receipt refers to a missing invoice" }

        val allocationsByWindow = draft.allocations.groupBy { it.subscriptionWindowId }
        val allocationsByPayment = draft.allocations.groupBy { it.paymentId }
        draft.payments.forEach { payment ->
            val allocated = allocationsByPayment[payment.id].orEmpty().sumOf { it.amount }
            require(allocated <= payment.amount + 0.005) { "Payment ${payment.id} allocates more than its amount" }
        }
        val payments = draft.payments.map { payment ->
            payment.copy(
                grossExpectedAmount = payment.expectedAmount,
                netExpectedAmount = (payment.expectedAmount - payment.discountAmount).coerceAtLeast(0.0),
                oldExpiryDateMillis = payment.periodStartMillis,
                newExpiryDateMillis = payment.periodEndMillis,
                periodLabel = DateUtils.billingPeriodLabel(payment.periodStartMillis, payment.periodEndMillis),
                reversedAt = if (payment.isVoided) payment.reversedAt ?: now else null,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        }

        val windows = draft.windows.map { window ->
            if (window.deletedAt != null) window.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) else {
                val allocated = allocationsByWindow[window.id]?.sumOf { it.amount } ?: window.amountPaid
                SubscriptionLedger.withCalculatedStatuses(
                    window.copy(amountPaid = allocated, syncStatus = SyncState.PENDING_SYNC, updatedAt = now), now
                )
            }
        }
        val activePayments = payments.filter { it.isConfirmed && !it.isVoided && it.deletedAt == null }
        val invoices = draft.invoices.map { invoice ->
            val linkedPayments = activePayments.filter { it.invoiceId == invoice.id }
            val paid = (if (linkedPayments.isEmpty()) invoice.amountPaid else linkedPayments.sumOf { it.amount })
                .coerceAtMost(invoice.netAmount)
            val balance = (invoice.netAmount - paid).coerceAtLeast(0.0)
            invoice.copy(
                amountPaid = paid,
                balance = balance,
                status = when {
                    invoice.isVoided -> InvoiceStatus.CANCELLED
                    balance <= 0.005 -> InvoiceStatus.PAID
                    paid > 0.0 -> InvoiceStatus.PARTIAL
                    now > invoice.dueAt -> InvoiceStatus.OVERDUE
                    else -> InvoiceStatus.ISSUED
                },
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        }
        val paymentMap = payments.associateBy { it.id }
        val receipts = draft.receipts.map { receipt ->
            val payment = paymentMap[receipt.paymentId]
            if (payment == null) receipt else receipt.copy(
                amount = payment.amount,
                method = payment.method,
                reference = payment.reference,
                receivedAt = payment.paidAt,
                isVoided = receipt.isVoided || payment.isVoided,
                voidReason = if (receipt.isVoided) receipt.voidReason else payment.voidReason,
                reversedAt = when {
                    receipt.isVoided -> receipt.reversedAt ?: now
                    payment.isVoided -> payment.reversedAt
                    else -> null
                },
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        }
        val invoiceMap = invoices.associateBy { it.id }
        val accounting = draft.accounting.map { entry ->
            val payment = entry.paymentId?.let(paymentMap::get)
            val invoice = entry.invoiceId?.let(invoiceMap::get)
            when {
                payment != null -> entry.copy(
                    amount = payment.amount,
                    reference = payment.reference,
                    transactionDate = payment.paidAt,
                    isReversed = payment.isVoided,
                    voidReason = payment.voidReason,
                    syncStatus = SyncState.PENDING_SYNC,
                    updatedAt = now
                )
                invoice != null -> entry.copy(
                    amount = invoice.netAmount,
                    transactionDate = invoice.issuedAt,
                    isReversed = invoice.isVoided,
                    voidReason = invoice.voidReason,
                    syncStatus = SyncState.PENDING_SYNC,
                    updatedAt = now
                )
                else -> entry
            }
        }
        val activeWindows = windows.filter { it.deletedAt == null }
        val latestEnd = activeWindows.maxOfOrNull { it.endDateMillis }
        val lifecycleSubscriber = when (draft.subscriber.status) {
            SubscriberStatus.INACTIVE -> draft.subscriber.copy(inactiveAt = draft.subscriber.inactiveAt ?: now)
            SubscriberStatus.SUSPENDED,
            SubscriberStatus.DISCONNECTED,
            SubscriberStatus.DISCONNECTED_MANUALLY -> draft.subscriber.copy(
                inactiveAt = null,
                suspendedAtMillis = draft.subscriber.suspendedAtMillis ?: now
            )
            else -> draft.subscriber.copy(inactiveAt = null, suspendedAtMillis = null, suspendedRemainingDays = null)
        }
        return draft.copy(
            subscriber = lifecycleSubscriber.copy(nextDueDateMillis = latestEnd, syncStatus = SyncState.PENDING_SYNC, updatedAt = now),
            payments = payments,
            windows = windows,
            allocations = draft.allocations.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            invoices = invoices,
            receipts = receipts,
            accounting = accounting
        )
    }

    suspend fun apply(original: SubscriberRecordSnapshot, proposed: SubscriberRecordSnapshot, reason: String, performedBy: String = "Admin"): String {
        require(reason.isNotBlank()) { "A reconciliation reason is required" }
        require(original.subscriber.id == proposed.subscriber.id)
        val normalized = normalize(proposed)
        val batchId = RecordIds.new("RECON")
        db.withTransaction {
            val persisted = persist(normalized, batchId)
            if (original.subscriber.status != persisted.subscriber.status) {
                val eventType = when (persisted.subscriber.status) {
                    SubscriberStatus.INACTIVE -> ServiceEventType.ARCHIVED
                    SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY, SubscriberStatus.SUSPENDED -> ServiceEventType.ADMIN_DISCONNECTED
                    else -> ServiceEventType.RECONNECTED
                }
                db.serviceEventDao().insert(
                    ServiceEventEntity(
                        subscriberId = persisted.subscriber.id,
                        type = eventType,
                        effectiveAt = System.currentTimeMillis(),
                        reason = reason,
                        performedBy = performedBy,
                        notes = "Created by reconciliation batch $batchId",
                        remoteId = RecordIds.new("SVC")
                    )
                )
            }
            db.recordReconciliationBatchDao().insert(
                RecordReconciliationBatchEntity(
                    id = batchId,
                    subscriberId = original.subscriber.id,
                    reason = reason.trim(),
                    beforeJson = json.encodeToString(original),
                    afterJson = json.encodeToString(persisted),
                    performedBy = performedBy
                )
            )
            db.auditLogDao().insert(
                AuditLogEntity(
                    actorType = AuditActorType.ADMIN,
                    action = "RECONCILIATION_APPLIED",
                    entityType = "SubscriberRecordSet",
                    entityId = original.subscriber.id,
                    oldValueJson = json.encodeToString(impact(original)),
                    newValueJson = json.encodeToString(impact(persisted)),
                    reason = reason,
                    performedBy = performedBy,
                    remoteId = RecordIds.new("AUDIT")
                )
            )
        }
        return batchId
    }

    suspend fun reverse(batchId: String, reason: String, performedBy: String = "Admin") {
        require(reason.isNotBlank())
        db.withTransaction {
            val batch = db.recordReconciliationBatchDao().getById(batchId) ?: error("Reconciliation batch not found")
            require(batch.status == ReconciliationBatchStatus.APPLIED) { "Batch is already reversed" }
            val before = json.decodeFromString<SubscriberRecordSnapshot>(batch.beforeJson)
            val after = json.decodeFromString<SubscriberRecordSnapshot>(batch.afterJson)
            tombstoneAddedRecords(before, after, reason)
            persist(markPending(before), "UNDO-$batchId")
            if (before.subscriber.status != after.subscriber.status) {
                db.serviceEventDao().insert(
                    ServiceEventEntity(
                        subscriberId = before.subscriber.id,
                        type = ServiceEventType.RESTORED,
                        effectiveAt = System.currentTimeMillis(),
                        reason = reason,
                        performedBy = performedBy,
                        notes = "Reversed reconciliation batch $batchId",
                        remoteId = RecordIds.new("SVC")
                    )
                )
            }
            db.recordReconciliationBatchDao().update(
                batch.copy(status = ReconciliationBatchStatus.REVERSED, reversedAt = System.currentTimeMillis(), reversalReason = reason)
            )
            db.auditLogDao().insert(
                AuditLogEntity(
                    actorType = AuditActorType.ADMIN,
                    action = "RECONCILIATION_REVERSED",
                    entityType = "SubscriberRecordSet",
                    entityId = batch.subscriberId,
                    reason = reason,
                    performedBy = performedBy,
                    remoteId = RecordIds.new("AUDIT")
                )
            )
        }
    }

    private suspend fun persist(snapshot: SubscriberRecordSnapshot, batchId: String): SubscriberRecordSnapshot {
        db.subscriberDao().update(snapshot.subscriber)
        val paymentIds = mutableMapOf<Long, Long>()
        val payments = snapshot.payments.map { row ->
            if (row.id <= 0L) {
                val id = db.paymentDao().insert(row.copy(id = 0, remoteId = row.remoteId ?: RecordIds.new("PAY")))
                paymentIds[row.id] = id
                row.copy(id = id)
            } else { db.paymentDao().update(row); row }
        }
        val windowIds = mutableMapOf<Long, Long>()
        val windows = snapshot.windows.map { row ->
            if (row.id <= 0L) {
                val id = db.subscriptionWindowDao().insert(row.copy(id = 0, remoteId = row.remoteId ?: RecordIds.new("WIN")))
                windowIds[row.id] = id
                row.copy(id = id)
            } else { db.subscriptionWindowDao().update(row); row }
        }
        val invoiceIds = mutableMapOf<Long, Long>()
        val invoices = snapshot.invoices.map { source ->
            val row = source.copy(subscriptionWindowId = source.subscriptionWindowId?.let { windowIds[it] ?: it })
            if (row.id <= 0L) {
                val id = db.invoiceDao().insert(row.copy(id = 0, invoiceNumber = "$batchId-INV-${-row.id}", remoteId = row.remoteId ?: RecordIds.new("INV")))
                invoiceIds[row.id] = id
                row.copy(id = id)
            } else { db.invoiceDao().update(row); row }
        }
        val allocations = snapshot.allocations.map { source ->
            val row = source.copy(
                paymentId = paymentIds[source.paymentId] ?: source.paymentId,
                subscriptionWindowId = source.subscriptionWindowId?.let { windowIds[it] ?: it }
            )
            if (row.id <= 0L) {
                val id = db.paymentAllocationDao().insert(row.copy(id = 0, remoteId = row.remoteId ?: RecordIds.new("ALLOC")))
                row.copy(id = id)
            } else { db.paymentAllocationDao().update(row); row }
        }
        val currentAllocations = db.paymentAllocationDao().getBySubscriber(snapshot.subscriber.id)
        val proposedIds = allocations.map { it.id }.toSet()
        currentAllocations.filter { it.id !in proposedIds && it.deletedAt == null }.forEach {
            db.paymentAllocationDao().update(it.copy(
                deletedAt = System.currentTimeMillis(), syncStatus = SyncState.PENDING_SYNC,
                updatedAt = System.currentTimeMillis(), notes = it.notes.ifBlank { "Removed during reconciliation" }
            ))
        }
        val receipts = snapshot.receipts.map { source ->
            val row = source.copy(
                paymentId = paymentIds[source.paymentId] ?: source.paymentId,
                invoiceId = source.invoiceId?.let { invoiceIds[it] ?: it }
            )
            if (row.id <= 0L) {
                val id = db.receiptDao().insert(row.copy(id = 0, receiptNumber = "$batchId-RCT-${-row.id}", remoteId = row.remoteId ?: RecordIds.new("RCT")))
                row.copy(id = id)
            } else { db.receiptDao().update(row); row }
        }
        val accounting = snapshot.accounting.map { source ->
            val row = source.copy(
                paymentId = source.paymentId?.let { paymentIds[it] ?: it },
                invoiceId = source.invoiceId?.let { invoiceIds[it] ?: it }
            )
            db.accountingTransactionDao().update(row)
            row
        }.toMutableList()
        val linkedPaymentIds = accounting.mapNotNull { it.paymentId }.toSet()
        val debitAccounts = mapOf(
            PaymentMethod.CASH to AccountingRepository.AC_CASH,
            PaymentMethod.BANK_TRANSFER to AccountingRepository.AC_BANK
        )
        val revenueAccount = db.accountDao().getByCode(AccountingRepository.AC_SUBSCRIPTION_REVENUE)
        payments.filter { it.id !in linkedPaymentIds && it.isConfirmed && !it.isVoided }.forEach { payment ->
            val debit = db.accountDao().getByCode(debitAccounts[payment.method] ?: AccountingRepository.AC_MOBILE_MONEY)
            if (debit != null && revenueAccount != null) {
                val entry = AccountingTransactionEntity(
                    transactionNumber = "$batchId-PAY-${payment.id}",
                    transactionType = AccountingTransactionType.PAYMENT,
                    subscriberId = payment.subscriberId,
                    invoiceId = payment.invoiceId?.let { invoiceIds[it] ?: it },
                    paymentId = payment.id,
                    amount = payment.amount,
                    debitAccountId = debit.id,
                    creditAccountId = revenueAccount.id,
                    description = "Reconciled subscriber payment",
                    reference = payment.reference,
                    transactionDate = payment.paidAt,
                    createdBy = "ADMIN_RECONCILIATION",
                    remoteId = RecordIds.new("TXN")
                )
                accounting += entry.copy(id = db.accountingTransactionDao().insert(entry))
            }
        }
        return snapshot.copy(payments = payments, windows = windows, allocations = allocations, invoices = invoices, receipts = receipts, accounting = accounting)
    }

    private fun markPending(snapshot: SubscriberRecordSnapshot): SubscriberRecordSnapshot {
        val now = System.currentTimeMillis()
        return snapshot.copy(
            subscriber = snapshot.subscriber.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now),
            payments = snapshot.payments.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            windows = snapshot.windows.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            allocations = snapshot.allocations.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            invoices = snapshot.invoices.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            receipts = snapshot.receipts.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) },
            accounting = snapshot.accounting.map { it.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now) }
        )
    }

    private suspend fun tombstoneAddedRecords(before: SubscriberRecordSnapshot, after: SubscriberRecordSnapshot, reason: String) {
        val now = System.currentTimeMillis()
        val beforeAccounting = before.accounting.map { it.id }.toSet()
        after.accounting.filter { it.id !in beforeAccounting }.forEach {
            db.accountingTransactionDao().update(it.copy(isReversed = true, voidReason = reason, deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        val beforeReceipts = before.receipts.map { it.id }.toSet()
        after.receipts.filter { it.id !in beforeReceipts }.forEach {
            db.receiptDao().update(it.copy(isVoided = true, voidReason = reason, reversedAt = now, deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        val beforeAllocations = before.allocations.map { it.id }.toSet()
        after.allocations.filter { it.id !in beforeAllocations }.forEach {
            db.paymentAllocationDao().update(it.copy(deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        val beforeInvoices = before.invoices.map { it.id }.toSet()
        after.invoices.filter { it.id !in beforeInvoices }.forEach {
            db.invoiceDao().update(it.copy(isVoided = true, status = InvoiceStatus.CANCELLED, voidReason = reason, reversedAt = now, deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        val beforeWindows = before.windows.map { it.id }.toSet()
        after.windows.filter { it.id !in beforeWindows }.forEach {
            db.subscriptionWindowDao().update(it.copy(deletedAt = now, sourceNotes = reason, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        val beforePayments = before.payments.map { it.id }.toSet()
        after.payments.filter { it.id !in beforePayments }.forEach {
            db.paymentDao().insert(it.copy(isVoided = true, voidReason = reason, reversedAt = now, deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
    }
}
