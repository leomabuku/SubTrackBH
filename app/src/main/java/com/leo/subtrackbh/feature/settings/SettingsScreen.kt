package com.leo.subtrackbh.feature.settings

import android.content.Intent
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.util.PhoneIntentUtils
import com.leo.subtrackbh.auth.GoogleCredentialClient
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val activity = context.findActivity()
    val coroutineScope = rememberCoroutineScope()
    val sectionPrefs = remember {
        context.getSharedPreferences("subtrack_ui_sections", android.content.Context.MODE_PRIVATE)
    }
    var expandedSection by remember {
        mutableStateOf(sectionPrefs.getString("settings_expanded_section", "") ?: "")
    }
    var settingsSearch by remember { mutableStateOf("") }
    fun matches(vararg terms: String): Boolean = settingsSearch.isBlank() || terms.any { it.contains(settingsSearch, ignoreCase = true) }
    fun setExpandedSection(value: String) {
        expandedSection = value
        sectionPrefs.edit().putString("settings_expanded_section", value).apply()
    }
    var expandedTemplateId by remember { mutableStateOf<Long?>(null) }
    var editingRoomId by remember { mutableStateOf<Long?>(null) }
    var editingRoomLabel by remember { mutableStateOf("") }
    var showDowntimeStartPicker by remember { mutableStateOf(false) }
    var showDowntimeEndPicker by remember { mutableStateOf(false) }
    val calculatedDowntimeDays = DateUtils.daysBetweenInclusive(state.downtimeStartMillis, state.downtimeEndMillis)

    val jsonExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val backup = state.backupJson
        if (uri != null && backup != null) {
            context.contentResolver.openOutputStream(uri)?.use { output ->
                output.write(backup.toByteArray(Charsets.UTF_8))
            }
        }
        viewModel.consumeJsonBackup()
    }
    val jsonImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val json = context.contentResolver.openInputStream(uri)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            viewModel.importJsonBackup(json)
        }
    }

    LaunchedEffect(state.backupText) {
        state.backupText?.let { backup ->
            context.startActivity(
                Intent.createChooser(
                    PhoneIntentUtils.shareTextIntent("SubTrack BH backup", backup),
                    "Export backup"
                )
            )
            viewModel.consumeBackup()
        }
    }

    LaunchedEffect(state.backupJson) {
        if (state.backupJson != null) {
            jsonExportLauncher.launch("subtrack-bh-backup-${System.currentTimeMillis()}.json")
        }
    }

    if (showDowntimeStartPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.downtimeStartMillis)
        DatePickerDialog(
            onDismissRequest = { showDowntimeStartPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onDowntimeStartSelected)
                        showDowntimeStartPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDowntimeStartPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    if (showDowntimeEndPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.downtimeEndMillis)
        DatePickerDialog(
            onDismissRequest = { showDowntimeEndPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onDowntimeEndSelected)
                        showDowntimeEndPicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = { TextButton(onClick = { showDowntimeEndPicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = pickerState) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text("Choose a focused destination", style = MaterialTheme.typography.bodyLarge)
            }
        }

        item {
            OutlinedTextField(
                value = settingsSearch,
                onValueChange = { settingsSearch = it },
                label = { Text("Search settings") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        state.message?.let { message ->
            item { Card { Text(message, modifier = Modifier.padding(16.dp)) } }
        }

        if (matches("Appearance", "theme", "dark", "light")) item {
            SettingsSection("Appearance", expandedSection, ::setExpandedSection) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("App theme mode", style = MaterialTheme.typography.titleMedium)
                        Text(if (state.themeMode == "dark") "Subscriber Pulse Dark" else "Subscriber Pulse Light")
                    }
                    Switch(checked = state.themeMode == "dark", onCheckedChange = viewModel::setNeonDarkMode)
                }
            }
        }

        if (matches("Business", "billing", "mode", "accounting")) item {
            SettingsSection("Business Mode", expandedSection, ::setExpandedSection) {
                Text("Setup Mode allows corrections. Live Mode requires reasons and creates audit history for sensitive actions.")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.FilterChip(
                        selected = state.appMode == com.leo.subtrackbh.core.domain.operations.AppMode.SETUP_MODE,
                        onClick = { viewModel.setAppMode(com.leo.subtrackbh.core.domain.operations.AppMode.SETUP_MODE) },
                        label = { Text("Setup Mode") }, modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material3.FilterChip(
                        selected = state.appMode == com.leo.subtrackbh.core.domain.operations.AppMode.LIVE_MODE,
                        onClick = { viewModel.setAppMode(com.leo.subtrackbh.core.domain.operations.AppMode.LIVE_MODE) },
                        label = { Text("Live Mode") }, modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (matches("Cloud", "Google", "backup", "sync", "diagnostics")) item {
            SettingsSection("Cloud Sync", expandedSection, ::setExpandedSection) {
                Text(if (state.cloudSignedIn) "Connected as ${state.cloudEmail}" else "Sign in with the approved Google administrator account to enable cloud sync.")
                Button(
                    onClick = {
                        if (state.cloudSignedIn) {
                            viewModel.syncNow()
                        } else if (activity != null) {
                            coroutineScope.launch {
                                runCatching { GoogleCredentialClient.requestIdToken(activity) }
                                    .onSuccess(viewModel::signInWithGoogle)
                                    .onFailure { viewModel.onCloudAuthError(it.message ?: "credential unavailable") }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.firestoreBusy
                ) { Text(if (state.cloudSignedIn) "Sync Now" else "Sign in with Google") }
                if (state.cloudSignedIn) {
                    TextButton(onClick = viewModel::signOutCloud, modifier = Modifier.fillMaxWidth()) {
                        Text("Disconnect Firebase Sync")
                    }
                }
                OutlinedButton(
                    onClick = viewModel::uploadBackupToFirestore,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.cloudSignedIn && !state.firestoreBusy
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null)
                    Text(if (state.firestoreBusy) "Uploading Firestore Backup..." else "Upload Backup to Firestore")
                }
            }
        }

        if (matches("Messaging", "WhatsApp", "contact")) item {
            SettingsSection("Messaging", expandedSection, ::setExpandedSection) {
                OutlinedTextField(
                    value = state.whatsappGroupLink,
                    onValueChange = viewModel::onWhatsappGroupLinkChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("WhatsApp group link") },
                    singleLine = true
                )
                Button(onClick = viewModel::saveWhatsappGroupLink, modifier = Modifier.fillMaxWidth()) {
                    Text("Save WhatsApp Group Link")
                }
                Text("Mobile money contacts: Leo Mabuku 0770464736 / 0768849651")
            }
        }

        if (matches("Security", "PIN")) item {
            SettingsSection("PIN Security", expandedSection, ::setExpandedSection) {
                OutlinedTextField(value = state.currentPin, onValueChange = viewModel::onCurrentPinChange, modifier = Modifier.fillMaxWidth(), label = { Text("Current PIN") }, singleLine = true)
                OutlinedTextField(value = state.newPin, onValueChange = viewModel::onNewPinChange, modifier = Modifier.fillMaxWidth(), label = { Text("New PIN") }, singleLine = true)
                Button(onClick = viewModel::changePin, modifier = Modifier.fillMaxWidth()) { Text("Save PIN") }
                OutlinedTextField(value = state.defaultSubscriberPin, onValueChange = viewModel::onDefaultSubscriberPinChange, modifier = Modifier.fillMaxWidth(), label = { Text("Default subscriber PIN") }, singleLine = true)
                Button(onClick = viewModel::saveDefaultSubscriberPin, modifier = Modifier.fillMaxWidth()) { Text("Save Default Subscriber PIN") }
            }
        }

        if (matches("Rooms", "location", "rename")) item {
            SettingsSection("Rooms", expandedSection, ::setExpandedSection) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = state.newRoomLabel, onValueChange = viewModel::onNewRoomLabelChange, modifier = Modifier.weight(1f), label = { Text("Room label") }, singleLine = true)
                    Button(onClick = viewModel::addRoom) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text("Add")
                    }
                }
                state.rooms.forEach { room ->
                    if (editingRoomId == room.id) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = editingRoomLabel,
                                onValueChange = { editingRoomLabel = it },
                                label = { Text("Room name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    viewModel.renameRoom(room.id, editingRoomLabel)
                                    editingRoomId = null
                                },
                                enabled = editingRoomLabel.isNotBlank()
                            ) { Text("Save") }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.label, style = MaterialTheme.typography.titleMedium)
                                Text(if (room.isActive) "Available" else "Archived")
                            }
                            if (room.isActive) {
                                TextButton(onClick = { editingRoomId = room.id; editingRoomLabel = room.label }) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Text("Rename")
                                }
                                TextButton(onClick = { viewModel.archiveRoom(room.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Text("Archive")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (matches("Business", "billing", "downtime", "days", "credit")) item {
            SettingsSection("Days and Downtime", expandedSection, ::setExpandedSection) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = state.expiringSoonDays, onValueChange = viewModel::onExpiringSoonDaysChange, modifier = Modifier.weight(1f), label = { Text("Expiring warning days") }, singleLine = true)
                    Button(onClick = viewModel::saveExpiringSoonDays) { Text("Save") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = state.globalCreditDays, onValueChange = viewModel::onGlobalCreditDaysChange, modifier = Modifier.weight(1f), label = { Text("Extra days") }, singleLine = true)
                    Button(onClick = viewModel::awardExtraDaysToAll) { Text("Award All") }
                }
                OutlinedButton(onClick = { showDowntimeStartPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Start ${DateUtils.formatDate(state.downtimeStartMillis)}")
                }
                OutlinedButton(onClick = { showDowntimeEndPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("End ${DateUtils.formatDate(state.downtimeEndMillis)}")
                }
                OutlinedTextField(
                    value = state.downtimeReason,
                    onValueChange = viewModel::onDowntimeReasonChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Downtime reason") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = state.downtimeNotes,
                    onValueChange = viewModel::onDowntimeNotesChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Downtime notes") },
                    minLines = 2
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Include suspended subscribers")
                    Switch(
                        checked = state.includeSuspendedInDowntime,
                        onCheckedChange = viewModel::onIncludeSuspendedInDowntimeChange
                    )
                }
                Text("Downtime days: $calculatedDowntimeDays")
                Button(onClick = viewModel::applyDowntimeToAll, modifier = Modifier.fillMaxWidth()) {
                    Text("Review and Apply Global Downtime")
                }
            }
        }

        if (matches("Messaging", "Templates", "notice", "reminder")) item {
            SettingsSection("Templates", expandedSection, ::setExpandedSection) {
                if (state.templateId == null) {
                    OutlinedTextField(value = state.templateKey, onValueChange = viewModel::onTemplateKeyChange, modifier = Modifier.fillMaxWidth(), label = { Text("New template key") }, singleLine = true)
                    OutlinedTextField(value = state.templateTitle, onValueChange = viewModel::onTemplateTitleChange, modifier = Modifier.fillMaxWidth(), label = { Text("New title") }, singleLine = true)
                    OutlinedTextField(value = state.templateBody, onValueChange = viewModel::onTemplateBodyChange, modifier = Modifier.fillMaxWidth(), label = { Text("New body with tokens") }, minLines = 3)
                    Button(onClick = viewModel::saveTemplate, modifier = Modifier.fillMaxWidth()) {
                        Text("Create Template")
                    }
                } else {
                    TextButton(onClick = viewModel::newTemplate, modifier = Modifier.fillMaxWidth()) { Text("Cancel Template Edit") }
                }
                Text("Tokens include {subscriberName}, {room}, {phone}, {planName}, {amountDue}, {amountPaid}, {balance}, {paymentDate}, {nextDueDate}, {subscriptionStart}, {subscriptionEnd}, {billingCycle}, {paymentStatus}, {daysRemaining}, {expiryDate}, {businessName}, {adminPhone}, {paymentMethod}, and {currentStatus}.")
                state.templates.forEach { template ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedTemplateId = if (expandedTemplateId == template.id) null else template.id
                                    },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(template.title, style = MaterialTheme.typography.titleMedium)
                                    Text(template.key, style = MaterialTheme.typography.bodySmall)
                                }
                                Icon(
                                    if (expandedTemplateId == template.id) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null
                                )
                            }
                            if (expandedTemplateId == template.id) {
                                if (state.templateId == template.id) {
                                    OutlinedTextField(value = state.templateKey, onValueChange = viewModel::onTemplateKeyChange, modifier = Modifier.fillMaxWidth(), label = { Text("Template key") }, singleLine = true)
                                    OutlinedTextField(value = state.templateTitle, onValueChange = viewModel::onTemplateTitleChange, modifier = Modifier.fillMaxWidth(), label = { Text("Title") }, singleLine = true)
                                    OutlinedTextField(value = state.templateBody, onValueChange = viewModel::onTemplateBodyChange, modifier = Modifier.fillMaxWidth(), label = { Text("Body with tokens") }, minLines = 4)
                                    Button(onClick = viewModel::saveTemplate, modifier = Modifier.fillMaxWidth()) {
                                        Text("Update Template")
                                    }
                                } else {
                                    TextButton(onClick = { viewModel.editTemplate(template) }) { Text("Edit Below") }
                                    if (!template.isDefault) {
                                        TextButton(onClick = { viewModel.deleteTemplate(template.id) }) {
                                            Text("Delete", color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (matches("Cloud", "Backup", "Restore", "import", "export", "diagnostics")) item {
            SettingsSection("Backup and Restore", expandedSection, ::setExpandedSection) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Full System Restore", style = MaterialTheme.typography.titleMedium)
                        Text("Use this to restore all your subscriber records, payments, and expenses from a JSON backup file.", style = MaterialTheme.typography.bodyMedium)
                        Button(
                            onClick = { jsonImportLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                            Text("Restore from JSON File")
                        }
                    }
                }

                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))

                Text("Manual Data Import (CSV)", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = state.importCsvData,
                    onValueChange = viewModel::onImportCsvDataChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Paste CSV Data Here") },
                    minLines = 4
                )
                Button(onClick = viewModel::importSubscribers, modifier = Modifier.fillMaxWidth(), enabled = state.importCsvData.isNotBlank()) {
                    Text("Process CSV Import")
                }

                androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))

                Text("Export Data", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::prepareJsonBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.IosShare, contentDescription = null)
                        Text("Save JSON")
                    }
                    OutlinedButton(onClick = viewModel::prepareBackup, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.IosShare, contentDescription = null)
                        Text("Save CSV")
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun SettingsSection(
    title: String,
    expandedSection: String,
    onSelect: (String) -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val expanded = expandedSection == title
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(if (expanded) "" else title) },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
            }
            if (expanded) {
                content()
            }
        }
    }
}
