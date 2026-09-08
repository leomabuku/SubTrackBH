package com.leo.subtrackbh.feature.plans.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.BillingCycle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanFormScreen(
    viewModel: PlanFormViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val state by viewModel.state.collectAsState()

    LaunchedEffect(state.saveSuccess) {
        if (state.saveSuccess) {
            viewModel.consumeSaveSuccess()
            onSaved()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) "Edit Plan" else "Add Plan") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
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
                value = state.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Plan name") },
                singleLine = true
            )
            OutlinedTextField(
                value = state.price,
                onValueChange = viewModel::onPriceChange,
                modifier = Modifier.fillMaxWidth(),
            label = { Text("Price (ZMW)") },
                singleLine = true
            )
            OutlinedTextField(
                value = state.billingDurationDays,
                onValueChange = viewModel::onBillingDurationDaysChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Billing duration in days") },
                singleLine = true
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BillingCycle.entries.forEach { cycle ->
                    FilterChip(
                        selected = state.billingCycle == cycle,
                        onClick = { viewModel.onBillingCycleChange(cycle) },
                        label = { Text(cycle.name.lowercase().replaceFirstChar { it.uppercase() }) }
                    )
                }
            }

            OutlinedTextField(
                value = state.speedLabel,
                onValueChange = viewModel::onSpeedLabelChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Speed label") },
                singleLine = true
            )
            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Description") },
                minLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Plan is active", style = MaterialTheme.typography.bodyLarge)
                Switch(checked = state.isActive, onCheckedChange = viewModel::onIsActiveChange)
            }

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
                onClick = viewModel::savePlan,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
                contentPadding = PaddingValues(vertical = 14.dp)
            ) {
                Text(if (state.isEditing) "Update Plan" else "Create Plan")
            }

            if (state.isEditing) {
                TextButton(
                    onClick = viewModel::deletePlan,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Archive Plan", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
