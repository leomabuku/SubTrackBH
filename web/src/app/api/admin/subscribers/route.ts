import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { hashPin, validatePinFormat } from "@/lib/auth/pin";
import { normalizePhone } from "@/lib/auth/phone";
import { newId, nowIso } from "@/lib/ids";
import { nextDocumentNumber } from "@/lib/services/numbering";

export const dynamic = "force-dynamic";

/**
 * Creates a subscriber (portal login by phone + PIN) and, when a plan is
 * chosen, starts their first subscription window and raises the matching
 * invoice — the same onboarding flow as the Android admin app.
 */
export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    fullName?: string;
    phone?: string;
    phoneAlt?: string;
    email?: string;
    roomId?: string | null;
    planId?: string | null;
    pin?: string;
    notes?: string;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const fullName = str(body.fullName, 120);
  if (!fullName || fullName.length < 2) return jsonError(400, "Full name is required");
  const phone = normalizePhone(body.phone);
  if (!phone) return jsonError(400, "A valid Zambian phone number is required");
  const pinError = validatePinFormat(body.pin);
  if (pinError) return jsonError(400, pinError);

  const db = await getDb();

  const dup = await db.query<{ id: string }>(
    `SELECT id FROM subscribers WHERE business_id = $1 AND phone = $2`,
    [session.businessId, phone]
  );
  if (dup.rows[0]) return jsonError(409, "A subscriber with this phone number already exists");

  let roomId = str(body.roomId, 64);
  if (roomId) {
    const room = await db.query<{ id: string }>(
      `SELECT id FROM rooms WHERE id = $1 AND business_id = $2`,
      [roomId, session.businessId]
    );
    if (!room.rows[0]) return jsonError(400, "Room not found");
  } else {
    roomId = null;
  }

  let planId = str(body.planId, 64);
  let plan: { id: string; amount_minor: number; billing_cycle_days: number; name: string } | null = null;
  if (planId) {
    const planRes = await db.query<{
      id: string;
      amount_minor: number;
      billing_cycle_days: number;
      name: string;
    }>(`SELECT id, amount_minor, billing_cycle_days, name FROM plans WHERE id = $1 AND business_id = $2`, [
      planId,
      session.businessId,
    ]);
    plan = planRes.rows[0] ?? null;
    if (!plan) return jsonError(400, "Plan not found");
  } else {
    planId = null;
  }

  const now = nowIso();
  const subscriberId = newId("sub");
  await db.query(
    `INSERT INTO subscribers (
       id, business_id, full_name, phone, phone_alt, email, room_id, plan_id,
       status, pin_hash, pin_change_required, login_failures, locked_until,
       notes, joined_at, created_at, updated_at
     ) VALUES ($1,$2,$3,$4,$5,$6,$7,$8,'ACTIVE',$9,FALSE,0,NULL,$10,$11,$11,$11)`,
    [
      subscriberId,
      session.businessId,
      fullName,
      phone,
      normalizePhone(body.phoneAlt),
      str(body.email, 200),
      roomId,
      planId,
      hashPin(body.pin as string),
      str(body.notes, 1000),
      now,
    ]
  );

  const created: { windowId?: string; invoiceId?: string; invoiceNumber?: string } = {};
  if (plan) {
    const cycleDays = plan.billing_cycle_days > 0 ? plan.billing_cycle_days : 30;
    const startsAt = new Date();
    const endsAt = new Date(startsAt.getTime() + cycleDays * 86_400_000);
    const windowId = newId("win");
    await db.query(
      `INSERT INTO subscription_windows (id, business_id, subscriber_id, plan_id, starts_at, ends_at, amount_minor, status, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,'ACTIVE',$8)`,
      [windowId, session.businessId, subscriberId, plan.id, startsAt.toISOString(), endsAt.toISOString(), plan.amount_minor, now]
    );
    const invoiceId = newId("inv");
    const invoiceNumber = await nextDocumentNumber(db, session.businessId, "INV");
    await db.query(
      `INSERT INTO invoices (id, business_id, subscriber_id, number, window_id, amount_minor, currency, issued_at, due_at, status, notes, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,'ZMW',$7,$8,'UNPAID',$9,$9)`,
      [
        invoiceId,
        session.businessId,
        subscriberId,
        invoiceNumber,
        windowId,
        plan.amount_minor,
        startsAt.toISOString(),
        endsAt.toISOString(),
        `First invoice for ${plan.name}`,
        now,
      ]
    );
    created.windowId = windowId;
    created.invoiceId = invoiceId;
    created.invoiceNumber = invoiceNumber;
  }

  return NextResponse.json({ ok: true, subscriberId, ...created }, { status: 201 });
}