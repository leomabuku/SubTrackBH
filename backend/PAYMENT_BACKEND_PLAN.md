# Payment Backend Plan

The backend module is the future home for payment provider integrations. Android apps must not store or call private provider credentials directly.

## Placeholder API Contract

```text
POST /payment-intents
  Creates a provider-backed payment intent for a subscriber/invoice.

POST /webhooks/{provider}
  Receives provider webhook events and verifies signatures server-side.

POST /provider-transactions/verify
  Verifies a provider transaction using provider server APIs.

POST /payments/{paymentId}/mark-successful
  Converts a confirmed provider transaction into a local payment/sync event.

POST /receipts/generate
  Generates a receipt after payment confirmation.
```

## Server-Only Responsibilities

- Store provider private keys.
- Verify webhook signatures.
- Confirm provider transaction state.
- Calculate provider fees and settlement records.
- Mark payment intents successful/failed/expired.
- Trigger receipt creation only after confirmed success.

## Android Boundary

The admin app may manage manual payments and review payment-readiness records. The subscriber app may create mock/draft payment intents and show a Pay Now placeholder. Neither Android app should mark provider payments successful without backend confirmation.
