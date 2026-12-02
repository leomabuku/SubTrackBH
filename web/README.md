# SubTrack BH — Web Platform

The web companion to the SubTrack BH Android apps: a responsive, installable (PWA)
platform that works on desktop **and** phone browsers, with a built-in payment
gateway layer supporting **MTN Mobile Money, Airtel Money, Zamtel Kwacha and
cards** via **DPO Pay by Network** (or the built-in simulator for demos).

```text
/            Landing page (Admin / Subscriber portal entry points)
/admin/*     Business dashboard — subscribers, rooms, plans, invoices, payments,
             expenses, reports, gateway console, support tickets
/portal/*    Subscriber portal — phone+PIN login, balance, invoices, Pay Now,
             payment history & receipts, support tickets, PIN settings
/checkout/sim  Simulated gateway checkout (demo mode)
/api/*       REST API: auth, admin mutations, payment intents, DPO webhook
```

## Quick start (local)

```bash
cd web
npm install
cp .env.example .env        # defaults work out of the box
npm run dev                 # http://localhost:3000
```

On first run an embedded WASM Postgres database ([pglite](https://pglite.dev)) is
created under `web/.pglite/` and seeded with demo data:

| Role | Login |
|---|---|
| Admin dashboard (`/admin`) | `admin@subtrack.test` / `admin12345` |
| Subscriber portal (`/portal`) | phone `0977 100 001`…`0977 100 008` / PIN `1234` |
| Cross-app PIN demo (`/portal`) | phone `0999 000 111` / PIN `5678` — hash stored in the Android format |

Demo data is fictional. Subscriber `Peter Mwape` (260977100008) has a forced PIN
change to demo that flow.

Useful scripts:

```bash
npm run typecheck           # TypeScript check
npm run db:migrate          # apply schema explicitly (idempotent)
npm run db:seed             # seed demo data if empty
npm run db:seed:sql         # (see scripts/export-seed-sql.ts) print seed as SQL
```

## Architecture

- **Next.js 15 (App Router) + TypeScript + Tailwind CSS.** Server components read
  the database directly; client components call the `/api` routes.
- **Database**: one portable SQL schema (`src/lib/db/schema.ts`) that runs on
  - **pglite** (embedded WASM Postgres) for local development, and
  - **Supabase Postgres** in production (set `SUPABASE_DB_URL`).
  Money is stored in minor units (ZMW ngwee, INTEGER); ids are app-generated
  TEXT UUIDs; timestamps are ISO-8601 UTC TEXT. No extensions or triggers, so
  the same DDL works on both engines.
- **Auth**: admin email+password (bcrypt) and subscriber phone+PIN
  (PBKDF2-SHA256). Sessions are HS256 JWTs in httpOnly cookies (`jose`).
  Subscriber logins get a 5-attempt / 15-minute lockout, like the Android apps.
  **Cross-app PIN compatibility**: the web verifier also accepts the PIN hashes
  written by the Android apps (`core` `PinHasher`: `<salt-b64>:<hash-b64>` with
  1000× SHA-256, and the legacy unsalted hex digest), and transparently upgrades
  them to PBKDF2 on successful login — so one subscriber credential works in
  the mobile apps and the web portal alike.
- **Payments**: provider-abstracted (`src/lib/gateway/`):
  - `SimulatedGateway` (default) — full checkout experience inside the app for
    demos and development; settles through the same confirmation pipeline.
  - `DpoGateway` — real **DPO Pay by Network v6** XML integration
    (`createToken` → hosted checkout → `verifyToken`).

### Google sign-in (subscriber portal)

Subscribers can sign in with their Google account instead of (or in addition
to) phone+PIN. Existing records were created by the office, so a Google
identity is attached to a record only when:

1. the record already carries that Google account (`sub` claim) — returning
   user, straight in;
2. `GOOGLE_LINK_MODE=auto` (default) and the **Google-verified email** matches
   an unlinked record's email; or
3. the user confirms **once** with the record's phone + PIN on `/portal/link`.

There is no self-registration: billing records belong to the provider's
office, so unmatched Google accounts are told to contact it. Phone+PIN keeps
working as a fallback at all times, and a subscriber can unlink Google from
Settings.

**Setup** (one-time, ~5 minutes):

1. [Google Cloud Console](https://console.cloud.google.com/apis/credentials) →
   create an **OAuth client ID** → *Web application*.
2. Authorized redirect URIs:
   - `https://<your-domain>/api/auth/google/callback`
   - `http://localhost:3000/api/auth/google/callback` (development)
3. Set `GOOGLE_CLIENT_ID` and `GOOGLE_CLIENT_SECRET` in the environment
   (Vercel → Project → Settings → Environment Variables, or `web/.env`).
   The button appears automatically once both are set.
4. Optionally set `GOOGLE_LINK_MODE=pin` to force the one-time phone+PIN
   confirmation even when emails match.

Captured profile data: Google `sub` (stable id, stored in
`subscribers.google_sub`), name, email, avatar (`subscribers.avatar_url`).
Nothing else is requested (scopes: `openid email profile`).

## Payment confirmation rules (security)

Per `PAYMENT_INTEGRATION_READINESS.md` in the repo root:

1. Provider **secrets never ship to clients** — all DPO calls happen in API
   routes on the server.
2. DPO callbacks (browser `RedirectURL` and server-to-server `pushPayments`)
   are **not cryptographically signed**, so they are treated only as *triggers*.
   Every event is logged (`webhook_logs`) and the transaction is confirmed
   server-side with `verifyToken` **before** a payment, receipt, or invoice
   update is written.
3. The settlement pipeline (`src/lib/services/payments.ts`) is idempotent:
   terminal intents are never double-settled; amount/currency mismatches go to
   `REVIEW_REQUIRED` instead of auto-confirming.
4. Confirmed payments create a receipt and a subscriber notification, and
   refresh the invoice (`UNPAID → PARTIALLY_PAID → PAID`), matching the
   Android accounting model (payments are confirmed, reversed or voided — never
   silently deleted).

### DPO Pay by Network integration

Official docs: <https://docs.dpopay.com/dpo-pay-by-network> (llms.txt index).

| Item | Value |
|---|---|
| API endpoint (v6, XML) | `https://secure.3gdirectpay.com/API/v6/` |
| Hosted checkout | `https://secure.3gdirectpay.com/payv3.php?ID={TransToken}` |
| Sandbox test CompanyToken | `7A9BC2CD-DE9F-4ABA-91F4-B22BC932C417` (public, per docs) |
| Sandbox service type id | `54841` (product) / `85325` (service) |
| Sandbox test cards | `5436 8862 6984 8367` (Visa), `4012 8888 8888 1881` (MC), `3456 7890 1234 564` (Amex) — any future expiry, CVV `123` |
| Result codes | `000` paid/created · `001` authorized · `002` over/underpaid → review · `900` unpaid · `901` declined · `903` time limit · `904` cancelled |

Channel mapping in `createToken`: `DefaultPayment=MO` + `DefaultPaymentCountry`
+ `DefaultPaymentMNO` (MTN / Airtel / Zamtel) for mobile money,
`DefaultPayment=CC` for cards. Zambia mobile-money availability through DPO
depends on the merchant account; confirm with your DPO account manager
(Zamtel Kwacha support in particular).

**Going live with DPO:**

1. Apply for a merchant account: <https://dpogroup.com/get-started-2/>
   (BoZ-licensed PSP operating in Zambia; cards + MTN + Airtel, Zamtel per
   account configuration).
2. Set in your hosting environment (never commit):
   - `PAYMENT_MODE=dpo`
   - `DPO_COMPANY_TOKEN=<your issued token>`
   - `DPO_SERVICE_TYPE_ID=<your service id>`
   - `APP_URL=https://your-domain` (RedirectURL/BackURL base)
3. Register the webhook/notification URL for your merchant account:
   `https://your-domain/api/webhooks/dpo`.
4. Test in DPO sandbox with the public test tokens/cards first, then switch to
   production credentials.

## Production deployment (Vercel + Supabase)

1. **Supabase**: create a project, then apply the schema
   (`npm run db:migrate` with `SUPABASE_DB_URL` set, or run
   `src/lib/db/schema.ts` statements via the Supabase SQL editor) and optionally
   seed (`npm run db:seed`, or `npx tsx scripts/export-seed-sql.ts` and run the
   output in the SQL editor).
2. **Vercel**: import the repository, set **root directory = `web`** (framework
   preset: Next.js). Environment variables:

   | Key | Value |
   |---|---|
   | `SUPABASE_DB_URL` | Supabase Postgres connection string (transaction pooler, `?pgbouncer=true` may be stripped automatically) |
   | `SESSION_SECRET` | long random string |
   | `APP_URL` | your public URL (optional — derived from request headers otherwise) |
   | `PAYMENT_MODE` | `simulated` (default) or `dpo` |
   | `DPO_*` | see above, when using `dpo` |

3. Deploy. The web app is a PWA — on phones, "Add to Home Screen" installs it
   like a native app.

## Feature parity with the Android apps

| Capability | Android admin | Android subscriber | Web admin | Web portal |
|---|---|---|---|---|
| Phone+PIN login / lockout | ✅ | ✅ | — (email+password) | ✅ |
| **Google sign-in** | ❌ (Firebase planned) | ❌ (planned) | — | ✅ |
| Forced PIN change | ✅ | ✅ | PIN reset | ✅ |
| Subscribers / rooms / plans | ✅ | — | ✅ | — |
| Subscription windows | ✅ | view | ✅ | view |
| Invoices & status | ✅ | view | ✅ + generation | ✅ |
| Manual payment recording | ✅ | — | ✅ | — |
| **Online payments (MoMo + card)** | ❌ (placeholder) | ❌ (placeholder) | console + verification | ✅ **Pay Now** |
| Receipts | ✅ | view | ✅ | ✅ |
| Expenses / reports | ✅ | — | ✅ | — |
| Support tickets | ✅ | ✅ | ✅ | ✅ |
| Notifications | ✅ | ✅ | — | ✅ |
| Accounting (journal, closings, reconciliation) | ✅ | — | planned (next phase) | — |
| Offline mode + local backup | ✅ | ✅ | ❌ (online by design) | ❌ |

The Android apps remain the offline-first local tools; the web platform is the
online source of truth for payments and a full-featured companion elsewhere.

On Android, Google sign-in would come through the existing Firebase groundwork
(Firebase Auth Google provider + backend verification of the ID token against
the same `subscribers.google_sub` column). The web portal is the first surface
with Google sign-in; the linking model there is the template for the apps.

## Planned: MikroTik payment-gated internet access

Future integration (router not purchased yet): gate hotspot/PPP access on
payment status. The data model already supports it —

- `subscribers.status` (`ACTIVE` / `SUSPENDED` / `ARCHIVED`) is the natural
  "internet allowed" flag;
- invoice/payment settlement (the `settleIntent` pipeline and manual payment
  recording) is where a status flip should happen;
- a MikroTik RouterOS integration would then push each subscriber's access on
  payment (e.g. RouterOS API `/ppp/secret` or Hotspot user profiles: enable +
  set a comment/expiry on payment, disable on suspension).

When the router exists, this becomes a small backend service (or Supabase
Edge Function) polling/subscribing to payment events and calling the RouterOS
API over the LAN — no schema changes expected beyond an optional
`router_identity` column per subscriber.

## Environment variables

See `.env.example` — everything is documented there. Only
`SESSION_SECRET`, `SUPABASE_DB_URL`, Google OAuth secrets and DPO production
credentials are secrets; the public DPO sandbox token is safe to use for testing.