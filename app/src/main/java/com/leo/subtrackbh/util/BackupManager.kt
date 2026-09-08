package com.leo.subtrackbh.util

import com.leo.subtrackbh.core.data.local.entity.*
import org.json.JSONArray
import org.json.JSONObject

class BackupManager {
    fun buildPlainTextBackup(
        subscribers: List<SubscriberEntity>,
        plans: List<PlanEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>
    ): String = buildString {
        appendLine("SubTrack BH Local Backup")
        appendLine()
        appendLine("[Subscribers]")
        appendLine(CsvExporter.subscribers(subscribers, plans))
        appendLine("[Payments]")
        appendLine(CsvExporter.payments(payments))
        appendLine("[Expenses]")
        appendLine(CsvExporter.expenses(expenses))
    }

    fun buildJsonBackup(
        subscribers: List<SubscriberEntity>,
        plans: List<PlanEntity>,
        payments: List<PaymentEntity>,
        expenses: List<ExpenseEntity>,
        rooms: List<RoomEntity>,
        devices: List<DeviceRecordEntity>,
        templates: List<MessageTemplateEntity>,
        reminders: List<ReminderLogEntity>,
        contacts: List<SubscriberContactEntity> = emptyList(),
        notifications: List<AppNotificationEntity> = emptyList(),
        subscriptionWindows: List<SubscriptionWindowEntity> = emptyList(),
        paymentAllocations: List<PaymentAllocationEntity> = emptyList(),
        downtimeRecords: List<DowntimeRecordEntity> = emptyList()
    ): String = JSONObject()
        .put("schemaVersion", 2)
        .put("app", "SubTrack BH")
        .put("exportedAt", System.currentTimeMillis())
        .put("plans", JSONArray(plans.map { it.toJson() }))
        .put("rooms", JSONArray(rooms.map { it.toJson() }))
        .put("subscribers", JSONArray(subscribers.map { it.toJson() }))
        .put("payments", JSONArray(payments.map { it.toJson() }))
        .put("expenses", JSONArray(expenses.map { it.toJson() }))
        .put("devices", JSONArray(devices.map { it.toJson() }))
        .put("contacts", JSONArray(contacts.map { it.toJson() }))
        .put("templates", JSONArray(templates.map { it.toJson() }))
        .put("reminders", JSONArray(reminders.map { it.toJson() }))
        .put("notifications", JSONArray(notifications.map { it.toJson() }))
        .put("subscriptionWindows", JSONArray(subscriptionWindows.map { it.toJson() }))
        .put("paymentAllocations", JSONArray(paymentAllocations.map { it.toJson() }))
        .put("downtimeRecords", JSONArray(downtimeRecords.map { it.toJson() }))
        .toString(2)

    fun parseJsonBackup(json: String): BackupPayload {
        val root = JSONObject(json)
        require(root.optString("app") == "SubTrack BH" || root.has("subscribers")) {
            "This does not look like a SubTrack BH backup"
        }
        return BackupPayload(
            plans = root.array("plans").mapObjects { it.toPlan() },
            rooms = root.array("rooms").mapObjects { it.toRoom() },
            subscribers = root.array("subscribers").mapObjects { it.toSubscriber() },
            payments = root.array("payments").mapObjects { it.toPayment() },
            expenses = root.array("expenses").mapObjects { it.toExpense() },
            devices = root.array("devices").mapObjects { it.toDevice() },
            contacts = root.array("contacts").mapObjects { it.toContact() },
            templates = root.array("templates").mapObjects { it.toTemplate() },
            reminders = root.array("reminders").mapObjects { it.toReminder() },
            notifications = root.array("notifications").mapObjects { it.toNotification() },
            subscriptionWindows = root.array("subscriptionWindows").mapObjects { it.toSubscriptionWindow() },
            paymentAllocations = root.array("paymentAllocations").mapObjects { it.toPaymentAllocation() },
            downtimeRecords = root.array("downtimeRecords").mapObjects { it.toDowntimeRecord() }
        )
    }

    private fun PlanEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("price", price)
        .put("billingCycle", billingCycle.name)
        .put("billingDurationDays", billingDurationDays)
        .put("speedLabel", speedLabel)
        .put("description", description)
        .put("isActive", isActive)
        .putSync(this.remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun SubscriberEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("fullName", fullName)
        .put("phoneNumber", phoneNumber)
        .put("subscriberEmail", subscriberEmail)
        .put("roomLabel", roomLabel)
        .put("roomId", roomId)
        .put("planId", planId)
        .put("status", status.name)
        .put("lifecycleStatus", lifecycleStatus.name)
        .put("accessStatus", accessStatus.name)
        .put("servicePolicyState", servicePolicyState.name)
        .put("graceEndsAtMillis", graceEndsAtMillis)
        .put("operatingPeriodId", operatingPeriodId)
        .put("accessChangedAtMillis", accessChangedAtMillis)
        .put("accessReason", accessReason)
        .put("accessChangedBy", accessChangedBy)
        .put("accessPausesBilling", accessPausesBilling)
        .put("terminatedAtMillis", terminatedAtMillis)
        .put("terminationReason", terminationReason)
        .put("terminatedBy", terminatedBy)
        .put("terminationNote", terminationNote)
        .put("joinDateMillis", joinDateMillis)
        .put("subscriptionStartDateMillis", subscriptionStartDateMillis)
        .put("installDateMillis", installDateMillis)
        .put("originalExpiryDateMillis", originalExpiryDateMillis)
        .put("nextDueDateMillis", nextDueDateMillis)
        .put("lastPaymentDateMillis", lastPaymentDateMillis)
        .put("billingDurationDays", billingDurationDays)
        .put("downtimeDaysApplied", downtimeDaysApplied)
        .put("extraCreditDays", extraCreditDays)
        .put("importedStatusLabel", importedStatusLabel)
        .put("subscriberPinHash", subscriberPinHash)
        .put("mustChangeSubscriberPin", mustChangeSubscriberPin)
        .put("suspensionPausesCountdown", suspensionPausesCountdown)
        .put("suspendedAtMillis", suspendedAtMillis)
        .put("suspendedRemainingDays", suspendedRemainingDays)
        .put("notes", notes)
        .put("inactiveAt", inactiveAt)
        .put("inactiveReason", inactiveReason)
        .put("archivedBy", archivedBy)
        .put("archiveNote", archiveNote)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun PaymentEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("packageId", packageId)
        .put("invoiceId", invoiceId)
        .put("amount", amount)
        .put("expectedAmount", expectedAmount)
        .put("grossExpectedAmount", grossExpectedAmount)
        .put("discountAmount", discountAmount)
        .put("discountReason", discountReason)
        .put("netExpectedAmount", netExpectedAmount)
        .put("periodStartMillis", periodStartMillis)
        .put("periodEndMillis", periodEndMillis)
        .put("cycleDays", cycleDays)
        .put("carriedBalanceBefore", carriedBalanceBefore)
        .put("balanceAfter", balanceAfter)
        .put("method", method.name)
        .put("reference", reference)
        .put("receivedBy", receivedBy)
        .put("oldExpiryDateMillis", oldExpiryDateMillis)
        .put("newExpiryDateMillis", newExpiryDateMillis)
        .put("periodLabel", periodLabel)
        .put("paidAt", paidAt)
        .put("paymentDateSpecified", paymentDateSpecified)
        .put("isConfirmed", isConfirmed)
        .put("isVoided", isVoided)
        .put("voidReason", voidReason)
        .put("reversedAt", reversedAt)
        .put("reversalTransactionId", reversalTransactionId)
        .put("notes", notes)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun ExpenseEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("expenseNumber", expenseNumber)
        .put("title", title)
        .put("amount", amount)
        .put("category", category.name)
        .put("customCategory", customCategory)
        .put("accountId", accountId)
        .put("paymentMethod", paymentMethod.name)
        .put("supplier", supplier)
        .put("receiptPhotoUri", receiptPhotoUri)
        .put("recurringExpense", recurringExpense)
        .put("recurrenceType", recurrenceType.name)
        .put("approvedBy", approvedBy)
        .put("paidBy", paidBy)
        .put("status", status.name)
        .put("spentAt", spentAt)
        .put("isVoided", isVoided)
        .put("voidReason", voidReason)
        .put("reversedAt", reversedAt)
        .put("reversalTransactionId", reversalTransactionId)
        .put("notes", notes)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun RoomEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("label", label)
        .put("isActive", isActive)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun DeviceRecordEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("deviceName", deviceName)
        .put("macAddress", macAddress)
        .put("deviceType", deviceType.name)
        .put("status", status.name)
        .put("addedAt", addedAt)
        .put("revokedAt", revokedAt)
        .put("notes", notes)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, addedAt, updatedAt)

    private fun SubscriberContactEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("displayName", displayName)
        .put("phoneNumber", phoneNumber)
        .put("normalizedPhone", normalizedPhone)
        .put("label", label)
        .put("isPrimary", isPrimary)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun MessageTemplateEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("key", key)
        .put("title", title)
        .put("body", body)
        .put("isDefault", isDefault)
        .put("category", category.name)
        .put("audience", audience.name)
        .put("channel", channel.name)
        .put("templateVersion", templateVersion)
        .put("isUserModified", isUserModified)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, updatedAt, updatedAt)

    private fun ReminderLogEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("templateKey", templateKey)
        .put("channel", channel.name)
        .put("status", status.name)
        .put("messagePreview", messagePreview)
        .put("sentAt", sentAt)
        .put("notes", notes)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun AppNotificationEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("targetRole", targetRole.name)
        .put("type", type.name)
        .put("title", title)
        .put("message", message)
        .put("actionRoute", actionRoute)
        .put("readAt", readAt)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun SubscriptionWindowEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("planId", planId)
        .put("planName", planName)
        .put("startDateMillis", startDateMillis)
        .put("endDateMillis", endDateMillis)
        .put("durationDays", durationDays)
        .put("baseAmount", baseAmount)
        .put("amountPaid", amountPaid)
        .put("discountAmount", discountAmount)
        .put("balance", balance)
        .put("paymentStatus", paymentStatus.name)
        .put("dateStatus", dateStatus.name)
        .put("source", source.name)
        .put("sourceNotes", sourceNotes)
        .put("isVoided", isVoided)
        .put("voidReason", voidReason)
        .put("voidedAt", voidedAt)
        .put("voidBatchId", voidBatchId)
        .put("operatingPeriodId", operatingPeriodId)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun PaymentAllocationEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("subscriberId", subscriberId)
        .put("paymentId", paymentId)
        .put("subscriptionWindowId", subscriptionWindowId)
        .put("allocationType", allocationType.name)
        .put("amount", amount)
        .put("notes", notes)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun DowntimeRecordEntity.toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("startDateMillis", startDateMillis)
        .put("endDateMillis", endDateMillis)
        .put("durationDays", durationDays)
        .put("reason", reason)
        .put("notes", notes)
        .put("appliedBy", appliedBy)
        .put("includeSuspended", includeSuspended)
        .put("isConfirmed", isConfirmed)
        .put("isApplied", isApplied)
        .put("affectedSubscriberIds", affectedSubscriberIds)
        .put("affectedWindowIds", affectedWindowIds)
        .putSync(remoteId, ownerId, syncStatus, lastSyncedAt, deletedAt, createdAt, updatedAt)

    private fun JSONObject.toPlan(): PlanEntity = PlanEntity(
        id = optLong("id", 0),
        name = optString("name"),
        price = optDouble("price", 0.0),
        billingCycle = enum("billingCycle", BillingCycle.MONTHLY),
        billingDurationDays = optInt("billingDurationDays", 30),
        speedLabel = optString("speedLabel"),
        description = optString("description"),
        isActive = optBoolean("isActive", true),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toSubscriber(): SubscriberEntity = SubscriberEntity(
        id = optLong("id", 0),
        fullName = optString("fullName"),
        phoneNumber = optString("phoneNumber"),
        subscriberEmail = optString("subscriberEmail"),
        roomLabel = optString("roomLabel"),
        roomId = longOrNull("roomId"),
        planId = longOrNull("planId"),
        status = enum("status", SubscriberStatus.PENDING),
        lifecycleStatus = enum(
            "lifecycleStatus",
            if (enum("status", SubscriberStatus.PENDING) == SubscriberStatus.INACTIVE) SubscriberLifecycleStatus.TERMINATED else SubscriberLifecycleStatus.CURRENT
        ),
        accessStatus = enum(
            "accessStatus",
            if (enum("status", SubscriberStatus.PENDING) in setOf(SubscriberStatus.SUSPENDED, SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY)) ServiceAccessStatus.BLOCKED else ServiceAccessStatus.CONNECTED
        ),
        servicePolicyState = enum("servicePolicyState", ServicePolicyState.ACTIVE),
        graceEndsAtMillis = longOrNull("graceEndsAtMillis"),
        operatingPeriodId = stringOrNull("operatingPeriodId"),
        accessChangedAtMillis = longOrNull("accessChangedAtMillis"),
        accessReason = optString("accessReason"),
        accessChangedBy = optString("accessChangedBy"),
        accessPausesBilling = optBoolean("accessPausesBilling", optBoolean("suspensionPausesCountdown", false)),
        terminatedAtMillis = longOrNull("terminatedAtMillis") ?: longOrNull("inactiveAt"),
        terminationReason = optString("terminationReason", optString("inactiveReason")),
        terminatedBy = optString("terminatedBy", optString("archivedBy")),
        terminationNote = optString("terminationNote", optString("archiveNote")),
        joinDateMillis = optLong("joinDateMillis", System.currentTimeMillis()),
        subscriptionStartDateMillis = optLong("subscriptionStartDateMillis", optLong("joinDateMillis", System.currentTimeMillis())),
        installDateMillis = longOrNull("installDateMillis"),
        originalExpiryDateMillis = longOrNull("originalExpiryDateMillis"),
        nextDueDateMillis = longOrNull("nextDueDateMillis"),
        lastPaymentDateMillis = longOrNull("lastPaymentDateMillis"),
        billingDurationDays = optInt("billingDurationDays", 30),
        downtimeDaysApplied = optInt("downtimeDaysApplied", 0),
        extraCreditDays = optInt("extraCreditDays", 0),
        importedStatusLabel = optString("importedStatusLabel"),
        subscriberPinHash = optString("subscriberPinHash"),
        mustChangeSubscriberPin = optBoolean("mustChangeSubscriberPin", true),
        suspensionPausesCountdown = optBoolean("suspensionPausesCountdown", false),
        suspendedAtMillis = longOrNull("suspendedAtMillis"),
        suspendedRemainingDays = if (has("suspendedRemainingDays") && !isNull("suspendedRemainingDays")) optInt("suspendedRemainingDays") else null,
        notes = optString("notes"),
        inactiveAt = longOrNull("inactiveAt"),
        inactiveReason = optString("inactiveReason"),
        archivedBy = optString("archivedBy"),
        archiveNote = optString("archiveNote"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toPayment(): PaymentEntity = PaymentEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId"),
        packageId = longOrNull("packageId"),
        invoiceId = longOrNull("invoiceId"),
        amount = optDouble("amount", 0.0),
        expectedAmount = optDouble("expectedAmount", optDouble("amount", 0.0)),
        grossExpectedAmount = optDouble("grossExpectedAmount", optDouble("expectedAmount", 0.0)),
        discountAmount = optDouble("discountAmount", 0.0),
        discountReason = optString("discountReason"),
        netExpectedAmount = optDouble("netExpectedAmount", optDouble("expectedAmount", 0.0)),
        periodStartMillis = optLong("periodStartMillis", optLong("paidAt", System.currentTimeMillis())),
        periodEndMillis = optLong("periodEndMillis", optLong("paidAt", System.currentTimeMillis())),
        cycleDays = optInt("cycleDays", 30),
        carriedBalanceBefore = optDouble("carriedBalanceBefore", 0.0),
        balanceAfter = optDouble("balanceAfter", 0.0),
        method = enum("method", PaymentMethod.CASH),
        reference = optString("reference"),
        receivedBy = optString("receivedBy"),
        oldExpiryDateMillis = longOrNull("oldExpiryDateMillis"),
        newExpiryDateMillis = longOrNull("newExpiryDateMillis"),
        periodLabel = optString("periodLabel"),
        paidAt = optLong("paidAt", System.currentTimeMillis()),
        paymentDateSpecified = optBoolean("paymentDateSpecified", false),
        isConfirmed = optBoolean("isConfirmed", true),
        isVoided = optBoolean("isVoided", false),
        voidReason = stringOrNull("voidReason"),
        reversedAt = longOrNull("reversedAt"),
        reversalTransactionId = longOrNull("reversalTransactionId"),
        notes = optString("notes"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", optLong("createdAt", System.currentTimeMillis()))
    )

    private fun JSONObject.toExpense(): ExpenseEntity = ExpenseEntity(
        id = optLong("id", 0),
        expenseNumber = optString("expenseNumber"),
        title = optString("title"),
        amount = optDouble("amount", 0.0),
        category = enum("category", ExpenseCategory.OTHER),
        customCategory = optString("customCategory"),
        accountId = longOrNull("accountId"),
        paymentMethod = enum("paymentMethod", PaymentMethod.CASH),
        supplier = optString("supplier"),
        receiptPhotoUri = stringOrNull("receiptPhotoUri"),
        recurringExpense = optBoolean("recurringExpense", false),
        recurrenceType = enum("recurrenceType", RecurrenceType.NONE),
        approvedBy = optString("approvedBy"),
        paidBy = optString("paidBy"),
        status = enum("status", ExpenseStatus.PAID),
        spentAt = optLong("spentAt", System.currentTimeMillis()),
        isVoided = optBoolean("isVoided", false),
        voidReason = stringOrNull("voidReason"),
        reversedAt = longOrNull("reversedAt"),
        reversalTransactionId = longOrNull("reversalTransactionId"),
        notes = optString("notes"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toRoom(): RoomEntity = RoomEntity(
        id = optLong("id", 0),
        label = optString("label"),
        isActive = optBoolean("isActive", true),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toDevice(): DeviceRecordEntity = DeviceRecordEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId"),
        deviceName = optString("deviceName"),
        macAddress = optString("macAddress"),
        deviceType = enum("deviceType", DeviceType.OTHER),
        status = enum("status", DeviceStatus.ALLOWED),
        addedAt = optLong("addedAt", System.currentTimeMillis()),
        revokedAt = longOrNull("revokedAt"),
        notes = optString("notes"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toContact(): SubscriberContactEntity = SubscriberContactEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId", 0),
        displayName = optString("displayName"),
        phoneNumber = optString("phoneNumber"),
        normalizedPhone = optString("normalizedPhone"),
        label = optString("label", "Other"),
        isPrimary = optBoolean("isPrimary", false),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toTemplate(): MessageTemplateEntity = MessageTemplateEntity(
        id = optLong("id", 0),
        key = optString("key"),
        title = optString("title"),
        body = optString("body"),
        isDefault = optBoolean("isDefault", false),
        category = enum("category", TemplateCategory.GENERAL),
        audience = enum("audience", TemplateAudience.SUBSCRIBER),
        channel = enum("channel", TemplateChannel.ANY),
        templateVersion = optInt("templateVersion", 1),
        isUserModified = optBoolean("isUserModified", false),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toReminder(): ReminderLogEntity = ReminderLogEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId"),
        templateKey = optString("templateKey"),
        channel = enum("channel", ReminderChannel.WHATSAPP),
        status = enum("status", ReminderStatus.PENDING),
        messagePreview = optString("messagePreview"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        sentAt = longOrNull("sentAt"),
        notes = optString("notes"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toNotification(): AppNotificationEntity = AppNotificationEntity(
        id = optLong("id", 0),
        subscriberId = longOrNull("subscriberId"),
        targetRole = enum("targetRole", NotificationTargetRole.ADMIN),
        type = enum("type", NotificationType.ADMIN_ACTION),
        title = optString("title"),
        message = optString("message"),
        actionRoute = optString("actionRoute"),
        readAt = longOrNull("readAt"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toSubscriptionWindow(): SubscriptionWindowEntity = SubscriptionWindowEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId"),
        planId = longOrNull("planId"),
        planName = optString("planName", "Monthly"),
        startDateMillis = optLong("startDateMillis", System.currentTimeMillis()),
        endDateMillis = optLong("endDateMillis", System.currentTimeMillis()),
        durationDays = optInt("durationDays", 30),
        baseAmount = optDouble("baseAmount", 0.0),
        amountPaid = optDouble("amountPaid", 0.0),
        discountAmount = optDouble("discountAmount", 0.0),
        balance = optDouble("balance", 0.0),
        paymentStatus = enum("paymentStatus", WindowPaymentStatus.UNPAID),
        dateStatus = enum("dateStatus", WindowDateStatus.QUEUED),
        source = enum("source", SubscriptionWindowSource.MANUAL),
        sourceNotes = optString("sourceNotes"),
        isVoided = optBoolean("isVoided", false),
        voidReason = stringOrNull("voidReason"),
        voidedAt = longOrNull("voidedAt"),
        voidBatchId = stringOrNull("voidBatchId"),
        operatingPeriodId = stringOrNull("operatingPeriodId"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toPaymentAllocation(): PaymentAllocationEntity = PaymentAllocationEntity(
        id = optLong("id", 0),
        subscriberId = optLong("subscriberId"),
        paymentId = optLong("paymentId"),
        subscriptionWindowId = longOrNull("subscriptionWindowId"),
        allocationType = enum("allocationType", PaymentAllocationType.NEW_SUBSCRIPTION),
        amount = optDouble("amount", 0.0),
        notes = optString("notes"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.toDowntimeRecord(): DowntimeRecordEntity = DowntimeRecordEntity(
        id = optLong("id", 0),
        startDateMillis = optLong("startDateMillis", System.currentTimeMillis()),
        endDateMillis = optLong("endDateMillis", System.currentTimeMillis()),
        durationDays = optInt("durationDays", 0),
        reason = optString("reason", "Global service downtime"),
        notes = optString("notes"),
        appliedBy = optString("appliedBy"),
        includeSuspended = optBoolean("includeSuspended", false),
        isConfirmed = optBoolean("isConfirmed", true),
        isApplied = optBoolean("isApplied", false),
        affectedSubscriberIds = optString("affectedSubscriberIds"),
        affectedWindowIds = optString("affectedWindowIds"),
        remoteId = stringOrNull("remoteId"),
        ownerId = stringOrNull("ownerId"),
        syncStatus = enum("syncStatus", SyncState.PENDING_SYNC),
        lastSyncedAt = longOrNull("lastSyncedAt"),
        deletedAt = longOrNull("deletedAt"),
        createdAt = optLong("createdAt", System.currentTimeMillis()),
        updatedAt = optLong("updatedAt", System.currentTimeMillis())
    )

    private fun JSONObject.putSync(
        remoteId: String?,
        ownerId: String?,
        syncStatus: SyncState,
        lastSyncedAt: Long?,
        deletedAt: Long?,
        createdAt: Long,
        updatedAt: Long
    ): JSONObject = put("remoteId", remoteId)
        .put("ownerId", ownerId)
        .put("syncStatus", syncStatus.name)
        .put("lastSyncedAt", lastSyncedAt)
        .put("deletedAt", deletedAt)
        .put("createdAt", createdAt)
        .put("updatedAt", updatedAt)

    private fun JSONObject.array(name: String): JSONArray = optJSONArray(name) ?: JSONArray()

    private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        List(length()) { index -> transform(getJSONObject(index)) }

    private fun JSONObject.stringOrNull(name: String): String? =
        if (!has(name) || isNull(name)) null else optString(name).takeIf { it.isNotBlank() }

    private fun JSONObject.longOrNull(name: String): Long? =
        if (!has(name) || isNull(name)) null else optLong(name)

    private inline fun <reified T : Enum<T>> JSONObject.enum(name: String, default: T): T =
        runCatching { enumValueOf<T>(optString(name, default.name)) }.getOrDefault(default)
}

data class BackupPayload(
    val plans: List<PlanEntity>,
    val rooms: List<RoomEntity>,
    val subscribers: List<SubscriberEntity>,
    val payments: List<PaymentEntity>,
    val expenses: List<ExpenseEntity>,
    val devices: List<DeviceRecordEntity>,
    val contacts: List<SubscriberContactEntity>,
    val templates: List<MessageTemplateEntity>,
    val reminders: List<ReminderLogEntity>,
    val notifications: List<AppNotificationEntity>,
    val subscriptionWindows: List<SubscriptionWindowEntity>,
    val paymentAllocations: List<PaymentAllocationEntity>,
    val downtimeRecords: List<DowntimeRecordEntity>
)
