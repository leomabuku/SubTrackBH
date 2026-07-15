# SubTrack BH Technical Review

Generated during the workspace review and upgrade pass.

## Current Workspace

SubTrack BH is now a multi-module Android workspace:

- `app/`: Admin/business/accounting application.
- `subscriber-app/`: Separate subscriber-facing Android application.
- `core/`: Shared Android library for cross-app safe code.
- `backend/`: Ktor backend preparation module.
- `firebase/`: Firestore model and Firebase security guidance.

## Admin App Functionality

The admin app is the operating system for the boarding-house internet business.

Implemented/retained capabilities:

- Subscriber records with status, contact details, room/plan relationships, payment summaries, and billing context.
- Rooms, plans, and subscription windows.
- Payments, payment allocation behavior, subscription ledger support, and receipt/PDF utilities.
- Expenses, reports, reminders, message templates, local backup/export/restore, Firebase sync support, and WorkManager background jobs.
- Admin PIN lock/session flow.
- Dashboard and admin navigation.

New accounting/control capabilities:

- Chart of accounts with default asset, income, expense, and adjustment accounts.
- Immutable accounting transaction journal.
- Invoice records and invoice status calculations.
- Receipt records linked to confirmed payments.
- Credit notes for downtime, discount, billing-correction, goodwill, and other credits.
- Document numbering counters stored in Room.
- Audit-log entity and repository support.
- Daily closing and monthly closing entities/calculators.
- Cashbook/reconciliation entities/calculators.
- Accounts receivable aging report calculator.
- Business health metrics calculator.
- Asset/inventory entity support.
- Support ticket entity support.
- Payment intent, provider transaction, webhook log, and settlement preparation entities.
- Payment/expense void and reversal fields.
- Plan/device billable device fields.

## Subscriber App Functionality

The subscriber app is a separate APK with no admin controls.

Implemented capabilities:

- Subscriber login by phone + PIN.
- Forced PIN change path.
- Account dashboard showing status, balance, plan, next due date, invoices, receipts, payment history, notifications, and support tickets.
- Payment instructions.
- Pay Now placeholder that creates only a local/mock intent and does not call real providers.
- Support ticket/request actions for payment proof, internet-down, reconnection, and device-change workflows.
- Subscriber-scoped DAO/repository access.

## Data Model Additions

New admin entities:

- `AccountEntity`
- `AccountingTransactionEntity`
- `InvoiceEntity`
- `ReceiptEntity`
- `CreditNoteEntity`
- `DocumentCounterEntity`
- `AuditLogEntity`
- `DailyClosingEntity`
- `MonthlyClosingEntity`
- `ReconciliationSessionEntity`
- `ReconciliationLineEntity`
- `AssetEntity`
- `SupportTicketEntity`
- `PaymentIntentEntity`
- `PaymentProviderTransactionEntity`
- `PaymentWebhookLogEntity`
- `SettlementEntity`

Extended entities:

- `PaymentEntity`: invoice/confirmation/void/reversal fields.
- `ExpenseEntity`: expense number, account mapping, vendor, payment method, recurring, approval, status, void/reversal fields.
- `PlanEntity`: allowed device and extra-device billing fields.
- `DeviceRecordEntity`: billable, fee, subscriber-requested, and approval fields.

New subscriber-app entities:

- `SubscriberAccountEntity`
- `SubscriberInvoiceEntity`
- `SubscriberReceiptEntity`
- `SubscriberPaymentEntity`
- `SubscriberNotificationEntity`
- `SubscriberSupportTicketEntity`
- `SubscriberPaymentIntentEntity`

## Repositories And Services

New domain/repository layer:

- `AccountingRules`
- `DocumentNumberFormatter`
- `InvoiceStatusCalculator`
- `PaymentIntentStateMachine`
- `ClosingCalculator`
- `MonthlyClosingCalculator`
- `ReconciliationCalculator`
- `AgingReportCalculator`
- `BusinessHealthCalculator`
- `DocumentNumberRepository`
- `AccountingRepository`
- Subscriber app repository/security helpers.

## Security Review

New PIN hashes are salted. Legacy verification remains for compatibility. Subscriber fallback PIN behavior is restricted to debug/dev builds. Admin and subscriber login flows include failed-attempt lockout state.

Remaining hardening:

- Persist login-attempt counters if lockout must survive process death.
- Complete audit logging for every existing legacy financial/settings action.
- Enforce closed-day/month edit blocking across every edit path.
- Ensure Firebase security rules are deployed and tested against real auth claims.

## Known Gaps After This Pass

The upgrade lays down the foundation and first UI entry points, but several production hardening items remain:

- Existing backup/restore and Firebase sync repositories still need full new-entity serialization/sync integration.
- Existing PDF generator should be further upgraded to render from `InvoiceEntity` and `ReceiptEntity` records everywhere.
- Existing legacy placeholder screens should be fully replaced with feature-rich screens in a later UI pass.
- Build verification is blocked on this workstation until a full JDK with `jlink` is available.
