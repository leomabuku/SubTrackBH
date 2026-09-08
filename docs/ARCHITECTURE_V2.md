# SubTrack BH 2.0 architecture

SubTrack BH 2.0 uses a cloud-authoritative command boundary with offline Room caches. The Android admin app, Android subscriber app, and responsive React portal authenticate with Firebase and call the Cloudflare Worker for privileged cloud operations. Clients may cache synchronized records, but they do not independently decide whether a payment settled, an account link was approved, a service command succeeded, or an operating period rolled over.

## Components

- `core`: Room v14 schema, reconciliation services, account state, access-policy engine, shared Material 3 tokens.
- `app`: admin operations, audited accounting commands, lossless backup/restore and cloud sync.
- `subscriber-app`: verified account sign-in, subscriber records, payments, receipts and support.
- `web-app`: responsive role-based admin/subscriber portal using the same Worker API.
- `cloudflare-worker`: authenticated command API, payment gateway boundary, conversations, device sessions, periods, router simulation and platform audit events.

The four account dimensions are lifecycle, billing, payment, and service access. Lifecycle and access are stored; billing/payment presentation is derived from non-voided persisted documents and coverage windows. `AccessPolicyEngine` applies the seven-day grace rule without creating billing records when a screen opens.

All real financial corrections remain immutable: the original is voided, reversal records are posted, allocations are replayed FIFO, and the audit batch identifies every dependent change. Sandbox financial settlement is written below `sandboxBusinesses`, never production business collections.

Room schema 14 adds identity, device, messaging, operating-period and router cache tables. Migration 13→14 is additive and preserves accounting history. `DatabaseSnapshotManager` produces a complete manifest/checksum backup and restores it transactionally only into the matching database version.
