package com.leo

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.math.BigDecimal
import java.util.Base64

interface PaymentProviderGateway {
    suspend fun collect(channel: PaymentChannel, request: ProviderCollectionRequest): ProviderCollectionResult
    suspend fun status(channel: PaymentChannel, providerReference: String): ProviderCollectionResult
    fun configured(channel: PaymentChannel): Boolean
    fun settlementCurrency(channel: PaymentChannel): String
}

class MobileMoneyGateway(
    private val config: PaymentConfig,
    private val client: HttpClient = defaultProviderHttpClient()
) : PaymentProviderGateway {
    private val mtn = MtnCollectionClient(config.mtn, client)
    private val airtel = AirtelCollectionClient(config.airtel, client)

    override fun configured(channel: PaymentChannel) = when (channel) {
        PaymentChannel.MTN_MOMO -> config.mtn.configured
        PaymentChannel.AIRTEL_MONEY -> config.airtel.configured
    }

    override fun settlementCurrency(channel: PaymentChannel) = when (channel) {
        PaymentChannel.MTN_MOMO -> config.mtn.currency
        PaymentChannel.AIRTEL_MONEY -> config.airtel.currency
    }

    override suspend fun collect(channel: PaymentChannel, request: ProviderCollectionRequest) = when (channel) {
        PaymentChannel.MTN_MOMO -> mtn.collect(request)
        PaymentChannel.AIRTEL_MONEY -> airtel.collect(request)
    }

    override suspend fun status(channel: PaymentChannel, providerReference: String) = when (channel) {
        PaymentChannel.MTN_MOMO -> mtn.status(providerReference)
        PaymentChannel.AIRTEL_MONEY -> airtel.status(providerReference)
    }
}

private fun defaultProviderHttpClient() = HttpClient(CIO) {
    install(ContentNegotiation) { json(providerJson) }
    expectSuccess = false
}

class ProviderException(message: String) : RuntimeException(message)

internal class MtnCollectionClient(
    private val config: MtnConfig,
    private val client: HttpClient
) {
    suspend fun collect(request: ProviderCollectionRequest): ProviderCollectionResult {
        ensureConfigured()
        val reference = request.providerReference
        val token = accessToken()
        val response = client.post("${config.baseUrl}/collection/v1_0/requesttopay") {
            bearerAuth(token)
            header("X-Reference-Id", reference)
            header("X-Target-Environment", config.targetEnvironment)
            header("Ocp-Apim-Subscription-Key", config.subscriptionKey)
            request.callbackUrl?.let { header("X-Callback-Url", it) }
            contentType(ContentType.Application.Json)
            setBody(
                MtnRequestToPay(
                    amount = minorToMajor(request.amountMinor),
                    currency = config.currency,
                    externalId = request.externalReference,
                    payer = MtnPayer(partyId = request.payerMsisdn),
                    payerMessage = request.payerMessage,
                    payeeNote = "SubTrack BH ${request.externalReference}"
                )
            )
        }
        if (response.status != HttpStatusCode.Accepted) throw response.providerError("MTN request-to-pay")
        return ProviderCollectionResult(providerReference = reference)
    }

    suspend fun status(reference: String): ProviderCollectionResult {
        ensureConfigured()
        val response = client.get("${config.baseUrl}/collection/v1_0/requesttopay/$reference") {
            bearerAuth(accessToken())
            header("X-Target-Environment", config.targetEnvironment)
            header("Ocp-Apim-Subscription-Key", config.subscriptionKey)
        }
        if (!response.status.isSuccess()) throw response.providerError("MTN status check")
        val body = response.body<MtnPaymentStatus>()
        return ProviderCollectionResult(
            providerReference = reference,
            providerTransactionId = body.financialTransactionId,
            status = providerStatus(body.status),
            failureReason = body.reason?.message,
            returnedAmountMinor = body.amount?.let(::majorToMinor),
            returnedCurrency = body.currency
        )
    }

    private suspend fun accessToken(): String {
        val basic = Base64.getEncoder().encodeToString("${config.apiUser}:${config.apiKey}".toByteArray())
        val response = client.post("${config.baseUrl}/collection/token/") {
            header(HttpHeaders.Authorization, "Basic $basic")
            header("Ocp-Apim-Subscription-Key", config.subscriptionKey)
            contentType(ContentType.Application.Json)
        }
        if (!response.status.isSuccess()) throw response.providerError("MTN token request")
        return response.body<MtnTokenResponse>().accessToken.takeIf(String::isNotBlank)
            ?: throw ProviderException("MTN token response did not include an access token")
    }

    private fun ensureConfigured() {
        if (!config.configured) throw ProviderException("MTN MoMo Collection credentials are not configured")
    }
}

internal class AirtelCollectionClient(
    private val config: AirtelConfig,
    private val client: HttpClient
) {
    suspend fun collect(request: ProviderCollectionRequest): ProviderCollectionResult {
        ensureConfigured()
        val reference = request.providerReference
        val response = client.post("${config.baseUrl}/merchant/v1/payments/") {
            bearerAuth(accessToken())
            header("X-Country", config.country)
            header("X-Currency", config.currency)
            contentType(ContentType.Application.Json)
            setBody(
                AirtelCollectionRequest(
                    reference = request.externalReference,
                    subscriber = AirtelSubscriber(config.country, config.currency, request.payerMsisdn),
                    transaction = AirtelTransaction(minorToMajor(request.amountMinor), reference)
                )
            )
        }
        if (!response.status.isSuccess()) throw response.providerError("Airtel Money collection")
        val payload = response.body<JsonObject>()
        val providerId = payload.stringAt("data", "transaction", "id") ?: reference
        val status = payload.stringAt("data", "transaction", "status") ?: payload.stringAt("status")
        return ProviderCollectionResult(
            providerReference = providerId,
            providerTransactionId = providerId,
            status = providerStatus(status)
        )
    }

    suspend fun status(reference: String): ProviderCollectionResult {
        ensureConfigured()
        val response = client.get("${config.baseUrl}/standard/v1/payments/$reference") {
            bearerAuth(accessToken())
            header("X-Country", config.country)
            header("X-Currency", config.currency)
        }
        if (!response.status.isSuccess()) throw response.providerError("Airtel Money status check")
        val payload = response.body<JsonObject>()
        val status = payload.stringAt("data", "transaction", "status")
            ?: payload.stringAt("data", "status")
            ?: payload.stringAt("status")
        val message = payload.stringAt("status", "message") ?: payload.stringAt("message")
        return ProviderCollectionResult(
            providerReference = reference,
            providerTransactionId = payload.stringAt("data", "transaction", "id") ?: reference,
            status = providerStatus(status),
            failureReason = message.takeIf { providerStatus(status) == IntentStatus.FAILED },
            returnedAmountMinor = payload.stringAt("data", "transaction", "amount")?.let(::majorToMinor),
            returnedCurrency = payload.stringAt("data", "transaction", "currency")
        )
    }

    private suspend fun accessToken(): String {
        val response = client.post("${config.baseUrl}/auth/oauth2/token") {
            contentType(ContentType.Application.Json)
            setBody(AirtelTokenRequest(config.clientId, config.clientSecret))
        }
        if (!response.status.isSuccess()) throw response.providerError("Airtel Money token request")
        return response.body<AirtelTokenResponse>().accessToken.takeIf(String::isNotBlank)
            ?: throw ProviderException("Airtel Money token response did not include an access token")
    }

    private fun ensureConfigured() {
        if (!config.configured) throw ProviderException("Airtel Money credentials are not configured")
    }
}

private suspend fun HttpResponse.providerError(operation: String): ProviderException {
    val detail = runCatching { bodyAsText().take(500) }.getOrDefault("")
    return ProviderException("$operation failed (${status.value})${if (detail.isBlank()) "" else ": $detail"}")
}

private fun providerStatus(value: String?): IntentStatus = when (value?.uppercase()) {
    "SUCCESS", "SUCCESSFUL", "COMPLETED", "TS" -> IntentStatus.SUCCESSFUL
    "FAILED", "FAIL", "TF", "REJECTED" -> IntentStatus.FAILED
    "CANCELLED", "CANCELED" -> IntentStatus.CANCELLED
    "EXPIRED" -> IntentStatus.EXPIRED
    else -> IntentStatus.PENDING
}

private fun minorToMajor(value: Long): String = BigDecimal.valueOf(value, 2).stripTrailingZeros().toPlainString()
private fun majorToMinor(value: String): Long? = runCatching {
    BigDecimal(value).movePointRight(2).longValueExact()
}.getOrNull()

private fun JsonObject.stringAt(vararg path: String): String? {
    var current: kotlinx.serialization.json.JsonElement = this
    path.forEach { key -> current = (current as? JsonObject)?.get(key) ?: return null }
    return runCatching { current.jsonPrimitive.content }.getOrNull()
}

private val providerJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

@Serializable private data class MtnTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("token_type") val tokenType: String? = null,
    @SerialName("expires_in") val expiresIn: Long? = null
)
@Serializable private data class MtnPayer(val partyIdType: String = "MSISDN", val partyId: String)
@Serializable private data class MtnRequestToPay(
    val amount: String,
    val currency: String,
    val externalId: String,
    val payer: MtnPayer,
    val payerMessage: String,
    val payeeNote: String
)
@Serializable private data class MtnReason(val code: String? = null, val message: String? = null)
@Serializable private data class MtnPaymentStatus(
    val financialTransactionId: String? = null,
    val externalId: String? = null,
    val amount: String? = null,
    val currency: String? = null,
    val status: String? = null,
    val reason: MtnReason? = null
)

@Serializable private data class AirtelTokenRequest(
    @SerialName("client_id") val clientId: String,
    @SerialName("client_secret") val clientSecret: String,
    @SerialName("grant_type") val grantType: String = "client_credentials"
)
@Serializable private data class AirtelTokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("expires_in") val expiresIn: Long? = null,
    @SerialName("token_type") val tokenType: String? = null
)
@Serializable private data class AirtelSubscriber(val country: String, val currency: String, val msisdn: String)
@Serializable private data class AirtelTransaction(val amount: String, val id: String)
@Serializable private data class AirtelCollectionRequest(
    val reference: String,
    val subscriber: AirtelSubscriber,
    val transaction: AirtelTransaction
)
