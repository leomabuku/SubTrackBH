# SubTrack BH payment backend

> Legacy rollback implementation: the active payment backend is now `cloudflare-worker/`. See `docs/CLOUDFLARE_PAYMENT_BACKEND.md`.

This Ktor service owns all MTN MoMo and Airtel Money private credentials. The Android apps never receive provider secrets.

## What is implemented

- Firebase ID-token authentication plus Firestore verification that the signed-in email owns the requested subscriber record.
- MTN MoMo Collection OAuth, `requesttopay`, callback handling, and provider status verification.
- Airtel Money OAuth, collection request, and provider status verification.
- Idempotent payment creation and optional durable Firestore payment-intent storage.
- Provider callbacks are treated as notifications only. Success is accepted only after a server-to-server status check.
- Atomic Firestore settlement that creates the confirmed payment and receipt and updates the invoice and subscription window.
- Production kill switch and refusal to run production collections with the in-memory store.

## Run locally

Copy the variables from `../.env.example` into your shell or deployment secret manager. For sandbox testing, leave `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=false`.

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS='C:\secure\firebase-service-account.json'
$env:SUBTRACK_PAYMENT_STORE='firestore'
$env:SUBTRACK_PUBLIC_BASE_URL='https://your-public-payment-host.example'
$env:MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY='...'
$env:MTN_MOMO_API_USER='...'
$env:MTN_MOMO_API_KEY='...'
./gradlew.bat :backend:run
```

For MTN sandbox, the target environment is `sandbox` and test currency is `EUR`. For Zambia production, use the production values supplied by MTN, normally target environment `mtnzambia` and currency `ZMW`. Do not guess production base URLs or credentials; copy them from the approved application.

Set this in the Android project's ignored `local.properties` after the backend is deployed behind HTTPS:

```properties
SUBTRACK_PAYMENT_BACKEND_URL=https://your-public-payment-host.example
```

## Cloud Run hosting

The backend includes a production container definition at `backend/Dockerfile` and a Cloud Build definition at `backend/cloudbuild.yaml`. Follow `docs/CLOUD_RUN_PAYMENT_BACKEND.md` for the project-specific deployment and callback values.

## Public API

- `GET /` — configuration-safe health response.
- `POST /v1/payment-intents` — creates a provider collection request. Requires a Firebase ID token.
- `GET /v1/payment-intents/{id}` — refreshes status directly from the provider. Requires a Firebase ID token.
- `POST /v1/payment-intents/{id}/verify` — explicit provider verification. Requires a Firebase ID token.
- `POST /v1/webhooks/mtn/{intentId}` and `/v1/webhooks/airtel/{intentId}` — provider notification targets; both re-query the provider before settlement.
- `GET /v1/admin/reconciliation` — requires the server-only admin token.

## Go-live safety gates

Production requests are rejected unless all of these are true:

1. Provider configuration points to production.
2. `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=true`.
3. `SUBTRACK_PAYMENT_STORE=firestore`.
4. Application Default Credentials can access the SubTrack BH Firebase project.
5. `SUBTRACK_PUBLIC_BASE_URL` is a public HTTPS host matching the callback host registered with the providers.
