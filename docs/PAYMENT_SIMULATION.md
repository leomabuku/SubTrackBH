# Payment simulation

Staging defaults to `SUBTRACK_ENVIRONMENT=SANDBOX` and `PAYMENT_PROVIDER_MODE=MOCK`. The same `/v1/payment-intents` request, idempotency rules, persisted intent, status polling and settlement boundary used by real providers are exercised. Supported neutral channels are MTN MoMo, Airtel Money, Zamtel Money and bank card.

Mock intents begin pending. OWNER/ADMIN can use the web Payments simulator or `POST /v2/admin/payment-simulator/{intentId}` with `status` set to `SUCCESS`, `FAILED`, `TIMED_OUT`, or `REVIEW_REQUIRED`. Simulation is rejected for production or real-provider intents.

Successful sandbox settlement writes only to `sandboxBusinesses/{businessId}`. It must not change production invoices, receipts, balances, reports, or service access. The UI always displays `SANDBOX`/`SIMULATED`; no result is described as real money movement.

Test duplicate idempotency keys, delayed outcomes, retries, timeout, review, cancellation, invalid amount/MSISDN, cross-account authorization and repeated success callbacks. A simulator is a developer/test control and must remain OWNER/ADMIN-only.
