package com.leo.subtrackbh.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.leo.subtrackbh.SubTrackApplication
import com.leo.subtrackbh.core.data.repository.*
import com.leo.subtrackbh.data.sync.SyncRepository
import com.leo.subtrackbh.feature.accounting.dashboard.*
import com.leo.subtrackbh.feature.accounting.journal.*
import com.leo.subtrackbh.feature.accounting.accounts.*
import com.leo.subtrackbh.feature.accounting.closing.*
import com.leo.subtrackbh.feature.accounting.reconciliation.*
import com.leo.subtrackbh.feature.dashboard.DashboardScreen
import com.leo.subtrackbh.feature.dashboard.DashboardViewModel
import com.leo.subtrackbh.feature.expenses.list.ExpensesScreen
import com.leo.subtrackbh.feature.expenses.list.ExpensesViewModel
import com.leo.subtrackbh.feature.more.MoreScreen
import com.leo.subtrackbh.feature.platform.PlatformOperationsScreen
import com.leo.subtrackbh.feature.platform.PlatformOperationsViewModel
import com.leo.subtrackbh.feature.payments.list.PaymentsScreen
import com.leo.subtrackbh.feature.payments.list.PaymentsViewModel
import com.leo.subtrackbh.feature.payments.record.RecordPaymentScreen
import com.leo.subtrackbh.feature.payments.record.RecordPaymentViewModel
import com.leo.subtrackbh.feature.plans.form.PlanFormScreen
import com.leo.subtrackbh.feature.plans.form.PlanFormViewModel
import com.leo.subtrackbh.feature.plans.list.PlansScreen
import com.leo.subtrackbh.feature.plans.list.PlansViewModel
import com.leo.subtrackbh.feature.reminders.list.RemindersScreen
import com.leo.subtrackbh.feature.reminders.list.RemindersViewModel
import com.leo.subtrackbh.feature.reports.ReportsScreen
import com.leo.subtrackbh.feature.reports.ReportsViewModel
import com.leo.subtrackbh.feature.security.lockgate.LockGateScreen
import com.leo.subtrackbh.feature.security.lockgate.LockGateViewModel
import com.leo.subtrackbh.feature.settings.SettingsScreen
import com.leo.subtrackbh.feature.settings.SettingsViewModel
import com.leo.subtrackbh.feature.subscriptions.AddSubscriptionScreen
import com.leo.subtrackbh.feature.subscriptions.AddSubscriptionViewModel
import com.leo.subtrackbh.feature.subscribers.detail.SubscriberDetailScreen
import com.leo.subtrackbh.feature.subscribers.detail.SubscriberDetailViewModel
import com.leo.subtrackbh.feature.subscribers.form.SubscriberFormScreen
import com.leo.subtrackbh.feature.subscribers.form.SubscriberFormViewModel
import com.leo.subtrackbh.feature.subscribers.list.SubscribersScreen
import com.leo.subtrackbh.feature.subscribers.list.SubscribersViewModel
import com.leo.subtrackbh.feature.start.RoleGateScreen

@Composable
fun SubTrackNavHost(
    navController: NavHostController,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current.applicationContext
    val app = context as SubTrackApplication
    val db = app.database
    val accountPostingService = AccountPostingService(db)
    val subscriberAdministrationService = SubscriberAdministrationService(db)

    val numberingRepository = DocumentNumberRepository(db.documentCounterDao())
    val accountingRepository = AccountingRepository(
        db.accountingTransactionDao(),
        db.accountDao(),
        db.invoiceDao(),
        db.receiptDao(),
        db.creditNoteDao(),
        db.closingDao(),
        db.reconciliationDao(),
        db.assetDao(),
        db.supportTicketDao(),
        db.paymentIntegrationDao(),
        numberingRepository
    )
    val invoiceRepository = InvoiceRepository(db.invoiceDao(), accountingRepository, numberingRepository)
    val receiptRepository = ReceiptRepository(db.receiptDao(), numberingRepository)
    val closingRepository = ClosingRepository(db.closingDao(), db.paymentDao(), db.expenseDao())
    val assetRepository = AssetRepository(db.assetDao())
    val supportTicketRepository = SupportTicketRepository(db.supportTicketDao())
    val auditLogRepository = AuditLogRepository(db.auditLogDao())
    val creditNoteRepository = CreditNoteRepository(db.creditNoteDao(), accountingRepository, numberingRepository, invoiceRepository)
    val reconciliationRepository = ReconciliationRepository(db.reconciliationDao())

    val subscriberRepository = SubscriberRepository(
        db.subscriberDao(),
        com.leo.subtrackbh.core.data.repository.ServiceEventRepository(db.serviceEventDao())
    )
    val planRepository = PlanRepository(db.planDao())
    val settingsRepository = SettingsRepository(db.appSettingDao())
    val subscriptionLedgerRepository = SubscriptionLedgerRepository(
        windowDao = db.subscriptionWindowDao(),
        allocationDao = db.paymentAllocationDao()
    )
    val paymentRepository = PaymentRepository(
        db.paymentDao(), subscriptionLedgerRepository, accountingRepository, receiptRepository, invoiceRepository,
        auditLogRepository = auditLogRepository,
        settingsRepository = settingsRepository
    )
    val expenseRepository = ExpenseRepository(db.expenseDao(), accountingRepository, numberingRepository)
    val reminderRepository = ReminderRepository(db.reminderLogDao())
    val deviceRepository = DeviceRepository(db.deviceRecordDao())
    val templateRepository = TemplateRepository(db.messageTemplateDao())
    val roomRepository = RoomRepository(db.roomDao())
    val appNotificationRepository = AppNotificationRepository(db.appNotificationDao())
    val subscriberContactRepository = SubscriberContactRepository(db.subscriberContactDao())
    val downtimeRepository = DowntimeRepository(
        downtimeRecordDao = db.downtimeRecordDao(),
        subscriptionWindowDao = db.subscriptionWindowDao(),
        subscriberDao = db.subscriberDao()
    )
    val syncRepository = SyncRepository(db)
    val dashboardRepository = DashboardRepository(
        subscriberDao = db.subscriberDao(),
        paymentDao = db.paymentDao(),
        planDao = db.planDao(),
        reminderLogDao = db.reminderLogDao(),
        expenseDao = db.expenseDao(),
        subscriptionWindowDao = db.subscriptionWindowDao()
    )
    val reportsRepository = ReportsRepository(
        subscriberDao = db.subscriberDao(),
        paymentDao = db.paymentDao(),
        expenseDao = db.expenseDao(),
        planDao = db.planDao(),
        subscriptionWindowDao = db.subscriptionWindowDao()
    )

    NavHost(
        navController = navController,
        startDestination = Routes.LOCK_GATE,
        modifier = modifier
    ) {
        composable(Routes.LOCK_GATE) {
            val vm: LockGateViewModel = viewModel(factory = LockGateViewModel.Factory(settingsRepository))
            LockGateScreen(
                viewModel = vm,
                onUnlockSuccess = {
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.LOCK_GATE) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.DASHBOARD) {
            val vm: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory(dashboardRepository, syncRepository, settingsRepository))
            DashboardScreen(
                viewModel = vm,
                onAddSubscriber = { navController.navigate(Routes.SUBSCRIBER_FORM) },
                onRecordPayment = { navController.navigate(Routes.RECORD_PAYMENT) },
                onSendReminder = { navController.navigate(Routes.REMINDERS) },
                onOpenSubscribers = { navController.navigate(Routes.SUBSCRIBERS) },
                onOpenReports = { navController.navigate(Routes.REPORTS) },
                onOpenSubscriber = { id -> navController.navigate(Routes.subscriberDetail(id)) }
            )
        }

        composable(Routes.SUBSCRIBERS) {
            val vm: SubscribersViewModel = viewModel(factory = SubscribersViewModel.Factory(subscriberRepository, paymentRepository, planRepository, subscriptionLedgerRepository, settingsRepository))
            SubscribersScreen(
                viewModel = vm,
                onAddSubscriberClick = { navController.navigate(Routes.SUBSCRIBER_FORM) },
                onSubscriberClick = { id -> navController.navigate(Routes.subscriberDetail(id)) },
                onMessageClick = { id -> navController.navigate(Routes.subscriberDetail(id)) }
            )
        }

        composable(Routes.SUBSCRIBER_FORM) {
            val vm: SubscriberFormViewModel = viewModel(factory = SubscriberFormViewModel.Factory(subscriberRepository, planRepository, roomRepository, null))
            SubscriberFormScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(
            route = Routes.SUBSCRIBER_FORM_WITH_ID,
            arguments = listOf(navArgument("subscriberId") { type = NavType.LongType })
        ) { backStackEntry ->
            val subscriberId = backStackEntry.arguments?.getLong("subscriberId") ?: 0L
            val vm: SubscriberFormViewModel = viewModel(factory = SubscriberFormViewModel.Factory(subscriberRepository, planRepository, roomRepository, subscriberId))
            SubscriberFormScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(
            route = Routes.SUBSCRIBER_DETAIL,
            arguments = listOf(navArgument("subscriberId") { type = NavType.LongType })
        ) { backStackEntry ->
            val subscriberId = backStackEntry.arguments?.getLong("subscriberId") ?: 0L
            val vm: SubscriberDetailViewModel = viewModel(factory = SubscriberDetailViewModel.Factory(subscriberId, subscriberRepository, planRepository, paymentRepository, invoiceRepository, receiptRepository, subscriptionLedgerRepository, deviceRepository, reminderRepository, subscriberContactRepository, templateRepository, subscriberAdministrationService, settingsRepository))
            SubscriberDetailScreen(viewModel = vm, onBack = { navController.popBackStack() }, onEdit = { id -> navController.navigate(Routes.subscriberForm(id)) }, onRecordPayment = { id -> navController.navigate(Routes.recordPayment(id)) }, onAddSubscription = { id -> navController.navigate(Routes.addSubscription(id)) })
        }

        composable(Routes.PAYMENTS) {
            val vm: PaymentsViewModel = viewModel(factory = PaymentsViewModel.Factory(paymentRepository, subscriberRepository, planRepository, accountPostingService))
            PaymentsScreen(viewModel = vm, onRecordPayment = { navController.navigate(Routes.RECORD_PAYMENT) }, onSubscriberClick = { id -> navController.navigate(Routes.subscriberDetail(id)) })
        }

        composable(Routes.EXPENSES) {
            val vm: ExpensesViewModel = viewModel(factory = ExpensesViewModel.Factory(expenseRepository, accountPostingService))
            ExpensesScreen(viewModel = vm)
        }

        composable(Routes.ACCOUNTING) {
            AccountingDashboardScreen(
                onViewJournal = { navController.navigate(Routes.JOURNAL) },
                onViewAccounts = { navController.navigate(Routes.CHART_OF_ACCOUNTS) },
                onReconciliation = { navController.navigate(Routes.RECONCILIATION) },
                onDailyClosing = { navController.navigate(Routes.DAILY_CLOSING) },
                onMonthlyClosing = { navController.navigate(Routes.MONTHLY_CLOSING) }
            )
        }

        composable(Routes.RECONCILIATION) {
            val vm: ReconciliationWorkspaceViewModel = viewModel(
                factory = ReconciliationWorkspaceViewModel.Factory(
                    subscriberRepository,
                    RecordReconciliationRepository(db)
                )
            )
            ReconciliationWorkspaceScreen(
                vm,
                onBack = { navController.popBackStack() },
                onAddSubscriber = { navController.navigate(Routes.SUBSCRIBER_FORM) }
            )
        }

        composable(Routes.CHART_OF_ACCOUNTS) {
            val vm: AccountsViewModel = viewModel(factory = AccountsViewModel.Factory(accountingRepository))
            AccountsScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.JOURNAL) {
            val vm: JournalViewModel = viewModel(factory = JournalViewModel.Factory(accountingRepository))
            JournalScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.DAILY_CLOSING) {
            val vm: DailyClosingViewModel = viewModel(factory = DailyClosingViewModel.Factory(closingRepository))
            DailyClosingScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.RECORD_PAYMENT) {
            val vm: RecordPaymentViewModel = viewModel(factory = RecordPaymentViewModel.Factory(subscriberRepository, planRepository, paymentRepository, subscriptionLedgerRepository, accountPostingService, null))
            RecordPaymentScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(
            route = Routes.RECORD_PAYMENT_WITH_ID,
            arguments = listOf(navArgument("subscriberId") { type = NavType.LongType })
        ) { backStackEntry ->
            val subscriberId = backStackEntry.arguments?.getLong("subscriberId") ?: 0L
            val vm: RecordPaymentViewModel = viewModel(factory = RecordPaymentViewModel.Factory(subscriberRepository, planRepository, paymentRepository, subscriptionLedgerRepository, accountPostingService, subscriberId))
            RecordPaymentScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(
            route = Routes.ADD_SUBSCRIPTION,
            arguments = listOf(navArgument("subscriberId") { type = NavType.LongType })
        ) { backStackEntry ->
            val subscriberId = backStackEntry.arguments?.getLong("subscriberId") ?: 0L
            val vm: AddSubscriptionViewModel = viewModel(factory = AddSubscriptionViewModel.Factory(subscriberId, subscriberRepository, planRepository, subscriptionLedgerRepository, accountPostingService))
            AddSubscriptionScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(Routes.PLANS) {
            val vm: PlansViewModel = viewModel(factory = PlansViewModel.Factory(planRepository, subscriberRepository))
            PlansScreen(
                viewModel = vm,
                onAddPlanClick = { navController.navigate(Routes.PLAN_FORM) },
                onPlanClick = { id -> navController.navigate(Routes.planForm(id)) }
            )
        }

        composable(Routes.PLAN_FORM) {
            val vm: PlanFormViewModel = viewModel(factory = PlanFormViewModel.Factory(planRepository, null))
            PlanFormScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(
            route = Routes.PLAN_FORM_WITH_ID,
            arguments = listOf(navArgument("planId") { type = NavType.LongType })
        ) { backStackEntry ->
            val planId = backStackEntry.arguments?.getLong("planId") ?: 0L
            val vm: PlanFormViewModel = viewModel(factory = PlanFormViewModel.Factory(planRepository, planId))
            PlanFormScreen(viewModel = vm, onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }

        composable(Routes.REMINDERS) {
            val vm: RemindersViewModel = viewModel(factory = RemindersViewModel.Factory(subscriberRepository, paymentRepository, planRepository, reminderRepository, templateRepository, subscriptionLedgerRepository, settingsRepository, appNotificationRepository))
            RemindersScreen(viewModel = vm)
        }

        composable(Routes.REPORTS) {
            val vm: ReportsViewModel = viewModel(factory = ReportsViewModel.Factory(reportsRepository))
            ReportsScreen(viewModel = vm)
        }

        composable(Routes.MORE) {
            MoreScreen(
                onPlans = { navController.navigate(Routes.PLANS) },
                onExpenses = { navController.navigate(Routes.EXPENSES) },
                onBusiness = { navController.navigate(Routes.ACCOUNTING) },
                onCloudOperations = { navController.navigate(Routes.CLOUD_OPERATIONS) },
                onSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.CLOUD_OPERATIONS) {
            val vm: PlatformOperationsViewModel = viewModel(factory = PlatformOperationsViewModel.Factory())
            PlatformOperationsScreen(vm)
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(settingsRepository, templateRepository, subscriberRepository, planRepository, paymentRepository, expenseRepository, deviceRepository, reminderRepository, roomRepository, subscriberContactRepository, appNotificationRepository, subscriptionLedgerRepository, downtimeRepository, syncRepository, auditLogRepository, subscriberAdministrationService, db))
            SettingsScreen(viewModel = vm)
        }
    }
}
