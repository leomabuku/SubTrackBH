package com.leo.subtrackbh.subscriber.data.cloud

import android.content.Context
import android.os.Build
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.subscriber.data.local.db.SubscriberDatabase
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SubscriberCloudRepository(
    private val context: Context,
    private val database: SubscriberDatabase,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun refreshForSignedInUser(): Long {
        val user = auth.currentUser ?: error("Sign in to your verified account first")
        val email = user.email?.lowercase() ?: error("Google account has no email")
        require(user.isEmailVerified) { "Verify the Google email before using subscriber cloud access" }

        val directory = firestore.collection("businessDirectory").document("subtrackbh").get().await()
        val businessId = directory.getString("businessId") ?: error("SubTrack BH cloud directory is not initialized. Ask the admin to sync once.")
        val profileDoc = firestore.collection("businesses").document(businessId)
            .collection("subscribers")
            .whereEqualTo("subscriberEmail", email)
            .limit(1)
            .get().await().documents.firstOrNull()
            ?: error("No subscriber account is linked to $email. Ask the admin to add this email to your profile and sync.")

        val existing = database.subscriberDao().getByRemoteId(profileDoc.id)
        val remoteUpdatedAt = profileDoc.getTimestamp("updatedAt")?.toDate()?.time ?: System.currentTimeMillis()
        val profile = (existing ?: SubscriberEntity(
            fullName = profileDoc.getString("fullName").orEmpty(),
            phoneNumber = profileDoc.getString("phoneNumber").orEmpty(),
            subscriberEmail = email,
            roomLabel = profileDoc.getString("roomLabel").orEmpty()
        )).copy(
            fullName = profileDoc.getString("fullName").orEmpty(),
            phoneNumber = profileDoc.getString("phoneNumber").orEmpty(),
            subscriberEmail = email,
            roomLabel = profileDoc.getString("roomLabel").orEmpty(),
            roomId = profileDoc.getLong("roomId"),
            status = enumValueOrDefault(profileDoc.getString("status"), SubscriberStatus.PENDING),
            lifecycleStatus = enumValueOrDefault(
                profileDoc.getString("lifecycleStatus"),
                if (profileDoc.getString("status") == SubscriberStatus.INACTIVE.name) SubscriberLifecycleStatus.TERMINATED else SubscriberLifecycleStatus.CURRENT
            ),
            accessStatus = enumValueOrDefault(
                profileDoc.getString("accessStatus"),
                if (profileDoc.getString("status") in setOf(SubscriberStatus.SUSPENDED.name, SubscriberStatus.DISCONNECTED.name, SubscriberStatus.DISCONNECTED_MANUALLY.name)) ServiceAccessStatus.BLOCKED else ServiceAccessStatus.CONNECTED
            ),
            servicePolicyState = enumValueOrDefault(profileDoc.getString("servicePolicyState"), ServicePolicyState.ACTIVE),
            graceEndsAtMillis = profileDoc.getLong("graceEndsAtMillis"),
            operatingPeriodId = profileDoc.getString("operatingPeriodId"),
            accessChangedAtMillis = profileDoc.getLong("accessChangedAtMillis"),
            accessReason = profileDoc.getString("accessReason").orEmpty(),
            accessChangedBy = profileDoc.getString("accessChangedBy").orEmpty(),
            accessPausesBilling = profileDoc.getBoolean("accessPausesBilling") ?: false,
            terminatedAtMillis = profileDoc.getLong("terminatedAtMillis"),
            terminationReason = profileDoc.getString("terminationReason").orEmpty(),
            terminatedBy = profileDoc.getString("terminatedBy").orEmpty(),
            terminationNote = profileDoc.getString("terminationNote").orEmpty(),
            joinDateMillis = profileDoc.getLong("joinDateMillis") ?: existing?.joinDateMillis ?: System.currentTimeMillis(),
            subscriptionStartDateMillis = profileDoc.getLong("subscriptionStartDateMillis") ?: existing?.subscriptionStartDateMillis ?: System.currentTimeMillis(),
            installDateMillis = profileDoc.getLong("installDateMillis"),
            originalExpiryDateMillis = profileDoc.getLong("originalExpiryDateMillis"),
            nextDueDateMillis = profileDoc.getLong("nextDueDateMillis"),
            lastPaymentDateMillis = profileDoc.getLong("lastPaymentDateMillis"),
            billingDurationDays = profileDoc.getLong("billingDurationDays")?.toInt() ?: 30,
            downtimeDaysApplied = profileDoc.getLong("downtimeDaysApplied")?.toInt() ?: 0,
            extraCreditDays = profileDoc.getLong("extraCreditDays")?.toInt() ?: 0,
            suspendedAtMillis = profileDoc.getLong("suspendedAtMillis"),
            suspendedRemainingDays = profileDoc.getLong("suspendedRemainingDays")?.toInt(),
            notes = profileDoc.getString("notes").orEmpty(),
            inactiveAt = profileDoc.getLong("inactiveAt"),
            inactiveReason = profileDoc.getString("inactiveReason").orEmpty(),
            archivedBy = profileDoc.getString("archivedBy").orEmpty(),
            archiveNote = profileDoc.getString("archiveNote").orEmpty(),
            remoteId = profileDoc.id,
            ownerId = businessId,
            syncStatus = SyncState.SYNCED,
            lastSyncedAt = System.currentTimeMillis(),
            updatedAt = remoteUpdatedAt
        )
        val localId = if (existing == null) database.subscriberDao().insert(profile) else {
            database.subscriberDao().update(profile)
            existing.id
        }

        syncSubscriptionWindows(businessId, profileDoc.id, localId)
        syncPayments(businessId, profileDoc.id, localId)
        syncInvoices(businessId, profileDoc.id, localId)
        syncReceipts(businessId, profileDoc.id, localId)
        context.getSharedPreferences("subscriber_cloud", Context.MODE_PRIVATE)
            .edit().putString("business_id", businessId).putLong("subscriber_id", localId).apply()
        registerDeviceToken(businessId, email)
        return localId
    }

    suspend fun submitSupportTicket(subscriberId: Long, ticket: SupportTicketEntity) {
        val profile = database.subscriberDao().getById(subscriberId) ?: error("Subscriber not found")
        val businessId = profile.ownerId ?: error("Cloud account is not connected")
        val uid = auth.currentUser?.uid ?: error("Sign in to your account first")
        firestore.collection("businesses").document(businessId).collection("supportTickets")
            .document(ticket.remoteId ?: "TICKET_${ticket.createdAt}_$uid")
            .set(mapOf(
                "subscriberRemoteId" to profile.remoteId,
                "subscriberEmail" to profile.subscriberEmail,
                "subscriberAuthUid" to uid,
                "category" to ticket.category.name,
                "priority" to ticket.priority.name,
                "status" to ticket.status.name,
                "message" to ticket.message,
                "createdAt" to ticket.createdAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
    }

    suspend fun registerCurrentToken() {
        val user = auth.currentUser ?: return
        val prefs = context.getSharedPreferences("subscriber_cloud", Context.MODE_PRIVATE)
        val businessId = prefs.getString("business_id", null) ?: return
        registerDeviceToken(businessId, user.email?.lowercase().orEmpty())
    }

    private suspend fun registerDeviceToken(businessId: String, email: String) {
        val user = auth.currentUser ?: return
        val token = FirebaseMessaging.getInstance().token.await()
        val prefs = context.getSharedPreferences("subscriber_cloud", Context.MODE_PRIVATE)
        val installationId = prefs.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString("installation_id", it).apply()
        }
        val device = mapOf(
                "installationId" to installationId,
                "userId" to user.uid,
                "role" to "SUBSCRIBER",
                "subscriberAuthUid" to user.uid,
                "subscriberEmail" to email,
                "token" to token,
                "platform" to "ANDROID",
                "model" to "${Build.MANUFACTURER} ${Build.MODEL}",
                "sessionStatus" to "ACTIVE",
                "appVersion" to runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull(),
                "locale" to java.util.Locale.getDefault().toLanguageTag(),
                "timezone" to java.util.TimeZone.getDefault().id,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        val business = firestore.collection("businesses").document(businessId)
        business.collection("accountDevices").document(installationId).set(device, SetOptions.merge()).await()
        // Compatibility registration for older push-dispatch jobs during the v2 rollout.
        business.collection("subscriberDevices").document(user.uid).set(device, SetOptions.merge()).await()
    }

    private suspend fun syncPayments(businessId: String, remoteSubscriberId: String, localId: Long) {
        val email = auth.currentUser?.email?.lowercase() ?: return
        val docs = collection(businessId, "payments").whereEqualTo("subscriberEmail", email).get().await().documents
        docs.forEach { doc ->
            val old = database.paymentDao().getByRemoteId(doc.id)
            if (doc.getLong("deletedAt") != null) {
                old?.let { database.paymentDao().deleteById(it.id) }
                return@forEach
            }
            val entity = (old ?: PaymentEntity(subscriberId = localId, amount = doc.getDouble("amount") ?: 0.0, periodLabel = doc.getString("periodLabel").orEmpty())).copy(
                subscriberId = localId,
                packageId = doc.getLong("packageId"),
                invoiceId = doc.getLong("invoiceId"),
                amount = doc.getDouble("amount") ?: 0.0,
                expectedAmount = doc.getDouble("expectedAmount") ?: 0.0,
                grossExpectedAmount = doc.getDouble("grossExpectedAmount") ?: doc.getDouble("expectedAmount") ?: 0.0,
                discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                discountReason = doc.getString("discountReason").orEmpty(),
                netExpectedAmount = doc.getDouble("netExpectedAmount") ?: doc.getDouble("expectedAmount") ?: 0.0,
                periodStartMillis = doc.getLong("periodStartMillis") ?: doc.getLong("paidAt") ?: 0L,
                periodEndMillis = doc.getLong("periodEndMillis") ?: doc.getLong("newExpiryDateMillis") ?: 0L,
                cycleDays = doc.getLong("cycleDays")?.toInt() ?: 30,
                carriedBalanceBefore = doc.getDouble("carriedBalanceBefore") ?: 0.0,
                balanceAfter = doc.getDouble("balanceAfter") ?: 0.0,
                method = enumValueOrDefault(doc.getString("method"), PaymentMethod.CASH),
                paidAt = doc.getLong("paidAt") ?: 0L,
                reference = doc.getString("reference").orEmpty(),
                receivedBy = doc.getString("receivedBy").orEmpty(),
                oldExpiryDateMillis = doc.getLong("oldExpiryDateMillis"),
                newExpiryDateMillis = doc.getLong("newExpiryDateMillis"),
                periodLabel = doc.getString("periodLabel").orEmpty(),
                paymentDateSpecified = doc.getBoolean("paymentDateSpecified") ?: false,
                isConfirmed = doc.getBoolean("isConfirmed") ?: true,
                isVoided = doc.getBoolean("isVoided") ?: false,
                voidReason = doc.getString("voidReason"),
                reversedAt = doc.getLong("reversedAt"),
                notes = doc.getString("notes").orEmpty(),
                remoteId = doc.id, ownerId = businessId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(), deletedAt = doc.getLong("deletedAt")
            )
            database.paymentDao().insert(entity)
        }
    }

    private suspend fun syncSubscriptionWindows(businessId: String, remoteSubscriberId: String, localId: Long) {
        val email = auth.currentUser?.email?.lowercase() ?: return
        collection(businessId, "subscriptionWindows").whereEqualTo("subscriberEmail", email).get().await().documents.forEach { doc ->
            val old = database.subscriptionWindowDao().getByRemoteId(doc.id)
            if (doc.getLong("deletedAt") != null) {
                old?.let { database.subscriptionWindowDao().delete(it) }
                return@forEach
            }
            val start = doc.getLong("startDateMillis") ?: return@forEach
            val end = doc.getLong("endDateMillis") ?: return@forEach
            val entity = (old ?: SubscriptionWindowEntity(
                subscriberId = localId,
                planName = doc.getString("planName") ?: "Subscription",
                startDateMillis = start,
                endDateMillis = end,
                durationDays = doc.getLong("durationDays")?.toInt() ?: 30,
                baseAmount = doc.getDouble("baseAmount") ?: 0.0
            )).copy(
                subscriberId = localId,
                planName = doc.getString("planName") ?: "Subscription",
                startDateMillis = start,
                endDateMillis = end,
                durationDays = doc.getLong("durationDays")?.toInt() ?: 30,
                baseAmount = doc.getDouble("baseAmount") ?: 0.0,
                amountPaid = doc.getDouble("amountPaid") ?: 0.0,
                discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                balance = doc.getDouble("balance") ?: 0.0,
                paymentStatus = enumValueOrDefault(doc.getString("paymentStatus"), WindowPaymentStatus.UNPAID),
                dateStatus = enumValueOrDefault(doc.getString("dateStatus"), WindowDateStatus.QUEUED),
                source = enumValueOrDefault(doc.getString("source"), SubscriptionWindowSource.REPAIR),
                sourceNotes = doc.getString("sourceNotes").orEmpty(),
                isVoided = doc.getBoolean("isVoided") ?: false,
                voidReason = doc.getString("voidReason"),
                voidedAt = doc.getLong("voidedAt"),
                voidBatchId = doc.getString("voidBatchId"),
                operatingPeriodId = doc.getString("operatingPeriodId"),
                deletedAt = doc.getLong("deletedAt"),
                remoteId = doc.id, ownerId = businessId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            )
            if (old == null) database.subscriptionWindowDao().insert(entity) else database.subscriptionWindowDao().update(entity)
        }
    }

    private suspend fun syncInvoices(businessId: String, remoteSubscriberId: String, localId: Long) {
        val email = auth.currentUser?.email?.lowercase() ?: return
        collection(businessId, "invoices").whereEqualTo("subscriberEmail", email).get().await().documents.forEach { doc ->
            val old = database.invoiceDao().getByRemoteId(doc.id)
            if (doc.getLong("deletedAt") != null) {
                old?.let { database.invoiceDao().deleteById(it.id) }
                return@forEach
            }
            val entity = (old ?: InvoiceEntity(
                invoiceNumber = doc.getString("invoiceNumber") ?: doc.id,
                subscriberId = localId,
                billingPeriodStart = doc.getLong("billingPeriodStart") ?: 0L,
                billingPeriodEnd = doc.getLong("billingPeriodEnd") ?: 0L,
                grossAmount = doc.getDouble("grossAmount") ?: 0.0,
                dueAt = doc.getLong("dueAt") ?: 0L
            )).copy(
                subscriberId = localId,
                billingPeriodStart = doc.getLong("billingPeriodStart") ?: 0L,
                billingPeriodEnd = doc.getLong("billingPeriodEnd") ?: 0L,
                grossAmount = doc.getDouble("grossAmount") ?: 0.0,
                discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                creditAmount = doc.getDouble("creditAmount") ?: 0.0,
                taxAmount = doc.getDouble("taxAmount") ?: 0.0,
                netAmount = doc.getDouble("netAmount") ?: 0.0,
                amountPaid = doc.getDouble("amountPaid") ?: 0.0,
                balance = doc.getDouble("balance") ?: 0.0,
                status = enumValueOrDefault(doc.getString("status"), InvoiceStatus.ISSUED),
                issuedAt = doc.getLong("issuedAt") ?: 0L,
                dueAt = doc.getLong("dueAt") ?: 0L,
                notes = doc.getString("notes").orEmpty(),
                isVoided = doc.getBoolean("isVoided") ?: false,
                voidReason = doc.getString("voidReason"),
                reversedAt = doc.getLong("reversedAt"),
                remoteId = doc.id, ownerId = businessId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(), deletedAt = doc.getLong("deletedAt")
            )
            if (old == null) database.invoiceDao().insert(entity) else database.invoiceDao().update(entity)
        }
    }

    private suspend fun syncReceipts(businessId: String, remoteSubscriberId: String, localId: Long) {
        val email = auth.currentUser?.email?.lowercase() ?: return
        collection(businessId, "receipts").whereEqualTo("subscriberEmail", email).get().await().documents.forEach { doc ->
            val old = database.receiptDao().getByRemoteId(doc.id)
            if (doc.getLong("deletedAt") != null) {
                old?.let { database.receiptDao().deleteById(it.id) }
                return@forEach
            }
            val localPaymentId = doc.getString("paymentRemoteId")
                ?.let { database.paymentDao().getByRemoteId(it)?.id }
                ?: old?.paymentId ?: doc.getLong("paymentId") ?: 0L
            val localInvoiceId = doc.getString("invoiceRemoteId")
                ?.let { database.invoiceDao().getByRemoteId(it)?.id }
                ?: old?.invoiceId
            val entity = (old ?: ReceiptEntity(
                receiptNumber = doc.getString("receiptNumber") ?: doc.id,
                subscriberId = localId,
                paymentId = localPaymentId,
                amount = doc.getDouble("amount") ?: 0.0,
                method = enumValueOrDefault(doc.getString("method"), PaymentMethod.CASH)
            )).copy(
                subscriberId = localId,
                paymentId = localPaymentId,
                invoiceId = localInvoiceId,
                amount = doc.getDouble("amount") ?: 0.0,
                method = enumValueOrDefault(doc.getString("method"), PaymentMethod.CASH),
                reference = doc.getString("reference").orEmpty(),
                receivedBy = doc.getString("receivedBy") ?: "ADMIN",
                receivedAt = doc.getLong("receivedAt") ?: 0L,
                balanceAfterPayment = doc.getDouble("balanceAfterPayment") ?: 0.0,
                notes = doc.getString("notes").orEmpty(),
                isVoided = doc.getBoolean("isVoided") ?: false,
                voidReason = doc.getString("voidReason"),
                reversedAt = doc.getLong("reversedAt"),
                remoteId = doc.id, ownerId = businessId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(), deletedAt = doc.getLong("deletedAt")
            )
            if (old == null) database.receiptDao().insert(entity) else database.receiptDao().update(entity)
        }
    }

    private fun collection(businessId: String, name: String) =
        firestore.collection("businesses").document(businessId).collection(name)

    private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
        runCatching { enumValueOf<T>(value.orEmpty()) }.getOrDefault(default)
}
