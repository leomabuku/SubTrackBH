import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, requireAdmin, requireSubscriber } from "@/lib/auth/guard";
import { verifySessionToken, ADMIN_COOKIE, SUBSCRIBER_COOKIE } from "@/lib/auth/session";
import { cookies } from "next/headers";
import { publicIntent } from "@/lib/services/public-intent";
import type { IntentRow } from "@/lib/services/payments";

export const dynamic = "force-dynamic";

/**
 * Intent status lookup, by intent id or company reference. Visible to the
 * owning subscriber or any admin. Used by the Pay Now result page to poll.
 */
export async function GET(_request: Request, ctx: { params: Promise<{ id: string }> }) {
  const { id } = await ctx.params;
  if (!id) return jsonError(400, "Missing intent id or reference");

  // Accept either role's session cookie.
  const jar = await cookies();
  const adminSession = await verifySessionToken(jar.get(ADMIN_COOKIE)?.value);
  const subSession = await verifySessionToken(jar.get(SUBSCRIBER_COOKIE)?.value);
  const isAdmin = Boolean(adminSession && adminSession.role === "admin");
  const isSubscriber = Boolean(subSession && subSession.role === "subscriber");
  if (!isAdmin && !isSubscriber) return jsonError(401, "Unauthorized");

  const db = await getDb();
  const res = await db.query<IntentRow>(
    `SELECT * FROM payment_intents WHERE id = $1 OR company_ref = $1`,
    [id]
  );
  const intent = res.rows[0];
  if (!intent) return jsonError(404, "Payment intent not found");

  if (!isAdmin) {
    // Subscriber sessions may only see their own intents.
    const guard = await requireSubscriber();
    if (isErrorResponse(guard)) return guard;
    if (intent.subscriber_id !== guard.sub) return jsonError(403, "This payment belongs to another subscriber");
  }

  return NextResponse.json({ ok: true, intent: publicIntent(intent) });
}