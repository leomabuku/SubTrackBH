# SubTrack BH Cloudflare payment Worker

This is the active server-side payment backend. It keeps MTN, Airtel, Firebase service-account, and admin credentials out of both Android applications. MTN is configured for the MADAPI Payments V1 route; the legacy MoMo Open API implementation is retained only as a fallback.

Staging URL: `https://subtrack-payments-staging.leokmabuku.workers.dev`

## Local verification

```powershell
cd cloudflare-worker
npm.cmd install
npm.cmd run check
```

Copy `.dev.vars.example` to `.dev.vars` for local secrets. Both files are excluded from Git except the example.

## Deployment

```powershell
npm.cmd run deploy:staging
npm.cmd run deploy:production
```

Production is intentionally disabled in `wrangler.jsonc`. Follow `docs/CLOUDFLARE_PAYMENT_BACKEND.md` before changing the production switch.

## Router simulation isolation

Mock router commands, simulator settings, audit records and simulated subscriber access states are stored only under `sandboxBusinesses/{businessId}`. The separate `routerSubscriberStates` collection never changes live subscriber profiles or sandbox payment records. Router-command history endpoints read the matching scope, and command/evaluation responses identify it with `dataScope: "SANDBOX"`.

Manual access-policy evaluation uses live coverage dates as read-only input and writes simulated results to that sandbox scope. Scheduled access-policy processing skips all database work unless the environment is `PRODUCTION` and router mode is `REAL`. Keeping router mode `MOCK` therefore cannot automatically block, restore or otherwise alter live subscriber service access.
