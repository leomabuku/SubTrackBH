import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";
import { nextDocumentNumber } from "@/lib/services/numbering";

export const dynamic = "force-dynamic";

interface WindowRow {
  id: string;
  subscriber_id: string;
  plan_id: string | null;
  amount_minor: number;
  starts_at: string;
  ends_at: string;
}

/**
 * Raises invoices for subscription windows that do not have one yet.
 * With { subscriberId } only that subscriber is processed; without it, every
 * ACTIVE subscriber is processed. UNIQUE(window_id) makes this idempotent.
 */
export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{ subscriberId?: string }>(request).catch(() => null);
  const subscriberId = str(body?.subscriberId, 64);

  const db = await getDb();
  const windows = await db.query<WindowRow>(
    `SELECT w.id, w.subscriber_id, w.plan_id, w.amount_minor, w.starts_at, w.ends_at
     FROM subscription_windows w
     LEFT JOIN invoices i ON i.window_id = w.id
     WHERE w.business_id = $1
       AND w.status = 'ACTIVE'
       AND i.id IS NULL
       AND ($2::text IS NULL OR w.subscriber_id = $2)
     ORDER BY w.starts_at`,
    [session.businessId, subscriberId ?? null]
  );

  if (windows.rows.length === 0) {
    return NextResponse.json({ ok: true, created: 0, invoices: [] });
  }

  const created: { id: string; number: string; subscriberId: string }[] = [];
  const now = nowIso();
  for (const w of windows.rows) {
    const invoiceId = newId("inv");
    const number = await nextDocumentNumber(db, session.businessId, "INV");
    await db.query(
      `INSERT INTO invoices (id, business_id, subscriber_id, number, window_id, amount_minor, currency, issued_at, due_at, status, notes, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,'ZMW',$7,$8,'UNPAID',$9,$10)`,
      [
        invoiceId,
        session.businessId,
        w.subscriber_id,
        number,
        w.id,
        w.amount_minor,
        w.starts_at,
        w.ends_at,
        null,
        now,
      ]
    );
    created.push({ id: invoiceId, number, subscriberId: w.subscriber_id });
  }

  return NextResponse.json({ ok: true, created: created.length, invoices: created }, { status: 201 });
}