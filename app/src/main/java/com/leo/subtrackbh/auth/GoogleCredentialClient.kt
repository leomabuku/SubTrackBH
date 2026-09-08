package com.leo.subtrackbh.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.leo.subtrackbh.R

object GoogleCredentialClient {
    const val ADMIN_EMAIL = "leokmabuku@gmail.com"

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

    fun configurationMessage(rawMessage: String): String {
        val normalized = rawMessage.lowercase()
        return if (
            "developer console" in normalized ||
            "error 10" in normalized ||
            "response from one tap: 10" in normalized ||
            "[28444]" in normalized
        ) {
            "Google sign-in is not configured for this app build. Add the admin app SHA fingerprints in Firebase, refresh google-services.json, then follow docs/GOOGLE_SIGN_IN_SETUP.md."
        } else {
            "Google sign-in was not completed: $rawMessage"
        }
    }
}
