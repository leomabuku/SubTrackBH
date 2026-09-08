package com.leo.subtrackbh.data.seed

import com.leo.subtrackbh.core.data.local.db.AppDatabase
import com.leo.subtrackbh.core.util.Constants
import com.leo.subtrackbh.core.util.DateUtils
import com.leo.subtrackbh.core.util.ValidationUtils
import com.leo.subtrackbh.core.data.local.entity.*
import com.leo.subtrackbh.domain.billing.SubscriptionLedger
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.ZoneId
import com.leo.subtrackbh.core.util.RecordIds

object SeedData {

    const val DEBUG_SUBSCRIBER_PHONE = "0770464736"

    fun shouldCreateDebugSubscriber(existingPhones: Collection<String>): Boolean =
        existingPhones.none { it.filter(Char::isDigit) == DEBUG_SUBSCRIBER_PHONE }

    suspend fun seedDebugSubscriberIfNeeded(database: AppDatabase): Boolean {
        val subscriberDao = database.subscriberDao()
        if (!shouldCreateDebugSubscriber(subscriberDao.getAll().map { it.phoneNumber })) return false
        val plan = ensureCorePlans(database).monthly
        val today = DateUtils.todayStartMillis()
        subscriberDao.insert(
            SubscriberEntity(
                fullName = "Leo Mabuku",
                phoneNumber = DEBUG_SUBSCRIBER_PHONE,
                roomLabel = "Test House",
                planId = plan.id,
                status = SubscriberStatus.ACTIVE,
                subscriptionStartDateMillis = today,
                originalExpiryDateMillis = DateUtils.addDays(today, plan.billingDurationDays),
                nextDueDateMillis = DateUtils.addDays(today, plan.billingDurationDays),
                billingDurationDays = plan.billingDurationDays,
                notes = "DEBUG TEST DATA — safe to remove in Setup Mode",
                remoteId = RecordIds.new("SUB_DEBUG")
            )
        )
        database.appSettingDao().insert(AppSettingEntity(Constants.DEBUG_SEED_LEO_KEY, "created"))
        return true
    }

    private data class ImportedSubscriber(
        val name: String,
        val room: String,
        val startDate: String,
        val durationDays: Int,
        val originalExpiryDate: String,
        val downtimeDays: Int,
        val extraCreditDays: Int,
        val adjustedExpiryDate: String,
        val daysRemainingAtImport: Int,
        val statusLabel: String
    )

    private val importedSubscribers = listOf(
        ImportedSubscriber("Kuda", "Saturn", "2026-03-03", 60, "2026-05-02", 5, 0, "2026-05-07", 1, "Due Soon"),
        ImportedSubscriber("mapalo", "Saturn", "2026-03-03", 60, "2026-05-02", 5, 0, "2026-05-07", 1, "Due Soon"),
        ImportedSubscriber("Nicholas", "house2", "2026-04-14", 30, "2026-05-14", 5, 0, "2026-05-19", 13, "Active"),
        ImportedSubscriber("benard", "common2", "2026-03-25", 60, "2026-05-24", 5, 0, "2026-05-29", 23, "Active"),
        ImportedSubscriber("loleni", "Jupiter", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("alex", "Jupiter", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("joshua", "mercury", "2026-04-16", 15, "2026-05-01", 5, 0, "2026-05-06", 0, "Due Soon"),
        ImportedSubscriber("wiza", "Jupiter", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("gift", "mars", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("bwalya", "common1", "2026-03-13", 30, "2026-04-12", 5, 0, "2026-04-17", -19, "Expired"),
        ImportedSubscriber("able", "common1", "2026-03-19", 30, "2026-04-18", 5, 0, "2026-04-23", -13, "Expired"),
        ImportedSubscriber("joel", "common1", "2026-03-25", 30, "2026-04-24", 5, 0, "2026-04-29", -7, "Expired"),
        ImportedSubscriber("charles", "Saturn", "2026-03-07", 60, "2026-05-06", 5, 0, "2026-05-11", 5, "Upcoming"),
        ImportedSubscriber("joshua", "mercury", "2026-04-16", 15, "2026-05-01", 5, 0, "2026-05-06", 0, "Due Soon"),
        ImportedSubscriber("Joseph", "mercury", "2026-04-14", 30, "2026-05-14", 5, 0, "2026-05-19", 13, "Active"),
        ImportedSubscriber("paul", "common2", "2026-04-15", 30, "2026-05-15", 5, 0, "2026-05-20", 14, "Active"),
        ImportedSubscriber("mbalendo", "solo", "2026-03-03", 90, "2026-06-01", 5, 0, "2026-06-06", 31, "Active"),
        ImportedSubscriber("eugene", "Jupiter", "2026-04-08", 60, "2026-06-07", 5, 0, "2026-06-12", 37, "Active"),
        ImportedSubscriber("Lenard", "mercury", "2026-04-09", 15, "2026-04-24", 5, 0, "2026-04-29", -7, "Expired"),
        ImportedSubscriber("saviour", "Jupiter", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("omega", "venus", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("lubinda moono", "common2", "2026-04-08", 30, "2026-05-08", 5, 0, "2026-05-13", 7, "Upcoming"),
        ImportedSubscriber("caleb", "mercury", "2026-04-25", 30, "2026-05-25", 0, 0, "2026-05-25", 19, "Active")
    )

    private data class CorePlans(
        val monthly: PlanEntity,
        val halfMonth: PlanEntity,
        val founders: PlanEntity
    )

    suspend fun seedDefaultsIfNeeded(database: AppDatabase) {
        val planDao = database.planDao()
        val templateDao = database.messageTemplateDao()

        val existingPlans = planDao.observeAll().first()

        if (existingPlans.isEmpty()) {
            planDao.insert(
                PlanEntity(
                    name = "Monthly",
                    price = 100.0,
                    billingCycle = BillingCycle.MONTHLY,
                    billingDurationDays = 30,
                    speedLabel = "Monthly",
                    description = "Standard K100 monthly boarding-house internet subscription"
                )
            )
            planDao.insert(
                PlanEntity(
                    name = "Half Month",
                    price = 50.0,
                    billingCycle = BillingCycle.MONTHLY,
                    billingDurationDays = 15,
                    speedLabel = "15 days",
                    description = "Half-month exception for historical or custom entries"
                )
            )
            planDao.insert(
                PlanEntity(
                    name = "Founders Discounted",
                    price = 100.0,
                    billingCycle = BillingCycle.MONTHLY,
                    billingDurationDays = 60,
                    speedLabel = "60 days",
                    description = "Founders promo: K100 for 60 days"
                )
            )
        }
        ensureCorePlans(database)
        seedAccounts(database)

        seedImportedRooms(database)
        seedImportedSubscribers(database)
        seedAdminPaymentContacts(database)
        repairHistoricalBillingIfNeeded(database)
        normalizePlansAndNamesIfNeeded(database)
        buildSubscriptionWindowsFromImportedDataIfNeeded(database)

        seedTemplates(database)
    }

    private suspend fun ensureCorePlans(database: AppDatabase): CorePlans {
        val planDao = database.planDao()
        val plans = planDao.getAll()
        val now = System.currentTimeMillis()

        val monthlySeed = plans.firstOrNull { it.name.equals("Monthly", true) }
            ?: plans.firstOrNull { it.name.equals("Basic", true) }
        val monthly = if (monthlySeed == null) {
            val created = PlanEntity(
                name = "Monthly",
                price = 100.0,
                billingCycle = BillingCycle.MONTHLY,
                billingDurationDays = 30,
                speedLabel = "Monthly",
                description = "Standard K100 monthly boarding-house internet subscription"
            )
            created.copy(id = planDao.insert(created))
        } else {
            monthlySeed.copy(
                name = "Monthly",
                price = 100.0,
                billingDurationDays = 30,
                speedLabel = monthlySeed.speedLabel.ifBlank { "Monthly" },
                description = monthlySeed.description.ifBlank { "Standard K100 monthly boarding-house internet subscription" },
                isActive = true,
                updatedAt = now
            ).also { planDao.update(it) }
        }

        val halfSeed = planDao.getAll().firstOrNull { it.name.equals("Half Month", true) }
        val half = if (halfSeed == null) {
            val created = PlanEntity(
                name = "Half Month",
                price = 50.0,
                billingCycle = BillingCycle.MONTHLY,
                billingDurationDays = 15,
                speedLabel = "15 days",
                description = "Half-month exception for historical or custom entries"
            )
            created.copy(id = planDao.insert(created))
        } else {
            halfSeed.copy(
                price = 50.0,
                billingDurationDays = 15,
                isActive = true,
                updatedAt = now
            ).also { planDao.update(it) }
        }

        val foundersSeed = planDao.getAll().firstOrNull { it.name.equals("Founders Discounted", true) }
        val founders = if (foundersSeed == null) {
            val created = PlanEntity(
                name = "Founders Discounted",
                price = 100.0,
                billingCycle = BillingCycle.MONTHLY,
                billingDurationDays = 60,
                speedLabel = "60 days",
                description = "Founders promo: K100 for 60 days"
            )
            created.copy(id = planDao.insert(created))
        } else {
            foundersSeed.copy(
                price = 100.0,
                billingDurationDays = 60,
                isActive = true,
                updatedAt = now
            ).also { planDao.update(it) }
        }

        planDao.getAll()
            .filter { it.name.equals("Standard", true) || it.name.equals("Premium", true) }
            .forEach { planDao.update(it.copy(isActive = false, updatedAt = now)) }

        return CorePlans(monthly = monthly, halfMonth = half, founders = founders)
    }

    private suspend fun seedAccounts(database: AppDatabase) {
        val dao = database.accountDao()
        if (dao.getAll().first().isNotEmpty()) return

        val accounts = listOf(
            // Assets
            AccountEntity(code = "1000", name = "Cash", category = AccountCategory.ASSET, description = "Physical cash on hand"),
            AccountEntity(code = "1010", name = "Mobile Money", category = AccountCategory.ASSET, description = "Funds in mobile money accounts (MTN, Airtel, Zamtel)"),
            AccountEntity(code = "1020", name = "Bank", category = AccountCategory.ASSET, description = "Funds in bank accounts"),
            AccountEntity(code = "1100", name = "Accounts Receivable", category = AccountCategory.ASSET, description = "Money owed by subscribers"),
            AccountEntity(code = "1200", name = "Equipment", category = AccountCategory.ASSET, description = "Starlink dishes, routers, mesh units"),

            // Income
            AccountEntity(code = "4000", name = "Subscription Revenue", category = AccountCategory.INCOME, description = "Income from monthly internet subscriptions"),
            AccountEntity(code = "4100", name = "Installation Revenue", category = AccountCategory.INCOME, description = "One-time installation fees"),
            AccountEntity(code = "4200", name = "Device Fee Revenue", category = AccountCategory.INCOME, description = "Extra device fees"),
            AccountEntity(code = "4900", name = "Other Revenue", category = AccountCategory.INCOME, description = "Miscellaneous income"),

            // Expenses
            AccountEntity(code = "5000", name = "Starlink Subscription Expense", category = AccountCategory.EXPENSE, description = "Monthly Starlink service cost"),
            AccountEntity(code = "5100", name = "Router/Mesh Equipment Expense", category = AccountCategory.EXPENSE, description = "Cost of buying networking hardware"),
            AccountEntity(code = "5200", name = "Transport Expense", category = AccountCategory.EXPENSE, description = "Travel costs for maintenance or installation"),
            AccountEntity(code = "5300", name = "Maintenance Expense", category = AccountCategory.EXPENSE, description = "Repairs and general maintenance costs"),
            AccountEntity(code = "5400", name = "Power/Backup Expense", category = AccountCategory.EXPENSE, description = "Solar, batteries, or electricity costs"),
            AccountEntity(code = "5500", name = "Marketing Expense", category = AccountCategory.EXPENSE, description = "Advertising and promotion"),
            AccountEntity(code = "5600", name = "Airtime/Communication Expense", category = AccountCategory.EXPENSE, description = "Phone airtime and data for admin"),
            AccountEntity(code = "5700", name = "Payment Processing Fees", category = AccountCategory.EXPENSE, description = "Fees charged by mobile money or payment gateways"),

            // Adjustments
            AccountEntity(code = "6000", name = "Discounts Allowed", category = AccountCategory.ADJUSTMENT, description = "Reductions given to subscribers"),
            AccountEntity(code = "6100", name = "Downtime Credits", category = AccountCategory.ADJUSTMENT, description = "Credits issued due to service downtime"),
            AccountEntity(code = "6200", name = "Bad Debts Written Off", category = AccountCategory.ADJUSTMENT, description = "Uncollectible receivables"),
            AccountEntity(code = "6300", name = "Refunds", category = AccountCategory.ADJUSTMENT, description = "Money returned to subscribers"),
            AccountEntity(code = "7000", name = "Owner Contribution", category = AccountCategory.ADJUSTMENT, description = "Money invested by the owner"),
            AccountEntity(code = "7100", name = "Owner Withdrawal", category = AccountCategory.ADJUSTMENT, description = "Money taken out by the owner")
        )

        accounts.forEach { dao.insert(it) }
    }

    private suspend fun seedTemplates(database: AppDatabase) {
        val templateDao = database.messageTemplateDao()
        val templates = listOf(
            "PAYMENT_REMINDER" to ("Payment Reminder" to "SubTrack BH: Dear {name}, your subscription for room {room} is due soon. Expected: ZMW {amountExpected}. Paid: ZMW {amountPaid}. Balance: ZMW {amountOwed}. Due date: {nextDueDate}. Please settle the balance to maintain service."),
            "PAYMENT_RECEIVED" to ("Payment Received" to "SubTrack BH: Dear {name}, we have received your payment of ZMW {amountPaid}. Current balance: ZMW {amountOwed}. Thank you for staying connected."),
            "DISCONNECTION_WARNING" to ("Manual Disconnection Warning" to "SubTrack BH: IMPORTANT. Room {room} has an outstanding balance of ZMW {amountOwed}. Failure to settle by tomorrow will result in service disconnection."),
            "SUBSCRIPTION_ACTIVATED" to ("Subscription Activated" to "SubTrack BH: Welcome {name}. Your {plan} subscription for room {room} is now active. Period: {periodStart} to {periodEnd}. Next due: {nextDueDate}."),
            "SUBSCRIPTION_EXPIRING_SOON" to ("Subscription Expiring Soon" to "SubTrack BH: Hello {name}, your {plan} subscription expires on {periodEnd} ({daysUntilDue} days remaining). Expected for next period: ZMW {amountExpected}."),
            "SUBSCRIPTION_EXPIRED" to ("Subscription Expired" to "SubTrack BH: Dear {name}, your subscription has expired. Period was {periodStart} - {periodEnd}. Balance: ZMW {amountOwed}. Please pay to restore access."),
            "PARTIAL_PAYMENT_RECEIVED" to ("Partial Payment Received" to "SubTrack BH: Payment of ZMW {amountPaid} received for {plan}. Balance remaining: ZMW {amountOwed}. Please settle before {nextDueDate}."),
            "FULL_PAYMENT_CONFIRMED" to ("Full Payment Confirmation" to "SubTrack BH: Full payment confirmed for {plan}. Amount: ZMW {amountPaid}. Your next due date is {nextDueDate}. Thank you."),
            "BALANCE_REMINDER" to ("Outstanding Balance Reminder" to "SubTrack BH: Friendly reminder of your outstanding balance: ZMW {amountOwed}. Total expected: ZMW {amountExpected}. Please clear this as soon as possible."),
            "CARRIED_BALANCE_NOTICE" to ("Carried Balance Notice" to "SubTrack BH: Note that ZMW {carriedBalance} was carried forward from your last period. Total owed for this period: ZMW {amountOwed}. Due by: {nextDueDate}."),
            "PAYMENT_DUE_TODAY" to ("Payment Due Today" to "SubTrack BH: Your payment for room {room} is due today. Balance: ZMW {amountOwed}. Please make payment today to avoid service interruption."),
            "ROOM_ACCOUNT_NOTICE" to ("Account Status Update" to "SubTrack BH: Account update for Room {room}. Plan: {plan}. Period: {periodStart} - {periodEnd}. Next due: {nextDueDate}. Balance: ZMW {amountOwed}."),
            "ACCOUNT_STATEMENT" to ("Account Statement" to "SubTrack BH: Statement for {name} (Room {room}). Plan: {plan}. Period: {periodStart} to {periodEnd}. Expected: ZMW {amountExpected}. Paid: ZMW {amountPaid}. Balance: ZMW {amountOwed}."),
            "FINAL_PAYMENT_WARNING" to ("Final Disconnection Warning" to "SubTrack BH: FINAL NOTICE. Your balance of ZMW {amountOwed} is past due. Service for Room {room} will be disconnected if not settled by {nextDueDate}."),
            "SERVICE_CONTINUATION_NOTICE" to ("Service Status" to "SubTrack BH: Your subscription is currently active until {periodEnd}. Days remaining: {daysUntilDue}. Balance: ZMW {amountOwed}."),
            "NEW_BILLING_PERIOD" to ("New Period Started" to "SubTrack BH: A new billing period has started for {plan}. Expected: ZMW {amountExpected}. Balance including previous: ZMW {amountOwed}. Due: {nextDueDate}."),
            "PAYMENT_FOLLOW_UP" to ("Payment Follow-Up" to "SubTrack BH: Following up on your {plan} payment. Balance: ZMW {amountOwed}. Please complete payment before {nextDueDate}."),
            "WELCOME_SUBSCRIBER" to ("Welcome Message" to "SubTrack BH: Welcome to the service, {name}. Room {room}, Plan {plan}. Your first period is {periodStart} to {periodEnd}. Next due: {nextDueDate}."),
            "DISCONNECTED_NOTICE" to ("Service Disconnected" to "SubTrack BH: Your service for Room {room} has been disconnected due to an outstanding balance of ZMW {amountOwed}. Contact Admin for reconnection."),
            "ADMIN_BROADCAST" to ("Admin Message" to "SubTrack BH: {messageBody}"),
            "RECEIPT_MESSAGE" to ("Payment Receipt" to "SubTrack BH: Receipt for {plan}. Amount: ZMW {amountPaid}. Remaining balance: ZMW {amountOwed}. Period: {periodStart} - {periodEnd}."),
            "INVOICE_MESSAGE" to ("Subscription Invoice" to "SubTrack BH: Invoice for {plan}. Expected: ZMW {amountExpected}. Balance: ZMW {amountOwed}. Due date: {nextDueDate}."),
            "INVOICE_ISSUED" to ("Invoice Issued" to "Dear {subscriberName}, an invoice has been issued for your {planName} service. Amount billed: ZMW {amountDue}. Cash applied: ZMW {amountPaid}. Balance outstanding: ZMW {balance}. Due date: {dueDate}."),
            "OVERDUE_BALANCE" to ("Overdue Balance" to "Dear {subscriberName}, your account has a past-due balance outstanding of ZMW {balance}. Please arrange payment or contact support to discuss the account."),
            "SERVICE_BLOCK_WARNING" to ("Service Block Warning" to "Dear {subscriberName}, your service may be blocked because the balance outstanding is ZMW {balance}. Please make payment or contact support before {dueDate}."),
            "SERVICE_RESTORED" to ("Service Restored" to "Dear {subscriberName}, internet access for {room} has been restored. Your current billing and payment status is shown in the SubTrack BH subscriber app."),
            "TERMINATION_FINAL_STATEMENT" to ("Termination and Final Statement" to "Dear {subscriberName}, service for {room} ended on {terminationDate}. Your final statement records amount billed, payment received, cash applied, credits, and any balance outstanding. Historical receipts remain available."),
            "GENERAL_NOTICE" to ("General Notice" to "Dear {subscriberName}, {messageBody}"),
            "FEEDBACK_NO_INTERNET" to ("Service Report" to "Admin: {name} (Room {room}) reports no internet access."),
            "FEEDBACK_PAYMENT" to ("Payment Notification" to "Admin: {name} (Room {room}) wishes to make a payment."),
            "FEEDBACK_CONTACT_ADMIN" to ("Contact Request" to "Admin: {name} (Room {room}) has requested a call/contact."),
            "RECEIPT_PDF_DETAILS" to ("Receipt PDF" to "RECEIPT\n{businessName}\n\nSubscriber: {name}\nRoom: {room}\nPlan: {plan}\nPeriod: {period}\nDate: {paymentDate}\nMethod: {paymentMethod}\nPaid: ZMW {amountPaid}\nDiscount: ZMW {discount}\nExpected: ZMW {amountExpected}\nBalance: ZMW {balanceAfter}\nRef: {reference}"),
            "INVOICE_PDF_DETAILS" to ("Invoice PDF" to "INVOICE\n{businessName}\n\nSubscriber: {name}\nRoom: {room}\nPlan: {plan}\nPeriod: {period}\nDue Date: {nextDueDate}\nExpected: ZMW {amountExpected}\nPaid: ZMW {amountPaid}\nBalance Owed: ZMW {amountOwed}")
        )
        templates.forEach { (key, titleAndBody) ->
            val existing = templateDao.getByKey(key)
            val category = when {
                key.contains("PAYMENT") || key.contains("RECEIPT") -> TemplateCategory.PAYMENT
                key.contains("INVOICE") || key.contains("BALANCE") -> TemplateCategory.BILLING
                key.contains("SUBSCRIPTION") || key.contains("PERIOD") -> TemplateCategory.ACCOUNT
                key.contains("BLOCK") || key.contains("DISCONNECT") || key.contains("SERVICE") -> TemplateCategory.SERVICE
                key.contains("TERMINATION") -> TemplateCategory.ACCOUNT
                key.contains("FEEDBACK") -> TemplateCategory.SUPPORT
                else -> TemplateCategory.GENERAL
            }
            if (existing == null) {
                templateDao.insert(
                    MessageTemplateEntity(
                        key = key,
                        title = titleAndBody.first,
                        body = titleAndBody.second,
                        isDefault = true,
                        category = category,
                        templateVersion = 2
                    )
                )
            } else if (!existing.isUserModified && existing.templateVersion < 2) {
                templateDao.update(
                    existing.copy(
                        title = titleAndBody.first,
                        body = titleAndBody.second,
                        category = category,
                        templateVersion = 2,
                        syncStatus = SyncState.PENDING_SYNC,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    private suspend fun seedImportedRooms(database: AppDatabase) {
        val roomDao = database.roomDao()
        importedSubscribers
            .map { it.room }
            .distinctBy { it.lowercase() }
            .forEach { label -> roomDao.insert(RoomEntity(label = label)) }
    }

    private suspend fun seedImportedSubscribers(database: AppDatabase) {
        val subscriberDao = database.subscriberDao()
        if (subscriberDao.getAll().isNotEmpty()) return

        val plan = database.planDao()
            .getAll()
            .firstOrNull { it.name.equals("Monthly", ignoreCase = true) }
            ?: database.planDao().getAll().firstOrNull()

        importedSubscribers.forEach { row ->
            val start = dateMillis(row.startDate)
            val originalExpiry = dateMillis(row.originalExpiryDate)
            val adjustedExpiry = dateMillis(row.adjustedExpiryDate)
            val notes = buildString {
                append("Imported from SubTrackBH_Upgraded_Tracker.xlsx.")
                append(" Excel status: ${row.statusLabel}.")
                append(" Days remaining at import: ${row.daysRemainingAtImport}.")
                if (row.durationDays > 30) {
                    append(" Counted as ${((row.durationDays - 1) / 30) + 1} separate 30-day subscriptions.")
                }
            }

            subscriberDao.insert(
                SubscriberEntity(
                    fullName = ValidationUtils.displayName(row.name),
                    phoneNumber = "",
                    roomLabel = row.room,
                    planId = plan?.id,
                    status = when (row.statusLabel.lowercase()) {
                        "expired" -> SubscriberStatus.OVERDUE
                        else -> SubscriberStatus.ACTIVE
                    },
                    joinDateMillis = start,
                    subscriptionStartDateMillis = start,
                    installDateMillis = start,
                    originalExpiryDateMillis = originalExpiry,
                    nextDueDateMillis = adjustedExpiry,
                    billingDurationDays = row.durationDays,
                    downtimeDaysApplied = row.downtimeDays,
                    extraCreditDays = row.extraCreditDays,
                    importedStatusLabel = row.statusLabel,
                    notes = notes
                )
            )
        }
    }

    private fun dateMillis(value: String): Long =
        LocalDate.parse(value)
            .atStartOfDay(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    private suspend fun seedAdminPaymentContacts(database: AppDatabase) {
        val dao = database.appSettingDao()
        if (dao.getByKey(Constants.ADMIN_PAYMENT_CONTACTS_KEY) == null) {
            dao.insert(
                AppSettingEntity(
                    key = Constants.ADMIN_PAYMENT_CONTACTS_KEY,
                    value = "Leo Mabuku|0770464736\nLeo Mabuku|0768849651"
                )
            )
        }
        if (dao.getByKey(Constants.SIGNED_IN_DISPLAY_NAME_KEY) == null) {
            dao.insert(AppSettingEntity(key = Constants.SIGNED_IN_DISPLAY_NAME_KEY, value = "Leo Mabuku"))
        }
    }

    private suspend fun repairHistoricalBillingIfNeeded(database: AppDatabase) {
        val settingsDao = database.appSettingDao()
        if (settingsDao.getByKey(Constants.HISTORICAL_BILLING_REPAIR_KEY)?.value == "done") return

        val corePlans = ensureCorePlans(database)

        val paymentDao = database.paymentDao()
        val existingPayments = paymentDao.getAll()
        database.subscriberDao().getAll().forEach { subscriber ->
            val rule = HistoricalBillingRepair.ruleFor(subscriber.fullName) ?: return@forEach
            val targetPlan = when {
                isFounderName(subscriber.fullName) -> corePlans.founders
                isHalfMonthName(subscriber.fullName) -> corePlans.halfMonth
                else -> corePlans.monthly
            }
            val start = subscriber.subscriptionStartDateMillis.takeIf { it > 0L }
                ?: subscriber.installDateMillis
                ?: subscriber.joinDateMillis
            val originalExpiry = DateUtils.addDays(start, rule.durationDays)
            val adjustedExpiry = DateUtils.addDays(
                start,
                rule.durationDays + subscriber.downtimeDaysApplied + subscriber.extraCreditDays
            )
            val now = System.currentTimeMillis()
            val repairedStatus = if (subscriber.fullName.trim().equals("joshua", ignoreCase = true) ||
                subscriber.fullName.trim().equals("lenard", ignoreCase = true)
            ) {
                SubscriberStatus.ACTIVE
            } else {
                subscriber.status
            }
            database.subscriberDao().update(
                subscriber.copy(
                    fullName = ValidationUtils.displayName(subscriber.fullName),
                    planId = targetPlan.id,
                    status = repairedStatus,
                    billingDurationDays = rule.durationDays,
                    originalExpiryDateMillis = originalExpiry,
                    nextDueDateMillis = adjustedExpiry,
                    notes = appendRepairNote(subscriber.notes, rule),
                    updatedAt = now
                )
            )
            val reference = "HISTORICAL_REPAIR_${subscriber.id}"
            val alreadyInserted = existingPayments.any { it.reference == reference } ||
                existingPayments.any { it.subscriberId == subscriber.id && it.notes.contains("Historical billing repair") }
            if (!alreadyInserted) {
                val periodEnd = DateUtils.addDays(start, rule.durationDays)
                paymentDao.insert(
                    PaymentEntity(
                        subscriberId = subscriber.id,
                        amount = rule.amountPaid,
                        expectedAmount = rule.expectedAmount,
                        grossExpectedAmount = rule.expectedAmount,
                        discountAmount = rule.discountAmount,
                        discountReason = rule.discountReason,
                        netExpectedAmount = (rule.expectedAmount - rule.discountAmount).coerceAtLeast(0.0),
                        periodStartMillis = start,
                        periodEndMillis = periodEnd,
                        cycleDays = rule.durationDays,
                        carriedBalanceBefore = 0.0,
                        balanceAfter = (rule.expectedAmount - rule.discountAmount - rule.amountPaid).coerceAtLeast(0.0),
                        method = PaymentMethod.MOBILE_MONEY,
                        reference = reference,
                        periodLabel = DateUtils.billingPeriodLabel(start, periodEnd),
                        paidAt = start,
                        paymentDateSpecified = true,
                        notes = "Historical billing repair. ${rule.discountReason}".trim(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        settingsDao.insert(AppSettingEntity(key = Constants.HISTORICAL_BILLING_REPAIR_KEY, value = "done"))
    }

    private suspend fun normalizePlansAndNamesIfNeeded(database: AppDatabase) {
        val settingsDao = database.appSettingDao()
        if (settingsDao.getByKey(Constants.PLAN_NORMALIZATION_REPAIR_KEY)?.value == "done") return

        val corePlans = ensureCorePlans(database)
        val subscriberDao = database.subscriberDao()
        val paymentDao = database.paymentDao()
        val payments = paymentDao.getAll()
        val now = System.currentTimeMillis()

        subscriberDao.getAll().forEach { subscriber ->
            val normalizedName = ValidationUtils.displayName(subscriber.fullName)
            val targetPlan = when {
                isFounderName(subscriber.fullName) -> corePlans.founders
                isHalfMonthName(subscriber.fullName) -> corePlans.halfMonth
                else -> corePlans.monthly
            }
            val historicalRule = HistoricalBillingRepair.ruleFor(subscriber.fullName)
            val targetDuration = when {
                isFounderName(subscriber.fullName) -> 60
                isHalfMonthName(subscriber.fullName) -> 15
                historicalRule != null -> historicalRule.durationDays
                else -> 30
            }
            val start = subscriber.subscriptionStartDateMillis.takeIf { it > 0L }
                ?: subscriber.installDateMillis
                ?: subscriber.joinDateMillis
            subscriberDao.update(
                subscriber.copy(
                    fullName = normalizedName,
                    planId = targetPlan.id,
                    billingDurationDays = targetDuration,
                    originalExpiryDateMillis = DateUtils.addDays(start, targetDuration),
                    nextDueDateMillis = DateUtils.addDays(
                        start,
                        targetDuration + subscriber.downtimeDaysApplied + subscriber.extraCreditDays
                    ),
                    updatedAt = now
                )
            )

            if (isFounderName(subscriber.fullName)) {
                payments
                    .filter { it.subscriberId == subscriber.id && (it.reference == "HISTORICAL_REPAIR_${subscriber.id}" || it.notes.contains("Historical billing repair", true)) }
                    .forEach { payment ->
                        val periodEnd = DateUtils.addDays(payment.periodStartMillis, 60)
                        paymentDao.insert(
                            payment.copy(
                                expectedAmount = 100.0,
                                grossExpectedAmount = 100.0,
                                discountAmount = 0.0,
                                discountReason = "Founders discounted 60-day plan",
                                netExpectedAmount = 100.0,
                                periodEndMillis = periodEnd,
                                cycleDays = 60,
                                balanceAfter = (100.0 - payment.amount).coerceAtLeast(0.0),
                                periodLabel = DateUtils.billingPeriodLabel(payment.periodStartMillis, periodEnd),
                                updatedAt = now
                            )
                        )
                    }
            }
        }

        settingsDao.insert(AppSettingEntity(key = Constants.PLAN_NORMALIZATION_REPAIR_KEY, value = "done"))
    }

    private suspend fun buildSubscriptionWindowsFromImportedDataIfNeeded(database: AppDatabase) {
        val settingsDao = database.appSettingDao()
        if (settingsDao.getByKey(Constants.SUBSCRIPTION_WINDOW_IMPORT_KEY)?.value == "done") return

        val windowDao = database.subscriptionWindowDao()
        val allocationDao = database.paymentAllocationDao()
        val subscriberDao = database.subscriberDao()
        val plans = database.planDao().getAll().associateBy { it.id }
        val paymentsBySubscriber = database.paymentDao().getAll().groupBy { it.subscriberId }
        val now = System.currentTimeMillis()

        subscriberDao.getAll().forEach { subscriber ->
            if (windowDao.countBySubscriber(subscriber.id) > 0) return@forEach
            val plan = subscriber.planId?.let(plans::get)
            val start = subscriber.subscriptionStartDateMillis.takeIf { it > 0L }
                ?: subscriber.installDateMillis
                ?: subscriber.joinDateMillis
            val duration = subscriber.billingDurationDays.coerceAtLeast(1)
            val end = SubscriptionLedger.inclusiveEndDate(start, duration)
            val subscriberPayments = paymentsBySubscriber[subscriber.id].orEmpty()
            val historicalRule = HistoricalBillingRepair.ruleFor(subscriber.fullName)
            val baseAmount = historicalRule?.expectedAmount
                ?: subscriberPayments.firstOrNull()?.grossExpectedAmount?.takeIf { it > 0.0 }
                ?: plan?.price
                ?: 100.0
            val paid = subscriberPayments.sumOf { it.amount }
            val discount = subscriberPayments.sumOf { it.discountAmount }
            val sourceNotes = buildString {
                append("Created from existing subscriber/payment records during ledger migration.")
                if (subscriber.downtimeDaysApplied > 0) {
                    append(" Imported downtime (${subscriber.downtimeDaysApplied} day(s)) is marked for review and is not auto-applied to this window.")
                }
                if (subscriber.importedStatusLabel.isNotBlank()) {
                    append(" Imported status: ${subscriber.importedStatusLabel}.")
                }
            }
            val window = SubscriptionLedger.withCalculatedStatuses(
                SubscriptionWindowEntity(
                    subscriberId = subscriber.id,
                    planId = plan?.id,
                    planName = plan?.name ?: "Monthly",
                    startDateMillis = start,
                    endDateMillis = end,
                    durationDays = duration,
                    baseAmount = baseAmount,
                    amountPaid = paid,
                    discountAmount = discount,
                    balance = (baseAmount - paid - discount).coerceAtLeast(0.0),
                    source = if (historicalRule != null) SubscriptionWindowSource.REPAIR else SubscriptionWindowSource.IMPORT,
                    sourceNotes = sourceNotes,
                    createdAt = now,
                    updatedAt = now
                ),
                nowMillis = now,
                suspended = subscriber.status == SubscriberStatus.SUSPENDED
            )
            val windowId = windowDao.insert(window)

            subscriberPayments.forEach { payment ->
                allocationDao.insert(
                    PaymentAllocationEntity(
                        subscriberId = subscriber.id,
                        paymentId = payment.id,
                        subscriptionWindowId = windowId,
                        allocationType = PaymentAllocationType.NEW_SUBSCRIPTION,
                        amount = payment.amount,
                        notes = "Imported payment allocated to initial subscription window.",
                        createdAt = payment.createdAt,
                        updatedAt = now
                    )
                )
            }

            if (subscriber.status != SubscriberStatus.SUSPENDED && subscriber.status != SubscriberStatus.DISCONNECTED) {
                val calculatedStatus = when (window.dateStatus) {
                    com.leo.subtrackbh.core.data.local.entity.WindowDateStatus.ACTIVE -> SubscriberStatus.ACTIVE
                    com.leo.subtrackbh.core.data.local.entity.WindowDateStatus.OVERDUE -> SubscriberStatus.OVERDUE
                    else -> subscriber.status
                }
                subscriberDao.update(
                    subscriber.copy(
                        nextDueDateMillis = end,
                        originalExpiryDateMillis = end,
                        status = calculatedStatus,
                        downtimeDaysApplied = 0,
                        notes = appendImportedDowntimeReviewNote(subscriber.notes, subscriber.downtimeDaysApplied),
                        updatedAt = now
                    )
                )
            }
        }

        settingsDao.insert(AppSettingEntity(key = Constants.SUBSCRIPTION_WINDOW_IMPORT_KEY, value = "done"))
    }

    private fun isFounderName(name: String): Boolean =
        name.trim().lowercase() in setOf("kuda", "mapalo", "mbalendo")

    private fun isHalfMonthName(name: String): Boolean =
        name.trim().lowercase() in setOf("joshua", "lenard")

    private fun appendRepairNote(existing: String, rule: HistoricalBillingRepairRule): String {
        if (existing.contains("Historical billing repair", ignoreCase = true)) return existing
        val line = "Historical billing repair: expected K${rule.expectedAmount.toInt()}, paid K${rule.amountPaid.toInt()}, discount K${rule.discountAmount.toInt()}."
        return listOf(existing.trim(), line).filter { it.isNotBlank() }.joinToString("\n")
    }

    private fun appendImportedDowntimeReviewNote(existing: String, downtimeDays: Int): String {
        if (downtimeDays <= 0 || existing.contains("Imported downtime is for review", true)) return existing
        val line = "Imported downtime is for review only and was not auto-applied to subscription windows."
        return listOf(existing.trim(), line).filter { it.isNotBlank() }.joinToString("\n")
    }
}
