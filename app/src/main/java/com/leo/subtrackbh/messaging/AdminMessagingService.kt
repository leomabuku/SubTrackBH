package com.leo.subtrackbh.messaging

import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.leo.subtrackbh.auth.GoogleCredentialClient
import com.leo.subtrackbh.data.sync.subTrackFirestore
import com.leo.subtrackbh.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AdminMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        CoroutineScope(Dispatchers.IO).launch { AdminDeviceRegistrar.register(token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val title = message.notification?.title ?: message.data["title"] ?: "SubTrack BH"
        val body = message.notification?.body ?: message.data["body"] ?: return
        NotificationHelper.showAdminNotification(this, title, body, message.messageId?.hashCode() ?: body.hashCode())
    }
}

object AdminDeviceRegistrar {
    suspend fun registerCurrentToken() = register(FirebaseMessaging.getInstance().token.await())

    suspend fun register(token: String) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        if (user.isAnonymous || !user.isEmailVerified) return
        val firestore = subTrackFirestore()
        val tokenResult = user.getIdToken(false).await()
        val businessId = (tokenResult.claims["businessId"] as? String)?.takeIf(String::isNotBlank) ?: user.uid
        val claimedRoles = when (val roles = tokenResult.claims["roles"]) {
            is List<*> -> roles.filterIsInstance<String>()
            is String -> listOf(roles)
            else -> emptyList()
        }
        val storedRoles = firestore.collection("businesses").document(businessId)
            .collection("userAccounts").document(user.uid).get().await()
            .get("roles") as? List<*> ?: emptyList<Any>()
        val roles = (claimedRoles + storedRoles.filterIsInstance<String>()).toSet()
        val legacyOwner = roles.isEmpty() && user.email.equals(GoogleCredentialClient.ADMIN_EMAIL, ignoreCase = true)
        if (!legacyOwner && roles.none { it in setOf("OWNER", "ADMIN", "ACCOUNTANT", "SUPPORT_AGENT") }) return
        firestore.collection("businesses").document(businessId)
            .collection("adminDevices").document(user.uid)
            .set(mapOf(
                "adminUid" to user.uid,
                "adminEmail" to user.email,
                "token" to token,
                "platform" to "android",
                "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "updatedAt" to FieldValue.serverTimestamp()
            ), SetOptions.merge()).await()
    }
}
