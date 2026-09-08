package com.leo

import com.google.api.gax.rpc.AlreadyExistsException
import com.google.firebase.cloud.FirestoreClient
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

interface PaymentStore {
    val durable: Boolean
    fun create(idempotencyKey: String, value: PaymentIntentResponse)
    fun byId(id: String): PaymentIntentResponse?
    fun byIdempotencyKey(businessId: String, key: String): PaymentIntentResponse?
    fun byProviderReference(reference: String): PaymentIntentResponse?
    fun update(value: PaymentIntentResponse)
    fun markWebhook(id: String): Boolean
    fun all(): List<PaymentIntentResponse>
}

class InMemoryPaymentStore : PaymentStore {
    override val durable = false
    private val intents = ConcurrentHashMap<String, PaymentIntentResponse>()
    private val idempotencyKeys = ConcurrentHashMap<String, String>()
    private val webhookEvents = ConcurrentHashMap.newKeySet<String>()

    override fun create(idempotencyKey: String, value: PaymentIntentResponse) {
        intents[value.id] = value
        idempotencyKeys["${value.businessId}:$idempotencyKey"] = value.id
    }

    override fun byId(id: String) = intents[id]
    override fun byIdempotencyKey(businessId: String, key: String) = idempotencyKeys["$businessId:$key"]?.let(intents::get)
    override fun byProviderReference(reference: String) = intents.values.firstOrNull { it.providerReference == reference }
    override fun update(value: PaymentIntentResponse) { intents[value.id] = value }
    override fun markWebhook(id: String) = webhookEvents.add(id)
    override fun all() = intents.values.sortedByDescending { it.createdAt }
}

class FirestorePaymentStore : PaymentStore {
    override val durable = true
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val firestore get() = ensureFirebaseInitialized().let { FirestoreClient.getFirestore() }

    override fun create(idempotencyKey: String, value: PaymentIntentResponse) {
        val intentRef = firestore.collection("paymentIntents").document(value.id)
        val keyRef = firestore.collection("paymentIdempotency").document(hash("${value.businessId}:$idempotencyKey"))
        firestore.runTransaction { transaction ->
            if (transaction.get(keyRef).get().exists()) return@runTransaction null
            transaction.create(intentRef, intentDocument(value))
            transaction.create(keyRef, mapOf("intentId" to value.id, "businessId" to value.businessId, "createdAt" to value.createdAt))
            null
        }.get()
    }

    override fun byId(id: String): PaymentIntentResponse? =
        firestore.collection("paymentIntents").document(id).get().get().takeIf { it.exists() }
            ?.getString("payload")?.let { json.decodeFromString<PaymentIntentResponse>(it) }

    override fun byIdempotencyKey(businessId: String, key: String): PaymentIntentResponse? {
        val keyDoc = firestore.collection("paymentIdempotency").document(hash("$businessId:$key")).get().get()
        return keyDoc.getString("intentId")?.let(::byId)
    }

    override fun byProviderReference(reference: String): PaymentIntentResponse? =
        firestore.collection("paymentIntents").whereEqualTo("providerReference", reference).limit(1).get().get()
            .documents.firstOrNull()?.getString("payload")?.let { json.decodeFromString<PaymentIntentResponse>(it) }

    override fun update(value: PaymentIntentResponse) {
        firestore.collection("paymentIntents").document(value.id).set(intentDocument(value)).get()
    }

    override fun markWebhook(id: String): Boolean = try {
        firestore.collection("paymentWebhookEvents").document(hash(id))
            .create(mapOf("createdAt" to System.currentTimeMillis())).get()
        true
    } catch (error: Exception) {
        if (error is AlreadyExistsException || error.cause is AlreadyExistsException) false else throw error
    }

    override fun all(): List<PaymentIntentResponse> =
        firestore.collection("paymentIntents").orderBy("createdAt").limit(1_000).get().get().documents
            .mapNotNull { document -> document.getString("payload")?.let { json.decodeFromString<PaymentIntentResponse>(it) } }
            .sortedByDescending { it.createdAt }

    private fun intentDocument(value: PaymentIntentResponse) = mapOf(
        "payload" to json.encodeToString(value),
        "businessId" to value.businessId,
        "providerReference" to value.providerReference,
        "status" to value.status.name,
        "createdAt" to value.createdAt,
        "updatedAt" to value.updatedAt
    )
}

fun paymentStoreFromEnvironment(): PaymentStore =
    if (System.getenv("SUBTRACK_PAYMENT_STORE").equals("firestore", true)) FirestorePaymentStore()
    else InMemoryPaymentStore()

private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
