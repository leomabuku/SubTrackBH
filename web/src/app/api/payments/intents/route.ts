import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireSubscriber, str } from "@/lib/auth/guard";
import { getBaseUrl } from "@/lib/app-url";
import { createPaymentIntent, PaymentServiceError } from "@/lib/services/payments";
import type { PaymentChannel } from "@/lib/gateway";
import { PAYMENT_CHANNELS } from "@/lib/gateway";

export const dynamic = "force-dynamic";

export function publicIntent(row: {
  id: string;
  company_ref: string;
  status: string;
  amount_minor: number;
  currency: string;
  channel: string;
  provider: string;
  checkout_url: string | null;
  created_at: string;
  completed_at: string | null;
  failure_reason: string | null;
}) {
  return {
    id: row.id,
    companyRef: row.company_ref,
    status: row.status,
    amountMinor: row.amount_minor,
    currency: row.currency,
    channel: row.channel,
    provider: row.provider,
    checkoutUrl: row.checkout_url,
    createdAt: row.created_at,
    completedAt: row.completed_at,
    failureReason: row.failure_reason,
  };
}

/**
 * Subscriber-initiated Pay Now: creates a payment intent and returns the
 * checkout URL (simulated checkout page or DPO hosted payment page).
 */
export async function POST(request: Request) {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    invoiceId?: string | null;
    amountMinor?: number;
    channel?: string;
    idempotencyKey?: string;
    payerPhone?: string;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const channel = str(body.channel, 20)?.toUpperCase() ?? "";
  if (!PAYMENT_CHANNELS.includes(channel as PaymentChannel)) {
    return jsonError(400, "channel must be MTN_MOMO, AIRTEL_MONEY, ZAMTEL or CARD");
  }

  const db = await getDb();
  const subRes = await db.query<{
    id: string;
    full_name: string;
    phone: string;
    email: string | null;
    business_id: string;
  }>(`SELECT id, full_name, phone, email, business_id FROM subscribers WHERE id = $1`, [session.sub]);
  const subscriber = subRes.rows[0];
  if (!subscriber) return jsonError(404, "Subscriber not found");

  try {
    const { intent, created } = await createPaymentIntent(db, {
      businessId: subscriber.business_id,
      subscriberId: subscriber.id,
      subscriberName: subscriber.full_name,
      subscriberPhone: subscriber.phone,
      subscriberEmail: subscriber.email,
      invoiceId: str(body.invoiceId, 64),
      amountMinor:
        body.amountMinor != null ? Math.round(Number(body.amountMinor)) : null,
      channel: channel as PaymentChannel,
      idempotencyKey: str(body.idempotencyKey, 128),
      payerPhone: str(body.payerPhone, 20),
      baseUrl: getBaseUrl(request),
    });
    return NextResponse.json({ ok: true, created, intent: publicIntent(intent) }, { status: created ? 201 : 200 });
  } catch (err) {
    if (err instanceof PaymentServiceError) return jsonError(err.status, err.message);
    const message = err instanceof Error ? err.message : "Payment gateway error";
    return jsonError(502, message);
  }
}