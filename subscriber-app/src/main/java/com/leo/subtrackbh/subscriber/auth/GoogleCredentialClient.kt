package com.leo.subtrackbh.subscriber.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.leo.subtrackbh.subscriber.R

object GoogleCredentialClient {
    suspend fun requestIdToken(activity: Activity): String {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(activity.getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val result = CredentialManager.create(activity).getCredential(
            context = activity,
            request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        )
        val credential = result.credential
        require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            "Google did not return a valid identity credential"
        }
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    fun friendlyError(message: String): String {
        val normalized = message.lowercase()
        return if ("developer console" in normalized || "response from one tap: 10" in normalized || "[28444]" in normalized) {
            "Google sign-in is not configured for this app build. The administrator must refresh the Firebase Android configuration. You can still use the offline PIN below."
        } else {
            "Google sign-in was not completed. Check your connection or use the offline PIN below."
        }
    }
}
