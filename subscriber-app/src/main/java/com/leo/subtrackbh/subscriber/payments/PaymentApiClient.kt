package com.leo.subtrackbh.subscriber.payments

import com.google.firebase.auth.FirebaseAuth
import com.leo.subtrackbh.core.data.local.entity.PaymentProvider
import com.leo.subtrackbh.subscriber.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

class PaymentApiClient(
    private val baseUrl: String = BuildConfig.PAYMENT_BACKEND_BASE_URL.trimEnd('/'),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val client: HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
        }
        expectSuccess = false
    }
) {
    val isConfigured: Boolean get() = baseUrl.startsWith("https://")

    suspend fun createPaymentIntent(
        businessId: String,
        subscriberRemoteId: String,
        invoiceRemoteId: String?,
        amountMinor: Long,
        channel: PaymentProvider,
        payerMsisdn: String,
        idempotencyKey: String
    ): MobileMoneyIntent {
        check(isConfigured) { "Payment service URL is not configured" }
        val token = firebaseToken()
        val response = client.post("$baseUrl/v1/payment-intents") {
            header(HttpHeaders.Authorization, "Bearer $token")
            contentType(ContentType.Application.Json)
            setBody(
                CreateMobileMoneyIntentRequest(
                    businessId = businessId,
                    subscriberRemoteId = subscriberRemoteId,
                    invoiceRemoteId = invoiceRemoteId,
                    amountMinor = amountMinor,
                    channel = channel.apiName(),
                    payerMsisdn = payerMsisdn,
                    idempotencyKey = idempotencyKey
                )
            )
        }
        if (!response.status.isSuccess()) throw PaymentApiException(response.errorMessage())
        return response.body()
    }

    suspend fun getPaymentIntent(intentId: String): MobileMoneyIntent {
        check(isConfigured) { "Payment service URL is not configured" }
        val response = client.get("$baseUrl/v1/payment-intents/$intentId") {
            header(HttpHeaders.Authorization, "Bearer ${firebaseToken()}")
        }
        if (!response.status.isSuccess()) throw PaymentApiException(response.errorMessage())
        return response.body()
    }

    private suspend fun firebaseToken(): String = auth.currentUser?.getIdToken(false)?.await()?.token
        ?: error("Sign in again before making a payment")
}

class PaymentApiException(message: String) : RuntimeException(message)

@Serializable
data class MobileMoneyIntent(
    val id: String,
    val amountMinor: Long,
    val currency: String,
    val channel: String,
    val payerMsisdnMasked: String,
    val checkoutReference: String,
    val status: String,
    val liveMode: Boolean,
    val promptMessage: String,
    val failureReason: String? = null
)

@Serializable
private data class CreateMobileMoneyIntentRequest(
    val businessId: String,
    val subscriberRemoteId: String,
    val invoiceRemoteId: String?,
    val amountMinor: Long,
    val currency: String = "ZMW",
    val channel: String,
    val payerMsisdn: String,
    val idempotencyKey: String
)

@Serializable private data class ApiError(val message: String)

private fun PaymentProvider.apiName(): String = when (this) {
    PaymentProvider.MTN_MOMO -> "MTN_MOMO"
    PaymentProvider.AIRTEL_MONEY -> "AIRTEL_MONEY"
    PaymentProvider.ZAMTEL -> "ZAMTEL_MONEY"
    PaymentProvider.BANK_CARD -> "BANK_CARD"
    else -> error("$this is not supported for in-app collection")
}

private suspend fun io.ktor.client.statement.HttpResponse.errorMessage(): String {
    val raw = bodyAsText()
    return runCatching { Json.decodeFromString<ApiError>(raw).message }
        .getOrElse { "Payment service returned ${status.value}" }
}
