# SubTrack BH — MikroTik hotspot sync (installer)

Paste this into the router **once**. It fetches the access list from SubTrack BH
and applies it, then repeats on a schedule.

Replace `REPLACE_WITH_ROUTER_SYNC_TOKEN` with the value of `ROUTER_SYNC_TOKEN`
(set in Vercel → project → Environment Variables). Generate one with:

    openssl rand -hex 24

---

## 1. One-off setup

```rsc
/system script
add name=stb-sync source="# placeholder" policy=read,write,test
/ip hotspot user
add name=0768849651 password=... profile=stb-unlimited comment="STB: demo"
```

Then write the real sync script:

```rsc
/system script
set [find name=stb-sync] policy=read,write,test source={
:global baseUrl "https://subtrack-bh-web.vercel.app"
:global token "REPLACE_WITH_ROUTER_SYNC_TOKEN"

/tool fetch url=("\$baseUrl/api/router/script?token=" . \$token) \
          dst-path="stb-sync.rsc" mode=https keep-result=yes

:if ([:len [/file find name=stb-sync.rsc]] > 0) do={
  /import stb-sync.rsc
  :delay 2s
  /file remove stb-sync.rsc
} else={
  :log error "SubTrack BH sync: fetch failed — keeping previous access state"
}
}
```

> **RouterOS 6 note:** `/tool fetch` over TLS needs current CA certificates.
> Run `/tool fetch` with `check-certificate=no` only on a bench router you
> control; on the live router, upgrade to 6.48+ (or 7.x) so the CA bundle is
> trusted. If the fetch fails the script logs an error and leaves the previous
> access state untouched — a dead subscription server never cuts everyone off.

## 2. Schedule it

```rsc
/system scheduler
add name=stb-sync interval=5m on-event=stb-sync \
    start-time=startup policy=read,write,test
```

Five minutes is the effective enforcement delay: a subscriber whose grace
period expires keeps internet for at most 5 minutes past the cut.

## 3. Hotspot user profile

One profile for the single K150 package:

```rsc
/ip hotspot user profile
add name=stb-unlimited shared-users=3 \
    session-timeout=24h idle-timeout=5m \
    keepalive-timeout=1m \
    rate-limit=("") \
    transparent-proxy=yes \
    status-autorefresh=1m
```

`shared-users=3` is the device cap from the Fair Use Policy. Set
`rate-limit` once real throughput targets exist — the policy is deliberately
"unlimited" today, so no throttle is configured.

## 4. Files in this folder

| File | What it is |
|---|---|
| `stb-sync.rsc` | The installer above (fetch + import + schedule). |
| `stb-enforce.rsc` | Optional hardening: orphan sweep, duplicate-session kick, session limits. |
| `stb-provision.rsc` | Create the hotspot account for a brand-new subscriber. |
| `TEST-PLAN.md` | Step-by-step test using a SIM / loaner router before the real hardware arrives. |

## 5. What the server sends

Three endpoints share one token gate (`ROUTER_SYNC_TOKEN`):

| Endpoint | Returns | Use for |
|---|---|---|
| `GET /api/router/script?token=…` | A complete RouterOS script | **MikroTik** — `/tool fetch` + `/import` |
| `GET /api/router/sync.rsc?token=…` | The same script | Alias, for routers already written against it |
| `GET /api/router/sync?token=…` | A plain-text ENABLE/DISABLE list | A Pi bridge, or reading the list by hand |

Prefer `/api/router/script` for new setups: a plain path is less likely to be
rewritten by a CDN than one ending in `.rsc`.

`GET /api/router/script?token=…` returns something like:

```rsc
# SubTrack BH hotspot sync
# generated 2026-12-02T09:00:00.000Z
# 10 subscriber(s): 7 allowed, 3 cut
# Safe to re-run: every command is guarded and idempotent.

:global stbAllowed {"0768849651";"0977000001"}
:global stbCut {"0977000002"}

:foreach n in=$stbAllowed do={
  :if ([:len [/ip hotspot user find name=$n]] > 0) do={
    /ip hotspot user set [find name=$n] disabled=no
  }
}
...
```

Why the server generates RouterOS instead of the router parsing data:

* RouterOS has no dependable CSV parser — `:deserialize` behaves differently
  between v6 and v7, and manual `:find`/`:pick` string surgery breaks on
  trailing newlines and CRLF.
* `/tool fetch` + `/import` is the mechanism MikroTik's own quick-set uses, and
  it is identical on v6 and v7.
* The 4 KB file-contents ceiling on RouterOS 6 disappears — nothing is read
  back into a variable.
* Usernames are validated server-side (`^[0-9+]{6,20}$`) so nothing can break
  out of a quoted string in the generated script.

## 6. Hotspot username = subscriber phone

The username is the subscriber's phone in local form: `0768849651`. The
converter lives in `web/src/lib/services/router-sync.ts` (`hotspotUsername`).
Admins can see the exact roster at **Admin → Router** (`/api/admin/router`).

## 7. Security notes

* `ROUTER_SYNC_TOKEN` grants **read access to a list of phone numbers** — no
  writes, no admin session, no other subscriber data. Rotate it in Vercel and
  on the router if it leaks.
* The token appears in the router's `/tool fetch` history; anyone with Winbox
  access can read it. That is acceptable for a read-only roster, but do not
  reuse a password.
* The endpoint is `no-store` and never cached.
* Restrict outbound from the router to just this host if you have a firewall
  rule: `/ip firewall filter add chain=output dst-address=<vercel-ip> ...` is
  usually unnecessary, but blocking everything else is good practice.