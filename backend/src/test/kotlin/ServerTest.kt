package com.leo

import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import kotlin.test.*

class ServerTest {
    private val config = PaymentConfig(apiToken = "test-token", publicBaseUrl = "https://payments.example.test")
    private val gateway = object : PaymentProviderGateway {
        override suspend fun collect(channel: PaymentChannel, request: ProviderCollectionRequest) =
            ProviderCollectionResult(providerReference = request.providerReference)

        override suspend fun status(channel: PaymentChannel, providerReference: String) =
            ProviderCollectionResult(providerReference = providerReference, status = IntentStatus.PENDING)

        override fun configured(channel: PaymentChannel) = true
        override fun settlementCurrency(channel: PaymentChannel) = "ZMW"
    }
    private val validBody = """{"businessId":"BIZ-1","subscriberRemoteId":"SUB-1","amountMinor":10000,"currency":"ZMW","channel":"MTN_MOMO","payerMsisdn":"0966123456","idempotencyKey":"payment-123"}"""
    private val settlement = object : PaymentSettlementService {
        override suspend fun settle(intent: PaymentIntentResponse) = Unit
    }

    @Test fun `root endpoint is healthy`() = testApplication {
        application { configureRouting(config, gateway = gateway, settlementService = settlement) }
        assertEquals(HttpStatusCode.OK, client.get("/").status)
    }

    @Test fun `intent requires authentication`() = testApplication {
        application { configureRouting(config, gateway = gateway, settlementService = settlement) }
        val response = client.post("/v1/payment-intents") {
            contentType(ContentType.Application.Json)
            setBody(validBody)
        }
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test fun `idempotency key returns same intent`() = testApplication {
        application { configureRouting(config, gateway = gateway, settlementService = settlement) }
        suspend fun create() = client.post("/v1/payment-intents") {
            header(HttpHeaders.Authorization, "Bearer test-token")
            contentType(ContentType.Application.Json)
            setBody(validBody)
        }
        val first = create()
        val second = create()
        assertEquals(HttpStatusCode.Created, first.status)
        assertEquals(HttpStatusCode.OK, second.status)
        assertEquals(first.bodyAsText(), second.bodyAsText())
    }

    @Test fun `invalid Zambian number is rejected before provider call`() = testApplication {
        application { configureRouting(config, gateway = gateway, settlementService = settlement) }
        val response = client.post("/v1/payment-intents") {
            header(HttpHeaders.Authorization, "Bearer test-token")
            contentType(ContentType.Application.Json)
            setBody(validBody.replace("0966123456", "123"))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test fun `callback refreshes status through provider`() = testApplication {
        val successfulGateway = object : PaymentProviderGateway {
            override suspend fun collect(channel: PaymentChannel, request: ProviderCollectionRequest) =
                ProviderCollectionResult(providerReference = "ref-1")
            override suspend fun status(channel: PaymentChannel, providerReference: String) =
                ProviderCollectionResult(providerReference, "txn-1", IntentStatus.SUCCESSFUL, returnedAmountMinor = 10000, returnedCurrency = "ZMW")
            override fun configured(channel: PaymentChannel) = true
            override fun settlementCurrency(channel: PaymentChannel) = "ZMW"
        }
        application { configureRouting(config, gateway = successfulGateway, settlementService = settlement) }
        val created = client.post("/v1/payment-intents") {
            header(HttpHeaders.Authorization, "Bearer test-token")
            contentType(ContentType.Application.Json)
            setBody(validBody)
        }.bodyAsText()
        val intentId = Regex("\\\"id\\\":\\\"([^\\\"]+)").find(created)!!.groupValues[1]
        val response = client.post("/v1/webhooks/mtn/$intentId") { setBody("{}") }
        assertEquals(HttpStatusCode.OK, response.status)
        val checked = client.get("/v1/payment-intents/$intentId") {
            header(HttpHeaders.Authorization, "Bearer test-token")
        }.bodyAsText()
        assertTrue(checked.contains("SUCCESSFUL"))
    }
}
