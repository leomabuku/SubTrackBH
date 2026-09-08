package com.leo.subtrackbh.data.sync

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.DocumentReference
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.data.local.entity.SyncState
import com.leo.subtrackbh.core.data.local.entity.ServiceEventEntity
import com.leo.subtrackbh.core.data.local.entity.ServiceEventType
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.ServicePolicyState
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.TemplateAudience
import com.leo.subtrackbh.core.data.local.entity.TemplateCategory
import com.leo.subtrackbh.core.data.local.entity.TemplateChannel
import com.leo.subtrackbh.core.util.RecordIds
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.data.local.entity.AppSettingEntity
import com.leo.subtrackbh.auth.GoogleCredentialClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class SyncResult(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val skipped: Int = 0,
    val pendingUploads: Int = 0,
    val failedCount: Int = 0,
    val lastSuccessfulSyncAt: Long? = null,
    val errorMessage: String? = null
) {
    val success: Boolean get() = errorMessage == null
}

class SyncRepository(
    private val database: AppDatabase,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun syncNow(): SyncResult = withContext(Dispatchers.IO) {
        val user = auth.currentUser ?: return@withContext SyncResult(errorMessage = "Not signed in")
        if (user.isAnonymous || !user.isEmailVerified) return@withContext SyncResult(errorMessage = "A verified administrator account is required")
        val token = user.getIdToken(false).await()
        val userId = (token.claims["businessId"] as? String)?.takeIf { it.isNotBlank() } ?: user.uid
        val claimedRoles = when (val value = token.claims["roles"]) {
            is List<*> -> value.filterIsInstance<String>()
            is String -> listOf(value)
            else -> emptyList()
        }
        val accountRoles = firestore.collection("businesses").document(userId).collection("userAccounts")
            .document(user.uid).get().await().get("roles") as? List<*> ?: emptyList<Any>()
        val roles = (claimedRoles + accountRoles.filterIsInstance<String>()).toSet()
        val legacyOwner = roles.isEmpty() && user.email.equals(GoogleCredentialClient.ADMIN_EMAIL, ignoreCase = true)
        if (!legacyOwner && roles.none { it in setOf("OWNER", "ADMIN", "ACCOUNTANT") }) {
            return@withContext SyncResult(errorMessage = "This account does not have an administrator or accountant role")
        }
        
        try {
            writeSyncHeartbeat("manual", userId)
            writeBusinessDirectory(userId)
            val pushed = pushPendingChanges(userId)
            val pulled = pullChanges(userId)
            val completedAt = System.currentTimeMillis()
            database.appSettingDao().insert(AppSettingEntity(Constants.LAST_SUCCESSFUL_SYNC_KEY, completedAt.toString()))
            database.appSettingDao().deleteByKey(Constants.LAST_SYNC_ERROR_KEY)
            SyncResult(pushed = pushed, pulled = pulled, pendingUploads = pendingUploadCount(), lastSuccessfulSyncAt = completedAt)
        } catch (e: Exception) {
            val message = e.message ?: "Firebase sync failed"
            database.appSettingDao().insert(AppSettingEntity(Constants.LAST_SYNC_ERROR_KEY, message))
            SyncResult(pendingUploads = pendingUploadCount(), failedCount = 1, errorMessage = message)
        }
    }

    suspend fun currentStatus(): SyncResult = withContext(Dispatchers.IO) {
        SyncResult(
            pendingUploads = pendingUploadCount(),
            failedCount = if (database.appSettingDao().getByKey(Constants.LAST_SYNC_ERROR_KEY) == null) 0 else 1,
            lastSuccessfulSyncAt = database.appSettingDao().getByKey(Constants.LAST_SUCCESSFUL_SYNC_KEY)?.value?.toLongOrNull(),
            errorMessage = database.appSettingDao().getByKey(Constants.LAST_SYNC_ERROR_KEY)?.value
        )
    }

    private suspend fun pendingUploadCount(): Int =
        database.subscriberDao().getPendingSync().size +
            database.planDao().getPendingSync().size +
            database.paymentDao().getPendingSync().size +
            database.subscriptionWindowDao().getPendingSync().size +
            database.paymentAllocationDao().getPendingSync().size +
            database.invoiceDao().getPendingSync().size +
            database.receiptDao().getPendingSync().size +
            database.accountingTransactionDao().getPendingSync().size +
            database.serviceEventDao().getPendingSync().size +
            database.expenseDao().getPendingSync().size +
            database.roomDao().getPendingSync().size +
            database.messageTemplateDao().getPendingSync().size +
            database.downtimeRecordDao().getPendingSync().size +
            database.auditLogDao().getPendingSync().size +
            database.supportTicketDao().getPendingSync().size

    private suspend fun pushPendingChanges(userId: String): Int {
        var totalPushed = 0
        
        // 1. Sync Subscribers
        database.subscriberDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("SUB")
            val data = mapOf(
                "fullName" to entity.fullName,
                "phoneNumber" to entity.phoneNumber,
                "subscriberEmail" to entity.subscriberEmail.lowercase(),
                "roomLabel" to entity.roomLabel,
                "roomId" to entity.roomId,
                "status" to entity.status.name,
                "lifecycleStatus" to entity.lifecycleStatus.name,
                "accessStatus" to entity.accessStatus.name,
                "servicePolicyState" to entity.servicePolicyState.name,
                "graceEndsAtMillis" to entity.graceEndsAtMillis,
                "operatingPeriodId" to entity.operatingPeriodId,
                "accessChangedAtMillis" to entity.accessChangedAtMillis,
                "accessReason" to entity.accessReason,
                "accessChangedBy" to entity.accessChangedBy,
                "accessPausesBilling" to entity.accessPausesBilling,
                "terminatedAtMillis" to entity.terminatedAtMillis,
                "terminationReason" to entity.terminationReason,
                "terminatedBy" to entity.terminatedBy,
                "terminationNote" to entity.terminationNote,
                "planId" to entity.planId,
                "joinDateMillis" to entity.joinDateMillis,
                "subscriptionStartDateMillis" to entity.subscriptionStartDateMillis,
                "installDateMillis" to entity.installDateMillis,
                "originalExpiryDateMillis" to entity.originalExpiryDateMillis,
                "nextDueDateMillis" to entity.nextDueDateMillis,
                "lastPaymentDateMillis" to entity.lastPaymentDateMillis,
                "billingDurationDays" to entity.billingDurationDays,
                "downtimeDaysApplied" to entity.downtimeDaysApplied,
                "extraCreditDays" to entity.extraCreditDays,
                "importedStatusLabel" to entity.importedStatusLabel,
                "suspensionPausesCountdown" to entity.suspensionPausesCountdown,
                "suspendedAtMillis" to entity.suspendedAtMillis,
                "suspendedRemainingDays" to entity.suspendedRemainingDays,
                "notes" to entity.notes,
                "inactiveAt" to entity.inactiveAt,
                "inactiveReason" to entity.inactiveReason,
                "archivedBy" to entity.archivedBy,
                "archiveNote" to entity.archiveNote,
                "deviceName" to entity.deviceName,
                "macAddress" to entity.macAddress,
                "routerUsername" to entity.routerUsername,
                "routerProfile" to entity.routerProfile,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("subscribers").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.subscriberDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 2. Sync Plans
        database.planDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("PLAN")
            val data = mapOf(
                "name" to entity.name,
                "price" to entity.price,
                "billingCycle" to entity.billingCycle.name,
                "billingDurationDays" to entity.billingDurationDays,
                "downloadSpeedMbps" to entity.downloadSpeedMbps,
                "uploadSpeedMbps" to entity.uploadSpeedMbps,
                "allowedDevices" to entity.allowedDevices,
                "routerProfileName" to entity.routerProfileName,
                "isActive" to entity.isActive,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("packages").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.planDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 3. Sync Payments
        database.paymentDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("PAY")
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            val data = mapOf(
                "subscriberId" to entity.subscriberId,
                "subscriberRemoteId" to subscriber?.remoteId,
                "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                "packageId" to entity.packageId,
                "invoiceId" to entity.invoiceId,
                "amount" to entity.amount,
                "expectedAmount" to entity.expectedAmount,
                "grossExpectedAmount" to entity.grossExpectedAmount,
                "discountAmount" to entity.discountAmount,
                "discountReason" to entity.discountReason,
                "netExpectedAmount" to entity.netExpectedAmount,
                "periodStartMillis" to entity.periodStartMillis,
                "periodEndMillis" to entity.periodEndMillis,
                "cycleDays" to entity.cycleDays,
                "carriedBalanceBefore" to entity.carriedBalanceBefore,
                "balanceAfter" to entity.balanceAfter,
                "method" to entity.method.name,
                "paidAt" to entity.paidAt,
                "reference" to entity.reference,
                "receivedBy" to entity.receivedBy,
                "oldExpiryDateMillis" to entity.oldExpiryDateMillis,
                "newExpiryDateMillis" to entity.newExpiryDateMillis,
                "periodLabel" to entity.periodLabel,
                "paymentDateSpecified" to entity.paymentDateSpecified,
                "isConfirmed" to entity.isConfirmed,
                "isVoided" to entity.isVoided,
                "voidReason" to entity.voidReason,
                "reversedAt" to entity.reversedAt,
                "reversalTransactionId" to entity.reversalTransactionId,
                "notes" to entity.notes,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("payments").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.paymentDao().insert(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // Billing windows and allocations are canonical reconciliation records. They are
        // synchronized independently so a repair is reproduced on every admin device.
        database.subscriptionWindowDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("WINDOW")
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            businessDocument(userId).collection("subscriptionWindows").document(remoteId)
                .set(mapOf(
                    "subscriberId" to entity.subscriberId,
                    "subscriberRemoteId" to subscriber?.remoteId,
                    "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                    "planId" to entity.planId,
                    "planName" to entity.planName,
                    "startDateMillis" to entity.startDateMillis,
                    "endDateMillis" to entity.endDateMillis,
                    "durationDays" to entity.durationDays,
                    "baseAmount" to entity.baseAmount,
                    "amountPaid" to entity.amountPaid,
                    "discountAmount" to entity.discountAmount,
                    "balance" to entity.balance,
                    "paymentStatus" to entity.paymentStatus.name,
                    "dateStatus" to entity.dateStatus.name,
                    "source" to entity.source.name,
                    "sourceNotes" to entity.sourceNotes,
                    "isVoided" to entity.isVoided,
                    "voidReason" to entity.voidReason,
                    "voidedAt" to entity.voidedAt,
                    "voidBatchId" to entity.voidBatchId,
                    "operatingPeriodId" to entity.operatingPeriodId,
                    "ownerId" to userId,
                    "deletedAt" to entity.deletedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                ), SetOptions.merge()).await()
            database.subscriptionWindowDao().update(entity.copy(
                remoteId = remoteId, ownerId = userId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        database.paymentAllocationDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("ALLOC")
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            val payment = database.paymentDao().getById(entity.paymentId)
            val window = entity.subscriptionWindowId?.let { database.subscriptionWindowDao().getById(it) }
            businessDocument(userId).collection("paymentAllocations").document(remoteId)
                .set(mapOf(
                    "subscriberId" to entity.subscriberId,
                    "subscriberRemoteId" to subscriber?.remoteId,
                    "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                    "paymentId" to entity.paymentId,
                    "paymentRemoteId" to payment?.remoteId,
                    "subscriptionWindowId" to entity.subscriptionWindowId,
                    "subscriptionWindowRemoteId" to window?.remoteId,
                    "allocationType" to entity.allocationType.name,
                    "amount" to entity.amount,
                    "notes" to entity.notes,
                    "ownerId" to userId,
                    "deletedAt" to entity.deletedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                ), SetOptions.merge()).await()
            database.paymentAllocationDao().update(entity.copy(
                remoteId = remoteId, ownerId = userId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 4. Sync Expenses
        database.expenseDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "EXP_${entity.id}"
            val data = mapOf(
                "title" to entity.title,
                "expenseNumber" to entity.expenseNumber,
                "amount" to entity.amount,
                "category" to entity.category.name,
                "customCategory" to entity.customCategory,
                "accountId" to entity.accountId,
                "paymentMethod" to entity.paymentMethod.name,
                "supplier" to entity.supplier,
                "receiptPhotoUri" to entity.receiptPhotoUri,
                "recurringExpense" to entity.recurringExpense,
                "recurrenceType" to entity.recurrenceType.name,
                "approvedBy" to entity.approvedBy,
                "paidBy" to entity.paidBy,
                "spentAt" to entity.spentAt,
                "status" to entity.status.name,
                "isVoided" to entity.isVoided,
                "voidReason" to entity.voidReason,
                "reversedAt" to entity.reversedAt,
                "reversalTransactionId" to entity.reversalTransactionId,
                "notes" to entity.notes,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("expenses").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.expenseDao().insert(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 5. Sync Rooms
        database.roomDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "ROOM_${entity.id}"
            val data = mapOf(
                "label" to entity.label,
                "isActive" to entity.isActive,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("rooms").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.roomDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // Message templates are versioned and user edits always win over seeded defaults.
        database.messageTemplateDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("TPL")
            val data = mapOf(
                "key" to entity.key,
                "title" to entity.title,
                "body" to entity.body,
                "isDefault" to entity.isDefault,
                "category" to entity.category.name,
                "audience" to entity.audience.name,
                "channel" to entity.channel.name,
                "templateVersion" to entity.templateVersion,
                "isUserModified" to entity.isUserModified,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("messageTemplates").document(remoteId)
                .set(data, SetOptions.merge())
                .await()

            database.messageTemplateDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 6. Sync Devices
        database.deviceRecordDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "DEV_${entity.id}"
            val data = mapOf(
                "subscriberId" to entity.subscriberId,
                "deviceName" to entity.deviceName,
                "macAddress" to entity.macAddress,
                "deviceType" to entity.deviceType.name,
                "status" to entity.status.name,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("devices").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            
            database.deviceRecordDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 7. Sync Invoices
        database.invoiceDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "INV_${entity.id}"
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            val data = mapOf(
                "subscriberId" to entity.subscriberId,
                "subscriberRemoteId" to subscriber?.remoteId,
                "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                "invoiceNumber" to entity.invoiceNumber,
                "subscriptionWindowId" to entity.subscriptionWindowId,
                "subscriptionWindowRemoteId" to entity.subscriptionWindowId?.let { database.subscriptionWindowDao().getById(it)?.remoteId },
                "billingPeriodStart" to entity.billingPeriodStart,
                "billingPeriodEnd" to entity.billingPeriodEnd,
                "grossAmount" to entity.grossAmount,
                "discountAmount" to entity.discountAmount,
                "creditAmount" to entity.creditAmount,
                "taxAmount" to entity.taxAmount,
                "amountPaid" to entity.amountPaid,
                "balance" to entity.balance,
                "netAmount" to entity.netAmount,
                "status" to entity.status.name,
                "issuedAt" to entity.issuedAt,
                "dueAt" to entity.dueAt,
                "notes" to entity.notes,
                "isVoided" to entity.isVoided,
                "voidReason" to entity.voidReason,
                "reversedAt" to entity.reversedAt,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("invoices").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            database.invoiceDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 8. Sync Receipts
        database.receiptDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "RCT_${entity.id}"
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            val data = mapOf(
                "paymentId" to entity.paymentId,
                "paymentRemoteId" to database.paymentDao().getById(entity.paymentId)?.remoteId,
                "invoiceId" to entity.invoiceId,
                "invoiceRemoteId" to entity.invoiceId?.let { database.invoiceDao().getById(it)?.remoteId },
                "subscriberId" to entity.subscriberId,
                "subscriberRemoteId" to subscriber?.remoteId,
                "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                "receiptNumber" to entity.receiptNumber,
                "amount" to entity.amount,
                "method" to entity.method.name,
                "reference" to entity.reference,
                "receivedBy" to entity.receivedBy,
                "receivedAt" to entity.receivedAt,
                "balanceAfterPayment" to entity.balanceAfterPayment,
                "notes" to entity.notes,
                "isVoided" to entity.isVoided,
                "voidReason" to entity.voidReason,
                "reversedAt" to entity.reversedAt,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("receipts").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            database.receiptDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // 9. Sync Accounting Transactions
        database.accountingTransactionDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: "TXN_${entity.id}"
            val subscriber = entity.subscriberId?.let { database.subscriberDao().getById(it) }
            val data = mapOf(
                "transactionNumber" to entity.transactionNumber,
                "amount" to entity.amount,
                "transactionType" to entity.transactionType.name,
                "subscriberId" to entity.subscriberId,
                "subscriberRemoteId" to subscriber?.remoteId,
                "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                "invoiceId" to entity.invoiceId,
                "invoiceRemoteId" to entity.invoiceId?.let { database.invoiceDao().getById(it)?.remoteId },
                "receiptId" to entity.receiptId,
                "receiptRemoteId" to entity.receiptId?.let { database.receiptDao().getById(it)?.remoteId },
                "paymentId" to entity.paymentId,
                "paymentRemoteId" to entity.paymentId?.let { database.paymentDao().getById(it)?.remoteId },
                "expenseId" to entity.expenseId,
                "creditNoteId" to entity.creditNoteId,
                "debitAccountId" to entity.debitAccountId,
                "creditAccountId" to entity.creditAccountId,
                "description" to entity.description,
                "reference" to entity.reference,
                "transactionDate" to entity.transactionDate,
                "createdBy" to entity.createdBy,
                "isReversed" to entity.isReversed,
                "reversalOfTransactionId" to entity.reversalOfTransactionId,
                "voidReason" to entity.voidReason,
                "ownerId" to userId,
                "deletedAt" to entity.deletedAt,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            businessDocument(userId)
                .collection("accountingTransactions").document(remoteId)
                .set(data, SetOptions.merge())
                .await()
            database.accountingTransactionDao().update(entity.copy(
                remoteId = remoteId,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        database.serviceEventDao().getPendingSync().forEach { entity ->
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            businessDocument(userId).collection("serviceEvents").document(entity.remoteId)
                .set(mapOf(
                    "subscriberId" to entity.subscriberId,
                    "subscriberRemoteId" to subscriber?.remoteId,
                    "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                    "type" to entity.type.name,
                    "effectiveAt" to entity.effectiveAt,
                    "reason" to entity.reason,
                    "performedBy" to entity.performedBy,
                    "notes" to entity.notes,
                    "ownerId" to userId,
                    "updatedAt" to FieldValue.serverTimestamp()
                ), SetOptions.merge()).await()
            database.serviceEventDao().update(entity.copy(
                ownerId = userId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        // Outages and audit logs are append-safe. Stable document IDs make retries idempotent.
        database.downtimeRecordDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("OUTAGE")
            businessDocument(userId).collection("outages").document(remoteId)
                .set(
                    mapOf(
                        "title" to entity.title,
                        "reason" to entity.reason,
                        "startDateTime" to entity.startDateMillis,
                        "endDateTime" to entity.endDateMillis,
                        "creditDays" to entity.durationDays,
                        "creditHours" to entity.creditHours,
                        "affectedSubscriberIds" to entity.affectedSubscriberIds,
                        "createdBy" to entity.appliedBy,
                        "notes" to entity.notes,
                        "deletedAt" to entity.deletedAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
            database.downtimeRecordDao().update(
                entity.copy(remoteId = remoteId, ownerId = userId, syncStatus = SyncState.SYNCED, lastSyncedAt = System.currentTimeMillis())
            )
            totalPushed++
        }

        database.auditLogDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("AUDIT")
            businessDocument(userId).collection("auditLogs").document(remoteId)
                .set(
                    mapOf(
                        "actionType" to entity.action,
                        "entityType" to entity.entityType,
                        "entityId" to entity.entityId,
                        "oldValue" to entity.oldValueJson,
                        "newValue" to entity.newValueJson,
                        "reason" to entity.reason,
                        "performedBy" to entity.performedBy,
                        "createdAt" to entity.createdAt,
                        "deviceInfo" to entity.deviceInfo
                    )
                ).await()
            database.auditLogDao().update(
                entity.copy(remoteId = remoteId, ownerId = userId, syncStatus = SyncState.SYNCED, lastSyncedAt = System.currentTimeMillis())
            )
            totalPushed++
        }

        database.supportTicketDao().getPendingSync().forEach { entity ->
            val remoteId = entity.remoteId ?: RecordIds.new("TICKET")
            val subscriber = database.subscriberDao().getById(entity.subscriberId)
            businessDocument(userId).collection("supportTickets").document(remoteId)
                .set(mapOf(
                    "subscriberRemoteId" to subscriber?.remoteId,
                    "subscriberEmail" to subscriber?.subscriberEmail?.lowercase(),
                    "category" to entity.category.name,
                    "priority" to entity.priority.name,
                    "status" to entity.status.name,
                    "message" to entity.message,
                    "adminResponse" to entity.adminResponse,
                    "createdAt" to entity.createdAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                ), SetOptions.merge()).await()
            database.supportTicketDao().update(entity.copy(
                remoteId = remoteId, ownerId = userId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(), updatedAt = System.currentTimeMillis()
            ))
            totalPushed++
        }

        return totalPushed
    }

    private suspend fun pullChanges(userId: String): Int {
        var totalPulled = 0
        totalPulled += pullSubscribers(userId)
        totalPulled += pullPlans(userId)
        totalPulled += pullPayments(userId)
        totalPulled += pullSubscriptionWindows(userId)
        totalPulled += pullPaymentAllocations(userId)
        totalPulled += pullExpenses(userId)
        totalPulled += pullRooms(userId)
        totalPulled += pullMessageTemplates(userId)
        totalPulled += pullDevices(userId)
        totalPulled += pullInvoices(userId)
        totalPulled += pullReceipts(userId)
        totalPulled += pullTransactions(userId)
        totalPulled += pullServiceEvents(userId)
        totalPulled += pullSupportTickets(userId)
        return totalPulled
    }

    private suspend fun pullServiceEvents(userId: String): Int {
        var count = 0
        businessDocument(userId).collection("serviceEvents").get().await().documents.forEach { doc ->
            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: return@forEach
            val existing = database.serviceEventDao().getByRemoteId(doc.id)
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            if (existing?.syncStatus == SyncState.PENDING_SYNC && existing.updatedAt > remoteUpdatedAt) return@forEach
            val event = (existing ?: ServiceEventEntity(
                subscriberId = subscriberId,
                type = ServiceEventType.CONNECTED,
                effectiveAt = doc.getLong("effectiveAt") ?: 0L,
                reason = doc.getString("reason").orEmpty(),
                remoteId = doc.id
            )).copy(
                subscriberId = subscriberId,
                type = runCatching { ServiceEventType.valueOf(doc.getString("type") ?: "CONNECTED") }.getOrDefault(ServiceEventType.CONNECTED),
                effectiveAt = doc.getLong("effectiveAt") ?: 0L,
                reason = doc.getString("reason").orEmpty(),
                performedBy = doc.getString("performedBy") ?: "Admin",
                notes = doc.getString("notes").orEmpty(),
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(),
                updatedAt = remoteUpdatedAt
            )
            if (existing == null) database.serviceEventDao().insert(event) else database.serviceEventDao().update(event)
            count++
        }
        return count
    }

    private suspend fun pullSupportTickets(userId: String): Int {
        var count = 0
        businessDocument(userId).collection("supportTickets").get().await().documents.forEach { doc ->
            val remoteSubscriberId = doc.getString("subscriberRemoteId") ?: return@forEach
            val subscriber = database.subscriberDao().getByRemoteId(remoteSubscriberId) ?: return@forEach
            val existing = database.supportTicketDao().getAllForSync().firstOrNull { it.remoteId == doc.id }
            val ticket = (existing ?: com.leo.subtrackbh.core.data.local.entity.SupportTicketEntity(
                subscriberId = subscriber.id,
                category = runCatching { com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory.valueOf(doc.getString("category") ?: "OTHER") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.SupportTicketCategory.OTHER),
                message = doc.getString("message").orEmpty()
            )).copy(
                subscriberId = subscriber.id,
                priority = runCatching { com.leo.subtrackbh.core.data.local.entity.SupportTicketPriority.valueOf(doc.getString("priority") ?: "NORMAL") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.SupportTicketPriority.NORMAL),
                status = runCatching { com.leo.subtrackbh.core.data.local.entity.SupportTicketStatus.valueOf(doc.getString("status") ?: "OPEN") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.SupportTicketStatus.OPEN),
                message = doc.getString("message").orEmpty(),
                adminResponse = doc.getString("adminResponse").orEmpty(),
                remoteId = doc.id, ownerId = userId, syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis()
            )
            if (existing == null) database.supportTicketDao().insert(ticket) else database.supportTicketDao().update(ticket)
            count++
        }
        return count
    }

    private suspend fun pullSubscribers(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("subscribers")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            
            val local = database.subscriberDao().getByRemoteId(remoteId)
            
            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                // If local exists and has pending changes, we might want to skip or merge.
                // For now, remote wins if it's newer than our last sync.
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) {
                    // Local is newer and not synced, skip pulling this one to avoid overwrite
                    return@forEach
                }

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.SubscriberEntity(
                    fullName = doc.getString("fullName") ?: "",
                    phoneNumber = doc.getString("phoneNumber") ?: "",
                    subscriberEmail = doc.getString("subscriberEmail") ?: "",
                    roomLabel = doc.getString("roomLabel") ?: ""
                )).copy(
                    fullName = doc.getString("fullName") ?: "",
                    phoneNumber = doc.getString("phoneNumber") ?: "",
                    subscriberEmail = doc.getString("subscriberEmail") ?: "",
                    roomLabel = doc.getString("roomLabel") ?: "",
                    roomId = doc.getLong("roomId"),
                    status = com.leo.subtrackbh.core.data.local.entity.SubscriberStatus.valueOf(doc.getString("status") ?: "PENDING"),
                    lifecycleStatus = runCatching { SubscriberLifecycleStatus.valueOf(doc.getString("lifecycleStatus") ?: "CURRENT") }
                        .getOrDefault(if (doc.getString("status") == "INACTIVE") SubscriberLifecycleStatus.TERMINATED else SubscriberLifecycleStatus.CURRENT),
                    accessStatus = runCatching { ServiceAccessStatus.valueOf(doc.getString("accessStatus") ?: "CONNECTED") }
                        .getOrDefault(if (doc.getString("status") in setOf("SUSPENDED", "DISCONNECTED", "DISCONNECTED_MANUALLY")) ServiceAccessStatus.BLOCKED else ServiceAccessStatus.CONNECTED),
                    servicePolicyState = runCatching { ServicePolicyState.valueOf(doc.getString("servicePolicyState") ?: "ACTIVE") }
                        .getOrDefault(ServicePolicyState.ACTIVE),
                    graceEndsAtMillis = doc.getLong("graceEndsAtMillis"),
                    operatingPeriodId = doc.getString("operatingPeriodId"),
                    accessChangedAtMillis = doc.getLong("accessChangedAtMillis"),
                    accessReason = doc.getString("accessReason") ?: "",
                    accessChangedBy = doc.getString("accessChangedBy") ?: "",
                    accessPausesBilling = doc.getBoolean("accessPausesBilling") ?: false,
                    terminatedAtMillis = doc.getLong("terminatedAtMillis") ?: doc.getLong("inactiveAt"),
                    terminationReason = doc.getString("terminationReason") ?: doc.getString("inactiveReason") ?: "",
                    terminatedBy = doc.getString("terminatedBy") ?: doc.getString("archivedBy") ?: "",
                    terminationNote = doc.getString("terminationNote") ?: doc.getString("archiveNote") ?: "",
                    planId = doc.getLong("planId"),
                    joinDateMillis = doc.getLong("joinDateMillis") ?: local?.joinDateMillis ?: System.currentTimeMillis(),
                    subscriptionStartDateMillis = doc.getLong("subscriptionStartDateMillis") ?: System.currentTimeMillis(),
                    installDateMillis = doc.getLong("installDateMillis"),
                    originalExpiryDateMillis = doc.getLong("originalExpiryDateMillis"),
                    nextDueDateMillis = doc.getLong("nextDueDateMillis"),
                    lastPaymentDateMillis = doc.getLong("lastPaymentDateMillis"),
                    billingDurationDays = doc.getLong("billingDurationDays")?.toInt() ?: 30,
                    downtimeDaysApplied = doc.getLong("downtimeDaysApplied")?.toInt() ?: 0,
                    extraCreditDays = doc.getLong("extraCreditDays")?.toInt() ?: 0,
                    importedStatusLabel = doc.getString("importedStatusLabel") ?: "",
                    suspensionPausesCountdown = doc.getBoolean("suspensionPausesCountdown") ?: false,
                    suspendedAtMillis = doc.getLong("suspendedAtMillis"),
                    suspendedRemainingDays = doc.getLong("suspendedRemainingDays")?.toInt(),
                    notes = doc.getString("notes") ?: "",
                    inactiveAt = doc.getLong("inactiveAt"),
                    inactiveReason = doc.getString("inactiveReason") ?: "",
                    archivedBy = doc.getString("archivedBy") ?: "",
                    archiveNote = doc.getString("archiveNote") ?: "",
                    deviceName = doc.getString("deviceName"),
                    macAddress = doc.getString("macAddress"),
                    routerUsername = doc.getString("routerUsername"),
                    routerProfile = doc.getString("routerProfile"),
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) {
                    database.subscriberDao().insert(entity)
                } else {
                    database.subscriberDao().update(entity)
                }
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullPlans(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("packages")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.planDao().getByRemoteId(remoteId)

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.PlanEntity(
                    name = doc.getString("name") ?: "",
                    price = doc.getDouble("price") ?: 0.0
                )).copy(
                    name = doc.getString("name") ?: "",
                    price = doc.getDouble("price") ?: 0.0,
                    billingCycle = com.leo.subtrackbh.core.data.local.entity.BillingCycle.valueOf(doc.getString("billingCycle") ?: "MONTHLY"),
                    billingDurationDays = doc.getLong("billingDurationDays")?.toInt() ?: 30,
                    downloadSpeedMbps = doc.getLong("downloadSpeedMbps")?.toInt(),
                    uploadSpeedMbps = doc.getLong("uploadSpeedMbps")?.toInt(),
                    allowedDevices = doc.getLong("allowedDevices")?.toInt() ?: 1,
                    routerProfileName = doc.getString("routerProfileName"),
                    isActive = doc.getBoolean("isActive") ?: true,
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.planDao().insert(entity) else database.planDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullPayments(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("payments")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.paymentDao().getByRemoteId(remoteId)
            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: 0L

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.PaymentEntity(
                    subscriberId = subscriberId,
                    packageId = doc.getLong("packageId"),
                    amount = doc.getDouble("amount") ?: 0.0,
                    expectedAmount = doc.getDouble("expectedAmount") ?: 0.0,
                    periodLabel = doc.getString("periodLabel") ?: ""
                )).copy(
                    subscriberId = subscriberId,
                    packageId = doc.getLong("packageId"),
                    invoiceId = doc.getLong("invoiceId"),
                    amount = doc.getDouble("amount") ?: 0.0,
                    expectedAmount = doc.getDouble("expectedAmount") ?: 0.0,
                    grossExpectedAmount = doc.getDouble("grossExpectedAmount") ?: doc.getDouble("expectedAmount") ?: 0.0,
                    discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                    discountReason = doc.getString("discountReason") ?: "",
                    netExpectedAmount = doc.getDouble("netExpectedAmount") ?: doc.getDouble("expectedAmount") ?: 0.0,
                    periodStartMillis = doc.getLong("periodStartMillis") ?: doc.getLong("paidAt") ?: System.currentTimeMillis(),
                    periodEndMillis = doc.getLong("periodEndMillis") ?: doc.getLong("newExpiryDateMillis") ?: System.currentTimeMillis(),
                    cycleDays = doc.getLong("cycleDays")?.toInt() ?: 30,
                    carriedBalanceBefore = doc.getDouble("carriedBalanceBefore") ?: 0.0,
                    balanceAfter = doc.getDouble("balanceAfter") ?: 0.0,
                    method = com.leo.subtrackbh.core.data.local.entity.PaymentMethod.valueOf(doc.getString("method") ?: "CASH"),
                    paidAt = doc.getLong("paidAt") ?: System.currentTimeMillis(),
                    reference = doc.getString("reference") ?: "",
                    receivedBy = doc.getString("receivedBy") ?: "",
                    oldExpiryDateMillis = doc.getLong("oldExpiryDateMillis"),
                    newExpiryDateMillis = doc.getLong("newExpiryDateMillis"),
                    periodLabel = doc.getString("periodLabel") ?: "",
                    paymentDateSpecified = doc.getBoolean("paymentDateSpecified") ?: false,
                    isConfirmed = doc.getBoolean("isConfirmed") ?: true,
                    isVoided = doc.getBoolean("isVoided") ?: false,
                    voidReason = doc.getString("voidReason"),
                    reversedAt = doc.getLong("reversedAt"),
                    reversalTransactionId = doc.getLong("reversalTransactionId"),
                    notes = doc.getString("notes") ?: "",
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.paymentDao().insert(entity) else database.paymentDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullSubscriptionWindows(userId: String): Int {
        var pulledCount = 0
        businessDocument(userId).collection("subscriptionWindows").get().await().documents.forEach { doc ->
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.subscriptionWindowDao().getByRemoteId(doc.id)
            if (local != null && (local.lastSyncedAt ?: 0L) >= remoteUpdatedAt) return@forEach
            if (local?.syncStatus == SyncState.PENDING_SYNC && local.updatedAt > remoteUpdatedAt) return@forEach

            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: return@forEach
            val start = doc.getLong("startDateMillis") ?: return@forEach
            val end = doc.getLong("endDateMillis") ?: return@forEach
            val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity(
                subscriberId = subscriberId,
                planName = doc.getString("planName") ?: "Reconciled plan",
                startDateMillis = start,
                endDateMillis = end,
                durationDays = doc.getLong("durationDays")?.toInt() ?: 30,
                baseAmount = doc.getDouble("baseAmount") ?: 0.0
            )).copy(
                subscriberId = subscriberId,
                planId = doc.getLong("planId"),
                planName = doc.getString("planName") ?: "Reconciled plan",
                startDateMillis = start,
                endDateMillis = end,
                durationDays = doc.getLong("durationDays")?.toInt() ?: 30,
                baseAmount = doc.getDouble("baseAmount") ?: 0.0,
                amountPaid = doc.getDouble("amountPaid") ?: 0.0,
                discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                balance = doc.getDouble("balance") ?: 0.0,
                paymentStatus = runCatching {
                    com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus.valueOf(doc.getString("paymentStatus") ?: "UNPAID")
                }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus.UNPAID),
                dateStatus = runCatching {
                    com.leo.subtrackbh.core.data.local.entity.WindowDateStatus.valueOf(doc.getString("dateStatus") ?: "QUEUED")
                }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.WindowDateStatus.QUEUED),
                source = runCatching {
                    com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource.valueOf(doc.getString("source") ?: "REPAIR")
                }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowSource.REPAIR),
                sourceNotes = doc.getString("sourceNotes") ?: "",
                isVoided = doc.getBoolean("isVoided") ?: false,
                voidReason = doc.getString("voidReason"),
                voidedAt = doc.getLong("voidedAt"),
                voidBatchId = doc.getString("voidBatchId"),
                operatingPeriodId = doc.getString("operatingPeriodId"),
                remoteId = doc.id,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(),
                updatedAt = remoteUpdatedAt,
                deletedAt = doc.getLong("deletedAt")
            )
            if (local == null) database.subscriptionWindowDao().insert(entity) else database.subscriptionWindowDao().update(entity)
            pulledCount++
        }
        return pulledCount
    }

    private suspend fun pullPaymentAllocations(userId: String): Int {
        var pulledCount = 0
        businessDocument(userId).collection("paymentAllocations").get().await().documents.forEach { doc ->
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.paymentAllocationDao().getByRemoteId(doc.id)
            if (local != null && (local.lastSyncedAt ?: 0L) >= remoteUpdatedAt) return@forEach
            if (local?.syncStatus == SyncState.PENDING_SYNC && local.updatedAt > remoteUpdatedAt) return@forEach

            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: return@forEach
            val paymentId = doc.getString("paymentRemoteId")
                ?.let { database.paymentDao().getByRemoteId(it)?.id }
                ?: doc.getLong("paymentId") ?: return@forEach
            if (database.paymentDao().getById(paymentId) == null) return@forEach
            val windowId = doc.getString("subscriptionWindowRemoteId")
                ?.let { database.subscriptionWindowDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriptionWindowId")?.takeIf { database.subscriptionWindowDao().getById(it) != null }
            val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity(
                subscriberId = subscriberId,
                paymentId = paymentId,
                allocationType = com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType.MANUAL_ADJUSTMENT,
                amount = doc.getDouble("amount") ?: 0.0
            )).copy(
                subscriberId = subscriberId,
                paymentId = paymentId,
                subscriptionWindowId = windowId,
                allocationType = runCatching {
                    com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType.valueOf(doc.getString("allocationType") ?: "MANUAL_ADJUSTMENT")
                }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.PaymentAllocationType.MANUAL_ADJUSTMENT),
                amount = doc.getDouble("amount") ?: 0.0,
                notes = doc.getString("notes") ?: "",
                remoteId = doc.id,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(),
                updatedAt = remoteUpdatedAt,
                deletedAt = doc.getLong("deletedAt")
            )
            if (local == null) database.paymentAllocationDao().insert(entity) else database.paymentAllocationDao().update(entity)
            pulledCount++
        }
        return pulledCount
    }

    private suspend fun pullExpenses(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("expenses")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.expenseDao().getByRemoteId(remoteId)

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.ExpenseEntity(
                    title = doc.getString("title") ?: "",
                    amount = doc.getDouble("amount") ?: 0.0
                )).copy(
                    expenseNumber = doc.getString("expenseNumber") ?: local?.expenseNumber.orEmpty(),
                    title = doc.getString("title") ?: "",
                    amount = doc.getDouble("amount") ?: 0.0,
                    category = runCatching { com.leo.subtrackbh.core.data.local.entity.ExpenseCategory.valueOf(doc.getString("category") ?: "OTHER") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.ExpenseCategory.OTHER),
                    customCategory = doc.getString("customCategory") ?: "",
                    accountId = doc.getLong("accountId"),
                    paymentMethod = runCatching { com.leo.subtrackbh.core.data.local.entity.PaymentMethod.valueOf(doc.getString("paymentMethod") ?: "CASH") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.PaymentMethod.CASH),
                    supplier = doc.getString("supplier") ?: "",
                    receiptPhotoUri = doc.getString("receiptPhotoUri"),
                    recurringExpense = doc.getBoolean("recurringExpense") ?: false,
                    recurrenceType = runCatching { com.leo.subtrackbh.core.data.local.entity.RecurrenceType.valueOf(doc.getString("recurrenceType") ?: "NONE") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.RecurrenceType.NONE),
                    approvedBy = doc.getString("approvedBy") ?: "",
                    paidBy = doc.getString("paidBy") ?: "",
                    status = runCatching { com.leo.subtrackbh.core.data.local.entity.ExpenseStatus.valueOf(doc.getString("status") ?: "PAID") }.getOrDefault(com.leo.subtrackbh.core.data.local.entity.ExpenseStatus.PAID),
                    spentAt = doc.getLong("spentAt") ?: System.currentTimeMillis(),
                    isVoided = doc.getBoolean("isVoided") ?: false,
                    voidReason = doc.getString("voidReason"),
                    reversedAt = doc.getLong("reversedAt"),
                    reversalTransactionId = doc.getLong("reversalTransactionId"),
                    notes = doc.getString("notes") ?: "",
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.expenseDao().insert(entity) else database.expenseDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullMessageTemplates(userId: String): Int {
        var pulledCount = 0
        businessDocument(userId).collection("messageTemplates").get().await().documents.forEach { doc ->
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.messageTemplateDao().getByRemoteId(doc.id)
                ?: doc.getString("key")?.let { database.messageTemplateDao().getByKey(it) }
            if (local?.syncStatus == SyncState.PENDING_SYNC && local.updatedAt > remoteUpdatedAt) return@forEach
            if (local != null && (local.lastSyncedAt ?: 0L) >= remoteUpdatedAt) return@forEach

            val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity(
                key = doc.getString("key") ?: doc.id,
                title = doc.getString("title") ?: "Message template",
                body = doc.getString("body") ?: ""
            )).copy(
                key = doc.getString("key") ?: local?.key ?: doc.id,
                title = doc.getString("title") ?: local?.title ?: "Message template",
                body = doc.getString("body") ?: local?.body.orEmpty(),
                isDefault = doc.getBoolean("isDefault") ?: false,
                category = runCatching { TemplateCategory.valueOf(doc.getString("category") ?: "GENERAL") }.getOrDefault(TemplateCategory.GENERAL),
                audience = runCatching { TemplateAudience.valueOf(doc.getString("audience") ?: "SUBSCRIBER") }.getOrDefault(TemplateAudience.SUBSCRIBER),
                channel = runCatching { TemplateChannel.valueOf(doc.getString("channel") ?: "ANY") }.getOrDefault(TemplateChannel.ANY),
                templateVersion = doc.getLong("templateVersion")?.toInt() ?: 1,
                isUserModified = doc.getBoolean("isUserModified") ?: false,
                remoteId = doc.id,
                ownerId = userId,
                syncStatus = SyncState.SYNCED,
                lastSyncedAt = System.currentTimeMillis(),
                updatedAt = remoteUpdatedAt,
                deletedAt = doc.getLong("deletedAt")
            )
            if (local == null) database.messageTemplateDao().insert(entity) else database.messageTemplateDao().update(entity)
            pulledCount++
        }
        return pulledCount
    }

    private suspend fun pullRooms(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("rooms")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.roomDao().getByRemoteId(remoteId)

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.RoomEntity(
                    label = doc.getString("label") ?: ""
                )).copy(
                    label = doc.getString("label") ?: "",
                    isActive = doc.getBoolean("isActive") ?: true,
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.roomDao().insert(entity) else database.roomDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullDevices(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("devices")
            .get()
            .await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.deviceRecordDao().getByRemoteId(remoteId)

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.DeviceRecordEntity(
                    subscriberId = doc.getLong("subscriberId") ?: 0L,
                    deviceName = doc.getString("deviceName") ?: "",
                    macAddress = doc.getString("macAddress") ?: ""
                )).copy(
                    subscriberId = doc.getLong("subscriberId") ?: 0L,
                    deviceName = doc.getString("deviceName") ?: "",
                    macAddress = doc.getString("macAddress") ?: "",
                    deviceType = com.leo.subtrackbh.core.data.local.entity.DeviceType.valueOf(doc.getString("deviceType") ?: "OTHER"),
                    status = com.leo.subtrackbh.core.data.local.entity.DeviceStatus.valueOf(doc.getString("status") ?: "ACTIVE"),
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.deviceRecordDao().insert(entity) else database.deviceRecordDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullInvoices(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("invoices").get().await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.invoiceDao().getByRemoteId(remoteId)
            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: 0L
            val windowId = doc.getString("subscriptionWindowRemoteId")
                ?.let { database.subscriptionWindowDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriptionWindowId")

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.InvoiceEntity(
                    invoiceNumber = doc.getString("invoiceNumber") ?: "",
                    subscriberId = subscriberId,
                    billingPeriodStart = doc.getLong("billingPeriodStart") ?: 0L,
                    billingPeriodEnd = doc.getLong("billingPeriodEnd") ?: 0L,
                    grossAmount = doc.getDouble("grossAmount") ?: 0.0,
                    dueAt = doc.getLong("dueAt") ?: 0L
                )).copy(
                    invoiceNumber = doc.getString("invoiceNumber") ?: "",
                    subscriberId = subscriberId,
                    subscriptionWindowId = windowId,
                    billingPeriodStart = doc.getLong("billingPeriodStart") ?: 0L,
                    billingPeriodEnd = doc.getLong("billingPeriodEnd") ?: 0L,
                    grossAmount = doc.getDouble("grossAmount") ?: 0.0,
                    discountAmount = doc.getDouble("discountAmount") ?: 0.0,
                    creditAmount = doc.getDouble("creditAmount") ?: 0.0,
                    taxAmount = doc.getDouble("taxAmount") ?: 0.0,
                    netAmount = doc.getDouble("netAmount") ?: 0.0,
                    amountPaid = doc.getDouble("amountPaid") ?: 0.0,
                    balance = doc.getDouble("balance") ?: 0.0,
                    status = com.leo.subtrackbh.core.data.local.entity.InvoiceStatus.valueOf(doc.getString("status") ?: "ISSUED"),
                    issuedAt = doc.getLong("issuedAt") ?: System.currentTimeMillis(),
                    dueAt = doc.getLong("dueAt") ?: 0L,
                    notes = doc.getString("notes") ?: "",
                    isVoided = doc.getBoolean("isVoided") ?: false,
                    voidReason = doc.getString("voidReason"),
                    reversedAt = doc.getLong("reversedAt"),
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.invoiceDao().insert(entity) else database.invoiceDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullReceipts(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("receipts").get().await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.receiptDao().getByRemoteId(remoteId)
            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId") ?: 0L
            val paymentId = doc.getString("paymentRemoteId")
                ?.let { database.paymentDao().getByRemoteId(it)?.id }
                ?: doc.getLong("paymentId") ?: 0L
            val invoiceId = doc.getString("invoiceRemoteId")
                ?.let { database.invoiceDao().getByRemoteId(it)?.id }
                ?: doc.getLong("invoiceId")

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.ReceiptEntity(
                    receiptNumber = doc.getString("receiptNumber") ?: "",
                    subscriberId = subscriberId,
                    paymentId = paymentId,
                    amount = doc.getDouble("amount") ?: 0.0,
                    method = com.leo.subtrackbh.core.data.local.entity.PaymentMethod.valueOf(doc.getString("method") ?: "CASH")
                )).copy(
                    receiptNumber = doc.getString("receiptNumber") ?: "",
                    subscriberId = subscriberId,
                    paymentId = paymentId,
                    invoiceId = invoiceId,
                    amount = doc.getDouble("amount") ?: 0.0,
                    method = com.leo.subtrackbh.core.data.local.entity.PaymentMethod.valueOf(doc.getString("method") ?: "CASH"),
                    reference = doc.getString("reference") ?: "",
                    receivedBy = doc.getString("receivedBy") ?: "ADMIN",
                    receivedAt = doc.getLong("receivedAt") ?: System.currentTimeMillis(),
                    balanceAfterPayment = doc.getDouble("balanceAfterPayment") ?: 0.0,
                    notes = doc.getString("notes") ?: "",
                    isVoided = doc.getBoolean("isVoided") ?: false,
                    voidReason = doc.getString("voidReason"),
                    reversedAt = doc.getLong("reversedAt"),
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.receiptDao().insert(entity) else database.receiptDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun pullTransactions(userId: String): Int {
        var pulledCount = 0
        val snapshot = businessDocument(userId)
            .collection("accountingTransactions").get().await()

        snapshot.documents.forEach { doc ->
            val remoteId = doc.id
            val remoteUpdatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val local = database.accountingTransactionDao().getByRemoteId(remoteId)
            val subscriberId = doc.getString("subscriberRemoteId")
                ?.let { database.subscriberDao().getByRemoteId(it)?.id }
                ?: doc.getLong("subscriberId")
            val invoiceId = doc.getString("invoiceRemoteId")
                ?.let { database.invoiceDao().getByRemoteId(it)?.id }
                ?: doc.getLong("invoiceId")
            val receiptId = doc.getString("receiptRemoteId")
                ?.let { database.receiptDao().getByRemoteId(it)?.id }
                ?: doc.getLong("receiptId")
            val paymentId = doc.getString("paymentRemoteId")
                ?.let { database.paymentDao().getByRemoteId(it)?.id }
                ?: doc.getLong("paymentId")

            if (local == null || (local.lastSyncedAt ?: 0L) < remoteUpdatedAt) {
                if (local?.syncStatus == SyncState.PENDING_SYNC && (local.updatedAt > remoteUpdatedAt)) return@forEach

                val entity = (local ?: com.leo.subtrackbh.core.data.local.entity.AccountingTransactionEntity(
                    transactionNumber = doc.getString("transactionNumber") ?: "",
                    transactionType = com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType.valueOf(doc.getString("transactionType") ?: "ADJUSTMENT"),
                    amount = doc.getDouble("amount") ?: 0.0,
                    debitAccountId = doc.getLong("debitAccountId") ?: 0L,
                    creditAccountId = doc.getLong("creditAccountId") ?: 0L,
                    description = doc.getString("description") ?: ""
                )).copy(
                    transactionNumber = doc.getString("transactionNumber") ?: "",
                    amount = doc.getDouble("amount") ?: 0.0,
                    transactionType = com.leo.subtrackbh.core.data.local.entity.AccountingTransactionType.valueOf(doc.getString("transactionType") ?: "ADJUSTMENT"),
                    subscriberId = subscriberId,
                    invoiceId = invoiceId,
                    receiptId = receiptId,
                    paymentId = paymentId,
                    expenseId = doc.getLong("expenseId"),
                    creditNoteId = doc.getLong("creditNoteId"),
                    debitAccountId = doc.getLong("debitAccountId") ?: 0L,
                    creditAccountId = doc.getLong("creditAccountId") ?: 0L,
                    description = doc.getString("description") ?: "",
                    reference = doc.getString("reference") ?: "",
                    transactionDate = doc.getLong("transactionDate") ?: System.currentTimeMillis(),
                    createdBy = doc.getString("createdBy") ?: "SYSTEM",
                    isReversed = doc.getBoolean("isReversed") ?: false,
                    reversalOfTransactionId = doc.getLong("reversalOfTransactionId"),
                    voidReason = doc.getString("voidReason"),
                    remoteId = remoteId,
                    ownerId = userId,
                    syncStatus = SyncState.SYNCED,
                    lastSyncedAt = System.currentTimeMillis(),
                    updatedAt = remoteUpdatedAt,
                    deletedAt = doc.getLong("deletedAt")
                )

                if (local == null) database.accountingTransactionDao().insert(entity) else database.accountingTransactionDao().update(entity)
                pulledCount++
            }
        }
        return pulledCount
    }

    private suspend fun writeSyncHeartbeat(trigger: String, userId: String) {
        val payload = mapOf(
            "trigger" to trigger,
            "userId" to userId,
            "createdAt" to Timestamp.now(),
            "serverUpdatedAt" to FieldValue.serverTimestamp(),
            "backend" to "firebase"
        )
        businessDocument(userId)
            .collection("syncMeta").document("heartbeat")
            .set(payload)
            .await()
    }

    private suspend fun writeBusinessDirectory(userId: String) {
        firestore.collection("businessDirectory").document("subtrackbh")
            .set(
                mapOf(
                    "businessId" to userId,
                    "name" to "SubTrack BH",
                    "adminEmail" to GoogleCredentialClient.ADMIN_EMAIL,
                    "updatedAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            )
            .await()
    }

    private fun businessDocument(businessId: String): DocumentReference =
        firestore.collection("businesses").document(businessId)
}
