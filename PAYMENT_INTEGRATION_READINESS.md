# Payment Integration Readiness

MTN MoMo and Airtel Money collection are implemented behind the server-side payment boundary. They are ready for credentialed sandbox/UAT testing. Live money remains deliberately locked until provider approval and deployment configuration are complete.

## Implemented

- Subscriber Pay Now flow for MTN MoMo and Airtel Money.
- Firebase ID-token authentication and subscriber ownership verification.
- Server-only provider secrets and OAuth.
- Idempotent collection requests.
- Callback notification endpoints plus authoritative provider status polling.
- Durable Firestore intent/event storage when `SUBTRACK_PAYMENT_STORE=firestore`.
- Atomic, idempotent creation of confirmed payments and receipts and invoice/window updates.
- Sandbox/live separation and a production kill switch.
- Reconciliation endpoint for pending and review-required intents.

## Still requires the account owner

- MTN approval and issued Zambia production credentials.
- Airtel developer signup, application registration, product approval, and issued credentials.
- A deployed public HTTPS backend and registered callback host.
- Backend secret-manager configuration and a Firebase service account.
- Sandbox/UAT, failure-path, and low-value production acceptance tests.

## Security boundary

Never store MTN or Airtel subscription keys, API users, API keys, client IDs, client secrets, access tokens, Firebase service-account credentials, or the backend admin token in either Android app. Only the public HTTPS backend URL belongs in `local.properties`/BuildConfig.

See [docs/MOBILE_MONEY_ONBOARDING.md](docs/MOBILE_MONEY_ONBOARDING.md) for the exact handoff checklist.
