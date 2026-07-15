package com.leo.subtrackbh.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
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
        route = Routes.PLANS,
        label = "Plans",
        icon = Icons.Default.Wifi
    ),
    BottomNavItem(
        route = Routes.EXPENSES,
        label = "Expenses",
        icon = Icons.Default.ReceiptLong
    ),
    BottomNavItem(
        route = Routes.REMINDERS,
        label = "Reminders",
        icon = Icons.Default.Notifications
    ),
    BottomNavItem(
        route = Routes.ACCOUNTING,
        label = "Business",
        icon = Icons.Default.Assessment
    ),
    BottomNavItem(
        route = Routes.SETTINGS,
        label = "Settings",
        icon = Icons.Default.Settings
    )
)
