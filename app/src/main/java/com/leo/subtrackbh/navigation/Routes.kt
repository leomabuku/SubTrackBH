package com.leo.subtrackbh.navigation

object Routes {
    const val ROLE_GATE = "role_gate"
    const val LOCK_GATE = "lock_gate"
    const val SUBSCRIBER_LOGIN = "subscriber_login"
    const val SUBSCRIBER_PORTAL = "subscriber_portal/{subscriberId}"
    const val DASHBOARD = "dashboard"
    const val SUBSCRIBERS = "subscribers"
    const val SUBSCRIBER_FORM = "subscriber_form"
    const val SUBSCRIBER_FORM_WITH_ID = "subscriber_form/{subscriberId}"
    const val SUBSCRIBER_DETAIL = "subscriber_detail/{subscriberId}"
    const val ADD_SUBSCRIPTION = "add_subscription/{subscriberId}"

    const val PAYMENTS = "payments"
    const val RECORD_PAYMENT = "record_payment"
    const val RECORD_PAYMENT_WITH_ID = "record_payment/{subscriberId}"

    const val EXPENSES = "expenses"
    const val RECORD_EXPENSE = "record_expense"

    const val PLANS = "plans"
    const val PLAN_FORM = "plan_form"
    const val PLAN_FORM_WITH_ID = "plan_form/{planId}"

    const val REMINDERS = "reminders"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val MORE = "more"
    const val CLOUD_OPERATIONS = "cloud_operations"

    // Accounting & Business Control
    const val ACCOUNTING = "accounting"
    const val CHART_OF_ACCOUNTS = "chart_of_accounts"
    const val JOURNAL = "journal"
    const val INVOICES = "invoices"
    const val RECEIPTS = "receipts"
    const val CREDIT_NOTES = "credit_notes"
    const val RECONCILIATION = "reconciliation"
    const val DAILY_CLOSING = "daily_closing"
    const val MONTHLY_CLOSING = "monthly_closing"
    const val ASSETS = "assets"
    const val SUPPORT_TICKETS = "support_tickets"
    const val SUPPORT_TICKET_DETAIL = "support_ticket_detail/{ticketId}"

    fun subscriberDetail(subscriberId: Long): String = "subscriber_detail/$subscriberId"
    fun subscriberPortal(subscriberId: Long): String = "subscriber_portal/$subscriberId"
    fun subscriberForm(subscriberId: Long): String = "subscriber_form/$subscriberId"
    fun planForm(planId: Long): String = "plan_form/$planId"
    fun recordPayment(subscriberId: Long): String = "record_payment/$subscriberId"
    fun addSubscription(subscriberId: Long): String = "add_subscription/$subscriberId"
    fun supportTicketDetail(ticketId: Long): String = "support_ticket_detail/$ticketId"
}
