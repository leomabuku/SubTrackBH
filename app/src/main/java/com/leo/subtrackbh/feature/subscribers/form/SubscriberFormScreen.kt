package com.leo.subtrackbh.feature.subscribers.form

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Event
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.domain.billing.BillingCalculator

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SubscriberFormScreen(
    viewModel: SubscriberFormViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.formState.collectAsState()
    val plans by viewModel.plans.collectAsState()
    val rooms by viewModel.rooms.collectAsState()
    val context = LocalContext.current

    var planExpanded by remember { mutableStateOf(false) }
    var roomExpanded by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    val contactLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { selected ->
                readPhoneNumberFromPickedPhone(context, selected)?.let { picked ->
                    viewModel.applyPickedContact(picked.displayName, picked.phoneNumber)
                }
            }
        }
    }

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            viewModel.consumeSaveSuccess()
            onSaved()
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = state.subscriptionStartDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let(viewModel::onSubscriptionStartDateSelected)
                        showStartDatePicker = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val selectedPlanName = plans.firstOrNull { it.id == state.selectedPlanId }?.name ?: "Select plan"
    val durationDays = state.billingDurationDays.toIntOrNull() ?: 0
    val subscriptionUnits = BillingCalculator.subscriptionUnits(durationDays.takeIf { it > 0 } ?: 1)
    val adjustedExpiry = if (durationDays > 0) {
        DateUtils.addDays(
            state.subscriptionStartDateMillis,
            BillingCalculator.effectiveCycleDays(durationDays, state.downtimeDaysApplied, state.extraCreditDays)
        )
    } else {
        null
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Edit Subscriber" else "Add Subscriber") },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OutlinedTextField(
                value = state.fullName,
                onValueChange = viewModel::onFullNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Full name") },
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.phoneNumber,
                    onValueChange = viewModel::onPhoneNumberChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Phone number") },
                    singleLine = true
                )
                OutlinedButton(
                    onClick = {
                        contactLauncher.launch(
                            Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
                        )
                    }
                ) {
                    Icon(Icons.Default.Contacts, contentDescription = null)
                    Text("Pick")
                }
            }

            OutlinedTextField(
                value = state.subscriberEmail,
                onValueChange = viewModel::onSubscriberEmailChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Subscriber Google email") },
                supportingText = { Text("Used to securely connect the subscriber app") },
                singleLine = true
            )

            ExposedDropdownMenuBox(
                expanded = roomExpanded,
                onExpandedChange = { roomExpanded = !roomExpanded }
            ) {
                OutlinedTextField(
                    value = state.roomLabel.ifBlank { "Select room" },
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    label = { Text("Room") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = roomExpanded)
                    }
                )

                ExposedDropdownMenu(
                    expanded = roomExpanded,
                    onDismissRequest = { roomExpanded = false }
                ) {
                    rooms.forEach { room ->
                        DropdownMenuItem(
                            text = { Text(room.label) },
                            onClick = {
                                viewModel.onRoomLabelChange(room.label)
                                roomExpanded = false
                            }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = state.newRoomLabel,
                    onValueChange = viewModel::onNewRoomLabelChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("New room") },
                    singleLine = true
                )
                Button(onClick = viewModel::addRoomAndSelect) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text("Add")
                }
            }

            ExposedDropdownMenuBox(
                expanded = planExpanded,
                onExpandedChange = { planExpanded = !planExpanded }
            ) {
                OutlinedTextField(
                    value = selectedPlanName,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth(),
                    label = { Text("Plan") },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = planExpanded)
                    }
                )

                ExposedDropdownMenu(
                    expanded = planExpanded,
                    onDismissRequest = { planExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("No plan") },
                        onClick = {
                            viewModel.onPlanSelected(null)
                            planExpanded = false
                        }
                    )

                    plans.forEach { plan ->
                        DropdownMenuItem(
                            text = { Text("${plan.name} - ${CurrencyUtils.format(plan.price)}") },
                            onClick = {
                                viewModel.onPlanSelected(plan.id)
                                planExpanded = false
                            }
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Subscription", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { showStartDatePicker = true }) {
                        Icon(Icons.Default.Event, contentDescription = null)
                        Text(DateUtils.formatDate(state.subscriptionStartDateMillis))
                    }
                    OutlinedTextField(
                        value = state.billingDurationDays,
                        onValueChange = viewModel::onBillingDurationDaysChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Duration in days") },
                        singleLine = true
                    )
                    if (durationDays > 0) {
                        Text("Subscription units: $subscriptionUnits")
                        Text("Adjusted expiry: ${DateUtils.formatDate(adjustedExpiry)}")
                        if (state.downtimeDaysApplied > 0 || state.extraCreditDays > 0) {
                            Text("Downtime ${state.downtimeDaysApplied} days, extra credit ${state.extraCreditDays} days")
                        }
                    }
                    if (state.importedStatusLabel.isNotBlank()) {
                        Text("Imported status: ${state.importedStatusLabel}")
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SubscriberStatus.entries.forEach { status ->
                    FilterChip(
                        selected = state.status == status,
                        onClick = { viewModel.onStatusSelected(status) },
                        label = { Text(status.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            OutlinedTextField(
                value = state.notes,
                onValueChange = viewModel::onNotesChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes") },
                minLines = 3
            )

            if (state.errorMessage != null) {
                Card {
                    Text(
                        text = state.errorMessage ?: "",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            Button(
                onClick = { viewModel.saveSubscriber() },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                if (state.isSaving) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
                Text(if (state.isEditing) "Update Subscriber" else "Save Subscriber")
            }
        }
    }
}

private data class PickedPhone(
    val displayName: String?,
    val phoneNumber: String
)

private fun readPhoneNumberFromPickedPhone(context: Context, phoneUri: Uri): PickedPhone? {
    return try {
        val resolver = context.contentResolver
        resolver.query(
            phoneUri,
            arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            ),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val name = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME))
            val phone = cursor.getString(cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER))
            return PickedPhone(displayName = name, phoneNumber = phone)
        }
        null
    } catch (_: SecurityException) {
        null
    }
}
