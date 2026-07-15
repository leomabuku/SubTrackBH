# Subscriber App Split

The original single-app role gate has been removed from admin navigation. The existing `app/` module now opens as the admin app and starts at the admin lock/dashboard flow.

## Admin App

Module: `app`

Display name: `SubTrack BH Admin`

Responsibilities:

- Admin lock/session.
- Business dashboard.
- Subscriber, room, plan, device, payment, expense, reminder, report, backup, PDF, sync, and settings workflows.
- Accounting: chart of accounts, journal, invoices, receipts, credit notes, reconciliation, daily closing, monthly closing, assets, support tickets, and payment readiness.

The admin app keeps the stable application id unless a later migration explicitly changes deployment strategy.

## Subscriber App

Module: `subscriber-app`

Application id: `com.leo.subtrackbh.subscriber`

Display name: `SubTrack BH`

Allowed capabilities:

- Phone + PIN login.
- Forced PIN change.
- Account status, plan, balance, invoices, receipts, payment history, statement-style view, downtime credits, reminders/notifications.
- Support ticket creation/history.
- Payment-proof placeholder.
- Reconnection request.
- Device-change request.
- Payment instructions.
- Pay Now placeholder.

Blocked capabilities:

- Admin dashboard.
- Admin PIN.
- Expense management.
- Accounting admin screens.
- Reports.
- Backup/restore.
- Room/plan/payment editing.
- Admin settings.

## Data Separation

Subscriber app repositories must load data only for the logged-in subscriber. Firebase Authentication plus Firestore security rules should enforce the same boundary remotely: subscribers can read only their own allowed records and create only their own tickets/payment-proof/payment-intent placeholder records.
