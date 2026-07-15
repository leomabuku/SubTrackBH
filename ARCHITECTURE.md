 # Architecture

## Workspace Layout

```text
root/
  app/              Admin Android app
  subscriber-app/   Subscriber Android app
  core/             Shared Android library
  backend/          Ktor payment/backend preparation module
  firebase/         Firestore model and Firebase security guidance
```

## Admin App

The admin app owns all financial write operations. It uses Compose for UI, Room as the local source of truth, WorkManager for background reminders/sync, Firebase for remote services, and existing PDF/backup utilities for operational exports.

Key responsibilities:

- Subscriber, room, plan, device, payment, expense, subscription-window, payment-allocation, reminder, report, backup, and sync management.
- Invoice, receipt, credit-note, journal, account, asset, closing, reconciliation, and support-ticket administration.
- Admin PIN lock/session control.
- Local-first operation with sync metadata on synced entities.

## Subscriber App

The subscriber app is a separate Android application module. It contains subscriber-safe local data models and read-oriented screens. It does not include admin navigation, admin settings, accounting reports, backup/restore, expense management, or payment editing.

Key responsibilities:

- Phone + PIN authentication.
- Forced subscriber PIN changes.
- Account status, invoices, receipts, payment history, statement-style summary, notifications, support tickets, device requests, payment instructions, and Pay Now placeholder.
- Subscriber-scoped data access only.

## Core Module

The `core/` module is the shared-code boundary for common utilities and contracts. Shared code belongs there when it is safe for both apps and does not expose admin-only business operations. Financial write logic stays in the admin app.

Good core candidates:

- DTOs and sync contracts.
- Money/date/phone utilities.
- Common enums and validation helpers.
- Read-only billing summary models.

## Backend Module

The `backend/` module prepares for future provider integrations. It should own provider private keys, webhook signature verification, transaction verification, and server-side receipt finalization. Android apps must never contain payment provider secret keys.

## Data Flow

Admin app:

1. Room stores business state locally.
2. Repositories/domain services apply subscription, billing, accounting, closing, and audit rules.
3. Sync pushes/pulls allowed data through Firebase.
4. PDF/backup utilities export local state.

Subscriber app:

1. Login resolves a subscriber-scoped account.
2. Screens observe only the logged-in subscriber's account, invoices, receipts, payments, notifications, tickets, and payment-intent placeholders.
3. Subscriber write operations are limited to tickets, payment-proof placeholders, PIN changes, and device/reconnection requests.

## Editing Financial Records

Financial records should be reversed or voided, not deleted. Existing low-level delete helpers are retained only for import/development cleanup and are not normal UI actions.
