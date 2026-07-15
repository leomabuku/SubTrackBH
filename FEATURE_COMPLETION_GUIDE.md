# Feature Completion Guide

This guide provides a roadmap for implementing the missing features identified in the `INCOMPLETE_FEATURES.md` audit.

---

## 1. Accounting UI Modules

Most accounting features have their Data layer (DAOs, Entities, Repositories) ready but lack the UI layer.

### A. Monthly Closing
*   **Goal**: Allow admins to finalize a month's financials and generate a profit/loss summary.
*   **Missing**: `MonthlyClosingScreen.kt`, `MonthlyClosingViewModel.kt`.
*   **Steps**:
    1.  Create `MonthlyClosingViewModel` using `ClosingRepository`.
    2.  Implement logic to calculate `totalBilled`, `totalCollected`, and `totalExpenses` for the selected month using `ReportsRepository`.
    3.  Create `MonthlyClosingScreen` with a list of historical closings and a "Close Current Month" dialog.
    4.  Update `SubTrackNavHost` to include `Routes.MONTHLY_CLOSING`.

### B. Reconciliation
*   **Goal**: Compare physical cash/mobile money balances with system records.
*   **Missing**: `ReconcileScreen.kt`, `ReconcileViewModel.kt`.
*   **Steps**:
    1.  Use `ReconciliationRepository` to fetch "Expected" balances.
    2.  In the UI, provide inputs for "Actual" balances for each `PaymentMethod`.
    3.  Calculate the difference and require a note if they don't match.
    4.  Save the session using `reconciliationRepository.insertSession`.

### C. Asset Tracking & Credit Notes
*   **Goal**: Manage physical equipment and issue refunds/adjustments.
*   **Steps**:
    1.  Create simple CRUD screens for `Assets` (similar to the Plans screen).
    2.  Create a "Issue Credit Note" dialog in the `SubscriberDetailScreen` or `AccountingScreen`.
    3.  When a Credit Note is issued, ensure it calls `accountingRepository.recordTransaction` with `AC_DOWNTIME_CREDITS` or `AC_DISCOUNTS_ALLOWED`.

---

## 2. Real Payment Integration

Currently, the system uses mock intents. To go live, follow this secure bridge strategy.

### A. Backend Implementation (`:backend`)
1.  **Provider Integration**: Implement real API calls in `Routing.kt` (or a service layer) to MTN MoMo / Airtel Money.
2.  **Environment Secrets**: Use a `.env` file or system environment variables to store `API_KEY` and `PARTNER_ID`. **Do not commit these to Git.**
3.  **Webhooks**: Implement `POST /api/payments/webhook/{provider}`. It must:
    *   Verify the HMAC signature.
    *   Update the `PaymentIntent` status in the database (Supabase).
    *   Trigger a push notification to the Admin app via Firebase.

### B. Mobile Integration
1.  **Replace Mock**: In `PaymentRepository.kt`, replace the mock intent logic with a call to your Ktor backend.
2.  **Handle Redirects**: If the provider requires a web checkout, use a `CustomTabs` or `WebView` to open the `providerUrl` returned by the backend.

---

## 3. Subscriber App Enhancements

### A. Transaction History
*   **Goal**: Allow subscribers to see what they owe and what they've paid.
*   **Steps**:
    1.  Update `SubscriberDashboardViewModel` to observe `InvoiceRepository.getInvoicesBySubscriber` and `PaymentRepository.observePaymentsBySubscriber`.
    2.  In `SubscriberDashboardScreen`, replace the TODOs with `LazyRow` or `Column` lists for Invoices and Payments.

### B. Support Tickets
*   **Steps**:
    1.  Implement a simple "Create Ticket" screen in the `:subscriber-app`.
    2.  Use `SupportTicketRepository` to save the ticket.
    3.  Ensure the ticket is synced to Supabase so the Admin can see it in the `:app` module.

---

## 4. Technical Debt & Robustness

### A. Localization (Strings)
*   **Task**: Move all hardcoded strings in `@Composable` functions to `res/values/strings.xml`.
*   **Reason**: Critical for maintainability and professional UI.

### B. Offline-First Verification
*   **Task**: Test the `SyncWorker` by performing edits while in Airplane mode, then reconnecting.
*   **Focus**: Ensure `PaymentAllocation` records are preserved and that the `lastSyncTimestamp` logic in `SyncRepository` prevents data loss.

### C. PDF Generation
*   **Task**: Implement a service (likely in the `:backend`) that takes a `ReceiptEntity` and returns a PDF byte stream using a library like `OpenPDF` or `iText`.
