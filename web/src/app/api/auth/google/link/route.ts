import { NextResponse } from "next/server";
import { cookies } from "next/headers";
import { getDb } from "@/lib/db";
import { jsonError, readJson } from "@/lib/auth/guard";
import { OAUTH_LINK_COOKIE, verifyLinkToken } from "@/lib/auth/google";
import { linkGoogleWithCredentials } from "@/lib/services/google-link";
import {
  SUBSCRIBER_COOKIE,
  sessionCookieOptions,
  signSession,
} from "@/lib/auth/session";

export const dynamic = "force-dynamic";

/**
 * One-time confirmation step: the Google profile from /api/auth/google/callback
 * (held in the short-lived link cookie) is attached to the subscriber record
 * after the user proves ownership with phone + PIN.
 */
export async function POST(request: Request) {
  const jar = await cookies();
  const profile = await verifyLinkToken(jar.get(OAUTH_LINK_COOKIE)?.value);
  if (!profile) {
    return jsonError(
      400,
      "Your Google sign-in session expired. Please try signing in with Google again."
    );
  }

  const body = await readJson<{ phone?: string; pin?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const result = await linkGoogleWithCredentials(
    await getDb(),
    profile,
    body.phone ?? "",
    body.pin ?? ""
  );
  if (result.kind === "error") return jsonError(result.status, result.message);
  if (result.kind !== "authenticated") {
    return jsonError(500, "Could not link your account. Please try again.");
  }

  const token = await signSession({
    sub: result.subscriber.id,
    role: "subscriber",
    businessId: result.subscriber.business_id,
    name: result.subscriber.full_name,
  });
  const res = NextResponse.json({
    ok: true,
    pinChangeRequired: result.subscriber.pin_change_required,
  });
  res.cookies.set(SUBSCRIBER_COOKIE, token, sessionCookieOptions());
  res.cookies.set(OAUTH_LINK_COOKIE, "", { path: "/", maxAge: 0 });
  return res;
}