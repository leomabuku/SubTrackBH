import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireSubscriber, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";
import { settleIntent, type IntentRow } from "@/lib/services/payments";
import { publicIntent } from "@/lib/services/public-intent";
import type { VerifyOutcome } from "@/lib/gateway";

export const dynamic = "force-dynamic";

/**
 * Settles a SIMULATED-gateway intent from the built-in test checkout page.
 * Only available for intents whose provider is SIMULATED, only by the owning
 * subscriber, and it flows through the exact same confirmation pipeline as a
 * real provider webhook (log event -> verify outcome -> payment/receipt).
 */
export async function POST(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<{ outcome?: string; payerPhone?: string; cardLast4?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const outcomeRaw = str(body.outcome, 20)?.toLowerCase() ?? "";
  const outcomeMap: Record<string, { outcome: VerifyOutcome; reason?: string }> = {
    success: { outcome: "paid" },
    fail: { outcome: "failed", reason: "Simulated provider decline" },
    cancel: { outcome: "cancelled", reason: "Cancelled at simulated checkout" },
  };
  const mapped = outcomeMap[outcomeRaw];
  if (!mapped) return jsonError(400, "outcome must be success, fail or cancel");

  const db = await getDb();
  const res = await db.query<IntentRow>(
    `SELECT * FROM payment_intents WHERE id = $1 OR company_ref = $1`,
    [id]
  );
  const intent = res.rows[0];
  if (!intent) return jsonError(404, "Payment intent not found");
  if (intent.subscriber_id !== session.sub) return jsonError(403, "This payment belongs to another subscriber");
  if (intent.provider !== "SIMULATED") {
    return jsonError(400, "This intent belongs to a live gateway — use the provider checkout");
  }
  if (intent.status !== "PENDING") {
    return jsonError(409, `Intent is already ${intent.status}`);
  }

  const now = nowIso();
  await db.query(
    `INSERT INTO webhook_logs (id, provider, event_key, company_ref, payload, signature_valid, processed, outcome, intent_id, received_at)
     VALUES ($1,'SIMULATED',$2,$3,$4,TRUE,FALSE,NULL,$5,$6)`,
    [
      newId("whl"),
      `${intent.company_ref}:${outcomeRaw}:${Math.floor(Date.now() / 60_000)}`,
      intent.company_ref,
      JSON.stringify({
        source: "simulated-checkout",
        outcome: outcomeRaw,
        payerPhone: str(body.payerPhone, 20),
        cardLast4: str(body.cardLast4, 4),
      }),
      intent.id,
      now,
    ]
  );

  const settled = await settleIntent(db, intent.id, {
    outcome: mapped.outcome,
    reason: mapped.reason,
    payerPhone: str(body.payerPhone, 20) ?? undefined,
    cardLast4: str(body.cardLast4, 4) ?? undefined,
  });

  await db.query(
    `UPDATE webhook_logs SET processed = TRUE, outcome = $2 WHERE intent_id = $1 AND provider = 'SIMULATED' AND processed = FALSE`,
    [intent.id, settled.status]
  );

  return NextResponse.json({ ok: true, intent: publicIntent(settled) });
}