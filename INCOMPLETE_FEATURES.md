# Audit of Incomplete Features and Potential Errors

This document identifies areas in the SubTrackBH project that are currently incomplete, use mock data, or lack necessary backend/security implementations.

## 1. Accounting & Financials
The `AccountingViewModel.kt` and `AccountingScreen.kt` reference several sub-features that are missing UI implementations or full business logic:

- **Monthly Closing**: 
  - *Status*: Backend repository logic exists, but no `MonthlyClosingScreen` or `MonthlyClosingViewModel` found in the UI layer.
  - *Impact*: Users cannot finalize monthly reports from the app.
- **Reconciliation**:
  - *Status*: `ReconciliationRepository` and `ReconciliationDao` are present, but no UI feature folder (`feature/accounting/reconcile` or similar) exists.
  - *Impact*: No way to reconcile physical cash vs. recorded payments in the UI.
- **Asset Tracking**:
  - *Status*: `AssetRepository` and `AssetDao` exist, but no dedicated UI for managing equipment (Starlink dishes, routers).
  - *Impact*: Assets are currently only visible as a read-only list in the Accounting Dashboard.
- **Credit Notes**:
  - *Status*: Dao/Repository exists, but no UI for issuing or managing credit notes.
- **Support Tickets**:
  - *Status*: Repository exists, but no admin UI to view or respond to tickets.

## 2. Payment Integration
- **Real Transactions**: 
  - *Status*: Not implemented. The project uses mock payment intents.
  - *Risk*: `PAYMENT_INTEGRATION_READINESS.md` correctly notes that secrets must not be stored on-device, but currently, no production-ready bridge exists.
- **Backend Bridge**:
  - *Status*: The `:backend` module is a Ktor skeleton with mock responses in `Routing.kt`.
  - *Impact*: `POST /api/payments/intent` and `GET /api/payments/verify` return hardcoded "SUCCESSFUL" or "PENDING" states.

## 3. Subscriber Application
- **Dashboard Details**: 
  - *Status*: `SubscriberDashboardScreen.kt` contains TODOs for listing invoices and payments.
  - *Impact*: Subscribers can see their profile but cannot view their transaction history.
- **Support Ticket Creation**:
  - *Status*: Button has a TODO; no ticket submission flow implemented.

## 4. Potential Error Sources & Technical Debt
- **Type Inference**: Recently fixed in `AccountingViewModel.kt`, but other large `combine` blocks (e.g., in `ReportsViewModel.kt`) might trigger similar issues if more flows are added.
- **Mock Seed Data**: `SeedData.kt` populates the database with hardcoded historical data. This is useful for development but should be guarded or removed for production releases.
- **Sync Logic**: `SyncWorker.kt` and `SupabaseRestClient.kt` exist, but the robustness of the "Offline-First" reconciliation (handling conflicts between local and remote changes) is not fully verified.
- **Hardcoded Strings**: Several screens still use hardcoded UI strings instead of `strings.xml` resources, which will hinder future localization.
- **Navigation Routes**: `AccountingScreen` attempts to navigate to routes (like `Routes.DAILY_CLOSING`) that were previously missing or inconsistent in `SubTrackNavHost`.

## 5. Missing Endpoints (Backend)
The following are documented as needed but only exist as mock logic in Ktor:
- Webhook signature verification for MTN/Airtel.
- Real Receipt PDF generation.
- Real settlement reconciliation logic.
