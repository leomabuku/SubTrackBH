package com.leo.subtrackbh.feature.subscriptions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.data.local.entity.PaymentAllocationEntity
import com.leo.subtrackbh.core.data.local.entity.SubscriptionWindowEntity

@Composable
fun SubscriptionLedgerScreen(
    windows: List<SubscriptionWindowEntity>,
    allocations: List<PaymentAllocationEntity>
) {
    val ledgerItems = windows.map { window ->
        LedgerItem.Window(window)
    } + allocations.map { allocation ->
        LedgerItem.Allocation(allocation)
    }
    
    val sortedItems = ledgerItems.sortedByDescending { 
        when (it) {
            is LedgerItem.Window -> it.window.createdAt
            is LedgerItem.Allocation -> it.allocation.createdAt
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Statement of Account", style = MaterialTheme.typography.titleLarge)
            Text("Chronological history of subscriptions and payments", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (sortedItems.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Text("No ledger records found for this subscriber.", modifier = Modifier.padding(16.dp))
                }
            }
        } else {
            items(sortedItems) { item ->
                when (item) {
                    is LedgerItem.Window -> WindowLedgerCard(item.window)
                    is LedgerItem.Allocation -> AllocationLedgerCard(item.allocation)
                }
            }
        }
    }
}

sealed class LedgerItem {
    data class Window(val window: SubscriptionWindowEntity) : LedgerItem()
    data class Allocation(val allocation: PaymentAllocationEntity) : LedgerItem()
}

@Composable
private fun WindowLedgerCard(window: SubscriptionWindowEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subscription Cycle", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(DateUtils.formatDate(window.createdAt), style = MaterialTheme.typography.labelSmall)
            }
            Text("${window.planName} Plan", style = MaterialTheme.typography.titleMedium)
            Text("Period: ${DateUtils.formatReadableDate(window.startDateMillis)} - ${DateUtils.formatReadableDate(window.endDateMillis)}")
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Cost:")
                Text(CurrencyUtils.format(window.baseAmount), style = MaterialTheme.typography.bodyLarge)
            }
            if (window.discountAmount > 0) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Discount:")
                    Text("- ${CurrencyUtils.format(window.discountAmount)}", color = Color(0xFF137333))
                }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Status:")
                Text(window.paymentStatus.name, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AllocationLedgerCard(allocation: PaymentAllocationEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Payment Received", style = MaterialTheme.typography.labelMedium, color = Color(0xFF137333))
                Text(allocation.notes.ifBlank { "Direct payment allocation" }, style = MaterialTheme.typography.bodyMedium)
                Text(DateUtils.formatDate(allocation.createdAt), style = MaterialTheme.typography.labelSmall)
            }
            Text(
                text = "+ ${CurrencyUtils.format(allocation.amount)}",
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFF137333)
            )
        }
    }
}
