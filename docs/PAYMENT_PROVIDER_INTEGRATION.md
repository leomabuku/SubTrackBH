# Real payment-provider integration

`PaymentGateway` is the single provider boundary. `MockPaymentGateway` implements every channel with production-shaped responses. `MobileMoneyGateway` contains MTN/Airtel adapters; Zamtel and bank-card channels remain `CONFIG_REQUIRED` until approved credentials and contracts exist.

Production enablement requires Worker secrets, provider base URLs/currencies, registered callback URLs, merchant identifiers, webhook verification material, settlement/reconciliation procedures and an explicit `PAYMENT_PROVIDER_MODE=REAL` plus `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=true`. Use `wrangler secret put`; never use `vars` for secrets.

Before enabling a channel, verify provider request signing, replay protection, idempotency, amount/currency, payer masking, callback authentication, timestamp tolerance, terminal-state monotonicity, refund behavior, daily provider reconciliation and operator alerts. Treat a client success screen as non-authoritative: only verified server status can post a payment and receipt.

Replacement is configuration driven: the UI and payment-intent model do not change when a mock adapter is replaced by an approved real adapter. Keep production fail-closed when any required capability is absent.
