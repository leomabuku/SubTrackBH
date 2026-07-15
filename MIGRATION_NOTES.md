# Migration Notes

## Room

The admin Room schema has been advanced to include professional accounting and business-control tables. Existing financial tables were extended with nullable/defaulted fields so current data can migrate safely.

Important additions:

- Accounts and immutable accounting transactions.
- Invoices, receipts, credit notes, document counters, audit logs.
- Daily/monthly closings and reconciliation sessions/lines.
- Assets, support tickets, payment intents, provider transactions, webhook logs, settlements.
- Payment void/reversal fields and invoice links.
- Expense numbering, vendor, payment method, recurring-expense, approval, status, and reversal fields.
- Plan/device billing fields.

## Firebase

Supabase has been removed from the architecture. Firestore collections and Firebase security rules should mirror the Room entities that need remote sync. Subscriber-facing rules must restrict reads and writes to the authenticated subscriber's owner/business scope and subscriber id.

## Backup And Sync

New entities are designed with sync metadata fields where appropriate. Backup/sync code should include these entities as the next hardening pass so accounting records, closings, support tickets, assets, and payment-readiness records can be exported and restored alongside existing subscription data.

## Financial Corrections

After migration, normal UI flows should void or reverse financial records instead of deleting them. Low-level delete methods should be reserved for development/import cleanup.

## Build Environment

The generated Gradle daemon JVM pin was removed because this workstation could not unpack the pinned JetBrains JBR 21 archive. Builds should be run with a full JDK 17+ that contains `jlink`; JDK 21 is recommended.
