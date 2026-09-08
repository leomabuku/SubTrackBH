package com.leo.subtrackbh.feature.plans.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.PlanEntity

@Composable
fun PlansScreen(
    viewModel: PlansViewModel,
    onAddPlanClick: () -> Unit,
    onPlanClick: (Long) -> Unit
) {
    val plans by viewModel.plans.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddPlanClick,
                icon = { androidx.compose.material3.Icon(Icons.Default.Add, contentDescription = "Add Plan") },
                text = { Text("Add Plan") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = innerPadding.calculateBottomPadding() + 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Plans",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Manage internet package definitions",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }

            if (plans.isEmpty()) {
                item {
                    Card {
                        Text(
                            text = "No plans available. Tap Add Plan to create one.",
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(plans, key = { it.plan.id }) { row ->
                    PlanCard(
                        plan = row.plan,
                        subscriberCount = row.currentSubscriberCount,
                        onClick = { onPlanClick(row.plan.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCard(
    plan: PlanEntity,
    subscriberCount: Int,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = plan.name,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Price: K${"%.2f".format(plan.price)}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "${plan.billingDurationDays} days · ${plan.billingCycle.name} · $subscriberCount current subscriber(s)",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Speed: ${plan.speedLabel.ifBlank { "Not specified" }}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text("Devices: ${plan.allowedDevices}${plan.maxDevices?.let { " included / $it maximum" } ?: " included"}")
            Text(
                text = "Description: ${plan.description.ifBlank { "No description" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                text = "Status: ${if (plan.isActive) "Active" else "Inactive"}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
