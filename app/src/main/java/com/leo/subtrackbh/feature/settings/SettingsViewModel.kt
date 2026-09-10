package com.leo.subtrackbh.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.MessageTemplateEntity
import com.leo.subtrackbh.core.data.local.entity.RoomEntity
import com.leo.subtrackbh.core.data.repository.DeviceRepository
import com.leo.subtrackbh.core.data.repository.DowntimeRepository
import com.leo.subtrackbh.core.data.repository.ExpenseRepository
import com.leo.subtrackbh.core.data.repository.PaymentRepository
import com.leo.subtrackbh.core.data.repository.PlanRepository
import com.leo.subtrackbh.core.data.repository.ReminderRepository
import com.leo.subtrackbh.core.data.repository.RoomRepository
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.data.repository.AppNotificationRepository
import com.leo.subtrackbh.core.data.repository.SubscriberContactRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.core.data.repository.SubscriptionLedgerRepository
import com.leo.subtrackbh.core.data.repository.TemplateRepository
import com.leo.subtrackbh.core.data.repository.AuditLogRepository
import com.leo.subtrackbh.core.data.repository.SubscriberAdministrationService
import com.leo.subtrackbh.core.data.local.entity.AuditActorType
import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.domain.operations.AppMode
import com.leo.subtrackbh.core.domain.operations.AppModePolicy
import com.leo.subtrackbh.core.domain.operations.SensitiveAction
import com.leo.subtrackbh.data.sync.FirestoreBackupRepository
import com.leo.subtrackbh.data.sync.SyncRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.leo.subtrackbh.data.sync.subTrackFirestore
import com.leo.subtrackbh.auth.GoogleCredentialClient
import com.leo.subtrackbh.messaging.AdminDeviceRegistrar
import com.leo.subtrackbh.security.pin.PinManager
import com.leo.subtrackbh.util.BackupManager
import com.leo.subtrackbh.util.DatabaseSnapshotManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class SettingsUiState(
    val templates: List<MessageTemplateEntity> = emptyList(),
    val rooms: List<RoomEntity> = emptyList(),
    val templateId: Long? = null,
    val templateKey: String = "",
    val templateTitle: String = "",
    val templateBody: String = "",
    val currentPin: String = "",
    val newPin: String = "",
    val defaultSubscriberPin: String = "",
    val themeMode: String = "light",
    val appMode: AppMode = AppMode.SETUP_MODE,
    val signedInDisplayName: String = "Leo Mabuku",
    val whatsappGroupLink: String = "",
    val whatsappGroupLinkEdited: Boolean = false,
    val newRoomLabel: String = "",
    val globalCreditDays: String = "",
    val expiringSoonDays: String = "3",
    val importCsvData: String = "",
    val downtimeStartMillis: Long = DateUtils.todayStartMillis(),
    val downtimeEndMillis: Long = DateUtils.todayStartMillis(),
    val downtimeReason: String = "",
    val downtimeNotes: String = "",
    val includeSuspendedInDowntime: Boolean = false,
    val message: String? = null,
    val backupText: String? = null,
    val backupJson: String? = null,
    val cloudSignedIn: Boolean = false,
    val cloudOwnerId: String? = null,
    val cloudEmail: String? = null,
    val firestoreBusy: Boolean = false
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val templateRepository: TemplateRepository,
    private val subscriberRepository: SubscriberRepository,
    private val planRepository: PlanRepository,
    private val paymentRepository: PaymentRepository,
    private val expenseRepository: ExpenseRepository,
    private val deviceRepository: DeviceRepository,
    private val reminderRepository: ReminderRepository,
    private val roomRepository: RoomRepository,
    private val contactRepository: SubscriberContactRepository,
    private val notificationRepository: AppNotificationRepository,
    private val ledgerRepository: SubscriptionLedgerRepository,
    private val downtimeRepository: DowntimeRepository,
    private val syncRepository: SyncRepository,
    private val auditLogRepository: AuditLogRepository,
    private val administrationService: SubscriberAdministrationService,
    private val database: AppDatabase,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = subTrackFirestore(),
    private val firestoreBackupRepository: FirestoreBackupRepository = FirestoreBackupRepository()
) : ViewModel() {
    private val form = MutableStateFlow(SettingsUiState())

    init {
        viewModelScope.launch {
            val savedMode = settingsRepository.getSetting(Constants.APP_MODE_KEY)
            val warningDays = settingsRepository.getSetting(Constants.EXPIRING_SOON_DAYS_KEY)?.toIntOrNull()?.coerceIn(0, 30) ?: 3
            form.value = form.value.copy(
                appMode = runCatching { AppMode.valueOf(savedMode ?: "SETUP_MODE") }.getOrDefault(AppMode.SETUP_MODE),
                expiringSoonDays = warningDays.toString()
            )
        }
    }

    val state: StateFlow<SettingsUiState> =
        combine<SettingsUiState, List<MessageTemplateEntity>, List<RoomEntity>, String?, String?, SettingsUiState>(
            form,
            templateRepository.observeTemplates(),
            roomRepository.observeRooms(),
            settingsRepository.observeValue(Constants.THEME_MODE_KEY),
            settingsRepository.observeValue(Constants.WHATSAPP_GROUP_LINK_KEY)
        ) { state: SettingsUiState, templates: List<MessageTemplateEntity>, rooms: List<RoomEntity>, themeMode: String?, whatsappGroupLink: String? ->
            state.copy(
                templates = templates,
                rooms = rooms,
                themeMode = themeMode ?: "light",
                whatsappGroupLink = if (state.whatsappGroupLinkEdited) state.whatsappGroupLink else whatsappGroupLink.orEmpty(),
                cloudSignedIn = auth.currentUser?.isAnonymous == false,
                cloudOwnerId = if (auth.currentUser?.isAnonymous == false) state.cloudOwnerId ?: auth.currentUser?.uid else null,
                cloudEmail = auth.currentUser?.email
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = SettingsUiState()
        )

    val rawState: StateFlow<SettingsUiState> = form.asStateFlow()

    fun signInWithGoogle(idToken: String) {
        viewModelScope.launch {
            form.value = form.value.copy(firestoreBusy = true, message = "Signing in with Google...")
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val existing = auth.currentUser
                val result = if (existing?.isAnonymous == true) {
                    try {
                        existing.linkWithCredential(credential).await()
                    } catch (_: FirebaseAuthUserCollisionException) {
                        auth.signInWithCredential(credential).await()
                    }
                } else {
                    auth.signInWithCredential(credential).await()
                }
                val user = result.user ?: error("Google sign-in returned no Firebase user")
                require(user.isEmailVerified) { "Verify this Google account before enabling administration" }
                val token = user.getIdToken(false).await()
                val businessId = (token.claims["businessId"] as? String)?.takeIf(String::isNotBlank) ?: user.uid
                val claimedRoles = when (val roles = token.claims["roles"]) {
                    is List<*> -> roles.filterIsInstance<String>()
                    is String -> listOf(roles)
                    else -> emptyList()
                }
                val storedRoles = firestore.collection("businesses").document(businessId)
                    .collection("userAccounts").document(user.uid).get().await()
                    .get("roles") as? List<*> ?: emptyList<Any>()
                val roles = (claimedRoles + storedRoles.filterIsInstance<String>()).toSet()
                val legacyOwner = roles.isEmpty() && user.email.equals(GoogleCredentialClient.ADMIN_EMAIL, ignoreCase = true)
                require(legacyOwner || roles.any { it in setOf("OWNER", "ADMIN", "ACCOUNTANT") }) {
                    "This account does not have an administrator or accountant role"
                }
                runCatching { AdminDeviceRegistrar.registerCurrentToken() }
                form.value = form.value.copy(
                    firestoreBusy = false,
                    cloudOwnerId = businessId,
                    message = "Cloud sync connected as ${user.email}"
                )
            } catch (error: Exception) {
                auth.signOut()
                form.value = form.value.copy(
                    firestoreBusy = false,
                    cloudOwnerId = null,
                    message = "Google sign-in failed: ${error.message ?: "check Firebase Authentication"}"
                )
            }
        }
    }

    fun signOutCloud() {
        auth.signOut()
        form.value = form.value.copy(message = "Firebase sync signed out", cloudEmail = null, cloudOwnerId = null)
    }

    fun onCloudAuthError(message: String) {
        form.value = form.value.copy(firestoreBusy = false, message = GoogleCredentialClient.configurationMessage(message))
    }

    fun syncNow() {
        viewModelScope.launch {
            val result = syncRepository.syncNow()
            form.value = form.value.copy(message = if (result.success) "Sync complete: ${result.pushed} pushed, ${result.pulled} pulled" else result.errorMessage)
        }
    }

    fun setNeonDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.putValue(Constants.THEME_MODE_KEY, if (enabled) "dark" else "light")
            form.value = form.value.copy(message = if (enabled) "Subscriber Pulse dark mode enabled" else "Subscriber Pulse light mode enabled")
        }
    }

    fun setAppMode(mode: AppMode) {
        viewModelScope.launch {
            settingsRepository.putValue(Constants.APP_MODE_KEY, mode.name)
            form.value = form.value.copy(appMode = mode, message = if (mode == AppMode.LIVE_MODE) "Live Mode enabled: sensitive actions now require reasons" else "Setup Mode enabled")
        }
    }

    fun onNewRoomLabelChange(value: String) {
        form.value = form.value.copy(newRoomLabel = value, message = null)
    }

    fun onWhatsappGroupLinkChange(value: String) {
        form.value = form.value.copy(whatsappGroupLink = value, whatsappGroupLinkEdited = true, message = null)
    }

    fun saveWhatsappGroupLink() {
        viewModelScope.launch {
            settingsRepository.putValue(Constants.WHATSAPP_GROUP_LINK_KEY, form.value.whatsappGroupLink.trim())
            form.value = form.value.copy(whatsappGroupLinkEdited = false, message = "WhatsApp group link saved")
        }
    }

    fun addRoom() {
        val label = form.value.newRoomLabel.trim()
        if (label.isBlank()) {
            form.value = form.value.copy(message = "Room label is required")
            return
        }
        viewModelScope.launch {
            roomRepository.addRoom(label)
            form.value = form.value.copy(newRoomLabel = "", message = "Room saved")
        }
    }

    fun archiveRoom(roomId: Long) {
        viewModelScope.launch {
            roomRepository.archiveRoom(roomId)
            form.value = form.value.copy(message = "Room removed from picker")
        }
    }

    fun renameRoom(roomId: Long, newLabel: String) {
        viewModelScope.launch {
            runCatching { administrationService.renameRoom(roomId, newLabel, form.value.signedInDisplayName) }
                .onSuccess { form.value = form.value.copy(message = "Room renamed across current subscriber and asset records") }
                .onFailure { form.value = form.value.copy(message = it.message ?: "Unable to rename room") }
        }
    }

    fun onGlobalCreditDaysChange(value: String) {
        form.value = form.value.copy(globalCreditDays = value.filter { it.isDigit() }.take(3), message = null)
    }

    fun onExpiringSoonDaysChange(value: String) { form.value = form.value.copy(expiringSoonDays = value.filter { it.isDigit() }.take(2), message = null) }

    fun saveExpiringSoonDays() {
        val days = form.value.expiringSoonDays.toIntOrNull()
        if (days == null || days !in 0..30) {
            form.value = form.value.copy(message = "Expiring warning must be between 0 and 30 days")
            return
        }
        viewModelScope.launch {
            settingsRepository.putValue(Constants.EXPIRING_SOON_DAYS_KEY, days.toString())
            form.value = form.value.copy(message = "Expiring-soon threshold saved")
        }
    }

    fun onImportCsvDataChange(value: String) {
        form.value = form.value.copy(importCsvData = value, message = null)
    }

    fun importSubscribers() {
        val csvData = form.value.importCsvData
        if (csvData.isBlank()) {
            form.value = form.value.copy(message = "Please paste CSV data first")
            return
        }
        viewModelScope.launch {
            try {
                val subscribers = com.leo.subtrackbh.util.CsvImporter.parseSubscribers(csvData)
                if (subscribers.isEmpty()) {
                    form.value = form.value.copy(message = "No valid subscribers found in CSV")
                    return@launch
                }

                var importedCount = 0
                subscribers.forEach { subscriber ->
                    // Add room if it doesn't exist
                    roomRepository.addRoom(subscriber.roomLabel)
                    // Insert subscriber
                    subscriberRepository.insertSubscriber(subscriber)
                    importedCount++
                }

                form.value = form.value.copy(
                    importCsvData = "",
                    message = "Successfully imported $importedCount subscribers"
                )
            } catch (e: Exception) {
                form.value = form.value.copy(message = "Import failed: ${e.message}")
            }
        }
    }

    fun awardExtraDaysToAll() {
        if (form.value.appMode == AppMode.LIVE_MODE) {
            form.value = form.value.copy(message = "Use the outage credit workflow with a reason while in Live Mode")
            return
        }
        val days = form.value.globalCreditDays.toIntOrNull()
        if (days == null || days <= 0) {
            form.value = form.value.copy(message = "Enter extra days to award")
            return
        }
        viewModelScope.launch {
            subscriberRepository.awardExtraDaysToAll(days)
            form.value = form.value.copy(globalCreditDays = "", message = "$days extra days added to all subscribers")
        }
    }

    fun onDowntimeStartSelected(millis: Long) {
        form.value = form.value.copy(downtimeStartMillis = DateUtils.startOfDayMillis(millis), message = null)
    }

    fun onDowntimeEndSelected(millis: Long) {
        form.value = form.value.copy(downtimeEndMillis = DateUtils.startOfDayMillis(millis), message = null)
    }

    fun onDowntimeReasonChange(value: String) {
        form.value = form.value.copy(downtimeReason = value, message = null)
    }

    fun onDowntimeNotesChange(value: String) {
        form.value = form.value.copy(downtimeNotes = value, message = null)
    }

    fun onIncludeSuspendedInDowntimeChange(value: Boolean) {
        form.value = form.value.copy(includeSuspendedInDowntime = value, message = null)
    }

    fun applyDowntimeToAll() {
        val state = form.value
        runCatching {
            AppModePolicy.validateReason(state.appMode, SensitiveAction.DOWNTIME_CREDIT_APPLICATION, state.downtimeReason)
        }.onFailure {
            form.value = state.copy(message = it.message)
            return
        }
        val days = DateUtils.daysBetweenInclusive(state.downtimeStartMillis, state.downtimeEndMillis)
        if (days <= 0) {
            form.value = state.copy(message = "Downtime end date must be on or after start date")
            return
        }
        viewModelScope.launch {
            val record = downtimeRepository.applyGlobalDowntime(
                startMillis = state.downtimeStartMillis,
                endMillis = state.downtimeEndMillis,
                reason = state.downtimeReason,
                notes = state.downtimeNotes,
                includeSuspended = state.includeSuspendedInDowntime,
                appliedBy = state.signedInDisplayName
            )
            val affectedCount = record.affectedSubscriberIds.split(",").filter { it.isNotBlank() }.size
            if (state.appMode == AppMode.LIVE_MODE) {
                auditLogRepository.log(
                    actorType = AuditActorType.ADMIN,
                    action = "DOWNTIME_CREDIT_APPLIED",
                    entityType = "DowntimeRecord",
                    entityId = record.id,
                    newValueJson = "{\"days\":$days,\"affectedSubscribers\":$affectedCount}",
                    reason = state.downtimeReason,
                    performedBy = state.signedInDisplayName
                )
            }
            form.value = state.copy(
                downtimeReason = "",
                downtimeNotes = "",
                message = "$days downtime day(s) applied to $affectedCount active subscriber(s)"
            )
        }
    }

    fun editTemplate(template: MessageTemplateEntity) {
        form.value = form.value.copy(
            templateId = template.id,
            templateKey = template.key,
            templateTitle = template.title,
            templateBody = template.body,
            message = null
        )
    }

    fun newTemplate() {
        form.value = form.value.copy(
            templateId = null,
            templateKey = "",
            templateTitle = "",
            templateBody = "",
            message = null
        )
    }

    fun onTemplateKeyChange(value: String) {
        form.value = form.value.copy(templateKey = value.uppercase().replace(" ", "_"), message = null)
    }

    fun onTemplateTitleChange(value: String) {
        form.value = form.value.copy(templateTitle = value, message = null)
    }

    fun onTemplateBodyChange(value: String) {
        form.value = form.value.copy(templateBody = value, message = null)
    }

    fun saveTemplate() {
        val state = form.value
        if (state.templateKey.isBlank() || state.templateTitle.isBlank() || state.templateBody.isBlank()) {
            form.value = state.copy(message = "Template key, title, and body are required")
            return
        }
        viewModelScope.launch {
            val existing = state.templateId?.let { id -> state.templates.firstOrNull { it.id == id } }
            templateRepository.save(
                MessageTemplateEntity(
                    id = state.templateId ?: 0L,
                    key = state.templateKey.trim(),
                    title = state.templateTitle.trim(),
                    body = state.templateBody.trim(),
                    isDefault = existing?.isDefault ?: false,
                    category = existing?.category ?: com.leo.subtrackbh.core.data.local.entity.TemplateCategory.GENERAL,
                    audience = existing?.audience ?: com.leo.subtrackbh.core.data.local.entity.TemplateAudience.SUBSCRIBER,
                    channel = existing?.channel ?: com.leo.subtrackbh.core.data.local.entity.TemplateChannel.ANY,
                    templateVersion = existing?.templateVersion ?: 1,
                    isUserModified = true,
                    remoteId = existing?.remoteId,
                    ownerId = existing?.ownerId
                )
            )
            form.value = state.copy(
                message = "Template saved",
                templateId = null,
                templateKey = "",
                templateTitle = "",
                templateBody = ""
            )
        }
    }

    fun deleteTemplate(templateId: Long) {
        viewModelScope.launch {
            templateRepository.deleteById(templateId)
            form.value = form.value.copy(message = "Template deleted")
        }
    }

    fun onCurrentPinChange(value: String) {
        form.value = form.value.copy(currentPin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun onNewPinChange(value: String) {
        form.value = form.value.copy(newPin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun onDefaultSubscriberPinChange(value: String) {
        form.value = form.value.copy(defaultSubscriberPin = value.filter { it.isDigit() }.take(6), message = null)
    }

    fun saveDefaultSubscriberPin() {
        val state = form.value
        if (!PinManager.isValidPinShape(state.defaultSubscriberPin)) {
            form.value = state.copy(message = "Default subscriber PIN must be 4 to 6 digits")
            return
        }
        viewModelScope.launch {
            settingsRepository.savePin(Constants.DEFAULT_SUBSCRIBER_PIN_KEY, state.defaultSubscriberPin)
            form.value = state.copy(defaultSubscriberPin = "", message = "Default subscriber PIN saved")
        }
    }

    fun changePin() {
        val state = form.value
        if (!PinManager.isValidPinShape(state.newPin)) {
            form.value = state.copy(message = "New PIN must be 4 to 6 digits")
            return
        }
        viewModelScope.launch {
            val hasPin = settingsRepository.hasPin(Constants.DEFAULT_PIN_KEY)
            if (hasPin && !settingsRepository.verifyPin(Constants.DEFAULT_PIN_KEY, state.currentPin)) {
                form.value = state.copy(message = "Current PIN is incorrect")
                return@launch
            }
            settingsRepository.savePin(Constants.DEFAULT_PIN_KEY, state.newPin)
            form.value = state.copy(currentPin = "", newPin = "", message = "PIN updated")
        }
    }

    fun prepareBackup() {
        viewModelScope.launch {
            val backup = BackupManager().buildPlainTextBackup(
                subscribers = subscriberRepository.getAllSubscribers(),
                plans = planRepository.getAllPlans(),
                payments = paymentRepository.getAllPayments(),
                expenses = expenseRepository.getAllExpenses()
            )
            form.value = form.value.copy(backupText = backup, message = "Backup prepared")
        }
    }

    fun prepareJsonBackup() {
        viewModelScope.launch {
            form.value = form.value.copy(
                backupJson = buildFullJsonBackup(),
                message = "Full JSON backup ready"
            )
        }
    }

    fun consumeBackup() {
        form.value = form.value.copy(backupText = null)
    }

    fun consumeJsonBackup() {
        form.value = form.value.copy(backupJson = null)
    }

    fun importJsonBackup(json: String) {
        viewModelScope.launch {
            try {
                if (org.json.JSONObject(json).optString("format") == DatabaseSnapshotManager.FORMAT) {
                    DatabaseSnapshotManager(database).restore(json)
                    form.value = form.value.copy(message = "Full database restored and verified. Restart the app to refresh all screens.")
                    return@launch
                }
                val payload = BackupManager().parseJsonBackup(json)
                payload.plans.forEach { planRepository.insert(it) }
                payload.rooms.forEach { roomRepository.saveRoom(it) }
                payload.subscribers.forEach { subscriberRepository.insertSubscriber(it) }
                payload.payments.forEach { paymentRepository.insert(it) }
                payload.expenses.forEach { expenseRepository.insert(it) }
                payload.devices.forEach { deviceRepository.insert(it) }
                payload.contacts.forEach { contactRepository.importContact(it) }
                payload.templates.forEach { templateRepository.importTemplate(it) }
                payload.reminders.forEach { reminderRepository.insert(it) }
                payload.notifications.forEach { notificationRepository.insert(it) }
                ledgerRepository.saveWindows(payload.subscriptionWindows)
                ledgerRepository.saveAllocations(payload.paymentAllocations)
                downtimeRepository.importDowntimeRecords(payload.downtimeRecords)
                form.value = form.value.copy(
                    message = "Imported ${payload.subscribers.size} subscribers, ${payload.payments.size} payments, and ${payload.expenses.size} expenses"
                )
            } catch (error: Exception) {
                form.value = form.value.copy(message = "Import failed: ${error.message ?: "Invalid backup file"}")
            }
        }
    }

    fun uploadBackupToFirestore() {
        viewModelScope.launch {
            val ownerId = auth.currentUser?.uid
            if (ownerId.isNullOrBlank()) {
                form.value = form.value.copy(message = "Sign in with Firebase sync before uploading to Firestore")
                return@launch
            }
            form.value = form.value.copy(firestoreBusy = true, message = "Uploading Firestore backup...")
            try {
                val result = firestoreBackupRepository.uploadLatestBackup(ownerId, buildFullJsonBackup())
                form.value = form.value.copy(firestoreBusy = false, message = result)
            } catch (error: Exception) {
                form.value = form.value.copy(
                    firestoreBusy = false,
                    message = "Firestore backup failed: ${error.message ?: "check Firebase setup"}"
                )
            }
        }
    }

    private suspend fun buildFullJsonBackup(): String = DatabaseSnapshotManager(database).export()

    class Factory(
        private val settingsRepository: SettingsRepository,
        private val templateRepository: TemplateRepository,
        private val subscriberRepository: SubscriberRepository,
        private val planRepository: PlanRepository,
        private val paymentRepository: PaymentRepository,
        private val expenseRepository: ExpenseRepository,
        private val deviceRepository: DeviceRepository,
        private val reminderRepository: ReminderRepository,
        private val roomRepository: RoomRepository,
        private val contactRepository: SubscriberContactRepository,
        private val notificationRepository: AppNotificationRepository,
        private val ledgerRepository: SubscriptionLedgerRepository,
        private val downtimeRepository: DowntimeRepository,
        private val syncRepository: SyncRepository,
        private val auditLogRepository: AuditLogRepository,
        private val administrationService: SubscriberAdministrationService,
        private val database: AppDatabase
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SettingsViewModel(
                settingsRepository = settingsRepository,
                templateRepository = templateRepository,
                subscriberRepository = subscriberRepository,
                planRepository = planRepository,
                paymentRepository = paymentRepository,
                expenseRepository = expenseRepository,
                deviceRepository = deviceRepository,
                reminderRepository = reminderRepository,
                roomRepository = roomRepository,
                contactRepository = contactRepository,
                notificationRepository = notificationRepository,
                ledgerRepository = ledgerRepository,
                downtimeRepository = downtimeRepository,
                syncRepository = syncRepository,
                auditLogRepository = auditLogRepository,
                administrationService = administrationService,
                database = database
            ) as T
    }
}
