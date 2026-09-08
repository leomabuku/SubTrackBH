# Operating periods

An operating period is a reporting boundary, not deletion. OWNER starts a period through the Worker with a name, reason and the ID of a `COMPLETE` schema-v2 backup under `businesses/{businessId}/backups`. The active period is closed in the same Firestore commit that creates the next period and updates the business pointer.

Carry options explicitly identify rooms, plans, templates, settings, subscribers and active subscriptions. Historical invoices, receipts, payments, journal entries, audit events and documents are never rewritten. Reactivation after termination never bills the gap automatically.

Android full backups contain every Room application table, a record/table manifest, database version and SHA-256 checksum. Restore accepts only the matching version/manifest and runs dependency-aware in one transaction. Restart the client after restore so all active flows reopen the restored snapshot.

Before rollover: reconcile cash/provider totals, resolve review-required payments, complete sync batches, create/upload/verify the backup, record the business reason, and review carry choices. After rollover: verify opening balances, current subscriber selection, active coverage, numbering and reports.
