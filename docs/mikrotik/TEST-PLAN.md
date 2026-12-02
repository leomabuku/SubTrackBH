# MikroTik test plan — run this before the real router arrives

You do not need the customer's hardware to validate the enforcement code.
Any of these works:

| Option | Cost | Notes |
|---|---|---|
| **hEX lite / hAP lite** (loaner or ~K400 second-hand) | cheapest | Full RouterOS, hotspot + scheduler identical to the real box |
| **CHR on a VPS or your PC** (RouterOS Cloud) | free 24h trial, then ~US$0.50/month | Install the CHR image, no hardware at all. Best option if you just want to prove the script. |
| **Gemmabox / any x86 box** | free if you have one | Same as CHR |
| **The real router, on a bench** | — | Do this last, once the script is proven |

The scripts in this folder are router-model independent — they use only
`/ip hotspot user`, `/ip hotspot active`, `/system script`, `/system scheduler`
and `/tool fetch`, which behave the same on every RouterOS device.

---

## Stage 0 — bench setup (15 minutes)

1. Winbox into the bench router. Confirm the version: `/system resource print`.
   Note whether it is v6 or v7 — the fetch step differs slightly (see below).
2. Create the hotspot user profile:

   ```rsc
   /ip hotspot user profile
   add name=stb-unlimited shared-users=3 session-timeout=24h idle-timeout=5m keepalive-timeout=1m
   ```

3. Enable the hotspot on the LAN interface (or use the default `hotspot`
   setup the quick-set gives you).

4. Create three test accounts — one per access state you want to see:

   ```rsc
   /ip hotspot user
   add name=0768849651 password=t1 profile=stb-unlimited comment="STB: active"
   add name=0977000001 password=t2 profile=stb-unlimited comment="STB: grace"
   add name=0977000002 password=t3 profile=stb-unlimited comment="STB: cut"
   ```

## Stage 1 — prove the server endpoint (5 minutes, no router)

From any machine:

```bash
curl -s "https://subtrack-bh-web.vercel.app/api/router/sync.rsc?token=<ROUTER_SYNC_TOKEN>"
```

You should see a `:global stbAllowed {...}` / `:global stbCut {...}` pair with
your test numbers in the right groups. If you get `503`, `ROUTER_SYNC_TOKEN`
is not set in Vercel. If you get `403`, the token is wrong.

Then confirm the human-readable roster matches: **Admin → Router**.

## Stage 2 — prove the fetch (5 minutes, bench router)

Set the token in the installer, then:

```rsc
/system script run stb-sync
/log print
```

Expected log line:

```
SubTrack BH sync: imported 612 bytes
SubTrack BH sync applied: 2 allowed, 1 cut
```

Check the accounts flipped:

```rsc
/ip hotspot user print
```

`0977000002` should show `disabled=yes`; the other two `disabled=no`.

### RouterOS 6 caveat

On v6, `/tool fetch ... mode=https` needs a current CA bundle. If the fetch
fails with a certificate error:

* upgrade to 6.48+ or 7.x (recommended — the real router should be on 7 anyway), or
* for the bench test only, add `check-certificate=no` to the fetch. **Never
  ship that to the production router** — it disables TLS validation.

## Stage 3 — prove enforcement with a real login (15 minutes)

1. Connect a phone/laptop to the hotspot, log in as `0768849651`. Browse.
2. In the app, set that subscriber's window so it ends **yesterday** (Admin →
   subscriber → renew with force, or edit the window). They move to *grace*.
3. Wait for the 5-minute scheduler tick, or force it: `/system script run stb-sync`.
4. `/ip hotspot user print` → still `disabled=no` (grace keeps access). ✅
5. Now push the window back so grace has expired — or simply run:

   ```rsc
   /ip hotspot user set [find name="0768849651"] disabled=yes
   ```

   and confirm the subscriber is kicked: `/ip hotspot active print` should be
   empty for them, and a new login attempt is refused with *"user is disabled"*.
6. Reverse it: `/ip hotspot user set [find name="0768849651"] disabled=no`,
   log in again, confirm access returns.

## Stage 4 — prove the fail-safe (5 minutes)

This is the one that matters most in production.

1. Break the URL in the installer (add a typo to the host).
2. `/system script run stb-sync` → expect
   `SubTrack BH sync: fetch failed — access unchanged`.
3. Confirm nobody was cut: `/ip hotspot user print` shows the previous state.

A dead or unreachable subscription server must never cut paying subscribers
off. That is the behaviour you want, and it is what the script does.

## Stage 5 — the SIM test

With a data SIM in the router (or a USB modem):

1. Put the SIM in, confirm `/interface lte` (or ppp) is up and the router has
   internet: `/tool ping subtrack-bh-web.vercel.app`.
2. Run stages 2–4 again over the mobile link.
3. Watch data usage: `/interface lte info lte1 once`. A sync runs every
   5 minutes and transfers well under 1 KB, so a monthly SIM plan is
   unaffected — but confirm on your actual tariff before leaving the scheduler
   at 5m on a metered link. If data is tight, raise `interval` to `15m`;
   enforcement delay becomes 15 minutes, which is still fine for a
   pay-before-you-use product.

## Sign-off checklist

- [ ] `sync.rsc` endpoint returns the expected allowed/cut split
- [ ] Fetch succeeds on the bench router (v6 **and** v7 if you have both)
- [ ] Grace-period subscriber keeps access
- [ ] Expired subscriber is cut and cannot re-login
- [ ] Re-enabling restores access without a reboot
- [ ] Fail-safe: unreachable server leaves access unchanged
- [ ] SIM/link test passes and data usage is acceptable
- [ ] Token rotated and stored outside the repo