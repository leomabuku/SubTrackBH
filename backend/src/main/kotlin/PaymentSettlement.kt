package com.leo

import com.google.firebase.cloud.FirestoreClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

interface PaymentSettlementService {
    suspend fun settle(intent: PaymentIntentResponse)
}

class FirestorePaymentSettlementService : PaymentSettlementService {
    override suspend fun settle(intent: PaymentIntentResponse) {
        withContext(Dispatchers.IO) {
            ensureFirebaseInitialized()
            val firestore = FirestoreClient.getFirestore()
            val business = firestore.collection("businesses").document(intent.businessId)
            val subscriberRef = business.collection("subscribers").document(intent.subscriberRemoteId)
            val paymentRef = business.collection("payments").document(intent.id)
            val receiptRef = business.collection("receipts").document("receipt_${intent.id}")
            val invoiceRef = intent.invoiceRemoteId?.let { business.collection("invoices").document(it) }
            val amount = intent.amountMinor / 100.0
            val paidAt = intent.completedAt ?: System.currentTimeMillis()

            firestore.runTransaction { transaction ->
            if (transaction.get(paymentRef).get().exists()) return@runTransaction null

            val subscriber = transaction.get(subscriberRef).get()
            check(subscriber.exists()) { "Subscriber no longer exists" }
            val subscriberEmail = subscriber.getString("subscriberEmail")?.lowercase().orEmpty()
            check(subscriberEmail.isNotBlank()) { "Subscriber has no verified email link" }

            val invoice = invoiceRef?.let { transaction.get(it).get() }
            val previousBalance = invoice?.getDouble("balance") ?: amount
            val previousPaid = invoice?.getDouble("amountPaid") ?: 0.0
            val newBalance = (previousBalance - amount).coerceAtLeast(0.0)
            val newPaid = previousPaid + amount
            val periodStart = invoice?.getLong("billingPeriodStart") ?: paidAt
            val periodEnd = invoice?.getLong("billingPeriodEnd") ?: paidAt
            val cycleDays = ChronoUnit.DAYS.between(
                Instant.ofEpochMilli(periodStart).atZone(ZoneId.of("Africa/Lusaka")).toLocalDate(),
                Instant.ofEpochMilli(periodEnd).atZone(ZoneId.of("Africa/Lusaka")).toLocalDate()
            ).toInt().coerceAtLeast(1)
            val method = if (intent.channel == PaymentChannel.MTN_MOMO) "MTN_MONEY" else "AIRTEL_MONEY"
            val providerReference = intent.providerTransactionId ?: intent.providerReference
            val existingWindowId = invoice?.getString("subscriptionWindowRemoteId")
            val windowRef = invoice?.takeIf { it.exists() }?.let {
                business.collection("subscriptionWindows").document(existingWindowId ?: "window_${intent.id}")
            }
            val window = if (existingWindowId != null && windowRef != null) transaction.get(windowRef).get() else null
            val windowBase = window?.getDouble("baseAmount") ?: invoice?.getDouble("netAmount") ?: amount
            val windowPaid = (window?.getDouble("amountPaid") ?: 0.0) + amount
            val windowDiscount = window?.getDouble("discountAmount") ?: 0.0
            val windowBalance = (windowBase - windowPaid - windowDiscount).coerceAtLeast(0.0)

            transaction.set(paymentRef, mapOf(
                "subscriberRemoteId" to intent.subscriberRemoteId,
                "subscriberEmail" to subscriberEmail,
                "invoiceRemoteId" to intent.invoiceRemoteId,
                "amount" to amount,
                "expectedAmount" to amount,
                "grossExpectedAmount" to amount,
                "discountAmount" to 0.0,
                "discountReason" to "",
                "netExpectedAmount" to amount,
                "periodStartMillis" to periodStart,
                "periodEndMillis" to periodEnd,
                "cycleDays" to cycleDays,
                "carriedBalanceBefore" to previousBalance,
                "balanceAfter" to newBalance,
                "method" to method,
                "paidAt" to paidAt,
                "reference" to providerReference,
                "receivedBy" to "MOBILE_MONEY_GATEWAY",
                "oldExpiryDateMillis" to subscriber.getLong("nextDueDateMillis"),
                "newExpiryDateMillis" to periodEnd,
                "periodLabel" to billingPeriodLabel(periodStart, periodEnd),
                "paymentDateSpecified" to true,
                "isConfirmed" to true,
                "isVoided" to false,
                "notes" to "Confirmed server-side via ${intent.channel}",
                "ownerId" to intent.businessId,
                "createdAt" to paidAt,
                "updatedAt" to paidAt
            ))

            transaction.set(receiptRef, mapOf(
                "paymentRemoteId" to intent.id,
                "invoiceRemoteId" to intent.invoiceRemoteId,
                "subscriberRemoteId" to intent.subscriberRemoteId,
                "subscriberEmail" to subscriberEmail,
                "receiptNumber" to "RCT-${intent.checkoutReference}",
                "amount" to amount,
                "method" to method,
                "reference" to providerReference,
                "receivedBy" to "MOBILE_MONEY_GATEWAY",
                "receivedAt" to paidAt,
                "balanceAfterPayment" to newBalance,
                "notes" to "Automatically issued after provider verification",
                "isVoided" to false,
                "ownerId" to intent.businessId,
                "createdAt" to paidAt,
                "updatedAt" to paidAt
            ))

            if (invoiceRef != null && invoice != null && invoice.exists()) {
                transaction.update(invoiceRef, mapOf(
                    "amountPaid" to newPaid,
                    "balance" to newBalance,
                    "status" to if (newBalance <= 0.005) "PAID" else "PARTIAL",
                    "updatedAt" to paidAt
                ))
                transaction.set(checkNotNull(windowRef), mapOf(
                    "subscriberRemoteId" to intent.subscriberRemoteId,
                    "subscriberEmail" to subscriberEmail,
                    "planName" to (window?.getString("planName") ?: "Subscription"),
                    "startDateMillis" to periodStart,
                    "endDateMillis" to periodEnd,
                    "durationDays" to cycleDays,
                    "baseAmount" to windowBase,
                    "amountPaid" to windowPaid,
                    "discountAmount" to windowDiscount,
                    "balance" to windowBalance,
                    "paymentStatus" to if (windowBalance <= 0.005) "PAID" else "PARTIAL",
                    "dateStatus" to if (System.currentTimeMillis() <= periodEnd) "ACTIVE" else "EXPIRED",
                    "source" to "PAYMENT",
                    "sourceNotes" to "Mobile money ${intent.checkoutReference}",
                    "isVoided" to false,
                    "ownerId" to intent.businessId,
                    "createdAt" to (window?.getLong("createdAt") ?: paidAt),
                    "updatedAt" to paidAt
                ))
                if (existingWindowId == null) {
                    transaction.update(invoiceRef, "subscriptionWindowRemoteId", windowRef.id)
                }
            }
            null
            }.get()
        }
    }
}

private val periodFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy")
private fun billingPeriodLabel(start: Long, end: Long): String =
    "${Instant.ofEpochMilli(start).atZone(ZoneId.of("Africa/Lusaka")).format(periodFormatter)} - " +
        Instant.ofEpochMilli(end).atZone(ZoneId.of("Africa/Lusaka")).format(periodFormatter)
