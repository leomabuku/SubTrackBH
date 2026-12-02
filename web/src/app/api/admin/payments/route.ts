import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";
import { nextDocumentNumber } from "@/lib/services/numbering";
import { refreshInvoiceStatus } from "@/lib/services/payments";

export const dynamic = "force-dynamic";

const VALID_METHODS = new Set(["CASH", "MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD", "BANK", "OTHER"]);

/** Records a manually confirmed payment (cash / office mobile money / bank). */
export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    subscriberId?: string;
    invoiceId?: string | null;
    amountMinor?: number;
    method?: string;
    reference?: string;
    note?: string;
    paidAt?: string;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const subscriberId = str(body.subscriberId, 64);
  if (!subscriberId) return jsonError(400, "subscriberId is required");
  const amountMinor = Math.round(Number(body.amountMinor));
  if (!Number.isFinite(amountMinor) || amountMinor <= 0 || amountMinor > 100_000_00) {
    return jsonError(400, "Amount must be between K0.01 and K100,000.00");
  }
  const method = str(body.method, 20)?.toUpperCase() ?? "";
  if (!VALID_METHODS.has(method)) {
    return jsonError(400, "method must be one of: CASH, MTN_MOMO, AIRTEL_MONEY, ZAMTEL, CARD, BANK, OTHER");
  }

  const db = await getDb();
  const subscriber = await db.query<{ id: string; full_name: string }>(
    `SELECT id, full_name FROM subscribers WHERE id = $1 AND business_id = $2`,
    [subscriberId, session.businessId]
  );
  if (!subscriber.rows[0]) return jsonError(404, "Subscriber not found");

  const invoiceId = str(body.invoiceId, 64);
  if (invoiceId) {
    const inv = await db.query<{ id: string; subscriber_id: string }>(
      `SELECT id, subscriber_id FROM invoices WHERE id = $1 AND business_id = $2`,
      [invoiceId, session.businessId]
    );
    if (!inv.rows[0] || inv.rows[0].subscriber_id !== subscriberId) {
      return jsonError(400, "Invoice not found for this subscriber");
    }
  }

  const now = nowIso();
  const paidAt = str(body.paidAt, 40) ?? now;
  const paymentId = newId("pay");
  await db.query(
    `INSERT INTO payments (id, business_id, subscriber_id, invoice_id, amount_minor, currency, method, status, reference, gateway_intent_id, recorded_by, notes, paid_at, created_at)
     VALUES ($1,$2,$3,$4,$5,'ZMW',$6,'CONFIRMED',$7,NULL,$8,$9,$10,$10)`,
    [
      paymentId,
      session.businessId,
      subscriberId,
      invoiceId ?? null,
      amountMinor,
      method,
      str(body.reference, 80),
      session.sub,
      str(body.note, 500),
      paidAt,
    ]
  );

  const receiptNumber = await nextDocumentNumber(db, session.businessId, "RCP");
  await db.query(
    `INSERT INTO receipts (id, business_id, payment_id, number, amount_minor, issued_at, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,$6)`,
    [newId("rcp"), session.businessId, paymentId, receiptNumber, amountMinor, now]
  );

  if (invoiceId) await refreshInvoiceStatus(db, invoiceId);

  await db.query(
    `INSERT INTO notifications (id, business_id, subscriber_id, title, body, kind, read_at, created_at)
     VALUES ($1,$2,$3,$4,$5,'PAYMENT',NULL,$6)`,
    [
      newId("ntf"),
      session.businessId,
      subscriberId,
      "Payment recorded",
      `The office recorded your payment of K${(amountMinor / 100).toFixed(2)} (receipt ${receiptNumber}).`,
      now,
    ]
  );

  return NextResponse.json({ ok: true, paymentId, receiptNumber }, { status: 201 });
}