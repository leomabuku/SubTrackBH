/**
 * Subscription billing rules for SubTrack BH.
 *
 * Product rules agreed with the business (December 2026):
 *
 *  1. One package — K150 "unlimited", billed in 30-day windows.
 *  2. A 7-day grace period runs after a window ends. The subscriber keeps
 *     internet access during grace and can still pay.
 *  3. Once grace expires the connection is cut until they resubscribe.
 *  4. On resubscription the new window is anchored to the END of the previous
 *     window, so the grace days already consumed count towards the new period.
 *     Paying late therefore shortens the new window instead of extending it —
 *     nobody can stretch a month by paying at the last moment.
 *
 * Access state is derived from dates on read, so it is always correct without
 * a background job. Actually cutting the signal is a router-side action
 * (MikroTik hotspot integration, planned separately).
 */

export const GRACE_DAYS = 7;
export const DAY_MS = 86_400_000;

export type AccessState = "active" | "grace" | "suspended" | "none";

export interface WindowLike {
  starts_at: string;
  ends_at: string;
  status?: string | null;
}

export interface AccessInfo {
  state: AccessState;
  endsAt: string | null;
  graceEndsAt: string | null;
  /** Whole days left in the grace period; 0 once suspended. */
  daysLeft: number;
  label: string;
  hint: string;
}

const DAY = 24 * 60 * 60 * 1000;

function iso(date: Date): string {
  return date.toISOString();
}

/** Human-readable Zambian-style date, e.g. "12 Jan 2027". */
function shortDate(value: string | Date): string {
  const d = typeof value === "string" ? new Date(value) : value;
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });
}

/**
 * Derives where a subscriber stands right now from their most recent window.
 * Pass the newest window (ORDER BY ends_at DESC LIMIT 1), if any.
 */
export function windowAccess(
  window: WindowLike | undefined | null,
  now: Date = new Date()
): AccessInfo {
  if (!window) {
    return {
      state: "none",
      endsAt: null,
      graceEndsAt: null,
      daysLeft: 0,
      label: "Not subscribed",
      hint: "No subscription window — contact the office to start one.",
    };
  }

  const endsAt = new Date(window.ends_at);
  const graceEndsAt = new Date(endsAt.getTime() + GRACE_DAYS * DAY);
  const valid = !Number.isNaN(endsAt.getTime());
  if (!valid) {
    return {
      state: "none",
      endsAt: window.ends_at,
      graceEndsAt: null,
      daysLeft: 0,
      label: "Not subscribed",
      hint: "Subscription window is malformed — contact the office.",
    };
  }

  const expiredByStatus = window.status === "EXPIRED";
  const pastGrace = now.getTime() >= graceEndsAt.getTime();

  if (expiredByStatus || pastGrace) {
    return {
      state: "suspended",
      endsAt: iso(endsAt),
      graceEndsAt: iso(graceEndsAt),
      daysLeft: 0,
      label: "Suspended",
      hint: `Grace ended ${shortDate(graceEndsAt)}. Internet access is cut until the subscriber resubscribes.`,
    };
  }

  if (now.getTime() >= endsAt.getTime()) {
    const daysLeft = Math.max(1, Math.ceil((graceEndsAt.getTime() - now.getTime()) / DAY));
    return {
      state: "grace",
      endsAt: iso(endsAt),
      graceEndsAt: iso(graceEndsAt),
      daysLeft,
      label: "Grace period",
      hint: `Window ended ${shortDate(endsAt)}. Pay within ${daysLeft} day${daysLeft === 1 ? "" : "s"} or access is cut on ${shortDate(graceEndsAt)}.`,
    };
  }

  const daysToEnd = Math.ceil((endsAt.getTime() - now.getTime()) / DAY);
  return {
    state: "active",
    endsAt: iso(endsAt),
    graceEndsAt: iso(graceEndsAt),
    daysLeft: 0,
    label: "Active",
    hint: `Valid until ${shortDate(endsAt)} · ${daysToEnd} day${daysToEnd === 1 ? "" : "s"} remaining.`,
  };
}

/**
 * Anchors the next subscription window.
 *
 * The new window starts where the previous one ended, so any grace days the
 * subscriber already used count towards the new period (rule 4). If the
 * previous window ended so long ago that the whole anchored period has
 * already elapsed, a fresh window starts from now instead of handing out
 * time that has already passed.
 */
export function nextWindowStart(
  previousEndsAt: string | null | undefined,
  cycleDays: number,
  now: Date = new Date()
): string {
  const cycle = (cycleDays > 0 ? cycleDays : 30) * DAY_MS;
  if (!previousEndsAt) return iso(now);
  const anchor = new Date(previousEndsAt);
  if (Number.isNaN(anchor.getTime())) return iso(now);
  if (anchor.getTime() + cycle <= now.getTime()) return iso(now);
  return iso(anchor);
}

/** Adds a billing cycle to a start date and returns both endpoints. */
export function windowPeriod(
  startsAt: string | Date,
  cycleDays: number
): { startsAt: string; endsAt: string } {
  const start = typeof startsAt === "string" ? new Date(startsAt) : startsAt;
  const cycle = (cycleDays > 0 ? cycleDays : 30) * DAY_MS;
  return { startsAt: start.toISOString(), endsAt: new Date(start.getTime() + cycle).toISOString() };
}