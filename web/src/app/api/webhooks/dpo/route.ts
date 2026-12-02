import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { parseFlatXml } from "@/lib/gateway/xml";
import { newId, nowIso } from "@/lib/ids";
import { reverifyIntent, type IntentRow } from "@/lib/services/payments";

export const dynamic = "force-dynamic";

const OK_XML = '<?xml version="1.0" encoding="utf-8"?><API3G><Response>OK</Response></API3G>';

/**
 * DPO pushPayments webhook (server-to-server, XML).
 *
 * DPO notifies this endpoint after successful payments. The notification is
 * NOT signed, so it is only ever treated as a trigger: every event is logged,
 * matched to an intent, and then confirmed server-side via verifyToken before
 * a payment is recorded. Always answers with the DPO acknowledgement XML.
 */
export async function POST(request: Request) {
  const raw = await request.text();
  const fields = parseFlatXml(raw);

  const result = fields.Result ?? "";
  const explanation = fields.ResultExplanation ?? "";
  const transactionToken = fields.TransactionToken || fields.TransToken || "";
  const transactionRef = fields.TransactionRef || fields.TransRef || "";
  const amount = fields.TransactionAmount ?? fields.PaymentAmount ?? "";
  const currency = fields.TransactionCurrency ?? "";

  const db = await getDb();

  // Match the intent by DPO token first, then by any reference we sent/returned.
  const res = await db.query<IntentRow>(
    `SELECT * FROM payment_intents
     WHERE ($1::text <> '' AND provider_token = $1)
        OR ($2::text <> '' AND provider_ref = $2)
        OR ($3::text <> '' AND company_ref = $3)
     LIMIT 1`,
    [transactionToken, transactionRef, transactionRef]
  );
  const intent = res.rows[0];

  const now = nowIso();
  const eventKey = `${transactionToken || transactionRef}|${result}|${now.slice(0, 16)}`;
  const dup = await db.query<{ id: string }>(
    `SELECT id FROM webhook_logs WHERE provider = 'DPO' AND event_key = $1`,
    [eventKey]
  );

  let outcome: string | null = null;
  if (dup.rows[0]) {
    outcome = "duplicate";
  } else {
    const logId = newId("whl");
    await db.query(
      `INSERT INTO webhook_logs (id, provider, event_key, company_ref, payload, signature_valid, processed, outcome, intent_id, received_at)
       VALUES ($1,'DPO',$2,$3,$4,NULL,FALSE,NULL,$5,$6)`,
      [
        logId,
        eventKey,
        intent?.company_ref ?? transactionRef ?? null,
        raw.slice(0, 20_000),
        intent?.id ?? null,
        now,
      ]
    );

    if (intent) {
      try {
        // Source of truth: verifyToken against DPO before confirming.
        const settled = await reverifyIntent(db, intent.id);
        outcome = settled.status;
        await db.query(
          `UPDATE webhook_logs SET processed = TRUE, outcome = $2, intent_id = $3 WHERE id = $1`,
          [logId, settled.status, intent.id]
        );
      } catch (err) {
        outcome = `verify_error:${err instanceof Error ? err.message : "unknown"}`;
        await db.query(
          `UPDATE webhook_logs SET processed = FALSE, outcome = $2 WHERE id = $1`,
          [logId, outcome]
        );
      }
    } else {
      outcome = "unmatched";
      await db.query(
        `UPDATE webhook_logs SET processed = TRUE, outcome = $2 WHERE id = $1`,
        [logId, outcome]
      );
    }
  }

  // DPO only needs an OK acknowledgement; details are logged above.
  void amount;
  void currency;
  void explanation;
  return new NextResponse(OK_XML, {
    status: 200,
    headers: { "Content-Type": "application/xml; charset=utf-8" },
  });
}