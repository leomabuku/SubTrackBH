package com.leo

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.request.receive
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest
import java.util.UUID

private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

fun Application.configureRouting(
    config: PaymentConfig = PaymentConfig.fromEnvironment(),
    store: PaymentStore = paymentStoreFromEnvironment(),
    gateway: PaymentProviderGateway = MobileMoneyGateway(config),
    authorizer: PaymentAuthorizer = DefaultPaymentAuthorizer(config),
    settlementService: PaymentSettlementService = FirestorePaymentSettlementService()
) {
    install(ContentNegotiation) { json(json) }

    routing {
        get("/") {
            call.respond(
                HealthResponse(
                    mtnConfigured = gateway.configured(PaymentChannel.MTN_MOMO),
                    airtelConfigured = gateway.configured(PaymentChannel.AIRTEL_MONEY),
                    productionPaymentsEnabled = config.productionEnabled,
                    durablePaymentStore = store.durable
                )
            )
        }

        route("/v1") {
            post("/payment-intents") {
                val request = runCatching { call.receive<CreatePaymentIntentRequest>() }.getOrElse {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse("Invalid payment intent request")); return@post
                }
                request.validate()?.let {
                    call.respond(HttpStatusCode.BadRequest, ErrorResponse(it)); return@post
                }
                if (!call.authorized(authorizer, request.businessId, request.subscriberRemoteId)) return@post
                if (!gateway.configured(request.channel)) {
                    call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("${request.channel.displayName()} is not configured")); return@post
                }
                if (config.isProductionChannel(request.channel) && !config.productionEnabled) {
                    call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Production payments are disabled")); return@post
                }
                if (config.isProductionChannel(request.channel) && !store.durable) {
                    call.respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("A durable payment store is required for production payments")); return@post
                }
                val existing = store.byIdempotencyKey(request.businessId, request.idempotencyKey)
                if (existing != null) {
                    call.respond(HttpStatusCode.OK, existing); return@post
                }

                val idempotencyUuid = UUID.nameUUIDFromBytes("${request.businessId}:${request.idempotencyKey}".toByteArray())
                val intentId = "pi_$idempotencyUuid"
                val providerReference = idempotencyUuid.toString()
                val checkoutReference = "STB-${UUID.randomUUID().toString().take(12).uppercase()}"
                val msisdn = normalizeZambianMsisdn(request.payerMsisdn)!!
                val callbackUrl = config.publicBaseUrl.takeIf(String::isNotBlank)
                    ?.let { "$it/v1/webhooks/${request.channel.callbackPath()}/$intentId" }
                val providerResult = runCatching {
                    gateway.collect(
                        request.channel,
                        ProviderCollectionRequest(
                            intentId = intentId,
                            providerReference = providerReference,
                            externalReference = checkoutReference,
                            amountMinor = request.amountMinor,
                            currency = request.currency,
                            payerMsisdn = msisdn,
                            payerMessage = request.payerMessage,
                            callbackUrl = callbackUrl
                        )
                    )
                }.recoverCatching { initiationError ->
                    application.log.warn("Payment initiation response was uncertain for $intentId; verifying the deterministic provider reference", initiationError)
                    gateway.status(request.channel, providerReference)
                }.getOrElse {
                    application.log.error("Payment initiation failed for $intentId via ${request.channel}", it)
                    call.respond(HttpStatusCode.BadGateway, ErrorResponse("The mobile money provider could not start this payment. Please try again."))
                    return@post
                }

                val now = System.currentTimeMillis()
                val response = PaymentIntentResponse(
                    id = intentId,
                    businessId = request.businessId,
                    subscriberRemoteId = request.subscriberRemoteId,
                    invoiceRemoteId = request.invoiceRemoteId,
                    amountMinor = request.amountMinor,
                    currency = request.currency,
                    channel = request.channel,
                    payerMsisdnMasked = maskMsisdn(msisdn),
                    checkoutReference = checkoutReference,
                    providerReference = providerResult.providerReference,
                    providerTransactionId = providerResult.providerTransactionId,
                    status = providerResult.status,
                    liveMode = config.isProductionChannel(request.channel),
                    promptMessage = if (config.isProductionChannel(request.channel)) {
                        "Approve the ${request.channel.displayName()} prompt on ${maskMsisdn(msisdn)}."
                    } else {
                        "Sandbox request started for ${request.channel.displayName()}; no real money will be collected."
                    },
                    failureReason = providerResult.failureReason,
                    createdAt = now,
                    updatedAt = now,
                    completedAt = now.takeIf { providerResult.status == IntentStatus.SUCCESSFUL }
                )
                store.create(request.idempotencyKey, response)
                call.respond(HttpStatusCode.Created, response)
            }

            get("/payment-intents/{id}") {
                val intent = call.parameters["id"]?.let(store::byId)
                if (intent == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Payment intent not found")); return@get
                }
                if (!call.authorized(authorizer, intent.businessId, intent.subscriberRemoteId)) return@get
                call.respond(refreshIntent(intent, store, gateway, settlementService, application))
            }

            post("/payment-intents/{id}/verify") {
                val intent = call.parameters["id"]?.let(store::byId)
                if (intent == null) {
                    call.respond(HttpStatusCode.NotFound, ErrorResponse("Payment intent not found")); return@post
                }
                if (!call.authorized(authorizer, intent.businessId, intent.subscriberRemoteId)) return@post
                call.respond(refreshIntent(intent, store, gateway, settlementService, application))
            }

            post("/webhooks/{provider}/{intentId}") {
                val intent = call.parameters["intentId"]?.let(store::byId)
                if (intent == null || intent.channel.callbackPath() != call.parameters["provider"]) {
                    call.respond(HttpStatusCode.Accepted, AcknowledgementResponse(message = "Unknown payment reference")); return@post
                }
                val rawBody = call.receiveText()
                val eventKey = "${intent.providerReference}:${sha256(rawBody)}"
                if (!store.markWebhook(eventKey)) {
                    call.respond(AcknowledgementResponse(duplicate = true)); return@post
                }
                refreshIntent(intent, store, gateway, settlementService, application)
                call.respond(AcknowledgementResponse())
            }

            post("/webhooks/airtel") {
                val rawBody = call.receiveText()
                val payload = runCatching { json.parseToJsonElement(rawBody) }.getOrNull()
                val providerReference = payload?.findString("transactionId", "transaction_id", "id", "reference")
                val intent = providerReference?.let(store::byProviderReference)
                if (intent == null || intent.channel != PaymentChannel.AIRTEL_MONEY) {
                    call.respond(HttpStatusCode.Accepted, AcknowledgementResponse(message = "Unknown payment reference")); return@post
                }
                val eventKey = "${intent.providerReference}:${sha256(rawBody)}"
                if (!store.markWebhook(eventKey)) {
                    call.respond(AcknowledgementResponse(duplicate = true)); return@post
                }
                refreshIntent(intent, store, gateway, settlementService, application)
                call.respond(AcknowledgementResponse())
            }

            get("/admin/reconciliation") {
                if (!call.adminAuthorized(config)) return@get
                val intents = store.all()
                call.respond(
                    ReconciliationResponse(
                        pending = intents.filter { it.status == IntentStatus.PENDING },
                        reviewRequired = intents.filter { it.status == IntentStatus.REVIEW_REQUIRED },
                        successfulCount = intents.count { it.status == IntentStatus.SUCCESSFUL },
                        grossSuccessfulMinor = intents.filter { it.status == IntentStatus.SUCCESSFUL }.sumOf { it.amountMinor },
                        feeMinor = intents.filter { it.status == IntentStatus.SUCCESSFUL }.sumOf { it.providerFeeMinor }
                    )
                )
            }
        }
    }
}

private suspend fun refreshIntent(
    intent: PaymentIntentResponse,
    store: PaymentStore,
    gateway: PaymentProviderGateway,
    settlementService: PaymentSettlementService,
    application: Application
): PaymentIntentResponse {
    if (intent.status in setOf(IntentStatus.SUCCESSFUL, IntentStatus.FAILED, IntentStatus.CANCELLED, IntentStatus.EXPIRED, IntentStatus.REVIEW_REQUIRED)) return intent
    return runCatching {
        val result = gateway.status(intent.channel, intent.providerReference)
        val mismatch = (result.returnedAmountMinor != null && result.returnedAmountMinor != intent.amountMinor) ||
            (result.returnedCurrency != null && result.returnedCurrency != gateway.settlementCurrency(intent.channel))
        val nextStatus = if (mismatch) IntentStatus.REVIEW_REQUIRED else result.status
        val now = System.currentTimeMillis()
        val updated = intent.copy(
            status = nextStatus,
            providerTransactionId = result.providerTransactionId ?: intent.providerTransactionId,
            failureReason = if (mismatch) "Provider amount/currency mismatch" else result.failureReason,
            updatedAt = now,
            completedAt = now.takeIf { nextStatus == IntentStatus.SUCCESSFUL }
        )
        if (nextStatus == IntentStatus.SUCCESSFUL && updated.liveMode) settlementService.settle(updated)
        updated.also(store::update)
    }.getOrElse {
        application.log.warn("Payment status refresh failed for ${intent.id}", it)
        intent
    }
}

private suspend fun ApplicationCall.authorized(
    authorizer: PaymentAuthorizer,
    businessId: String,
    subscriberRemoteId: String
): Boolean {
    val token = request.headers[HttpHeaders.Authorization]?.removePrefix("Bearer ")?.takeIf { it.isNotBlank() }
    if (!authorizer.authorized(token, businessId, subscriberRemoteId)) {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Unauthorized")); return false
    }
    return true
}

private suspend fun ApplicationCall.adminAuthorized(config: PaymentConfig): Boolean {
    if (config.apiToken.isBlank()) {
        respond(HttpStatusCode.ServiceUnavailable, ErrorResponse("Backend admin authentication is not configured")); return false
    }
    if (request.headers[HttpHeaders.Authorization] != "Bearer ${config.apiToken}") {
        respond(HttpStatusCode.Unauthorized, ErrorResponse("Unauthorized")); return false
    }
    return true
}

private fun PaymentChannel.displayName() = when (this) {
    PaymentChannel.MTN_MOMO -> "MTN MoMo"
    PaymentChannel.AIRTEL_MONEY -> "Airtel Money"
}

private fun PaymentChannel.callbackPath() = when (this) {
    PaymentChannel.MTN_MOMO -> "mtn"
    PaymentChannel.AIRTEL_MONEY -> "airtel"
}

private fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }

private fun JsonElement.findString(vararg keys: String): String? = when (this) {
    is JsonObject -> {
        keys.firstNotNullOfOrNull { key ->
            get(key)?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
        } ?: values.firstNotNullOfOrNull { it.findString(*keys) }
    }
    is JsonArray -> firstNotNullOfOrNull { it.findString(*keys) }
    else -> null
}
