import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, jsonError, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { getBaseUrl } from "@/lib/app-url";
import { newId, nowIso } from "@/lib/ids";
import {
  createPaymentIntent,
  PaymentServiceError,
  settleIntent,
  type IntentRow,
} from "@/lib/services/payments";
import { publicIntent } from "@/lib/services/public-intent";
import { PAYMENT_CHANNELS, type PaymentChannel, type VerifyOutcome } from "@/lib/gateway";

export const dynamic = "force-dynamic";

/**
 * Payment playground (admin).
 *
 * Exercises the real payment pipeline end to end while DPO merchant
 * credentials are still pending: create an intent, run it through the
 * simulated checkout, settle it, and read back the chain the settlement
 * produced (webhook log -> payment -> receipt -> invoice -> subscription
 * window).
 *
 * It deliberately does NOT reimplement anything: intents are created with the
 * same createPaymentIntent() the subscriber portal uses, and settling goes
 * through the same settleIntent() the provider webhook calls. When PAYMENT_MODE
 * flips to "dpo" the only thing that changes is which gateway object answers.
 */

/** Recent playground activity for this business. */
export async function GET() {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const db = await getDb();
  const res = await db.query<IntentRow & { full_name: string }>(
    `SELECT i.*, s.full_name
     FROM payment_intents i
     JOIN subscribers s ON s.id = i.subscriber_id
     WHERE i.business_id = $1
     ORDER BY i.created_at DESC
     LIMIT 25`,
    [session.businessId]
  );

  return NextResponse.json({
    ok: true,
    paymentMode: process.env.PAYMENT_MODE?.trim().toLowerCase() === "dpo" ? "dpo" : "simulated",
    intents: res.rows.map((r) => ({ ...publicIntent(r), subscriberName: r.full_name })),
  });
}

/**
 * { action: "start",  subscriberId, channel, amountMinor?, invoiceId? }
 * { action: "settle", intentId, outcome: "success"|"fail"|"cancel", payerPhone?, cardLast4? }
 * { action: "renew",  subscriberId }
 */
export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    action?: string;
    subscriberId?: string;
    channel?: string;
    amountMinor?: number;
    invoiceId?: string | null;
    intentId?: string;
    outcome?: string;
    payerPhone?: string;
    cardLast4?: string;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const db = await getDb();
  const action = str(body.action, 20)?.toLowerCase() ?? "";

  if (action === "start") {
    const subscriberId = str(body.subscriberId, 64);
    if (!subscriberId) return jsonError(400, "subscriberId is required");

    const channel = str(body.channel, 20)?.toUpperCase() ?? "MTN_MOMO";
    if (!PAYMENT_CHANNELS.includes(channel as PaymentChannel)) {
      return jsonError(400, "channel must be MTN_MOMO, AIRTEL_MONEY, ZAMTEL or CARD");
    }

    const subRes = await db.query<{ id: string; full_name: string; phone: string; email: string | null }>(
      `SELECT id, full_name, phone, email FROM subscribers WHERE id = $1 AND business_id = $2`,
      [subscriberId, session.businessId]
    );
    const subscriber = subRes.rows[0];
    if (!subscriber) return jsonError(404, "Subscriber not found");

    const amountMinor =
      body.amountMinor != null && Number.isFinite(Number(body.amountMinor))
        ? Math.round(Number(body.amountMinor))
        : null;
    if (amountMinor != null && (amountMinor <= 0 || amountMinor > 100_000_00)) {
      return jsonError(400, "Amount must be between K0.01 and K100,000.00");
    }

    try {
      const { intent, created } = await createPaymentIntent(db, {
        businessId: session.businessId,
        subscriberId: subscriber.id,
        subscriberName: subscriber.full_name,
        subscriberPhone: subscriber.phone,
        subscriberEmail: subscriber.email,
        invoiceId: str(body.invoiceId, 64),
        amountMinor,
        channel: channel as PaymentChannel,
        idempotencyKey: `playground:${newId("pg")}`,
        payerPhone: str(body.payerPhone, 20),
        baseUrl: getBaseUrl(request),
      });
      return NextResponse.json({ ok: true, created, intent: publicIntent(intent) }, { status: 201 });
    } catch (err) {
      if (err instanceof PaymentServiceError) return jsonError(err.status, err.message);
      return jsonError(502, err instanceof Error ? err.message : "Payment gateway error");
    }
  }

  if (action === "settle") {
    const intentId = str(body.intentId, 64);
    if (!intentId) return jsonError(400, "intentId is required");

    const outcomeRaw = str(body.outcome, 20)?.toLowerCase() ?? "success";
    const outcomeMap: Record<string, { outcome: VerifyOutcome; reason?: string }> = {
      success: { outcome: "paid" },
      fail: { outcome: "failed", reason: "Playground: simulated provider decline" },
      cancel: { outcome: "cancelled", reason: "Playground: cancelled at checkout" },
      expired: { outcome: "expired", reason: "Playground: intent expired" },
    };
    const mapped = outcomeMap[outcomeRaw];
    if (!mapped) return jsonError(400, "outcome must be success, fail, cancel or expired");

    const res = await db.query<IntentRow>(
      `SELECT * FROM payment_intents WHERE id = $1 AND business_id = $2`,
      [intentId, session.businessId]
    );
    const intent = res.rows[0];
    if (!intent) return jsonError(404, "Payment intent not found");
    if (intent.provider !== "SIMULATED") {
      return jsonError(400, "This intent belongs to a live gateway — settle it from the provider");
    }
    if (intent.status !== "PENDING") {
      return jsonError(409, `Intent is already ${intent.status}`);
    }

    const now = nowIso();
    await db.query(
      `INSERT INTO webhook_logs (id, provider, event_key, company_ref, payload, signature_valid, processed, outcome, intent_id, received_at)
       VALUES ($1,'PLAYGROUND',$2,$3,$4,TRUE,FALSE,NULL,$5,$6)`,
      [
        newId("whl"),
        `${intent.company_ref}:${outcomeRaw}:${Math.floor(Date.now() / 60_000)}`,
        intent.company_ref,
        JSON.stringify({
          source: "admin-playground",
          outcome: outcomeRaw,
          payerPhone: str(body.payerPhone, 20),
          cardLast4: str(body.cardLast4, 4),
        }),
        intent.id,
        now,
      ]
    );

    try {
      const settled = await settleIntent(db, intent.id, {
        outcome: mapped.outcome,
        reason: mapped.reason,
        payerPhone: str(body.payerPhone, 20) ?? undefined,
        cardLast4: str(body.cardLast4, 4) ?? undefined,
      });
      await db.query(
        `UPDATE webhook_logs SET processed = TRUE, outcome = $2
         WHERE intent_id = $1 AND provider = 'PLAYGROUND' AND processed = FALSE`,
        [intent.id, settled.status]
      );
      return NextResponse.json({ ok: true, intent: publicIntent(settled) });
    } catch (err) {
      if (err instanceof PaymentServiceError) return jsonError(err.status, err.message);
      return jsonError(502, err instanceof Error ? err.message : "Settlement failed");
    }
  }

  return jsonError(400, "action must be start or settle");
}