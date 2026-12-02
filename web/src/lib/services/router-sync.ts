import type { DbClient } from "@/lib/db";
import { windowAccess, type AccessInfo, type AccessState } from "@/lib/billing";

/**
 * Feeds MikroTik hotspot access from subscriber payment status.
 *
 * The router polls a plain-text directive file (see
 * docs/mikrotik/stb-sync.rsc). Plain lines rather than JSON or CSV on purpose:
 * RouterOS can split a newline-delimited list with a documented, well-tested
 * construct, but has no reliable native CSV parser, so anything more complex
 * would have to be hand-rolled string surgery on the router.
 *
 * Access rule, matching the billing policy:
 *   active or grace  -> internet allowed
 *   suspended/no window, or an admin-suspended account -> internet cut
 */

export interface RouterRosterEntry {
  /** Hotspot username: the subscriber's phone in local form, e.g. 0768849651. */
  username: string;
  fullName: string;
  accountStatus: string;
  accessState: AccessState;
  enabled: boolean;
  endsAt: string | null;
  graceEndsAt: string | null;
  daysLeft: number;
  planName: string | null;
}

interface Row {
  id: string;
  full_name: string;
  phone: string;
  status: string;
  plan_name: string | null;
  starts_at: string | null;
  ends_at: string | null;
  window_status: string | null;
}

/** Canonical 260… digits to the local 0… form used as the hotspot username. */
export function hotspotUsername(phone: string): string {
  if (phone.startsWith("260") && phone.length === 12) return `0${phone.slice(3)}`;
  return phone;
}

export async function loadRouterRoster(db: DbClient, businessId: string): Promise<RouterRosterEntry[]> {
  const res = await db.query<Row>(
    `SELECT s.id, s.full_name, s.phone, s.status,
            p.name AS plan_name,
            w.starts_at, w.ends_at, w.status AS window_status
     FROM subscribers s
     LEFT JOIN plans p ON p.id = s.plan_id
     LEFT JOIN LATERAL (
       SELECT starts_at, ends_at, status
       FROM subscription_windows sw
       WHERE sw.subscriber_id = s.id
       ORDER BY sw.ends_at DESC
       LIMIT 1
     ) w ON TRUE
     WHERE s.business_id = $1 AND s.status <> 'ARCHIVED'
     ORDER BY s.full_name`,
    [businessId]
  );

  return res.rows.map((r) => {
    const window =
      r.ends_at && r.starts_at
        ? { starts_at: r.starts_at, ends_at: r.ends_at, status: r.window_status }
        : undefined;
    const access: AccessInfo = windowAccess(window);
    const accountCut = r.status === "SUSPENDED";
    const enabled = !accountCut && (access.state === "active" || access.state === "grace");
    return {
      username: hotspotUsername(r.phone),
      fullName: r.full_name,
      accountStatus: r.status,
      accessState: access.state,
      enabled,
      endsAt: access.endsAt,
      graceEndsAt: access.graceEndsAt,
      daysLeft: access.daysLeft,
      planName: r.plan_name,
    };
  });
}

/**
 * Hotspot usernames are used as shell-ish literals inside a generated
 * RouterOS script, so they are restricted to characters that cannot break
 * out of a quoted string. Anything else is rejected rather than escaped.
 */
const SAFE_USERNAME = /^[0-9+]{6,20}$/;

export function isSafeUsername(value: string): boolean {
  return SAFE_USERNAME.test(value);
}

/**
 * Renders a complete, self-contained RouterOS script.
 *
 * The design choice that matters: the SERVER emits RouterOS commands instead
 * of the router parsing data. That removes every fragile piece — no CSV
 * splitting, no `:deserialize` (which behaves differently between RouterOS 6
 * and 7), no chunked file reads, no 4 KB variable ceiling. `/tool fetch` +
 * `/import` is the same mechanism MikroTik's own quick-set uses, and it works
 * identically on v6 and v7.
 *
 * Every command is guarded by a `[:len [find ...]]` check, so re-running the
 * script is safe and unknown usernames are silently skipped.
 */
export function renderRouterScript(roster: RouterRosterEntry[], generatedAt: string): string {
  const allowed = roster.filter((r) => r.enabled && isSafeUsername(r.username)).map((r) => r.username);
  const cut = roster.filter((r) => !r.enabled && isSafeUsername(r.username)).map((r) => r.username);

  const out: string[] = [
    "# SubTrack BH hotspot sync",
    `# generated ${generatedAt}`,
    `# ${roster.length} subscriber(s): ${allowed.length} allowed, ${cut.length} cut`,
    "# Safe to re-run: every command is guarded and idempotent.",
    "",
    `:global stbAllowed {${allowed.map((u) => `"${u}"`).join(";")}}`,
    `:global stbCut {${cut.map((u) => `"${u}"`).join(";")}}`,
    "",
    ":foreach n in=$stbAllowed do={",
    "  :if ([:len [/ip hotspot user find name=$n]] > 0) do={",
    "    /ip hotspot user set [find name=$n] disabled=no",
    "  }",
    "}",
    "",
    ":foreach n in=$stbCut do={",
    "  :if ([:len [/ip hotspot user find name=$n]] > 0) do={",
    "    /ip hotspot user set [find name=$n] disabled=yes",
    "  }",
    "}",
    "",
    ':log info ("SubTrack BH sync applied: " . [:len $stbAllowed] . " allowed, " . [:len $stbCut] . " cut")',
    "",
  ];
  return out.join("\n");
}

/**
 * Renders the directive file the router consumes:
 *
 *   # comment lines ignored
 *   ENABLE
 *   0768849651
 *   DISABLE
 *   0977100002
 *
 * Kept for debugging and for routers driven by something other than /import
 * (a Raspberry Pi bridge, for instance). Newline-delimited with a single
 * column so a plain line split is enough.
 */
export function renderHotspotDirective(roster: RouterRosterEntry[], generatedAt: string): string {
  const lines: string[] = [
    "# SubTrack BH hotspot sync",
    `# generated ${generatedAt}`,
    `# subscribers ${roster.length} · enabled ${roster.filter((r) => r.enabled).length} · cut ${roster.filter((r) => !r.enabled).length}`,
    "ENABLE",
  ];
  for (const r of roster) if (r.enabled) lines.push(r.username);
  lines.push("DISABLE");
  for (const r of roster) if (!r.enabled) lines.push(r.username);
  return lines.join("\n") + "\n";
}