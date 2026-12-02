import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, jsonError, readJson, requireAdmin } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";
import { nextDocumentNumber } from "@/lib/services/numbering";
import { DAY_MS, nextWindowStart, windowAccess, windowPeriod } from "@/lib/billing";

export const dynamic = "force-dynamic";

/**
 * Raises the next subscription window for a subscriber (resubscription).
 *
 * The new window is anchored to the END of the previous one, so the 7-day
 * grace period the subscriber already used counts towards the new period —
 * paying late shortens the new window rather than extending it. If the
 * previous window ended more than a full cycle ago, the new window starts
 * from now instead.
 *
 * Pass { force: true } to raise a window even when the current one is still
 * active (e.g. an early renewal or a correction).
 */
export async function POST(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const { id } = await ctx.params;
  const body = await readJson<{ force?: boolean }>(request).catch(() => null);
  const force = body?.force === true;

  const db = await getDb();

  const subRes = await db.query<{
    id: string;
    business_id: string;
    full_name: string;
    status: string;
    plan_id: string | null;
  }>(
    `SELECT id, business_id, full_name, status, plan_id
     FROM subscribers WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  const subscriber = subRes.rows[0];
  if (!subscriber) return jsonError(404, "Subscriber not found");
  if (subscriber.status === "ARCHIVED") return jsonError(403, "This subscriber is archived");

  const planRes = await db.query<{
    id: string;
    name: string;
    amount_minor: number;
    billing_cycle_days: number;
  }>(
    `SELECT id, name, amount_minor, billing_cycle_days
     FROM plans WHERE id = $1 AND is_active = TRUE`,
    [subscriber.plan_id]
  );
  const plan = planRes.rows[0];
  if (!plan) {
    return jsonError(409, "Assign an active plan to this subscriber before renewing");
  }

  const cycleDays = plan.billing_cycle_days > 0 ? plan.billing_cycle_days : 30;

  const prevRes = await db.query<{
    id: string;
    starts_at: string;
    ends_at: string;
    status: string;
  }>(
    `SELECT id, starts_at, ends_at, status
     FROM subscription_windows WHERE subscriber_id = $1
     ORDER BY ends_at DESC LIMIT 1`,
    [id]
  );
  const previous = prevRes.rows[0];

  const access = windowAccess(previous);
  if (access.state === "active" && !force) {
    return jsonError(
      409,
      `Subscription is still active until ${access.endsAt}. Pass force to renew anyway.`
    );
  }

  const startsAt = nextWindowStart(previous?.ends_at ?? null, cycleDays);
  const { endsAt } = windowPeriod(startsAt, cycleDays);
  const now = nowIso();

  // Refuse to hand out a window that has already elapsed.
  if (new Date(endsAt).getTime() <= Date.now()) {
    return jsonError(409, "The anchored window would already have expired — renew from now instead");
  }

  const windowId = newId("win");
  await db.query(
    `INSERT INTO subscription_windows
       (id, business_id, subscriber_id, plan_id, starts_at, ends_at, amount_minor, status, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,'ACTIVE',$8)`,
    [windowId, session.businessId, id, plan.id, startsAt, endsAt, plan.amount_minor, now]
  );

  const invoiceId = newId("inv");
  const invoiceNumber = await nextDocumentNumber(db, session.businessId, "INV");
  await db.query(
    `INSERT INTO invoices
       (id, business_id, subscriber_id, number, window_id, amount_minor, currency, issued_at, due_at, status, notes, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,'ZMW',$7,$8,'UNPAID',$9,$10)`,
    [
      invoiceId,
      session.businessId,
      id,
      invoiceNumber,
      windowId,
      plan.amount_minor,
      startsAt,
      endsAt,
      `Renewal — ${plan.name}`,
      now,
    ]
  );

  // Keep the subscriber's own status honest: someone whose grace lapsed is
  // suspended, and resubscribing restores them.
  if (subscriber.status === "SUSPENDED") {
    await db.query(
      `UPDATE subscribers SET status = 'ACTIVE', updated_at = $2 WHERE id = $1`,
      [id, now]
    );
  }

  return NextResponse.json(
    {
      ok: true,
      windowId,
      invoiceId,
      invoiceNumber,
      startsAt,
      endsAt,
      graceEndsAt: new Date(new Date(endsAt).getTime() + 7 * DAY_MS).toISOString(),
      amountMinor: plan.amount_minor,
      planName: plan.name,
    },
    { status: 201 }
  );
}