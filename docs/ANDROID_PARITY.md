# Web ↔ Android feature parity

What exists where, what is shared, and what is still missing. Written so the
gap is visible rather than assumed.

## The three codebases

| Module | What it is | Talks to |
|---|---|---|
| `web/` | Next.js App Router app — the production product | Supabase Postgres directly |
| `app/` | **Admin** Android app (Room + Compose + Firebase) | Local Room, mirrored to Firestore |
| `subscriber-app/` | **Subscriber** Android app (Room + Compose + Firebase) | Local Room, mirrored to Firestore |
| `core/` | Shared Android/Kotlin library — entities, DAOs, domain rules, UI theme | — |
| `backend/` | Standalone Ktor service. **Unused.** Not referenced by any app | — |

The web app and the Android apps do **not** share a database. Web writes to
Postgres; Android writes to Room and mirrors to Firestore. That is the single
biggest structural difference and the reason parity is partial.

## Shared: the billing rules

`web/src/lib/billing.ts` and
`core/src/main/java/com/leo/subtrackbh/core/domain/billing/SubscriptionAccessPolicy.kt`
are deliberate twins. Both encode:

1. One package — **K150 unlimited**, billed in 30-day windows.
2. A **7-day grace period** after a window ends; access is kept during grace.
3. After grace, access is **cut** until the subscriber resubscribes.
4. Resubscription **anchors the new window to the end of the previous one**, so
   grace days already consumed count towards the new period. Paying late
   shortens the new window instead of extending it.

Change one, change the other. The test suites mirror each other:

* `core/src/test/java/.../SubscriptionAccessPolicyTest.kt` (16 assertions)
* the same assertions were run against `billing.ts` and pass

Run the Android side with:

```bash
./gradlew :core:testReleaseUnitTest
```

## Parity matrix

| Feature | Web | Admin app | Subscriber app |
|---|---|---|---|
| Single K150 unlimited package | ✅ | ✅ | ✅ |
| 30-day windows | ✅ | ✅ | ✅ |
| 7-day grace period | ✅ | ✅ | ✅ **new** |
| Access cut after grace | ✅ (router) | ✅ shown | ✅ **new** banner |
| Anchored resubscription | ✅ | ✅ renew button | ❌ not exposed |
| Access-state banner on dashboard | ✅ | ✅ | ✅ **new** |
| Hotspot username derivation | ✅ | ✅ | ✅ (shared helper in web) |
| Router enforcement (MikroTik) | ✅ | ✅ Router page | n/a |
| Payment playground | ✅ | ✅ **new** | n/a |
| Simulated checkout | ✅ | ✅ | ✅ |
| DPO live gateway | ✅ | ✅ | ✅ |
| Manual payment recording | ✅ | ✅ | ❌ (subscriber never records) |
| Invoices / receipts | ✅ | ✅ | ✅ read-only |
| Support tickets | ✅ | ✅ | ✅ |
| Google sign-in | ✅ | ❌ (email + password) | ✅ |
| PIN login | ✅ | ❌ | ✅ |
| Push notifications (FCM) | ❌ | ✅ | ✅ |
| Offline-first local storage | ❌ (needs network) | ✅ | ✅ |
| PWA install / offline shell | ✅ **new** | ❌ | ❌ |

**New** = added in this pass.

## What the Android apps still cannot do

These are real gaps, not oversights. Each needs a decision about where the
source of truth lives.

1. **Resubscription / renew.** The web admin can raise the next window with one
   click (`POST /api/admin/subscribers/[id]/renew`). The Android admin app has
   no equivalent action — windows are created by payment reconciliation or by
   hand. The *rule* now exists in Kotlin (`SubscriptionAccessPolicy.renewalPlan`)
   but nothing calls it yet.

2. **Talking to the web backend.** The Android apps read Firestore; the web app
   reads Postgres. Until one of them is the source of truth, a payment made in
   the web portal will not appear in the Android admin app. Options:
   * expose the Next.js API to the apps (needs auth bridging), or
   * make Firestore the primary store and have web read it, or
   * run a sync worker. **Not decided.**

3. **Automatic settlement → next window.** Neither web nor Android yet raises
   the next window automatically when a payment lands. Web does it on an admin
   click; Android does it during reconciliation. Closing this is the same
   decision as #2.

4. **Fair-use metering.** The policy is published at `/fair-use` but nothing
   measures throughput yet — that waits on the router.

## Recommended next step for parity

Make `web/` the source of truth for money and windows, and have the Android
apps read a small read-only REST surface from it. Concretely:

1. Add `/api/mobile/roster` and `/api/mobile/subscriber/{id}` to the Next app,
   authenticated with the same subscriber/admin sessions.
2. Replace `SubscriberCloudRepository`'s Firestore calls with those endpoints,
   keeping Room as the offline cache.
3. Port `renewalPlan` into the admin app's subscriber-detail screen as a
   "Renew" action, matching the web button.

That keeps the apps offline-capable, removes the double-bookkeeping, and makes
the billing rules single-sourced.