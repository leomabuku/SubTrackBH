package com.leo.subtrackbh.core.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.util.DateUtils

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (action != null && onAction != null) {
            Text(action, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clickable(onClick = onAction).padding(8.dp))
        }
    }
}

@Composable
fun StatusChip(status: SubscriberStatus, modifier: Modifier = Modifier) {
    val (container, content) = when (status) {
        SubscriberStatus.ACTIVE -> Color(0xFFD8F5EE) to Color(0xFF006B56)
        SubscriberStatus.EXPIRING_SOON -> Color(0xFFFFE9B8) to Color(0xFF8B5000)
        SubscriberStatus.EXPIRED, SubscriberStatus.OVERDUE -> Color(0xFFFFDAD6) to Color(0xFFBA1A1A)
        SubscriberStatus.SUSPENDED -> Color(0xFFE2E8F0) to Color(0xFF475569)
        SubscriberStatus.DISCONNECTED, SubscriberStatus.DISCONNECTED_MANUALLY -> Color(0xFFE4E7EC) to Color(0xFF344054)
        SubscriberStatus.INACTIVE, SubscriberStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(modifier = modifier, color = container, contentColor = content, shape = RoundedCornerShape(50)) {
        Text(status.displayName(), modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

fun SubscriberStatus.displayName(): String = when (this) {
    SubscriberStatus.EXPIRING_SOON -> "Expiring soon"
    SubscriberStatus.DISCONNECTED_MANUALLY -> "Disconnected"
    else -> name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun MetricCard(title: String, value: String, icon: ImageVector, accent: Color, supporting: String? = null, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .18f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(color = accent.copy(alpha = .13f), shape = RoundedCornerShape(50)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.padding(8.dp))
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(title, color = accent, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
fun ExpandableInfoCard(
    title: String,
    summary: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    leadingIcon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "expand")
    Card(
        modifier = modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .18f)),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(
                Modifier.fillMaxWidth().clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                leadingIcon?.let { Icon(it, null, tint = MaterialTheme.colorScheme.primary) }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Expand", Modifier.graphicsLayer { rotationZ = rotation })
            }
            AnimatedVisibility(expanded, enter = fadeIn() + slideInVertically { -it / 4 }, exit = fadeOut() + slideOutVertically { -it / 4 }) {
                Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
            }
        }
    }
}

@Composable
fun SyncStatusBanner(isSyncing: Boolean, lastSyncAt: Long?, pendingUploads: Int, failedCount: Int, onSync: () -> Unit, modifier: Modifier = Modifier) {
    val hasError = failedCount > 0
    val color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
    Surface(
        modifier = modifier.fillMaxWidth().clickable(enabled = !isSyncing, onClick = onSync),
        color = color.copy(alpha = .11f), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, color.copy(alpha = .28f))
    ) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Sync, null, tint = color)
            Column(Modifier.weight(1f)) {
                Text(if (isSyncing) "Syncing business records…" else if (hasError) "Cloud sync needs attention" else "Cloud sync up to date", fontWeight = FontWeight.SemiBold)
                val detail = when {
                    hasError -> "$failedCount failed sync • tap to retry"
                    pendingUploads > 0 -> "$pendingUploads changes waiting to upload"
                    lastSyncAt != null -> "Last successful sync ${DateUtils.formatReadableDateWithYear(lastSyncAt)}"
                    else -> "Tap to run the first sync"
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if (isSyncing) "Please wait" else "Sync now", color = color, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer, shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(message, Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            onRetry?.let { Text("Retry", Modifier.clickable(onClick = it).padding(8.dp), fontWeight = FontWeight.Bold) }
        }
    }
}
