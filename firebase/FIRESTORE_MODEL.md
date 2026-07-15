# Firebase Data Model

SubTrack BH is now Firebase-only for remote services. Room remains the local source of truth on Android, while Firebase provides authentication, remote sync, file storage, and future backend integration.

## Firebase Services

- Firebase Authentication: admin/subscriber identity and future custom claims.
- Cloud Firestore: remote sync store for business data.
- Firebase Storage: generated PDFs, receipt images, payment-proof uploads, and backup archives where needed.
- Cloud Functions or the `backend/` Ktor service: payment-provider secrets, webhooks, and trusted server actions.
- Firebase Cloud Messaging: future reminder/notification delivery.

## Suggested Firestore Collections

```text
owners/{ownerId}
owners/{ownerId}/subscribers/{subscriberId}
owners/{ownerId}/rooms/{roomId}
owners/{ownerId}/plans/{planId}
owners/{ownerId}/payments/{paymentId}
owners/{ownerId}/expenses/{expenseId}
owners/{ownerId}/subscriptionWindows/{windowId}
owners/{ownerId}/paymentAllocations/{allocationId}
owners/{ownerId}/accounts/{accountId}
owners/{ownerId}/accountingTransactions/{transactionId}
owners/{ownerId}/invoices/{invoiceId}
owners/{ownerId}/receipts/{receiptId}
owners/{ownerId}/creditNotes/{creditNoteId}
owners/{ownerId}/dailyClosings/{closingId}
owners/{ownerId}/monthlyClosings/{closingId}
owners/{ownerId}/reconciliations/{sessionId}
owners/{ownerId}/assets/{assetId}
owners/{ownerId}/supportTickets/{ticketId}
owners/{ownerId}/paymentIntents/{intentId}
owners/{ownerId}/providerTransactions/{transactionId}
owners/{ownerId}/settlements/{settlementId}
sync_heartbeats/{userId}
```

## Security Rules Direction

- Admin users can read/write documents for their assigned `ownerId`.
- Subscriber users can read only subscriber-safe documents for their own `subscriberId`.
- Subscriber users can create their own support tickets, payment-proof placeholders, reconnection requests, and device-change requests.
- Subscriber users cannot read accounting journals, reports, expenses, closings, reconciliations, settlements, webhook logs, or owner-wide dashboards.
- Provider webhooks and settlement updates must be written only by trusted backend service accounts.

## Android Boundary

Android apps should not store provider secrets. Admin and subscriber apps may use Firebase client SDKs for authenticated data access, but trusted payment confirmation and webhook handling must happen server-side.
