package com.leo.subtrackbh.core.data.repository

import androidx.room.withTransaction
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.core.domain.billing.SubscriptionLedger
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.RecordIds
import kotlinx.coroutines.flow.first

data class PaymentPostingResult(
    val paymentId: Long,
    val invoiceId: Long?,
    val receiptId: Long,
    val subscriptionWindowId: Long?
)

/**
 * The sole posting boundary for money and subscription corrections.
 * Every public command is atomic and leaves immutable reversal evidence.
 */
class AccountPostingService(private val db: AppDatabase) {
    private val numbers = DocumentNumberRepository(db.documentCounterDao())

    suspend fun postPayment(
        payment: PaymentEntity,
        plan: PlanEntity?,
        createInvoice: Boolean = true,
        performedBy: String = payment.receivedBy.ifBlank { "Admin" }
    ): PaymentPostingResult = db.withTransaction {
        postPaymentInternal(payment, plan, createInvoice, performedBy)
    }

    suspend fun postSubscription(
        subscriberId: Long,
        plan: PlanEntity,
        requestedStartMillis: Long,
        queueAfterExisting: Boolean,
        discountAmount: Double,
        notes: String,
        payment: PaymentEntity? = null,
        performedBy: String = "Admin"
    ): Long = db.withTransaction {
        val subscriber = db.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
        require(!subscriber.isBillingLocked && subscriber.lifecycleStatus == SubscriberLifecycleStatus.CURRENT) {
            "Terminated subscribers cannot receive new subscriptions"
        }
        val now = System.currentTimeMillis()
        val existing = db.subscriptionWindowDao().getBySubscriber(subscriberId).filter { !it.isVoided && it.deletedAt == null }
        val window = SubscriptionLedger.createManualWindow(
            subscriberId = subscriberId,
            existingWindows = existing,
            planId = plan.id,
            planName = plan.name,
            planPrice = plan.price,
            durationDays = plan.billingDurationDays,
            requestedStartMillis = requestedStartMillis,
            queueAfterExisting = queueAfterExisting,
            amountPaid = 0.0,
            discountAmount = discountAmount,
            sourceNotes = notes,
            nowMillis = now
        )
        val windowId = db.subscriptionWindowDao().insert(
            window.copy(remoteId = RecordIds.new("WIN"), syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
        )
        val invoiceSource = (payment ?: PaymentEntity(
            subscriberId = subscriberId,
            packageId = plan.id,
            amount = 0.0,
            expectedAmount = window.baseAmount,
            grossExpectedAmount = window.baseAmount,
            discountAmount = discountAmount,
            netExpectedAmount = (window.baseAmount - discountAmount).coerceAtLeast(0.0),
            periodStartMillis = window.startDateMillis,
            periodEndMillis = window.endDateMillis,
            cycleDays = window.durationDays,
            periodLabel = DateUtils.billingPeriodLabel(window.startDateMillis, window.endDateMillis),
            notes = notes
        )).copy(
            packageId = plan.id,
            periodStartMillis = window.startDateMillis,
            periodEndMillis = window.endDateMillis,
            cycleDays = window.durationDays,
            grossExpectedAmount = window.baseAmount,
            expectedAmount = window.baseAmount,
            discountAmount = discountAmount,
            netExpectedAmount = (window.baseAmount - discountAmount).coerceAtLeast(0.0)
        )
        val invoiceId = createInvoice(invoiceSource, window.startDateMillis, performedBy)
        db.invoiceDao().getById(invoiceId)?.let { invoice ->
            db.invoiceDao().update(invoice.copy(subscriptionWindowId = windowId, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        }
        if (payment != null && payment.amount > 0.0) {
            postPaymentInternal(invoiceSource.copy(invoiceId = invoiceId), plan, createInvoice = false, performedBy = performedBy)
        }
        db.subscriberDao().update(
            subscriber.copy(
                planId = plan.id,
                subscriptionStartDateMillis = minOf(subscriber.subscriptionStartDateMillis, window.startDateMillis),
                originalExpiryDateMillis = subscriber.originalExpiryDateMillis ?: window.endDateMillis,
                nextDueDateMillis = (existing + window).maxOfOrNull { it.endDateMillis },
                billingDurationDays = plan.billingDurationDays,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        audit("SUBSCRIPTION_POSTED", "SubscriptionWindow", windowId, notes.ifBlank { "Subscription charge posted" }, performedBy)
        windowId
    }

    suspend fun correctPayment(
        originalPaymentId: Long,
        correctedPayment: PaymentEntity,
        plan: PlanEntity?,
        reason: String,
        performedBy: String = "Admin"
    ): PaymentPostingResult {
        require(reason.isNotBlank()) { "A correction reason is required" }
        return db.withTransaction {
            val original = db.paymentDao().getById(originalPaymentId) ?: error("Payment not found")
            voidPaymentInternal(original, reason, cancelLinkedSubscription = false, performedBy = performedBy)
            postPaymentInternal(
                correctedPayment.copy(
                    id = 0,
                    subscriberId = original.subscriberId,
                    invoiceId = original.invoiceId,
                    notes = listOf(correctedPayment.notes, "Correction of payment ${original.id}: ${reason.trim()}")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                ),
                plan,
                createInvoice = original.invoiceId == null,
                performedBy = performedBy
            )
        }
    }

    suspend fun voidPayment(
        paymentId: Long,
        reason: String,
        cancelLinkedSubscription: Boolean = false,
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A void reason is required" }
        db.withTransaction {
            val payment = db.paymentDao().getById(paymentId) ?: error("Payment not found")
            voidPaymentInternal(payment, reason, cancelLinkedSubscription, performedBy)
        }
    }

    suspend fun voidSubscription(
        windowId: Long,
        reason: String,
        performedBy: String = "Admin"
    ) {
        require(reason.isNotBlank()) { "A void reason is required" }
        db.withTransaction {
            val window = db.subscriptionWindowDao().getById(windowId) ?: error("Subscription not found")
            if (window.isVoided) return@withTransaction
            val now = System.currentTimeMillis()
            val batchId = RecordIds.new("RECON")
            db.subscriptionWindowDao().update(
                window.copy(
                    isVoided = true,
                    voidReason = reason.trim(),
                    voidedAt = now,
                    voidBatchId = batchId,
                    syncStatus = SyncState.PENDING_SYNC,
                    updatedAt = now
                )
            )
            db.invoiceDao().getBySubscriber(window.subscriberId).first()
                .filter { it.subscriptionWindowId == windowId && !it.isVoided }
                .forEach { invoice -> voidInvoiceAndJournal(invoice, reason, now) }
            replayAllocations(window.subscriberId, now)
            refreshSubscriberDates(window.subscriberId, now)
            audit("SUBSCRIPTION_VOIDED", "SubscriptionWindow", windowId, reason, performedBy, batchId)
        }
    }

    suspend fun postExpense(expense: ExpenseEntity, performedBy: String = "Admin"): Long = db.withTransaction {
        require(expense.amount > 0.0) { "Expense amount must be greater than zero" }
        val now = System.currentTimeMillis()
        val expenseNumber = expense.expenseNumber.ifBlank { numbers.nextExpenseNumber() }
        val id = db.expenseDao().insert(
            expense.copy(
                expenseNumber = expenseNumber,
                remoteId = expense.remoteId ?: RecordIds.new("EXP"),
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        val (debitCode, creditCode) = expenseAccounts(expense)
        insertAccounting(
            type = AccountingTransactionType.EXPENSE,
            amount = expense.amount,
            debitCode = debitCode,
            creditCode = creditCode,
            description = "Expense $expenseNumber: ${expense.title}",
            expenseId = id,
            reference = expenseNumber,
            transactionDate = expense.spentAt,
            performedBy = performedBy
        )
        audit("EXPENSE_POSTED", "Expense", id, expense.notes.ifBlank { "Expense posted" }, performedBy)
        id
    }

    suspend fun correctExpense(
        expenseId: Long,
        corrected: ExpenseEntity,
        reason: String,
        performedBy: String = "Admin"
    ): Long {
        require(reason.isNotBlank()) { "A correction reason is required" }
        return db.withTransaction {
            voidExpenseInternal(expenseId, reason, performedBy)
            postExpenseInternal(
                corrected.copy(
                    id = 0,
                    expenseNumber = "",
                    notes = listOf(corrected.notes, "Correction of expense $expenseId: ${reason.trim()}")
                        .filter { it.isNotBlank() }.joinToString(" · ")
                ),
                performedBy
            )
        }
    }

    suspend fun voidExpense(expenseId: Long, reason: String, performedBy: String = "Admin") {
        require(reason.isNotBlank()) { "A void reason is required" }
        db.withTransaction { voidExpenseInternal(expenseId, reason, performedBy) }
    }

    private suspend fun postPaymentInternal(
        source: PaymentEntity,
        plan: PlanEntity?,
        createInvoice: Boolean,
        performedBy: String
    ): PaymentPostingResult {
        require(source.amount > 0.0) { "Payment amount must be greater than zero" }
        val subscriber = db.subscriberDao().getById(source.subscriberId) ?: error("Subscriber not found")
        require(!subscriber.isBillingLocked && subscriber.lifecycleStatus == SubscriberLifecycleStatus.CURRENT) {
            "Terminated subscribers cannot receive new payments"
        }
        val now = System.currentTimeMillis()
        val existingWindows = db.subscriptionWindowDao().getBySubscriber(subscriber.id)
            .filter { !it.isVoided && it.deletedAt == null }
        val requestedStart = source.periodStartMillis.takeIf { it > 0L }
            ?: SubscriptionLedger.nextWindowStart(existingWindows, source.paidAt)
        val invoiceId = source.invoiceId ?: if (createInvoice) {
            createInvoice(source, requestedStart, performedBy)
        } else null
        val paymentId = db.paymentDao().insert(
            source.copy(
                id = 0,
                invoiceId = invoiceId,
                remoteId = source.remoteId ?: RecordIds.new("PAY"),
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        val payment = db.paymentDao().getById(paymentId) ?: error("Payment insert failed")
        val ledger = SubscriptionLedger.allocatePayment(
            subscriberId = subscriber.id,
            paymentId = paymentId,
            amount = payment.amount,
            discountAmount = payment.discountAmount,
            existingWindows = existingWindows,
            planId = plan?.id ?: payment.packageId,
            planName = plan?.name ?: "Subscription",
            planPrice = payment.grossExpectedAmount.takeIf { it > 0.0 } ?: plan?.price ?: payment.expectedAmount,
            durationDays = payment.cycleDays.coerceAtLeast(1),
            requestedStartMillis = requestedStart,
            resumeFromPaymentDate = subscriber.isAccessBlocked,
            nowMillis = payment.paidAt
        )
        val newWindowIds = mutableListOf<Long>()
        ledger.windows.forEach { window ->
            if (window.id > 0L) {
                db.subscriptionWindowDao().update(window.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
            } else {
                newWindowIds += db.subscriptionWindowDao().insert(
                    window.copy(remoteId = window.remoteId ?: RecordIds.new("WIN"), syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
                )
            }
        }
        val createdWindowId = newWindowIds.firstOrNull()
        if (invoiceId != null && createdWindowId != null) {
            db.invoiceDao().getById(invoiceId)?.let { invoice ->
                db.invoiceDao().update(
                    invoice.copy(
                        subscriptionWindowId = createdWindowId,
                        syncStatus = SyncState.PENDING_SYNC,
                        updatedAt = now
                    )
                )
            }
        }
        ledger.allocations.forEach { allocation ->
            db.paymentAllocationDao().insert(
                allocation.copy(
                    subscriptionWindowId = allocation.subscriptionWindowId ?: createdWindowId,
                    remoteId = allocation.remoteId ?: RecordIds.new("ALLOC"),
                    syncStatus = SyncState.PENDING_SYNC,
                    updatedAt = now
                )
            )
        }
        val receiptNumber = numbers.nextReceiptNumber()
        val receiptId = db.receiptDao().insert(
            ReceiptEntity(
                receiptNumber = receiptNumber,
                subscriberId = subscriber.id,
                paymentId = paymentId,
                invoiceId = invoiceId,
                amount = payment.amount,
                method = payment.method,
                reference = payment.reference,
                receivedBy = performedBy,
                receivedAt = payment.paidAt,
                balanceAfterPayment = payment.balanceAfter,
                notes = payment.notes,
                remoteId = RecordIds.new("RCT")
            )
        )
        insertAccounting(
            type = AccountingTransactionType.PAYMENT,
            amount = payment.amount,
            debitCode = cashAccount(payment.method),
            creditCode = AccountingRepository.AC_RECEIVABLES,
            description = "Payment received from subscriber ${subscriber.id}",
            subscriberId = subscriber.id,
            invoiceId = invoiceId,
            receiptId = receiptId,
            paymentId = paymentId,
            reference = payment.reference,
            transactionDate = payment.paidAt,
            performedBy = performedBy
        )
        if (invoiceId != null) refreshInvoice(invoiceId, now)
        refreshSubscriberDates(subscriber.id, now, payment.paidAt)
        audit("PAYMENT_POSTED", "Payment", paymentId, payment.notes.ifBlank { "Payment received" }, performedBy)
        return PaymentPostingResult(paymentId, invoiceId, receiptId, createdWindowId)
    }

    private suspend fun createInvoice(payment: PaymentEntity, start: Long, performedBy: String): Long {
        val gross = payment.grossExpectedAmount.takeIf { it > 0.0 } ?: payment.expectedAmount
        val net = (gross - payment.discountAmount).coerceAtLeast(0.0)
        val number = numbers.nextInvoiceNumber()
        val invoiceId = db.invoiceDao().insert(
            InvoiceEntity(
                invoiceNumber = number,
                subscriberId = payment.subscriberId,
                billingPeriodStart = start,
                billingPeriodEnd = payment.periodEndMillis.coerceAtLeast(start),
                grossAmount = gross,
                discountAmount = payment.discountAmount,
                netAmount = net,
                balance = net,
                dueAt = payment.periodEndMillis.coerceAtLeast(start),
                notes = payment.notes,
                remoteId = RecordIds.new("INV")
            )
        )
        insertAccounting(
            type = AccountingTransactionType.INVOICE,
            amount = net,
            debitCode = AccountingRepository.AC_RECEIVABLES,
            creditCode = AccountingRepository.AC_SUBSCRIPTION_REVENUE,
            description = "Subscription invoice $number",
            subscriberId = payment.subscriberId,
            invoiceId = invoiceId,
            reference = number,
            transactionDate = payment.paidAt,
            performedBy = performedBy
        )
        return invoiceId
    }

    private suspend fun voidPaymentInternal(payment: PaymentEntity, reason: String, cancelLinkedSubscription: Boolean, performedBy: String) {
        if (payment.isVoided) return
        val now = System.currentTimeMillis()
        val batchId = RecordIds.new("RECON")
        db.paymentDao().update(
            payment.copy(
                isVoided = true,
                voidReason = reason.trim(),
                reversedAt = now,
                syncStatus = SyncState.PENDING_SYNC,
                updatedAt = now
            )
        )
        db.receiptDao().getByPayment(payment.id).first().filterNot { it.isVoided }.forEach { receipt ->
            db.receiptDao().update(
                receipt.copy(isVoided = true, voidReason = reason.trim(), reversedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
            )
        }
        reverseAccountingFor(paymentId = payment.id, reason = reason, performedBy = performedBy, now = now)
        if (cancelLinkedSubscription) {
            db.subscriptionWindowDao().getBySubscriber(payment.subscriberId)
                .filter { !it.isVoided && (it.startDateMillis == payment.periodStartMillis || it.endDateMillis == payment.periodEndMillis) }
                .forEach { window ->
                    db.subscriptionWindowDao().update(
                        window.copy(isVoided = true, voidReason = reason.trim(), voidedAt = now, voidBatchId = batchId, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
                    )
                    db.invoiceDao().getBySubscriber(payment.subscriberId).first()
                        .filter { it.subscriptionWindowId == window.id && !it.isVoided }
                        .forEach { voidInvoiceAndJournal(it, reason, now) }
                }
        }
        replayAllocations(payment.subscriberId, now)
        payment.invoiceId?.let { refreshInvoice(it, now) }
        refreshSubscriberDates(payment.subscriberId, now)
        audit("PAYMENT_VOIDED", "Payment", payment.id, reason, performedBy, batchId)
    }

    private suspend fun replayAllocations(subscriberId: Long, now: Long) {
        db.paymentAllocationDao().getBySubscriber(subscriberId)
            .filter { it.deletedAt == null }
            .forEach { db.paymentAllocationDao().update(it.copy(deletedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)) }
        val windows = db.subscriptionWindowDao().getBySubscriber(subscriberId)
            .filter { !it.isVoided && it.deletedAt == null }
            .sortedWith(compareBy<SubscriptionWindowEntity> { it.startDateMillis }.thenBy { it.id })
            .map { it.copy(amountPaid = 0.0) }
            .toMutableList()
        val payments = db.paymentDao().getBySubscriber(subscriberId)
            .filter { it.isConfirmed && !it.isVoided && it.deletedAt == null }
            .sortedWith(compareBy<PaymentEntity> { it.paidAt }.thenBy { it.id })
        payments.forEach { payment ->
            var remaining = payment.amount.coerceAtLeast(0.0)
            windows.indices.forEach { index ->
                if (remaining <= 0.005) return@forEach
                val window = windows[index]
                val balance = (window.baseAmount - window.discountAmount - window.amountPaid).coerceAtLeast(0.0)
                if (balance <= 0.005) return@forEach
                val applied = minOf(balance, remaining)
                remaining -= applied
                windows[index] = window.copy(amountPaid = window.amountPaid + applied)
                db.paymentAllocationDao().insert(
                    PaymentAllocationEntity(
                        subscriberId = subscriberId,
                        paymentId = payment.id,
                        subscriptionWindowId = window.id,
                        allocationType = PaymentAllocationType.PREVIOUS_BALANCE,
                        amount = applied,
                        notes = "Reconciled FIFO cash application",
                        remoteId = RecordIds.new("ALLOC"),
                        updatedAt = now
                    )
                )
            }
            if (remaining > 0.005) {
                db.paymentAllocationDao().insert(
                    PaymentAllocationEntity(
                        subscriberId = subscriberId,
                        paymentId = payment.id,
                        allocationType = PaymentAllocationType.ACCOUNT_CREDIT,
                        amount = remaining,
                        notes = "Unapplied subscriber credit after reconciliation",
                        remoteId = RecordIds.new("ALLOC"),
                        updatedAt = now
                    )
                )
            }
        }
        windows.forEach { window ->
            db.subscriptionWindowDao().update(
                SubscriptionLedger.withCalculatedStatuses(window.copy(syncStatus = SyncState.PENDING_SYNC, updatedAt = now), now)
            )
        }
    }

    private suspend fun voidInvoiceAndJournal(invoice: InvoiceEntity, reason: String, now: Long) {
        db.invoiceDao().update(
            invoice.copy(isVoided = true, status = InvoiceStatus.CANCELLED, voidReason = reason.trim(), reversedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
        )
        reverseAccountingFor(invoiceId = invoice.id, reason = reason, performedBy = "Admin", now = now)
    }

    private suspend fun refreshInvoice(invoiceId: Long, now: Long) {
        val invoice = db.invoiceDao().getById(invoiceId) ?: return
        if (invoice.isVoided) return
        val paid = db.paymentDao().getAll()
            .filter { it.invoiceId == invoiceId && it.isConfirmed && !it.isVoided && it.deletedAt == null }
            .sumOf { it.amount }
            .coerceAtMost(invoice.netAmount)
        val balance = (invoice.netAmount - paid).coerceAtLeast(0.0)
        val status = when {
            balance <= 0.005 -> InvoiceStatus.PAID
            paid > 0.005 -> InvoiceStatus.PARTIAL
            now > invoice.dueAt -> InvoiceStatus.OVERDUE
            else -> InvoiceStatus.ISSUED
        }
        db.invoiceDao().update(invoice.copy(amountPaid = paid, balance = balance, status = status, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
    }

    private suspend fun refreshSubscriberDates(subscriberId: Long, now: Long, paymentAt: Long? = null) {
        val subscriber = db.subscriberDao().getById(subscriberId) ?: return
        val latestEnd = db.subscriptionWindowDao().getBySubscriber(subscriberId)
            .filter { !it.isVoided && it.deletedAt == null }
            .maxOfOrNull { it.endDateMillis }
        val latestPayment = paymentAt ?: db.paymentDao().getBySubscriber(subscriberId)
            .filter { !it.isVoided && it.deletedAt == null }
            .maxOfOrNull { it.paidAt }
        db.subscriberDao().update(
            subscriber.copy(nextDueDateMillis = latestEnd, lastPaymentDateMillis = latestPayment, syncStatus = SyncState.PENDING_SYNC, updatedAt = now)
        )
    }

    private suspend fun reverseAccountingFor(
        paymentId: Long? = null,
        invoiceId: Long? = null,
        expenseId: Long? = null,
        reason: String,
        performedBy: String,
        now: Long
    ) {
        db.accountingTransactionDao().getAll().first()
            .filter { !it.isReversed && ((paymentId != null && it.paymentId == paymentId) || (invoiceId != null && it.invoiceId == invoiceId) || (expenseId != null && it.expenseId == expenseId)) }
            .forEach { original ->
                db.accountingTransactionDao().update(original.copy(isReversed = true, voidReason = reason.trim(), syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
                db.accountingTransactionDao().insert(
                    AccountingTransactionEntity(
                        transactionNumber = numbers.nextReversalNumber(),
                        transactionType = AccountingTransactionType.REVERSAL,
                        subscriberId = original.subscriberId,
                        invoiceId = original.invoiceId,
                        receiptId = original.receiptId,
                        paymentId = original.paymentId,
                        expenseId = original.expenseId,
                        amount = original.amount,
                        debitAccountId = original.creditAccountId,
                        creditAccountId = original.debitAccountId,
                        description = "Reversal of ${original.transactionNumber}: ${reason.trim()}",
                        reference = original.transactionNumber,
                        transactionDate = now,
                        createdBy = performedBy,
                        reversalOfTransactionId = original.id,
                        voidReason = reason.trim(),
                        remoteId = RecordIds.new("TXN")
                    )
                )
            }
    }

    private suspend fun postExpenseInternal(expense: ExpenseEntity, performedBy: String): Long {
        require(expense.amount > 0.0) { "Expense amount must be greater than zero" }
        val number = expense.expenseNumber.ifBlank { numbers.nextExpenseNumber() }
        val id = db.expenseDao().insert(expense.copy(id = 0, expenseNumber = number, remoteId = expense.remoteId ?: RecordIds.new("EXP"), syncStatus = SyncState.PENDING_SYNC))
        val (debit, credit) = expenseAccounts(expense)
        insertAccounting(AccountingTransactionType.EXPENSE, expense.amount, debit, credit, "Expense $number: ${expense.title}", expenseId = id, reference = number, transactionDate = expense.spentAt, performedBy = performedBy)
        audit("EXPENSE_POSTED", "Expense", id, expense.notes.ifBlank { "Corrected expense posted" }, performedBy)
        return id
    }

    private suspend fun voidExpenseInternal(expenseId: Long, reason: String, performedBy: String) {
        val expense = db.expenseDao().getAll().firstOrNull { it.id == expenseId } ?: error("Expense not found")
        if (expense.isVoided) return
        val now = System.currentTimeMillis()
        db.expenseDao().update(expense.copy(isVoided = true, status = ExpenseStatus.VOIDED, voidReason = reason.trim(), reversedAt = now, syncStatus = SyncState.PENDING_SYNC, updatedAt = now))
        reverseAccountingFor(expenseId = expenseId, reason = reason, performedBy = performedBy, now = now)
        audit("EXPENSE_VOIDED", "Expense", expenseId, reason, performedBy)
    }

    private suspend fun insertAccounting(
        type: AccountingTransactionType,
        amount: Double,
        debitCode: String,
        creditCode: String,
        description: String,
        subscriberId: Long? = null,
        invoiceId: Long? = null,
        receiptId: Long? = null,
        paymentId: Long? = null,
        expenseId: Long? = null,
        reference: String = "",
        transactionDate: Long = System.currentTimeMillis(),
        performedBy: String
    ): Long {
        val debit = db.accountDao().getByCode(debitCode) ?: error("Debit account $debitCode is not configured")
        val credit = db.accountDao().getByCode(creditCode) ?: error("Credit account $creditCode is not configured")
        return db.accountingTransactionDao().insert(
            AccountingTransactionEntity(
                transactionNumber = numbers.nextTransactionNumber(),
                transactionType = type,
                subscriberId = subscriberId,
                invoiceId = invoiceId,
                receiptId = receiptId,
                paymentId = paymentId,
                expenseId = expenseId,
                amount = amount,
                debitAccountId = debit.id,
                creditAccountId = credit.id,
                description = description,
                reference = reference,
                transactionDate = transactionDate,
                createdBy = performedBy,
                remoteId = RecordIds.new("TXN")
            )
        )
    }

    private fun cashAccount(method: PaymentMethod): String = when (method) {
        PaymentMethod.CASH -> AccountingRepository.AC_CASH
        PaymentMethod.BANK_TRANSFER -> AccountingRepository.AC_BANK
        else -> AccountingRepository.AC_MOBILE_MONEY
    }

    private fun expenseAccounts(expense: ExpenseEntity): Pair<String, String> {
        val debit = when (expense.category) {
            ExpenseCategory.INTERNET_BILL -> AccountingRepository.AC_STARLINK_EXPENSE
            ExpenseCategory.ROUTER, ExpenseCategory.CABLE -> AccountingRepository.AC_HARDWARE_EXPENSE
            ExpenseCategory.MAINTENANCE -> AccountingRepository.AC_MAINTENANCE_EXPENSE
            ExpenseCategory.TRANSPORT -> AccountingRepository.AC_TRANSPORT_EXPENSE
            ExpenseCategory.POWER -> AccountingRepository.AC_POWER_EXPENSE
            ExpenseCategory.OTHER -> AccountingRepository.AC_COMMUNICATION_EXPENSE
        }
        return debit to cashAccount(expense.paymentMethod)
    }

    private suspend fun audit(action: String, entityType: String, entityId: Long, reason: String, performedBy: String, batchId: String? = null) {
        db.auditLogDao().insert(
            AuditLogEntity(
                actorType = AuditActorType.ADMIN,
                action = action,
                entityType = entityType,
                entityId = entityId,
                newValueJson = batchId?.let { "{\"batchId\":\"$it\"}" },
                reason = reason.trim(),
                performedBy = performedBy,
                remoteId = RecordIds.new("AUDIT")
            )
        )
    }
}
