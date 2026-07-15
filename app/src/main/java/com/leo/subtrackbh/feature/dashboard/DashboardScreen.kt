package com.leo.subtrackbh.feature.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.tooling.preview.Preview
import android.content.res.Configuration
import com.leo.subtrackbh.R
import com.leo.subtrackbh.core.data.local.entity.SubscriberStatus
import com.leo.subtrackbh.core.ui.components.EmptyState
import com.leo.subtrackbh.core.ui.components.ExpandableInfoCard
import com.leo.subtrackbh.core.ui.components.SectionHeader
import com.leo.subtrackbh.core.ui.components.StatusChip
import com.leo.subtrackbh.core.ui.components.SyncStatusBanner
import com.leo.subtrackbh.core.util.CurrencyUtils
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.ui.theme.SubTrackBHTheme

private val PulseNavy = Color(0xFF06274A)
private val PulseTeal = Color(0xFF009C95)
private val PulseAmber = Color(0xFFFFB300)
private val PulseRed = Color(0xFFE5484D)

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onAddSubscriber: () -> Unit,
    onRecordPayment: () -> Unit,
    onSendReminder: () -> Unit,
    onOpenSubscribers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSubscriber: (Long) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    DashboardPulseContent(
        state = state,
        onSync = viewModel::syncNow,
        onAddSubscriber = onAddSubscriber,
        onRecordPayment = onRecordPayment,
        onSendReminder = onSendReminder,
        onOpenSubscribers = onOpenSubscribers,
        onOpenReports = onOpenReports,
        onOpenSubscriber = onOpenSubscriber
    )
}

@Composable
private fun DashboardPulseContent(
    state: DashboardUiState,
    onSync: () -> Unit,
    onAddSubscriber: () -> Unit,
    onRecordPayment: () -> Unit,
    onSendReminder: () -> Unit,
    onOpenSubscribers: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenSubscriber: (Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var syncError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.syncErrorMessage) { syncError = state.syncErrorMessage }

    val expiringRows = remember(state.expiringSoonRows, query) {
        state.expiringSoonRows.filter {
            query.isBlank() || it.subscriber.fullName.contains(query, true) ||
                it.subscriber.phoneNumber.contains(query, true) || it.planName.contains(query, true)
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                PulseHeader()
            }
            item {
                LifecycleStrip(state, Modifier.padding(horizontal = 16.dp))
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SyncStatusBanner(
                        isSyncing = state.isSyncing,
                        lastSyncAt = state.lastSuccessfulSyncAt,
                        pendingUploads = state.pendingUploads,
                        failedCount = state.failedSyncCount,
                        onSync = onSync
                    )
                    syncError?.let { error ->
                        com.leo.subtrackbh.core.ui.components.ErrorState(error, onRetry = onSync)
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        leadingIcon = { Icon(Icons.Default.Groups, null) },
                        label = { Text("Search expiring subscribers") },
                        placeholder = { Text("Name, phone or plan") }
                    )
                }
            }
            item {
                SectionHeader("Expiring soon (≤ 3 days)", "View all", onOpenSubscribers)
            }
            if (expiringRows.isEmpty()) {
                item { EmptyState("No urgent expiries", "No subscribers match this search.", Modifier.padding(horizontal = 16.dp)) }
            } else {
                items(expiringRows, key = { it.subscriber.id }) { row ->
                    ExpiringSubscriberRow(row, onOpen = { onOpenSubscriber(row.subscriber.id) }, onReminder = onSendReminder)
                }
            }
            item {
                ManualActionsCard(state, onOpenSubscribers, Modifier.padding(horizontal = 16.dp))
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader("Revenue this month", "Reports", onOpenReports)
                    RevenueSummary(state)
                }
            }
            item {
                QuickActions(
                    onAddSubscriber = onAddSubscriber,
                    onRecordPayment = onRecordPayment,
                    onSendReminder = onSendReminder,
                    onSync = onSync,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            item {
                ExpandableInfoCard(
                    title = "Recent operations",
                    summary = "${state.recentPayments.size} recent payments • ${state.pendingUploads} pending cloud changes",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    leadingIcon = Icons.Default.Assessment
                ) {
                    if (state.recentPayments.isEmpty()) {
                        Text("No payments recorded yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.recentPayments.forEach { payment ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(payment.method.name.replace('_', ' '), style = MaterialTheme.typography.bodyMedium)
                                Text(CurrencyUtils.format(payment.amount), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PulseHeader() {
    val headerColor by animateColorAsState(
        if (MaterialTheme.colorScheme.background.luminance() < .4f) Color(0xFF071B2E) else PulseNavy,
        label = "header"
    )
    Column(
        Modifier.fillMaxWidth().background(headerColor).statusBarsPadding().padding(horizontal = 20.dp, vertical = 22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.app_logo), "SubTrack BH", Modifier.width(210.dp).height(66.dp))
            Surface(shape = CircleShape, color = PulseTeal, contentColor = Color.White) {
                Text("AD", Modifier.padding(13.dp), fontWeight = FontWeight.Bold)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Subscriber Pulse", color = Color(0xFF2DD4BF), style = MaterialTheme.typography.titleMedium)
                Text("Welcome back, Admin", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Here’s an overview of your subscriber network.", color = Color.White.copy(alpha = .76f), style = MaterialTheme.typography.bodyMedium)
            }
            Icon(Icons.Default.CloudDone, "Cloud sync", tint = Color(0xFF2DD4BF), modifier = Modifier.size(34.dp))
        }
    }
}

@Composable
private fun LifecycleStrip(state: DashboardUiState, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .16f)),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 8.dp)) {
            LifecycleMetric("Active", state.activeSubscribers, Icons.Default.Groups, PulseTeal, Modifier.weight(1f))
            LifecycleMetric("Expiring", state.expiringWithinThreeDays, Icons.Default.Schedule, PulseAmber, Modifier.weight(1f))
            LifecycleMetric("Expired", state.expiredSubscribers, Icons.Default.Warning, PulseRed, Modifier.weight(1f))
            LifecycleMetric("Suspended", state.suspendedSubscribers, Icons.Default.PauseCircle, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LifecycleMetric(label: String, value: Int, icon: ImageVector, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(shape = CircleShape, color = accent.copy(alpha = .14f)) { Icon(icon, null, tint = accent, modifier = Modifier.padding(7.dp).size(20.dp)) }
        Text(value.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, color = accent, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        Box(Modifier.fillMaxWidth().height(3.dp).background(accent, RoundedCornerShape(50)))
    }
}

@Composable
private fun ExpiringSubscriberRow(row: SubscriberBillingRow, onOpen: () -> Unit, onReminder: () -> Unit) {
    val subscriber = row.subscriber
    val days = DateUtils.daysUntil(row.nextDueDateMillis)
    Surface(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable(onClick = onOpen),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .16f))
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(color = PulseTeal.copy(alpha = .12f), contentColor = PulseTeal, shape = CircleShape) {
                Text(initials(subscriber.fullName), Modifier.padding(13.dp), fontWeight = FontWeight.Bold)
            }
            Column(Modifier.weight(1f)) {
                Text(subscriber.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subscriber.phoneNumber.ifBlank { subscriber.roomLabel }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(row.planName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                StatusChip(if (days < 0) SubscriberStatus.EXPIRED else SubscriberStatus.EXPIRING_SOON)
                Text(if (days == 0L) "Expires today" else "$days day${if (days == 1L) "" else "s"} left", style = MaterialTheme.typography.bodySmall)
                Button(onClick = onReminder, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp), colors = ButtonDefaults.buttonColors(containerColor = PulseTeal)) {
                    Icon(Icons.AutoMirrored.Filled.Message, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Send")
                }
            }
        }
    }
}

@Composable
private fun ManualActionsCard(state: DashboardUiState, onReview: () -> Unit, modifier: Modifier = Modifier) {
    val count = state.pendingManualDisconnections
    Surface(modifier.fillMaxWidth(), color = PulseAmber.copy(alpha = .1f), shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, PulseAmber.copy(alpha = .45f))) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Default.Warning, null, tint = Color(0xFFB06000), modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f)) {
                Text("Pending manual disconnections ($count)", fontWeight = FontWeight.SemiBold)
                Text("Overdue subscribers need a manual review.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Button(onClick = onReview, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color(0xFFB06000)), border = BorderStroke(1.dp, PulseAmber)) { Text("Review") }
        }
    }
}

@Composable
private fun RevenueSummary(state: DashboardUiState) {
    Surface(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .16f))) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RevenueMetric("Collected", CurrencyUtils.format(state.collectedThisMonth), Icons.Default.Payments, PulseTeal, Modifier.weight(1f))
            RevenueMetric("Payments", state.paymentsThisMonth.toString(), Icons.Default.Assessment, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            RevenueMetric("Average", CurrencyUtils.format(state.averagePaymentThisMonth), Icons.Default.Assessment, Color(0xFF2E7D32), Modifier.weight(1f))
        }
    }
}

@Composable
private fun RevenueMetric(label: String, value: String, icon: ImageVector, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

@Composable
private fun QuickActions(onAddSubscriber: () -> Unit, onRecordPayment: () -> Unit, onSendReminder: () -> Unit, onSync: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Quick actions")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile("Add subscriber", Icons.Default.Add, onAddSubscriber, Modifier.weight(1f))
            ActionTile("Record payment", Icons.Default.Payments, onRecordPayment, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ActionTile("Send reminder", Icons.AutoMirrored.Filled.Message, onSendReminder, Modifier.weight(1f))
            ActionTile("Sync now", Icons.Default.Sync, onSync, Modifier.weight(1f))
        }
    }
}

@Composable
private fun ActionTile(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier.clickable(onClick = onClick), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = .18f))) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Surface(color = PulseTeal, contentColor = Color.White, shape = CircleShape) { Icon(icon, null, Modifier.padding(8.dp).size(19.dp)) }
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun initials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "?" }

private fun Color.luminance(): Float = (red * .299f + green * .587f + blue * .114f)

private fun previewState(): DashboardUiState = DashboardUiState(
    totalSubscribers = 99,
    activeSubscribers = 86,
    expiringWithinThreeDays = 7,
    expiredSubscribers = 4,
    suspendedSubscribers = 2,
    collectedThisMonth = 12_480.0,
    paymentsThisMonth = 28,
    averagePaymentThisMonth = 445.0,
    expectedMonthlyRevenue = 14_600.0,
    pendingManualDisconnections = 2,
    pendingManualReconnections = 1,
    lastSuccessfulSyncAt = System.currentTimeMillis(),
    pendingUploads = 0
)

@Preview(name = "Subscriber Pulse Light", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun SubscriberPulseLightPreview() {
    SubTrackBHTheme(darkTheme = false) {
        DashboardPulseContent(previewState(), {}, {}, {}, {}, {}, {}, {})
    }
}

@Preview(
    name = "Subscriber Pulse Dark",
    widthDp = 390,
    heightDp = 844,
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun SubscriberPulseDarkPreview() {
    SubTrackBHTheme(darkTheme = true) {
        DashboardPulseContent(previewState(), {}, {}, {}, {}, {}, {}, {})
    }
}
