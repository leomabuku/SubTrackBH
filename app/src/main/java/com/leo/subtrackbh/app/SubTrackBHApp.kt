package com.leo.subtrackbh.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.leo.subtrackbh.SubTrackApplication
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.ui.theme.SubTrackBHTheme
import com.leo.subtrackbh.data.seed.SeedData
import com.leo.subtrackbh.navigation.Routes
import com.leo.subtrackbh.navigation.SubTrackNavHost
import com.leo.subtrackbh.navigation.bottomNavItems
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SubTrackBHApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val context = LocalContext.current.applicationContext
    val app = context as SubTrackApplication
    val themeSetting by app.database.appSettingDao()
        .observeByKey(Constants.THEME_MODE_KEY)
        .collectAsState(initial = null)

    val hiddenBottomBarRoutes = setOf(
        Routes.LOCK_GATE,
        Routes.SUBSCRIBER_FORM,
        Routes.SUBSCRIBER_FORM_WITH_ID,
        Routes.PLAN_FORM,
        Routes.PLAN_FORM_WITH_ID,
        Routes.ADD_SUBSCRIPTION,
        Routes.RECORD_PAYMENT,
        Routes.RECORD_PAYMENT_WITH_ID
    )

    val showBottomBar = currentDestination?.route !in hiddenBottomBarRoutes &&
            currentDestination?.route != Routes.SUBSCRIBER_DETAIL

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            SeedData.seedDefaultsIfNeeded(app.database)
            if (com.leo.subtrackbh.BuildConfig.DEBUG) {
                SeedData.seedDebugSubscriberIfNeeded(app.database)
            }
        }
    }

    SubTrackBHTheme(darkTheme = themeSetting?.value == "dark") {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp && showBottomBar
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f)) {
                        bottomNavItems.forEach { item ->
                            NavigationRailItem(
                                selected = isNavigationSelected(currentDestination?.route, item.route),
                                onClick = { navigateTopLevel(navController, item.route) },
                                icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
                Scaffold(
                    modifier = Modifier.weight(1f),
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (showBottomBar && !useRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                                tonalElevation = NavigationBarDefaults.Elevation
                            ) {
                                bottomNavItems.forEach { item ->
                                    NavigationBarItem(
                                        selected = isNavigationSelected(currentDestination?.route, item.route),
                                        onClick = { navigateTopLevel(navController, item.route) },
                                        icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label, maxLines = 1) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(innerPadding)
                    ) {
                        SubTrackNavHost(navController = navController)
                    }
                }
            }
        }
    }
}

private fun isNavigationSelected(currentRoute: String?, itemRoute: String): Boolean {
    if (currentRoute == itemRoute) return true
    return itemRoute == Routes.MORE && currentRoute in setOf(
        Routes.PLANS, Routes.EXPENSES, Routes.ACCOUNTING, Routes.SETTINGS,
        Routes.CHART_OF_ACCOUNTS, Routes.JOURNAL, Routes.RECONCILIATION,
        Routes.DAILY_CLOSING, Routes.MONTHLY_CLOSING
    )
}

private fun navigateTopLevel(navController: androidx.navigation.NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(Routes.DASHBOARD) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
