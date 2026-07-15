package com.leo

import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun Application.configureRouting(config: PaymentConfig = PaymentConfig.fromEnvironment()) {
    install(ContentNegotiation) { json(json) }
    val store = InMemoryPaymentStore()

    routing {
        get("/") {
            call.respond(
                HealthResponse(
                    paymentSandboxEnabled = config.sandboxEnabled,
                    productionPaymentsEnabled = config.productionEnabled
                )
            )
        }

        route("/v1") {
            post("/payment-intents") {
                if (!call.authorized(config)) return@post
                val request = runCatching { call.receive<CreatePaymentIntentRequest>() }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid payment intent request")); return@post
                }
                val validation = request.validate()
                if (validation != null) {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse(validation)); return@post
                }
                if (!config.sandboxEnabled && !config.productionEnabled) {
                    call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Lenco collections are not configured")); return@post
                }
                val existing = store.byIdempotencyKey(request.idempotencyKey)
                if (existing != null) {
                    call.respond(HttpStatusCode.OK, existing); return@post
                }
                val intentId = "pi_${UUID.randomUUID()}"
                val checkoutReference = "STB-${UUID.randomUUID().toString().take(12).uppercase()}"
                val response = PaymentIntentResponse(
                    id = intentId,
                    subscriberRemoteId = request.subscriberRemoteId,
                    invoiceRemoteId = request.invoiceRemoteId,
                    amountMinor = request.amountMinor,
                    currency = request.currency,
                    channel = request.channel,
                    checkoutReference = checkoutReference,
                    status = IntentStatus.PENDING,
                    checkoutUrl = "${config.checkoutBaseUrl.trimEnd('/')}/$checkoutReference",
                    createdAt = System.currentTimeMillis()
                )
                store.create(request.idempotencyKey, response)
                call.respond(HttpStatusCode.Created, response)
            }

            get("/payment-intents/{id}") {
                if (!call.authorized(config)) return@get
                val intent = call.parameters["id"]?.let(store::byId)
                if (intent == null) call.respond(HttpStatusCode.NotFound, ErrorResponse("Payment intent not found"))
                else call.respond(intent)
            }

            post("/webhooks/lenco") {
                val rawBody = call.receiveText()
                val signature = call.request.headers[config.signatureHeader]
                if (!WebhookSignatures.verify(rawBody, signature, config.webhookSecret)) {
                    call.respond(HttpStatusCode.Unauthorized, ErrorResponse("Invalid webhook signature")); return@post
                }
                val event = runCatching { json.decodeFromString<LencoWebhookEvent>(rawBody) }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid webhook payload")); return@post
                }
                if (!store.markWebhook(event.eventId)) {
                    call.respond(HttpStatusCode.OK, AcknowledgementResponse(duplicate = true)); return@post
                }
                val intent = store.byCheckoutReference(event.checkoutReference)
                if (intent == null) {
                    call.respond(HttpStatusCode.Accepted, AcknowledgementResponse(message = "Unmatched transaction queued")); return@post
                }
                if (event.currency != intent.currency || event.amountMinor != intent.amountMinor) {
                    store.update(intent.copy(status = IntentStatus.REVIEW_REQUIRED, failureReason = "Provider amount/currency mismatch"))
                    call.respond(HttpStatusCode.Accepted, AcknowledgementResponse(message = "Transaction queued for review")); return@post
                }
                val nextStatus = when (event.status.uppercase()) {
                    "SUCCESS", "SUCCESSFUL", "CONFIRMED" -> IntentStatus.SUCCESSFUL
                    "FAILED" -> IntentStatus.FAILED
                    "CANCELLED" -> IntentStatus.CANCELLED
                    else -> IntentStatus.PENDING
                }
                store.update(intent.copy(
                    status = nextStatus,
                    providerTransactionId = event.providerTransactionId,
                    providerFeeMinor = event.feeMinor.coerceAtLeast(0),
                    completedAt = if (nextStatus == IntentStatus.SUCCESSFUL) event.occurredAt else null
                ))
                call.respond(AcknowledgementResponse())
            }

            get("/admin/reconciliation") {
                if (!call.authorized(config)) return@get
                val intents = store.all()
                call.respond(ReconciliationResponse(
                    pending = intents.filter { it.status == IntentStatus.PENDING },
                    reviewRequired = intents.filter { it.status == IntentStatus.REVIEW_REQUIRED },
                    successfulCount = intents.count { it.status == IntentStatus.SUCCESSFUL },
                    grossSuccessfulMinor = intents.filter { it.status == IntentStatus.SUCCESSFUL }.sumOf { it.amountMinor },
                    feeMinor = intents.filter { it.status == IntentStatus.SUCCESSFUL }.sumOf { it.providerFeeMinor }
                ))
            }
        }
    }
}

private suspend fun ApplicationCall.authorized(config: PaymentConfig): Boolean {
    if (config.apiToken.isBlank()) {
        respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Backend API authentication is not configured")); return false
    }
    if (request.headers["Authorization"] != "Bearer ${config.apiToken}") {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Unauthorized")); return false
    }
    return true
}

data class PaymentConfig(
    val apiToken: String,
    val webhookSecret: String,
    val signatureHeader: String = "X-Lenco-Signature",
    val checkoutBaseUrl: String,
    val sandboxEnabled: Boolean,
    val productionEnabled: Boolean
) {
    companion object {
        fun fromEnvironment() = PaymentConfig(
            apiToken = System.getenv("SUBTRACK_BACKEND_API_TOKEN").orEmpty(),
            webhookSecret = System.getenv("LENCO_WEBHOOK_SECRET").orEmpty(),
            signatureHeader = System.getenv("LENCO_SIGNATURE_HEADER") ?: "X-Lenco-Signature",
            checkoutBaseUrl = System.getenv("LENCO_CHECKOUT_BASE_URL") ?: "https://sandbox.example.invalid/checkout",
            sandboxEnabled = System.getenv("SUBTRACK_PAYMENT_SANDBOX_ENABLED").equals("true", true),
            productionEnabled = System.getenv("SUBTRACK_PAYMENT_PRODUCTION_ENABLED").equals("true", true)
        )
    }
}

object WebhookSignatures {
    fun sign(body: String, secret: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(secret.toByteArray(), "HmacSHA256"))
        return mac.doFinal(body.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    fun verify(body: String, supplied: String?, secret: String): Boolean {
        if (supplied.isNullOrBlank() || secret.isBlank()) return false
        return MessageDigest.isEqual(sign(body, secret).toByteArray(), supplied.lowercase().toByteArray())
    }
}

class InMemoryPaymentStore {
    private val intents = ConcurrentHashMap<String, PaymentIntentResponse>()
    private val idempotencyKeys = ConcurrentHashMap<String, String>()
    private val webhookEvents = ConcurrentHashMap.newKeySet<String>()
    fun create(key: String, value: PaymentIntentResponse) { intents[value.id] = value; idempotencyKeys[key] = value.id }
    fun byId(id: String) = intents[id]
    fun byIdempotencyKey(key: String) = idempotencyKeys[key]?.let(intents::get)
    fun byCheckoutReference(reference: String) = intents.values.firstOrNull { it.checkoutReference == reference }
    fun update(value: PaymentIntentResponse) { intents[value.id] = value }
    fun markWebhook(id: String) = webhookEvents.add(id)
    fun all() = intents.values.sortedByDescending { it.createdAt }
}

@Serializable enum class PaymentChannel { MTN_MOMO, AIRTEL_MONEY, ZAMTEL }
@Serializable enum class IntentStatus { PENDING, SUCCESSFUL, FAILED, CANCELLED, REVIEW_REQUIRED }

@Serializable data class CreatePaymentIntentRequest(
    val subscriberRemoteId: String,
    val invoiceRemoteId: String? = null,
    val amountMinor: Long,
    val currency: String = "ZMW",
    val channel: PaymentChannel,
    val idempotencyKey: String
) {
    fun validate(): String? = when {
        subscriberRemoteId.isBlank() -> "subscriberRemoteId is required"
        amountMinor <= 0 -> "amountMinor must be greater than zero"
        currency != "ZMW" -> "Only ZMW is supported"
        idempotencyKey.length !in 8..128 -> "idempotencyKey must contain 8 to 128 characters"
        else -> null
    }
}

@Serializable data class PaymentIntentResponse(
    val id: String, val subscriberRemoteId: String, val invoiceRemoteId: String?,
    val amountMinor: Long, val currency: String, val channel: PaymentChannel,
    val checkoutReference: String, val status: IntentStatus, val checkoutUrl: String,
    val providerTransactionId: String? = null, val providerFeeMinor: Long = 0,
    val failureReason: String? = null, val createdAt: Long, val completedAt: Long? = null
)

@Serializable data class LencoWebhookEvent(
    val eventId: String, val checkoutReference: String, val providerTransactionId: String,
    val status: String, val amountMinor: Long, val feeMinor: Long = 0,
    val currency: String, val occurredAt: Long
)

@Serializable data class ReconciliationResponse(
    val pending: List<PaymentIntentResponse>, val reviewRequired: List<PaymentIntentResponse>,
    val successfulCount: Int, val grossSuccessfulMinor: Long, val feeMinor: Long
)
@Serializable data class ErrorResponse(val message: String)
@Serializable data class HealthResponse(
    val status: String = "healthy", val service: String = "SubTrack BH Payment Gateway Backend",
    val paymentSandboxEnabled: Boolean, val productionPaymentsEnabled: Boolean
)
@Serializable data class AcknowledgementResponse(
    val status: String = "received", val duplicate: Boolean = false, val message: String = "Processed"
)
