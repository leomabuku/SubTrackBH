package com.leo.subtrackbh.feature.subscribers.list

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.SubscriberEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.domain.billing.BillingCalculator
import com.leo.subtrackbh.domain.billing.BillingSummary
import com.leo.subtrackbh.domain.billing.PaymentState
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState
import com.leo.subtrackbh.core.ui.components.AccountStatusBadges
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.ui.components.AccountStatusBadges

@Composable
fun SubscribersScreen(
    viewModel: SubscribersViewModel,
    onAddSubscriberClick: () -> Unit,
    onSubscriberClick: (Long) -> Unit = {},
    onMessageClick: (Long) -> Unit = onSubscriberClick
) {
    val rows by viewModel.rows.collectAsState()
    val query by viewModel.query.collectAsState()
    val filter by viewModel.filter.collectAsState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddSubscriberClick,
                icon = { Icon(Icons.Default.Add, contentDescription = "Add Subscriber") },
                text = { Text("Add Subscriber") }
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
                    Text("Subscribers", style = MaterialTheme.typography.headlineMedium)
                    Text("Manage boarding house internet clients", style = MaterialTheme.typography.bodyLarge)
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search by name, phone, or room") },
                    singleLine = true
                )
            }

            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SubscriberListFilter.entries.forEach { option ->
                        FilterChip(
                            selected = filter == option,
                            onClick = { viewModel.onFilterChange(option) },
                            label = { Text(option.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }
            }

            if (rows.isEmpty()) {
                item {
                    Card {
                        Text("No subscribers yet. Tap Add Subscriber to create the first record.", modifier = Modifier.padding(16.dp))
                    }
                }
            } else {
                items(rows, key = { it.subscriber.id }) { row ->
                    SubscriberCard(
                        row = row,
                        onClick = { onSubscriberClick(row.subscriber.id) },
                        onMessageClick = { onMessageClick(row.subscriber.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SubscriberCard(
    row: SubscriberListRow,
    onClick: () -> Unit,
    onMessageClick: () -> Unit
) {
    val subscriber = row.subscriber
    val shape = RoundedCornerShape(12.dp)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(subscriber.fullName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Room ${subscriber.roomLabel}  |  ${subscriber.phoneNumber.ifBlank { "No phone" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (row.accountState.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED) {
                    AccountBadge("TERMINATED", Color(0xFFE5E7EB), Color(0xFF4B5563))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                AccountStatusBadges(row.accountState)
                row.billingSummary?.let { summary ->
                    Text(
                        text = "Owed: ${CurrencyUtils.format(summary.amountOwed)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (summary.amountOwed > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }

            row.billingSummary?.let { summary ->
                Text(
                    text = "Expiry: ${expiryText(summary.nextDueDateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = BillingCalculator.timelineText(summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onMessageClick) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(18.dp))
                    androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
                    Text("Message")
                }
            }
        }
    }
}

@Composable
private fun CanonicalBadges(state: SubscriberAccountState) {
    AccountStatusBadges(state)
}

@Composable
private fun AccountBadge(label: String, container: Color, content: Color) {
    Card(colors = CardDefaults.cardColors(containerColor = container, contentColor = content), shape = RoundedCornerShape(8.dp)) {
        Text(label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun StatusBadge(status: SubscriberStatus) {
    val containerColor = when (status) {
        SubscriberStatus.ACTIVE -> Color(0xFFE6F4EA)
        SubscriberStatus.EXPIRING_SOON -> Color(0xFFFFF3CD)
        SubscriberStatus.EXPIRED, SubscriberStatus.OVERDUE -> Color(0xFFFCE8E6)
        SubscriberStatus.SUSPENDED -> Color(0xFFFEF7E0)
        SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY, SubscriberStatus.INACTIVE, SubscriberStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (status) {
        SubscriberStatus.ACTIVE -> Color(0xFF137333)
        SubscriberStatus.EXPIRING_SOON -> Color(0xFF8B5000)
        SubscriberStatus.EXPIRED, SubscriberStatus.OVERDUE -> Color(0xFFC5221F)
        SubscriberStatus.SUSPENDED -> Color(0xFFB06000)
        SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY, SubscriberStatus.INACTIVE, SubscriberStatus.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = status.name,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

@Composable
private fun PaymentBadge(state: PaymentState) {
    val containerColor = when (state) {
        PaymentState.PAID -> Color(0xFFE6F4EA)
        PaymentState.PARTIAL -> Color(0xFFE8F0FE)
        PaymentState.UNPAID -> Color(0xFFF1F3F4)
        PaymentState.OVERDUE -> Color(0xFFFCE8E6)
    }
    val contentColor = when (state) {
        PaymentState.PAID -> Color(0xFF137333)
        PaymentState.PARTIAL -> Color(0xFF1967D2)
        PaymentState.UNPAID -> Color(0xFF3C4043)
        PaymentState.OVERDUE -> Color(0xFFC5221F)
    }
    Card(
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = state.name,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium
        )
    }
}

private fun expiryText(nextDueDateMillis: Long): String {
    val days = DateUtils.daysUntil(nextDueDateMillis)
    return when {
        days > 1 -> "${DateUtils.formatReadableDate(nextDueDateMillis)} ($days days left)"
        days == 1L -> "${DateUtils.formatReadableDate(nextDueDateMillis)} (1 day left)"
        days == 0L -> "${DateUtils.formatReadableDate(nextDueDateMillis)} (today)"
        days == -1L -> "${DateUtils.formatReadableDate(nextDueDateMillis)} (1 day overdue)"
        else -> "${DateUtils.formatReadableDate(nextDueDateMillis)} (${kotlin.math.abs(days)} days overdue)"
    }
}
