# Firebase Integration Guide

SubTrack BH uses Room as the reliable local source of truth and Firestore as a business-scoped cloud backup/sync layer. Firebase is not the authority for manual payment confirmation.

## Console setup

1. Create a Firebase project and register the admin Android application ID `com.leo.subtrackbh`.
2. Place the downloaded `google-services.json` in `app/` locally. Do not commit private service-account credentials.
3. Enable **Google Authentication**. The admin build accepts only `leokmabuku@gmail.com`; subscribers use the Google email linked to their subscriber profile.
4. Create Firestore in production mode and deploy the checked-in [`firestore.rules`](firestore.rules).
5. Keep Firebase Admin SDK credentials on a trusted backend only; never ship them in either APK.

## Firestore layout

The authenticated Firebase UID currently acts as `businessId`:

```text
businesses/{businessId}
  subscribers/{recordUuid}
  packages/{recordUuid}
  payments/{recordUuid}
  expenses/{recordUuid}
  rooms/{recordUuid}
  devices/{recordUuid}
  invoices/{recordUuid}
  receipts/{recordUuid}
  accountingTransactions/{recordUuid}
  outages/{recordUuid}
  auditLogs/{recordUuid}
  syncMeta/heartbeat
```

The production rules deny hard deletion, restrict administration to the approved Gmail account, and permit subscribers to read only records carrying their verified `subscriberEmail`. See [`CLOUD_SYNC_SETUP.md`](CLOUD_SYNC_SETUP.md).

## Sync behavior

- Room remains usable offline and is written first.
- Locally-created records receive stable UUID-based remote IDs.
- `updatedAt`, `deletedAt`, and `syncStatus` protect local changes and tombstones.
- Simple profile/package records use a newer-update-wins rule while preserving newer pending local edits.
- Payments, outages, and audit logs use stable document IDs so retries are idempotent. Financial conflicts are preserved instead of silently merged.
- WorkManager retries failed sync with exponential backoff; the dashboard shows last success, pending uploads, failures, and a manual **Sync now** action.

## Verification

1. Open **Settings > Cloud Sync** and select **Sign in with Google**.
2. Make a local subscriber edit and confirm the dashboard shows a pending change.
3. Tap **Sync now** and verify the matching document under `businesses/{uid}`.
4. Edit a non-financial record on a second test installation and verify the newest `updatedAt` wins.
5. Repeat a payment/outage upload and confirm only one cloud document exists for its stable remote ID.

Live payment providers and MikroTik/router calls are intentionally excluded from this Firebase setup.
