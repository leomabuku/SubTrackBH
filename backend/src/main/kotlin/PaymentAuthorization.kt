package com.leo

import com.google.auth.oauth2.GoogleCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.cloud.FirestoreClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

interface PaymentAuthorizer {
    suspend fun authorized(bearerToken: String?, businessId: String, subscriberRemoteId: String): Boolean
}

class DefaultPaymentAuthorizer(private val config: PaymentConfig) : PaymentAuthorizer {
    override suspend fun authorized(bearerToken: String?, businessId: String, subscriberRemoteId: String): Boolean {
        if (bearerToken.isNullOrBlank()) return false
        if (config.apiToken.isNotBlank() && bearerToken == config.apiToken) return true
        return verifyFirebaseSubscriber(bearerToken, businessId, subscriberRemoteId)
    }

    private suspend fun verifyFirebaseSubscriber(token: String, businessId: String, subscriberRemoteId: String): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                ensureFirebaseInitialized()
                val decoded = FirebaseAuth.getInstance().verifyIdToken(token)
                val email = decoded.email?.trim()?.lowercase().orEmpty()
                if (email.isBlank() || decoded.claims["email_verified"] != true) return@runCatching false
                val subscriber = FirestoreClient.getFirestore()
                    .collection("businesses").document(businessId)
                    .collection("subscribers").document(subscriberRemoteId)
                    .get().get()
                subscriber.exists() && subscriber.getString("subscriberEmail")?.trim()?.lowercase() == email
            }.getOrDefault(false)
        }
}

internal fun ensureFirebaseInitialized() {
    if (FirebaseApp.getApps().isNotEmpty()) return
    val options = FirebaseOptions.builder()
        .setCredentials(GoogleCredentials.getApplicationDefault())
        .build()
    FirebaseApp.initializeApp(options)
}
