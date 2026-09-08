package com.leo.subtrackbh.feature.accounting.reconciliation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.data.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class RecordSection(val label: String) {
    PROFILE("Subscriber master record"), PAYMENTS("Cash receipts"), BILLING("Subscription charges"),
    ALLOCATIONS("Cash application"), INVOICES("Sales invoices"), RECEIPTS("Official receipts"), ACCOUNTING("General journal entries")
}

data class ReconciliationWorkspaceState(
    val subscribers: List<SubscriberEntity> = emptyList(),
    val selectedSubscriberId: Long? = null,
    val original: SubscriberRecordSnapshot? = null,
    val draft: SubscriberRecordSnapshot? = null,
    val selectedSection: RecordSection? = null,
    val originalImpact: ReconciliationImpact? = null,
    val proposedImpact: ReconciliationImpact? = null,
    val reason: String = "",
    val previewAcknowledged: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val message: String? = null,
    val lastBatchId: String? = null,
    val syncRequestId: Long = 0L
) {
    val subscriber get() = draft?.subscriber
    val hasChanges get() = original != null && draft != null && original != draft
    val canApply get() = hasChanges && reason.isNotBlank() && previewAcknowledged && !isSaving
}

class ReconciliationWorkspaceViewModel(
    private val subscriberRepository: SubscriberRepository,
    private val records: RecordReconciliationRepository
) : ViewModel() {
    private val form = MutableStateFlow(ReconciliationWorkspaceState())
    val state = combine(form, subscriberRepository.observeAllSubscribers()) { current, subscribers ->
        current.copy(subscribers = subscribers)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReconciliationWorkspaceState())

    fun selectSubscriber(id: Long) {
        form.value = form.value.copy(selectedSubscriberId = id, isLoading = true, message = null, selectedSection = null)
        viewModelScope.launch {
            runCatching { records.load(id) }
                .onSuccess { snapshot ->
                    form.value = form.value.copy(
                        original = snapshot, draft = snapshot,
                        originalImpact = records.impact(snapshot), proposedImpact = records.impact(snapshot),
                        isLoading = false, reason = "", previewAcknowledged = false, lastBatchId = null
                    )
                }
                .onFailure { form.value = form.value.copy(isLoading = false, message = it.message) }
        }
    }

    fun selectSection(section: RecordSection?) { form.value = form.value.copy(selectedSection = section) }
    fun clearSubscriber() { form.value = ReconciliationWorkspaceState(subscribers = form.value.subscribers) }
    fun setReason(value: String) { form.value = form.value.copy(reason = value, previewAcknowledged = false) }
    fun acknowledgePreview(value: Boolean) { form.value = form.value.copy(previewAcknowledged = value) }

    fun updateSubscriber(value: SubscriberEntity) = mutate { it.copy(subscriber = value) }
    fun updatePayment(value: PaymentEntity) = mutate { it.copy(payments = it.payments.replace(value) { row -> row.id }) }
    fun updateWindow(value: SubscriptionWindowEntity) = mutate { it.copy(windows = it.windows.replace(value) { row -> row.id }) }
    fun deleteWindow(id: Long, reason: String) = mutate { snapshot ->
        require(reason.isNotBlank()) { "A deletion reason is required" }
        val now = System.currentTimeMillis()
        val linkedInvoiceIds = snapshot.invoices
            .filter { it.subscriptionWindowId == id && !it.isVoided }
            .map { it.id }
            .toSet()
        snapshot.copy(
            windows = snapshot.windows.map { window ->
                if (window.id == id) window.copy(
                    deletedAt = now,
                    source = SubscriptionWindowSource.REPAIR,
                    sourceNotes = reason.trim()
                ) else window
            },
            allocations = snapshot.allocations.map { allocation ->
                if (allocation.subscriptionWindowId == id) allocation.copy(
                    subscriptionWindowId = null,
                    allocationType = PaymentAllocationType.ACCOUNT_CREDIT,
                    notes = listOf(allocation.notes, "Reclassified to customer credit: ${reason.trim()}")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                ) else allocation
            },
            invoices = snapshot.invoices.map { invoice ->
                if (invoice.id in linkedInvoiceIds) invoice.copy(
                    isVoided = true,
                    status = InvoiceStatus.CANCELLED,
                    voidReason = reason.trim(),
                    reversedAt = now
                ) else invoice
            },
            payments = snapshot.payments.map { payment ->
                if (payment.invoiceId in linkedInvoiceIds) payment.copy(
                    invoiceId = null,
                    notes = listOf(payment.notes, "Cash left unapplied after service-period deletion")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                ) else payment
            },
            receipts = snapshot.receipts.map { receipt ->
                if (receipt.invoiceId in linkedInvoiceIds) receipt.copy(
                    invoiceId = null,
                    notes = listOf(receipt.notes, "Source invoice cancelled during reconciliation")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                ) else receipt
            }
        )
    }
    fun updateAllocation(value: PaymentAllocationEntity) = mutate { it.copy(allocations = it.allocations.replace(value) { row -> row.id }) }
    fun removeAllocation(id: Long) = mutate { snapshot ->
        val removed = snapshot.allocations.firstOrNull { it.id == id }
        val remaining = snapshot.allocations.filterNot { it.id == id }
        val windows = snapshot.windows.map { window ->
            if (removed?.subscriptionWindowId == window.id) {
                window.copy(amountPaid = remaining.filter { it.subscriptionWindowId == window.id }.sumOf { it.amount })
            } else window
        }
        snapshot.copy(allocations = remaining, windows = windows)
    }
    fun updateInvoice(value: InvoiceEntity) = mutate { it.copy(invoices = it.invoices.replace(value) { row -> row.id }) }
    fun updateReceipt(value: ReceiptEntity) = mutate { it.copy(receipts = it.receipts.replace(value) { row -> row.id }) }

    fun addPayment() = mutate { snapshot ->
        val now = System.currentTimeMillis(); val id = snapshot.nextTempId()
        snapshot.copy(payments = listOf(PaymentEntity(id=id, subscriberId=snapshot.subscriber.id, amount=0.0, expectedAmount=0.0, grossExpectedAmount=0.0, netExpectedAmount=0.0, periodStartMillis=now, periodEndMillis=now, cycleDays=30, periodLabel="New reconciled payment", paidAt=now, isConfirmed=false, notes="Added during reconciliation")) + snapshot.payments)
    }
    fun addWindow() = mutate { snapshot ->
        val now=System.currentTimeMillis(); val id=snapshot.nextTempId()
        snapshot.copy(windows=listOf(SubscriptionWindowEntity(id=id,subscriberId=snapshot.subscriber.id,planId=snapshot.subscriber.planId,planName="Reconciled coverage",startDateMillis=now,endDateMillis=now,durationDays=1,baseAmount=0.0,source=SubscriptionWindowSource.REPAIR,sourceNotes="Added during reconciliation"))+snapshot.windows)
    }
    fun addAllocation() = mutate { snapshot ->
        val payment=snapshot.payments.firstOrNull() ?: error("Add a payment before adding an allocation"); val id=snapshot.nextTempId()
        snapshot.copy(allocations=listOf(PaymentAllocationEntity(id=id,subscriberId=snapshot.subscriber.id,paymentId=payment.id,allocationType=PaymentAllocationType.ACCOUNT_CREDIT,amount=0.0,notes="Added during reconciliation"))+snapshot.allocations)
    }
    fun addInvoice() = mutate { snapshot ->
        val now=System.currentTimeMillis(); val id=snapshot.nextTempId()
        snapshot.copy(invoices=listOf(InvoiceEntity(id=id,invoiceNumber="RECON-DRAFT-${-id}",subscriberId=snapshot.subscriber.id,billingPeriodStart=now,billingPeriodEnd=now,grossAmount=0.0,dueAt=now,notes="Added during reconciliation"))+snapshot.invoices)
    }
    fun addReceipt() = mutate { snapshot ->
        val payment=snapshot.payments.firstOrNull() ?: error("Add a payment before adding a receipt"); val id=snapshot.nextTempId()
        snapshot.copy(receipts=listOf(ReceiptEntity(id=id,receiptNumber="RECON-DRAFT-${-id}",subscriberId=snapshot.subscriber.id,paymentId=payment.id,amount=payment.amount,method=payment.method,reference=payment.reference,receivedAt=payment.paidAt,notes="Added during reconciliation"))+snapshot.receipts)
    }

    fun resetDraft() {
        val original = form.value.original ?: return
        form.value = form.value.copy(
            draft = original, proposedImpact = records.impact(original), reason = "",
            previewAcknowledged = false, message = "Unsaved changes discarded"
        )
    }

    fun applyChanges() {
        val current = form.value
        val original = current.original ?: return
        val draft = current.draft ?: return
        if (!current.canApply) {
            form.value = current.copy(message = "Enter an adjustment narrative and confirm the posting preview")
            return
        }
        form.value = current.copy(isSaving = true, message = null)
        viewModelScope.launch {
            runCatching { records.apply(original, draft, current.reason) }
                .onSuccess { batchId ->
                    val saved = records.load(original.subscriber.id)
                    form.value = form.value.copy(
                        original = saved, draft = saved, originalImpact = records.impact(saved), proposedImpact = records.impact(saved),
                        reason = "", previewAcknowledged = false, isSaving = false,
                        message = "Adjustment batch $batchId was posted locally and queued for cloud synchronisation",
                        lastBatchId = batchId,
                        syncRequestId = form.value.syncRequestId + 1
                    )
                }
                .onFailure { form.value = form.value.copy(isSaving = false, message = it.message ?: "Reconciliation failed") }
        }
    }

    fun undoLastBatch() {
        val batchId = form.value.lastBatchId ?: return
        val subscriberId = form.value.selectedSubscriberId ?: return
        viewModelScope.launch {
            runCatching { records.reverse(batchId, "Admin undid the reconciliation from the preview screen") }
                .onSuccess {
                    val restored = records.load(subscriberId)
                    form.value = form.value.copy(
                        original = restored, draft = restored, originalImpact = records.impact(restored), proposedImpact = records.impact(restored),
                        lastBatchId = null, message = "The adjustment batch was reversed and queued for cloud synchronisation",
                        previewAcknowledged = false, syncRequestId = form.value.syncRequestId + 1
                    )
                }
                .onFailure { form.value = form.value.copy(message = it.message) }
        }
    }

    private fun mutate(block: (SubscriberRecordSnapshot) -> SubscriberRecordSnapshot) {
        val draft = form.value.draft ?: return
        runCatching { records.normalize(block(draft)) }
            .onSuccess { normalized -> form.value = form.value.copy(draft = normalized, proposedImpact = records.impact(normalized), previewAcknowledged = false, message = null) }
            .onFailure { form.value = form.value.copy(message = it.message) }
    }

    private fun <T> List<T>.replace(value: T, id: (T) -> Long): List<T> = map { if (id(it) == id(value)) value else it }
    private fun SubscriberRecordSnapshot.nextTempId(): Long =
        (payments.map { it.id } + windows.map { it.id } + allocations.map { it.id } + invoices.map { it.id } + receipts.map { it.id })
            .minOrNull()?.coerceAtMost(0L)?.minus(1L) ?: -1L

    class Factory(
        private val subscriberRepository: SubscriberRepository,
        private val records: RecordReconciliationRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = ReconciliationWorkspaceViewModel(subscriberRepository, records) as T
    }
}
