import type { DbClient } from "@/lib/db";
import type { GoogleProfile } from "@/lib/auth/google";
import { verifyPin } from "@/lib/auth/pin";
import { normalizePhone } from "@/lib/auth/phone";

/**
 * Links verified Google identities to existing subscriber records.
 *
 * Existing records were created by the office with phone+PIN, so a Google
 * profile is only attached to a record when one of these holds:
 *  1. the record already carries this Google `sub` (returning user), or
 *  2. GOOGLE_LINK_MODE=auto (default) and the Google-verified email matches an
 *     unlinked record's email, or
 *  3. the user confirms ownership once with the record's phone+PIN.
 *
 * Self-registration is intentionally NOT supported: billing records belong to
 * the provider's office, so unknown Google accounts are told to contact it.
 */

export interface LinkedSubscriber {
  id: string;
  business_id: string;
  full_name: string;
  status: string;
  pin_change_required: boolean;
}

export type GoogleLoginResult =
  | { kind: "authenticated"; subscriber: LinkedSubscriber }
  | { kind: "needs_link" }
  | { kind: "error"; status: number; message: string };

const SUBSCRIBER_COLUMNS = "id, business_id, full_name, status, pin_change_required";

function isUniqueViolation(err: unknown): boolean {
  const code = (err as { code?: string } | null)?.code;
  const message = err instanceof Error ? err.message : String(err);
  return code === "23505" || /duplicate key|unique constraint/i.test(message);
}

async function attachGoogleProfile(
  db: DbClient,
  subscriberId: string,
  profile: GoogleProfile
): Promise<void> {
  await db.query(
    `UPDATE subscribers
     SET google_sub = $2,
         avatar_url = COALESCE(avatar_url, $3),
         updated_at = $4
     WHERE id = $1`,
    [subscriberId, profile.sub, profile.picture, new Date().toISOString()]
  );
}

/** Resolves a Google profile against existing subscriber records. */
export async function resolveGoogleProfile(
  db: DbClient,
  profile: GoogleProfile
): Promise<GoogleLoginResult> {
  // 1. Already-linked account → sign straight in.
  const bySub = await db.query<LinkedSubscriber>(
    `SELECT ${SUBSCRIBER_COLUMNS} FROM subscribers
     WHERE google_sub = $1 AND status <> 'ARCHIVED' LIMIT 1`,
    [profile.sub]
  );
  if (bySub.rows[0]) return { kind: "authenticated", subscriber: bySub.rows[0] };

  // 2. Verified-email match (auto-link mode).
  const mode = (process.env.GOOGLE_LINK_MODE?.trim().toLowerCase() || "auto");
  if (mode !== "pin" && profile.email && profile.emailVerified) {
    const byEmail = await db.query<LinkedSubscriber>(
      `SELECT ${SUBSCRIBER_COLUMNS} FROM subscribers
       WHERE google_sub IS NULL
         AND email IS NOT NULL AND LOWER(email) = LOWER($1)
         AND status <> 'ARCHIVED'
       ORDER BY created_at LIMIT 1`,
      [profile.email]
    );
    const match = byEmail.rows[0];
    if (match) {
      try {
        await attachGoogleProfile(db, match.id, profile);
        return { kind: "authenticated", subscriber: match };
      } catch (err) {
        if (!isUniqueViolation(err)) throw err;
        // Linked concurrently — fall through to PIN confirmation.
      }
    }
  }

  // 3. Ask for a one-time phone+PIN confirmation.
  return { kind: "needs_link" };
}

/**
 * Confirms Google-account ownership with the subscriber's phone number + PIN,
 * then links the Google account and authenticates.
 */
export async function linkGoogleWithCredentials(
  db: DbClient,
  profile: GoogleProfile,
  phone: string,
  pin: string
): Promise<GoogleLoginResult> {
  const normalized = normalizePhone(phone);
  if (!normalized) {
    return { kind: "error", status: 400, message: "Enter a valid phone number" };
  }

  const res = await db.query<
    LinkedSubscriber & { pin_hash: string; google_sub: string | null }
  >(
    `SELECT ${SUBSCRIBER_COLUMNS}, pin_hash, google_sub FROM subscribers WHERE phone = $1`,
    [normalized]
  );
  const subscriber = res.rows[0];
  if (!subscriber) {
    return {
      kind: "error",
      status: 404,
      message:
        "No subscriber account found for that phone number. Please contact your provider's office.",
    };
  }
  if (subscriber.status === "ARCHIVED") {
    return {
      kind: "error",
      status: 403,
      message: "This account is archived. Please contact the office.",
    };
  }
  if (subscriber.google_sub && subscriber.google_sub !== profile.sub) {
    return {
      kind: "error",
      status: 409,
      message:
        "That Google account is already linked to a subscriber record. Please contact your provider's office.",
    };
  }
  if (!verifyPin(pin, subscriber.pin_hash)) {
    return { kind: "error", status: 401, message: "Invalid phone number or PIN" };
  }

  try {
    await attachGoogleProfile(db, subscriber.id, profile);
  } catch (err) {
    if (isUniqueViolation(err)) {
      return {
        kind: "error",
        status: 409,
        message:
          "That Google account is already linked to another subscriber. Please contact your provider's office.",
      };
    }
    throw err;
  }
  return { kind: "authenticated", subscriber };
}