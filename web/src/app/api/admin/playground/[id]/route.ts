import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, jsonError, requireAdmin } from "@/lib/auth/guard";
import { windowAccess } from "@/lib/billing";
import { hotspotUsername } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * The full trail a playground payment produced, so a test can be verified
 * rather than trusted: intent -> webhook log -> payment -> receipt -> invoice
 * -> subscription window -> what the router would do next.
 */
export async function GET(
  _request: Request,
  ctx: { params: Promise<{ id: string }> }
) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const db = await getDb();

  const intentRes = await db.query<{
    id: string;
    company_ref: string;
    subscriber_id: string;
    invoice_id: string | null;
    amount_minor: number;
    currency: string;
    channel: string;
    status: string;
    provider: string;
    provider_ref: string | null;
    checkout_url: string | null;
    failure_reason: string | null;
    created_at: string;
    completed_at: string | null;
  }>(`SELECT * FROM payment_intents WHERE id = $1 AND business_id = $2`, [id, session.businessId]);
  const intent = intentRes.rows[0];
  if (!intent) return jsonError(404, "Payment intent not found");

  const subRes = await db.query<{
    id: string;
    full_name: string;
    phone: string;
    status: string;
    plan_name: string | null;
    starts_at: string | null;
    ends_at: string | null;
    window_status: string | null;
  }>(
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
     WHERE s.id = $1`,
    [intent.subscriber_id]
  );
  const subscriber = subRes.rows[0];

  const logs = await db.query<{
    id: string;
    provider: string;
    event_key: string;
    signature_valid: boolean;
    processed: boolean;
    outcome: string | null;
    received_at: string;
  }>(
    `SELECT id, provider, event_key, signature_valid, processed, outcome, received_at
     FROM webhook_logs WHERE intent_id = $1 ORDER BY received_at DESC LIMIT 10`,
    [intent.id]
  );

  const payments = await db.query<{
    id: string;
    amount_minor: number;
    currency: string;
    method: string;
    status: string;
    reference: string | null;
    paid_at: string;
    invoice_id: string | null;
  }>(
    `SELECT id, amount_minor, currency, method, status, reference, paid_at, invoice_id
     FROM payments WHERE gateway_intent_id = $1 ORDER BY paid_at DESC LIMIT 10`,
    [intent.id]
  );

  const receipts = await db.query<{ id: string; number: string; amount_minor: number; issued_at: string }>(
    `SELECT r.id, r.number, r.amount_minor, r.issued_at
     FROM receipts r JOIN payments p ON p.id = r.payment_id
     WHERE p.gateway_intent_id = $1 ORDER BY r.issued_at DESC LIMIT 10`,
    [intent.id]
  );

  const invoice = intent.invoice_id
    ? await db.query<{ id: string; number: string; amount_minor: number; status: string; due_at: string }>(
        `SELECT id, number, amount_minor, status, due_at FROM invoices WHERE id = $1`,
        [intent.invoice_id]
      )
    : { rows: [] as { id: string; number: string; amount_minor: number; status: string; due_at: string }[] };

  const windows = subscriber
    ? await db.query<{ id: string; starts_at: string; ends_at: string; status: string; amount_minor: number }>(
        `SELECT id, starts_at, ends_at, status, amount_minor
         FROM subscription_windows WHERE subscriber_id = $1 ORDER BY ends_at DESC LIMIT 5`,
        [subscriber.id]
      )
    : { rows: [] as { id: string; starts_at: string; ends_at: string; status: string; amount_minor: number }[] };

  const access = subscriber?.ends_at
    ? windowAccess({ starts_at: subscriber.starts_at!, ends_at: subscriber.ends_at, status: subscriber.window_status })
    : null;

  return NextResponse.json({
    ok: true,
    intent,
    subscriber: subscriber
      ? {
          id: subscriber.id,
          fullName: subscriber.full_name,
          phone: subscriber.phone,
          hotspotUsername: hotspotUsername(subscriber.phone),
          accountStatus: subscriber.status,
          planName: subscriber.plan_name,
          accessState: access?.state ?? "none",
          accessLabel: access?.label ?? "Not subscribed",
          accessHint: access?.hint ?? "",
          graceDaysLeft: access?.daysLeft ?? 0,
        }
      : null,
    webhookLogs: logs.rows,
    payments: payments.rows,
    receipts: receipts.rows,
    invoices: invoice.rows,
    windows: windows.rows,
  });
}