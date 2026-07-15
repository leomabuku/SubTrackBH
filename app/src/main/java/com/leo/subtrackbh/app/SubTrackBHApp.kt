package com.leo.subtrackbh.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f),
                        tonalElevation = NavigationBarDefaults.Elevation
                    ) {
                        bottomNavItems.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true

                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(item.route) {
                                        popUpTo(Routes.DASHBOARD) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    androidx.compose.material3.Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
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
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding)
            ) {
                SubTrackNavHost(navController = navController)
            }
        }
    }
}
