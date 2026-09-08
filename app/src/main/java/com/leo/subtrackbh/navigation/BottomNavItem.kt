package com.leo.subtrackbh.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.ui.graphics.vector.ImageVector

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(
        route = Routes.DASHBOARD,
        label = "Dashboard",
        icon = Icons.Default.Dashboard
    ),
    BottomNavItem(
        route = Routes.SUBSCRIBERS,
        label = "Subscribers",
        icon = Icons.AutoMirrored.Filled.ListAlt
    ),
    BottomNavItem(
        route = Routes.PAYMENTS,
        label = "Payments",
        icon = Icons.Default.AttachMoney
    ),
    BottomNavItem(
        route = Routes.REMINDERS,
        label = "Reminders",
        icon = Icons.Default.Notifications
    ),
    BottomNavItem(
        route = Routes.MORE,
        label = "More",
        icon = Icons.Default.MoreHoriz
    )
)
