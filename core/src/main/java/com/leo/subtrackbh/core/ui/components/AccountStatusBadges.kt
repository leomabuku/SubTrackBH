package com.leo.subtrackbh.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.leo.subtrackbh.core.data.local.entity.ServiceAccessStatus
import com.leo.subtrackbh.core.data.local.entity.SubscriberLifecycleStatus
import com.leo.subtrackbh.core.data.local.entity.WindowPaymentStatus
import com.leo.subtrackbh.core.domain.subscriber.BillingStatus
import com.leo.subtrackbh.core.domain.subscriber.SubscriberAccountState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountStatusBadges(state: SubscriberAccountState, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusBadge(state.billingStatus.name.replace('_', ' '), billingColors(state.billingStatus))
            StatusBadge(state.paymentStatus.name.replace('_', ' '), paymentColors(state.paymentStatus))
        }
        if (state.accessStatus != ServiceAccessStatus.CONNECTED || state.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when (state.accessStatus) {
                    ServiceAccessStatus.CONNECTED -> Unit
                    ServiceAccessStatus.GRACE_PERIOD -> StatusBadge("GRACE PERIOD", Color(0xFFFFE9B8) to Color(0xFF7A4B00))
                    ServiceAccessStatus.BLOCK_PENDING -> StatusBadge("BLOCK PENDING", Color(0xFFFFE0B2) to Color(0xFF8A3B00))
                    ServiceAccessStatus.BLOCKED -> StatusBadge("INTERNET BLOCKED", Color(0xFFFFE0B2) to Color(0xFF8A3B00))
                    ServiceAccessStatus.RESTORE_PENDING -> StatusBadge("RESTORE PENDING", Color(0xFFDCE8FF) to Color(0xFF174EA6))
                }
                if (state.lifecycleStatus == SubscriberLifecycleStatus.TERMINATED) StatusBadge("TERMINATED", Color(0xFFE5E7EB) to Color(0xFF4B5563))
            }
        }
    }
}

@Composable
private fun StatusBadge(label: String, colors: Pair<Color, Color>) {
    Surface(color = colors.first, contentColor = colors.second, shape = RoundedCornerShape(8.dp)) {
        Text(label, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelSmall)
    }
}

private fun billingColors(status: BillingStatus): Pair<Color, Color> = when (status) {
    BillingStatus.ACTIVE -> Color(0xFFDDF5E5) to Color(0xFF146C3A)
    BillingStatus.EXPIRING_SOON, BillingStatus.UPCOMING -> Color(0xFFFFE9B8) to Color(0xFF7A4B00)
    BillingStatus.EXPIRED, BillingStatus.OVERDUE -> Color(0xFFFFDAD6) to Color(0xFFB3261E)
    BillingStatus.NO_SUBSCRIPTION -> Color(0xFFE5E7EB) to Color(0xFF4B5563)
}

private fun paymentColors(status: WindowPaymentStatus): Pair<Color, Color> = when (status) {
    WindowPaymentStatus.PAID -> Color(0xFFDDF5E5) to Color(0xFF146C3A)
    WindowPaymentStatus.PARTIAL -> Color(0xFFFFE9B8) to Color(0xFF7A4B00)
    WindowPaymentStatus.UNPAID -> Color(0xFFDCE8FF) to Color(0xFF174EA6)
}
