# Payment Integration Readiness

Real payment provider calls are not implemented in the Android apps. The project is prepared for future backend-backed payments without exposing provider secrets on devices.

## Android Tables

The admin database includes preparation entities for:

- `PaymentIntentEntity`
- `PaymentProviderTransactionEntity`
- `PaymentWebhookLogEntity`
- `SettlementEntity`

The subscriber app includes subscriber-safe local payment-intent placeholder records so the Pay Now UI can be shown without confirming real payments.

## Required Backend Responsibilities

The backend must own:

- Provider private keys and API secrets.
- Payment intent creation against provider APIs.
- Webhook signature verification.
- Provider transaction verification.
- Settlement reconciliation.
- Marking payments successful only after confirmed provider success.
- Receipt generation after confirmed payment.

## Placeholder Endpoints

The backend module should expose or document these future endpoints:

- `POST /payment-intents`
- `POST /webhooks/{provider}`
- `POST /provider-transactions/verify`
- `POST /payments/{paymentId}/mark-successful`
- `POST /receipts/generate`

## Subscriber Pay Now

The subscriber app includes a Pay Now placeholder. It can create a local/mock payment intent and tells the user that integration is coming soon. It does not call real providers and does not mark a real payment as successful.

## Security Rule

Never store MTN, Airtel, Zamtel, Flutterwave, DPO, Pesapal, bank, or aggregator private credentials in either Android app. Only publishable/client-safe configuration may be shipped to Android.
