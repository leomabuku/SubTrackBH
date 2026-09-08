# Cloudflare payment backend migration

## Current state

- Staging Worker: `https://subtrack-payments-staging.leokmabuku.workers.dev`
- Health endpoint: `GET /`
- Firebase project: `subtrackbh-b22f2`
- Firebase service-account email and private key: installed as encrypted staging secrets
- Android local build: points to the staging Worker
- MTN mode: `MADAPI_PAYMENTS_V1` (Payments V1 `/payments` route)
- MTN and Airtel credentials: not installed yet
- Production collection: disabled

The Ktor service remains in `backend/` only as a rollback option. Do not deploy both backends against live provider callbacks at the same time.

## Callback URLs

### MTN Payments V1 callback

Register this callback URL if MTN enables callbacks for the Payments V1 application:

```text
https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/mtn/{intentId}
```

The Worker sends the concrete per-payment URL in the `callbackURL` request field. Status polling remains authoritative even if no callback arrives.

The active MTN contract is the MADAPI `Payments v1` OpenAPI document supplied from `developers.mtn.com`. The old MoMo Open API adapter remains in the source as a fallback but is not selected by `wrangler.jsonc`.

### MTN OAuth

The Worker exchanges the app consumer key and consumer secret at:

```text
POST https://api.mtn.com/v1/oauth/access_token?grant_type=client_credentials
```

### Airtel staging

Use this as the static callback URL when the Airtel portal asks for one:

```text
https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/airtel
```

If Airtel enables per-payment callbacks for your product, the Worker also accepts:

```text
https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/airtel/{intentId}
```

## Your actions — MTN (step by step)

1. In `developers.mtn.com`, confirm **Payments V1** appears under the `SUBTRACK BH` application's approved production products.
2. Do not use the Withdrawals V1 product for invoice collection.
3. Keep the consumer key and consumer secret private. Do not paste them into Android Studio, source files, chat, screenshots, or Git.
4. Ask MTN Zambia onboarding/support to confirm the Payments V1 values for `merchantId`, `partnerId`, `targetSystem`, `callingSystem`, and `channelId`. The downloaded OpenAPI document defines these fields but does not supply partner-specific values.
5. From `cloudflare-worker/`, enter the required secret values interactively:

   ```powershell
   .\node_modules\.bin\wrangler.cmd secret put MTN_MADAPI_CONSUMER_KEY -e staging
   .\node_modules\.bin\wrangler.cmd secret put MTN_MADAPI_CONSUMER_SECRET -e staging
   .\node_modules\.bin\wrangler.cmd secret put MTN_MADAPI_MERCHANT_ID -e staging
   ```

6. If MTN supplies partner and target-system identifiers, also store them interactively:

   ```powershell
   .\node_modules\.bin\wrangler.cmd secret put MTN_MADAPI_PARTNER_ID -e staging
   .\node_modules\.bin\wrangler.cmd secret put MTN_MADAPI_TARGET_SYSTEM -e staging
   ```

7. Replace `MTN_MADAPI_CALLING_SYSTEM` and `MTN_MADAPI_CHANNEL_ID` in `wrangler.jsonc` with the exact MTN-issued values before any live call.
8. Redeploy with `npm.cmd run deploy:staging`, then confirm the health response reports `mtnMode: "MADAPI_PAYMENTS_V1"` and `mtnConfigured: true`.
9. Payments V1 exposes only the production `api.mtn.com` server in the supplied contract. The Worker therefore treats every MADAPI call as live and refuses it while `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=false`.
10. Arrange a controlled, low-value certification transaction with MTN. Only after MTN confirms all identifiers and the request payload should the production switch be enabled.
11. Test success, rejection, wrong number, timeout, duplicate request, repeated callback, status mismatch, and reconciliation before wider rollout.

## Your actions — Airtel (step by step)

1. In Airtel Africa Developer Portal, create/select the application and add the **Collection API** product for Zambia.
2. Add the staging static callback URL shown above.
3. Keep the application in UAT until Airtel approves the production product and callback.
4. Copy the client ID and client secret. Do not put them in either Android app or Git.
5. From `cloudflare-worker/`, enter each value interactively:

   ```powershell
   .\node_modules\.bin\wrangler.cmd secret put AIRTEL_MONEY_CLIENT_ID -e staging
   .\node_modules\.bin\wrangler.cmd secret put AIRTEL_MONEY_CLIENT_SECRET -e staging
   ```

6. Redeploy with `npm.cmd run deploy:staging`.
7. Open the health URL and confirm `airtelConfigured` is `true`.
8. Run a UAT payment and verify status polling. A callback alone never marks a payment successful; the Worker re-queries Airtel first.
9. Repeat the callback and confirm that only one payment/receipt exists.
10. When Airtel approves production, install the live client ID/secret under `-e production` and confirm the production callback separately.

## Admin token

Generate a unique random token and enter it interactively in each environment. This token is only for `/v1/admin/reconciliation`; Android does not need it.

```powershell
.\node_modules\.bin\wrangler.cmd secret put SUBTRACK_BACKEND_API_TOKEN -e staging
.\node_modules\.bin\wrangler.cmd secret put SUBTRACK_BACKEND_API_TOKEN -e production
```

Store the token in a password manager. Never commit it.

## Production cutover

1. Prefer a Cloudflare Custom Domain such as `payments.yourdomain.com` for production. A domain is not required for staging, but Cloudflare recommends a custom domain for a business-critical Worker.
2. Register the final custom-domain callbacks with MTN and Airtel before switching Android.
3. Install Firebase, admin, MTN MADAPI production, and Airtel production secrets using `-e production`.
4. Run low-value provider tests and check Firestore collections `paymentIntents`, `paymentIdempotency`, `paymentWebhookEvents`, and `businesses/{businessId}/payments`.
5. Change only the production environment value `SUBTRACK_PAYMENT_PRODUCTION_ENABLED` to `true` in `wrangler.jsonc`.
6. Run `npm.cmd run check`, then `npm.cmd run deploy:production`.
7. Change `SUBTRACK_PAYMENT_BACKEND_URL` in the release build environment to the production custom domain and rebuild the subscriber app.
8. Monitor Workers Logs and reconciliation during the initial rollout. Keep the Ktor backend inactive but available for rollback until live verification is complete.
