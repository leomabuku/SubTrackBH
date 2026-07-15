package com.leo

import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.testing.testApplication
import kotlin.test.*

class ServerTest {
    private val config = PaymentConfig("test-token", "webhook-secret", checkoutBaseUrl = "https://sandbox.test", sandboxEnabled = true, productionEnabled = false)

    @Test fun `root endpoint is healthy`() = testApplication {
        application { configureRouting(config) }
        assertEquals(HttpStatusCode.OK, client.get("/").status)
    }

    @Test fun `intent requires authentication`() = testApplication {
        application { configureRouting(config) }
        assertEquals(HttpStatusCode.Unauthorized, client.post("/v1/payment-intents").status)
    }

    @Test fun `idempotency key returns same intent`() = testApplication {
        application { configureRouting(config) }
        val body = """{"subscriberRemoteId":"SUB-1","amountMinor":10000,"currency":"ZMW","channel":"MTN_MOMO","idempotencyKey":"payment-123"}"""
        suspend fun create() = client.post("/v1/payment-intents") {
            header(HttpHeaders.Authorization, "Bearer test-token")
            contentType(ContentType.Application.Json); setBody(body)
        }
        val first = create(); val second = create()
        assertEquals(HttpStatusCode.Created, first.status)
        assertEquals(HttpStatusCode.OK, second.status)
        assertEquals(first.bodyAsText(), second.bodyAsText())
    }

    @Test fun `webhook rejects bad signature`() = testApplication {
        application { configureRouting(config) }
        val response = client.post("/v1/webhooks/lenco") {
            header("X-Lenco-Signature", "bad"); setBody("{}")
        }
        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }
}
