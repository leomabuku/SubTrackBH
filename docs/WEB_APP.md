# Web application

`web-app` is a Vite/React/TypeScript portal sharing Firebase identity and the Cloudflare Worker with Android. It includes responsive desktop/mobile navigation, dark mode, loading/error/empty states and role-aware destinations.

Subscriber destinations: Home, Billing, Messages, Receipts and Account/device sessions. Admin destinations: Dashboard, Subscribers, Payments/simulator, Support, Network/router simulator, Operating Periods and Settings/account-link approval.

Setup:

1. Copy `.env.example` to `.env.local`.
2. Provide only public Firebase web configuration, `VITE_SUBTRACK_API_URL`, and `VITE_SUBTRACK_BUSINESS_ID`.
3. Add the deployed origin to Firebase authorized domains and Worker `WEB_ALLOWED_ORIGINS`.
4. Run `npm install`, `npm test`, and `npm run build`.

Never place service-account credentials or provider secrets in a `VITE_` variable; Vite embeds them in browser JavaScript. Production CORS is empty/fail-closed until a real portal origin is supplied.
