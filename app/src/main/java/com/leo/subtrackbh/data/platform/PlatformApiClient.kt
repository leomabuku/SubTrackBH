package com.leo.subtrackbh.data.platform

import com.google.firebase.auth.FirebaseAuth
import com.leo.subtrackbh.BuildConfig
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class PlatformApiClient(
    private val baseUrl: String = BuildConfig.PLATFORM_API_BASE_URL.trimEnd('/'),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val client: HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        expectSuccess = false
    }
) {
    val isConfigured get() = baseUrl.startsWith("https://")

    suspend fun currentBusinessId(): String {
        val user = auth.currentUser ?: error("Administrator cloud sign-in is required")
        val token = user.getIdToken(false).await()
        return token.claims["businessId"] as? String ?: user.uid
    }

    suspend fun configuration(): JsonObject = get("/v2/config", authenticated = false)
    suspend fun overview(businessId: String): JsonObject = get("/v2/admin/overview?businessId=$businessId")
    suspend fun routerState(businessId: String): JsonObject = get("/v2/admin/router-simulator?businessId=$businessId")
    suspend fun operatingPeriods(businessId: String): List<JsonObject> = getList("/v2/admin/operating-periods?businessId=$businessId")

    suspend fun configureRouter(businessId: String, online: Boolean, failNext: Boolean = false, timeoutNext: Boolean = false): JsonObject =
        post("/v2/admin/router-simulator", buildJsonObject {
            put("businessId", businessId); put("online", online); put("failNextCommand", failNext); put("timeoutNextCommand", timeoutNext)
        })

    suspend fun evaluateAccess(businessId: String): JsonObject =
        post("/v2/admin/access-policy/evaluate", buildJsonObject { put("businessId", businessId) })

    suspend fun startPeriod(businessId: String, name: String, backupId: String, reason: String): JsonObject =
        post("/v2/admin/operating-periods/start", buildJsonObject {
            put("businessId", businessId); put("name", name); put("backupId", backupId); put("reason", reason)
            put("carryRooms", true); put("carryPlans", true); put("carryTemplates", true); put("carrySettings", true)
        })

    private suspend fun get(path: String, authenticated: Boolean = true): JsonObject {
        check(isConfigured) { "Platform API URL is not configured" }
        val response = client.get("$baseUrl$path") { if (authenticated) header(HttpHeaders.Authorization, "Bearer ${token()}") }
        if (!response.status.isSuccess()) error(response.bodyAsText().take(500))
        return response.body()
    }

    private suspend fun getList(path: String): List<JsonObject> {
        check(isConfigured) { "Platform API URL is not configured" }
        val response = client.get("$baseUrl$path") { header(HttpHeaders.Authorization, "Bearer ${token()}") }
        if (!response.status.isSuccess()) error(response.bodyAsText().take(500))
        return response.body()
    }

    private suspend fun post(path: String, body: JsonObject): JsonObject {
        check(isConfigured) { "Platform API URL is not configured" }
        val response = client.post("$baseUrl$path") {
            header(HttpHeaders.Authorization, "Bearer ${token()}")
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        if (!response.status.isSuccess()) error(response.bodyAsText().take(500))
        return response.body()
    }

    private suspend fun token(): String = auth.currentUser?.getIdToken(false)?.await()?.token
        ?: error("Sign in with the approved administrator account first")
}
