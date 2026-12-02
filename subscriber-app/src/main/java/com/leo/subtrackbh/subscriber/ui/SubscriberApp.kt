package com.leo.subtrackbh.subscriber.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.leo.subtrackbh.core.ui.theme.SubTrackBHTheme
import com.leo.subtrackbh.core.data.repository.SettingsRepository
import com.leo.subtrackbh.core.data.repository.SubscriberRepository
import com.leo.subtrackbh.subscriber.SubscriberApplication
import com.leo.subtrackbh.subscriber.feature.login.LoginScreen
import com.leo.subtrackbh.subscriber.feature.login.LoginViewModel
import com.leo.subtrackbh.subscriber.navigation.SubscriberRoutes

import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.leo.subtrackbh.subscriber.feature.dashboard.SubscriberDashboardScreen
import com.leo.subtrackbh.subscriber.feature.dashboard.SubscriberDashboardViewModel

@Composable
fun SubscriberApp() {
    val navController = rememberNavController()
    val context = LocalContext.current.applicationContext as SubscriberApplication
    val db = context.database
    
    val subscriberRepository = SubscriberRepository(db.subscriberDao())
    val settingsRepository = SettingsRepository(db.appSettingDao())
    val supportTicketRepository = com.leo.subtrackbh.core.data.repository.SupportTicketRepository(db.supportTicketDao())
    val cloudRepository = remember(context, db) { com.leo.subtrackbh.subscriber.data.cloud.SubscriberCloudRepository(context, db) }
    
    SubTrackBHTheme {
        Scaffold { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = SubscriberRoutes.LOGIN,
                modifier = Modifier.padding(innerPadding)
            ) {
                composable(SubscriberRoutes.LOGIN) {
                    val vm: LoginViewModel = viewModel(factory = LoginViewModel.Factory(subscriberRepository, settingsRepository, cloudRepository))
                    LoginScreen(
                        viewModel = vm,
                        onLoginSuccess = { subscriberId ->
                            navController.navigate("dashboard/$subscriberId") {
                                popUpTo(SubscriberRoutes.LOGIN) { inclusive = true }
                            }
                        }
                    )
                }
                composable(
                    route = "dashboard/{subscriberId}",
                    arguments = listOf(navArgument("subscriberId") { type = NavType.LongType })
                ) { backStackEntry ->
                    val subscriberId = backStackEntry.arguments?.getLong("subscriberId") ?: 0L
                    val vm: SubscriberDashboardViewModel = viewModel(
                        factory = SubscriberDashboardViewModel.Factory(
                            subscriberId, subscriberRepository, db.paymentDao(), db.invoiceDao(), db.receiptDao(), db.subscriptionWindowDao(), supportTicketRepository, cloudRepository
                        )
                    )
                    SubscriberDashboardScreen(
                        viewModel = vm,
                        onLogout = {
                            // Without google-services.json there is no Firebase
                            // session to clear; local sign-out still applies.
                            runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().signOut() }
                            navController.navigate(SubscriberRoutes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}
