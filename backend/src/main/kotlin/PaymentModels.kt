package com.leo

import kotlinx.serialization.Serializable

@Serializable
enum class PaymentChannel { MTN_MOMO, AIRTEL_MONEY }

@Serializable
enum class IntentStatus { PENDING, SUCCESSFUL, FAILED, CANCELLED, EXPIRED, REVIEW_REQUIRED }

@Serializable
data class CreatePaymentIntentRequest(
    val businessId: String,
    val subscriberRemoteId: String,
    val invoiceRemoteId: String? = null,
    val amountMinor: Long,
    val currency: String = "ZMW",
    val channel: PaymentChannel,
    val payerMsisdn: String,
    val idempotencyKey: String,
    val payerMessage: String = "SubTrack BH subscription payment"
) {
    fun validate(): String? = when {
        businessId.isBlank() -> "businessId is required"
        subscriberRemoteId.isBlank() -> "subscriberRemoteId is required"
        amountMinor <= 0 -> "amountMinor must be greater than zero"
        currency != "ZMW" -> "Only ZMW is supported"
        normalizeZambianMsisdn(payerMsisdn) == null -> "payerMsisdn must be a valid Zambian mobile number"
        idempotencyKey.length !in 8..128 -> "idempotencyKey must contain 8 to 128 characters"
        payerMessage.length > 160 -> "payerMessage must not exceed 160 characters"
        else -> null
    }
}

@Serializable
data class PaymentIntentResponse(
    val id: String,
    val businessId: String,
    val subscriberRemoteId: String,
    val invoiceRemoteId: String?,
    val amountMinor: Long,
    val currency: String,
    val channel: PaymentChannel,
    val payerMsisdnMasked: String,
    val checkoutReference: String,
    val providerReference: String,
    val status: IntentStatus,
    val liveMode: Boolean,
    val promptMessage: String,
    val providerTransactionId: String? = null,
    val providerFeeMinor: Long = 0,
    val failureReason: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long? = null
)

@Serializable
data class ReconciliationResponse(
    val pending: List<PaymentIntentResponse>,
    val reviewRequired: List<PaymentIntentResponse>,
    val successfulCount: Int,
    val grossSuccessfulMinor: Long,
    val feeMinor: Long
)

@Serializable data class ErrorResponse(val message: String)
@Serializable data class HealthResponse(
    val status: String = "healthy",
    val service: String = "SubTrack BH Payment Gateway Backend",
    val mtnConfigured: Boolean,
    val airtelConfigured: Boolean,
    val productionPaymentsEnabled: Boolean,
    val durablePaymentStore: Boolean
)
@Serializable data class AcknowledgementResponse(
    val status: String = "received",
    val duplicate: Boolean = false,
    val message: String = "Processed"
)

data class ProviderCollectionRequest(
    val intentId: String,
    val providerReference: String,
    val externalReference: String,
    val amountMinor: Long,
    val currency: String,
    val payerMsisdn: String,
    val payerMessage: String,
    val callbackUrl: String?
)

data class ProviderCollectionResult(
    val providerReference: String,
    val providerTransactionId: String? = null,
    val status: IntentStatus = IntentStatus.PENDING,
    val failureReason: String? = null,
    val returnedAmountMinor: Long? = null,
    val returnedCurrency: String? = null
)

fun normalizeZambianMsisdn(value: String): String? {
    val digits = value.filter(Char::isDigit)
    val normalized = when {
        digits.startsWith("260") -> digits
        digits.startsWith("0") -> "260${digits.drop(1)}"
        digits.length == 9 -> "260$digits"
        else -> digits
    }
    return normalized.takeIf { it.length == 12 && it.startsWith("260") }
}

fun maskMsisdn(value: String): String = value.takeIf { it.length >= 7 }
    ?.let { "${it.take(5)}***${it.takeLast(4)}" } ?: "***"
