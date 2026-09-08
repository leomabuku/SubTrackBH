# MTN MoMo and Airtel Money onboarding

Checked on 3 August 2026 for Zambia.

## Current MTN state — MADAPI Payments V1

The signed-in MTN developer account contains an application named **SUBTRACK BH** with a consumer key and consumer secret. Do not create a duplicate application and do not renew those credentials unless compromise is suspected.

Complete these items in the existing app:

1. Confirm the application country is Zambia and that **Payments V1** is listed under its approved production products.
2. The downloaded `payments-v1.yaml` specifies OAuth client credentials, `POST /payments`, and `GET /{correlatorId}/transactionStatus`; the Worker implements those operations.
3. Store the consumer key and consumer secret as `MTN_MADAPI_CONSUMER_KEY` and `MTN_MADAPI_CONSUMER_SECRET` Cloudflare secrets.
4. Ask MTN Zambia for the Payments V1 `merchantId` and confirmation of `partnerId`, `targetSystem`, `callingSystem`, and `channelId`. These values are partner-specific and are not contained in the OpenAPI file.
5. Register the HTTPS callback pattern `https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/mtn/{intentId}` if MTN's application setup exposes callback registration.
6. The supplied Payments V1 contract exposes `https://api.mtn.com/v1`, which is a production server. The backend therefore treats it as live and keeps all requests blocked while `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=false`.
7. Complete MTN Zambia commercial/certification onboarding and arrange a controlled low-value test before enabling production.

MTN documentation: [Payments V1](https://developers.mtn.com/products/payments-v1) and [OAuth 2.0](https://developers.mtn.com/getting-started/understanding-oauth-20).

## Airtel Zambia registration

The Zambia portal is [developers.airtel.co.zm](https://developers.airtel.co.zm/user/signup). Its public flow requires first name, last name, username, email, phone number, password, and a CAPTCHA. Account creation and CAPTCHA completion must be done by the account owner.

After signing in:

1. Register an application named **SUBTRACK BH**.
2. Select **Selling Goods & Services** (the collections product), not Remittance or Bulk Payments.
3. Request UAT access and copy the client ID and client secret into the backend secret manager as `AIRTEL_MONEY_CLIENT_ID` and `AIRTEL_MONEY_CLIENT_SECRET`.
4. Register `https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/airtel/INTENT_ID` if Airtel supports per-request callbacks for the approved product. If Airtel accepts only one static callback, register `https://subtrack-payments-staging.leokmabuku.workers.dev/v1/webhooks/airtel`; status polling remains authoritative.
5. Use country `ZM` and currency `ZMW` in UAT unless Airtel's application-specific documentation says otherwise.
6. Complete legal/commercial production onboarding, then replace the UAT base URL with the production URL Airtel supplies and run a low-value real-wallet test.

The Airtel portal describes the lifecycle as: choose a product and register an application, test for free, then complete legal compliance/onboarding for production.

## Secrets and deployment

- Never paste provider secrets into Kotlin, `local.properties`, Firebase Remote Config, Git, screenshots, or chat.
- Store secrets only in the backend host's encrypted secret manager.
- The Firebase service-account JSON is a backend-only deployment secret.
- Set `SUBTRACK_PAYMENT_BACKEND_URL` in `local.properties` to the deployed HTTPS backend, rebuild the subscriber app, and verify that the APK contains no provider keys.
- Keep `SUBTRACK_PAYMENT_PRODUCTION_ENABLED=false` until both providers approve production.

## Acceptance test

For each provider:

1. Sign into the subscriber app with the email linked to a subscriber.
2. Ensure the subscriber has a synced invoice and a valid Zambian wallet number.
3. Tap the provider, approve the handset prompt, and wait for `SUCCESSFUL`.
4. Confirm exactly one payment and one receipt appear, the invoice balance decreases once, and the subscription window is updated.
5. Repeat the status callback and verify no duplicate payment is created.
6. Test rejected, expired, wrong-number, lost-callback, and provider-timeout paths before enabling production.
