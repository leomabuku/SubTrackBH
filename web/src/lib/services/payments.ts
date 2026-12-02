import type { DbClient } from "../db";
import { newCompanyRef, newId, nowIso } from "../ids";
import {
  DpoGateway,
  SimulatedGateway,
  PAYMENT_CHANNELS,
  type PaymentChannel,
  type VerifyOutcome,
  type VerifyResult,
} from "../gateway";

export interface IntentRow {
  id: string;
  business_id: string;
  subscriber_id: string;
  invoice_id: string | null;
  amount_minor: number;
  currency: string;
  channel: string;
  status: string;
  provider: string;
  provider_token: string | null;
  provider_ref: string | null;
  company_ref: string;
  checkout_url: string | null;
  payer_phone: string | null;
  failure_reason: string | null;
  fee_minor: number;
  idempotency_key: string | null;
  created_at: string;
  updated_at: string;
  completed_at: string | null;
}

const TERMINAL_STATUSES = new Set(["SUCCESSFUL", "FAILED", "CANCELLED", "EXPIRED"]);

export class PaymentServiceError extends Error {
  readonly status: number;
  constructor(message: string, status = 400) {
    super(message);
    this.name = "PaymentServiceError";
    this.status = status;
  }
}

const CHANNEL_TO_METHOD: Record<string, string> = {
  MTN_MOMO: "MTN_MOMO",
  AIRTEL_MONEY: "AIRTEL_MONEY",
  ZAMTEL: "ZAMTEL",
  CARD: "CARD",
};

/** Total still outstanding on an invoice (confirmed payments subtracted). */
export async function invoiceOutstanding(db: DbClient, invoiceId: string): Promise<number> {
  const { rows } = await db.query<{ total: number }>(
    `SELECT COALESCE(SUM(amount_minor), 0)::int AS total
     FROM payments
     WHERE invoice_id = $1 AND status = 'CONFIRMED'`,
    [invoiceId]
  );
  const paid = Number(rows[0]?.total ?? 0);
  const inv = await db.query<{ amount_minor: number }>(
    `SELECT amount_minor FROM invoices WHERE id = $1`,
    [invoiceId]
  );
  if (!inv.rows[0]) throw new PaymentServiceError("Invoice not found", 404);
  return Math.max(0, inv.rows[0].amount_minor - paid);
}

/** Sum of UNPAID/PARTIALLY_PAID invoices for a subscriber. */
export async function subscriberOutstanding(db: DbClient, subscriberId: string): Promise<number> {
  const { rows } = await db.query<{ total: number }>(
    `SELECT COALESCE(SUM(amount_minor), 0)::int AS total
     FROM invoices
     WHERE subscriber_id = $1 AND status IN ('UNPAID', 'PARTIALLY_PAID')`,
    [subscriberId]
  );
  return Number(rows[0]?.total ?? 0);
}

export interface CreateIntentInput {
  businessId: string;
  subscriberId: string;
  subscriberName: string;
  subscriberPhone: string;
  subscriberEmail?: string | null;
  invoiceId?: string | null;
  amountMinor?: number | null;
  channel: PaymentChannel;
  idempotencyKey?: string | null;
  payerPhone?: string | null;
  baseUrl?: string;
}

/**
 * Creates a payment intent and asks the configured gateway for a checkout.
 * The intent stays PENDING until a webhook / return / simulation settles it.
 */
export async function createPaymentIntent(
  db: DbClient,
  input: CreateIntentInput
): Promise<{ intent: IntentRow; created: boolean }> {
  if (!PAYMENT_CHANNELS.includes(input.channel)) {
    throw new PaymentServiceError("Unsupported payment channel");
  }

  if (input.idempotencyKey) {
    const existing = await db.query<IntentRow>(
      `SELECT * FROM payment_intents WHERE idempotency_key = $1`,
      [input.idempotencyKey]
    );
    if (existing.rows[0]) return { intent: existing.rows[0], created: false };
  }

  let amountMinor = input.amountMinor ?? 0;
  if (input.invoiceId) {
    const inv = await db.query<{ id: string; subscriber_id: string; status: string }>(
      `SELECT id, subscriber_id, status FROM invoices WHERE id = $1`,
      [input.invoiceId]
    );
    if (!inv.rows[0] || inv.rows[0].subscriber_id !== input.subscriberId) {
      throw new PaymentServiceError("Invoice not found for this subscriber", 404);
    }
    if (amountMinor <= 0) {
      amountMinor = await invoiceOutstanding(db, input.invoiceId);
    }
  }
  if (!Number.isFinite(amountMinor) || amountMinor <= 0 || amountMinor > 100_000_00) {
    throw new PaymentServiceError("Amount must be between K0.01 and K100,000.00");
  }

  // Ask the gateway to create the transaction BEFORE persisting, so failed
  // gateway calls do not leave orphan intents behind.
  const gateway =
    process.env.PAYMENT_MODE?.trim().toLowerCase() === "dpo"
      ? new DpoGateway()
      : new SimulatedGateway();
  const companyRef = newCompanyRef();
  const gw = await gateway.createIntent(
    {
      companyRef,
      amountMinor,
      currency: "ZMW",
      channel: input.channel,
      subscriberName: input.subscriberName,
      subscriberPhone: input.subscriberPhone,
      subscriberEmail: input.subscriberEmail ?? null,
    },
    input.baseUrl
  );

  const now = nowIso();
  const id = newId("pi");
  await db.query(
    `INSERT INTO payment_intents (
       id, business_id, subscriber_id, invoice_id, amount_minor, currency, channel,
       status, provider, provider_token, provider_ref, company_ref, checkout_url,
       payer_phone, failure_reason, fee_minor, idempotency_key,
       created_at, updated_at, completed_at
     ) VALUES ($1,$2,$3,$4,$5,'ZMW',$6,'PENDING',$7,$8,$9,$10,$11,$12,NULL,0,$13,$14,$14,NULL)`,
    [
      id,
      input.businessId,
      input.subscriberId,
      input.invoiceId ?? null,
      amountMinor,
      input.channel,
      gateway.name,
      gw.providerToken,
      gw.providerRef,
      companyRef,
      gw.checkoutUrl,
      input.payerPhone ?? null,
      input.idempotencyKey ?? null,
      now,
    ]
  );

  const saved = await db.query<IntentRow>(`SELECT * FROM payment_intents WHERE id = $1`, [id]);
  return { intent: saved.rows[0], created: true };
}

export interface SettleInput {
  outcome: VerifyOutcome;
  amountMinor?: number;
  currency?: string;
  feeMinor?: number;
  providerTransactionId?: string;
  payerPhone?: string;
  cardLast4?: string;
  reason?: string;
  raw?: string;
}

/**
 * The single confirmation pipeline. Idempotent: terminal intents are returned
 * unchanged. On success it records the payment, issues a receipt, refreshes
 * the invoice status, and notifies the subscriber — exactly the flow the
 * Android apps reserve for backend-confirmed payments.
 */
export async function settleIntent(
  db: DbClient,
  intentId: string,
  input: SettleInput
): Promise<IntentRow> {
  const res = await db.query<IntentRow>(`SELECT * FROM payment_intents WHERE id = $1`, [intentId]);
  let intent = res.rows[0];
  if (!intent) throw new PaymentServiceError("Payment intent not found", 404);
  if (TERMINAL_STATUSES.has(intent.status)) return intent;

  const now = nowIso();

  if (input.outcome === "paid" || input.outcome === "authorized") {
    if (
      input.amountMinor != null &&
      input.amountMinor > 0 &&
      input.amountMinor !== intent.amount_minor
    ) {
      intent = await updateIntent(db, intent.id, {
        status: "REVIEW_REQUIRED",
        failure_reason: `Provider reported amount ${input.amountMinor} != intent ${intent.amount_minor}`,
        providerTransactionId: input.providerTransactionId,
      });
      return intent;
    }
    if (input.currency && input.currency.toUpperCase() !== intent.currency.toUpperCase()) {
      intent = await updateIntent(db, intent.id, {
        status: "REVIEW_REQUIRED",
        failure_reason: `Provider reported currency ${input.currency} != ${intent.currency}`,
        providerTransactionId: input.providerTransactionId,
      });
      return intent;
    }

    const paymentId = newId("pay");
    const method = CHANNEL_TO_METHOD[intent.channel] ?? "OTHER";
    await db.query(
      `INSERT INTO payments (
         id, business_id, subscriber_id, invoice_id, amount_minor, currency, method,
         status, reference, gateway_intent_id, recorded_by, notes, paid_at, created_at
       ) VALUES ($1,$2,$3,$4,$5,'ZMW',$6,'CONFIRMED',$7,$8,'SUBSCRIBER_ONLINE',$9,$10,$10)`,
      [
        paymentId,
        intent.business_id,
        intent.subscriber_id,
        intent.invoice_id,
        intent.amount_minor,
        method,
        input.providerTransactionId ?? null,
        intent.id,
        input.cardLast4 ? `card last4 ${input.cardLast4}` : input.payerPhone ? `paid via ${input.payerPhone}` : null,
        now,
      ]
    );

    const receiptNumber = await nextDocumentNumberSafe(db, intent.business_id);
    await db.query(
      `INSERT INTO receipts (id, business_id, payment_id, number, amount_minor, issued_at, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$6)`,
      [newId("rcp"), intent.business_id, paymentId, receiptNumber, intent.amount_minor, now]
    );

    if (intent.invoice_id) {
      await refreshInvoiceStatus(db, intent.invoice_id);
    }

    await db.query(
      `INSERT INTO notifications (id, business_id, subscriber_id, title, body, kind, read_at, created_at)
       VALUES ($1,$2,$3,$4,$5,'PAYMENT',NULL,$6)`,
      [
        newId("ntf"),
        intent.business_id,
        intent.subscriber_id,
        "Payment received",
        `We received your payment of K${(intent.amount_minor / 100).toFixed(2)} (ref ${intent.company_ref}). Receipt ${receiptNumber} is available in your portal.`,
        now,
      ]
    );

    intent = await updateIntent(db, intent.id, {
      status: "SUCCESSFUL",
      failure_reason: null,
      providerTransactionId: input.providerTransactionId,
      feeMinor: input.feeMinor ?? 0,
      payerPhone: input.payerPhone ?? intent.payer_phone,
      completedAt: now,
    });
    return intent;
  }

  if (input.outcome === "review_required") {
    return updateIntent(db, intent.id, {
      status: "REVIEW_REQUIRED",
      failure_reason: input.reason ?? "Requires manual review",
      providerTransactionId: input.providerTransactionId,
    });
  }
  if (input.outcome === "failed") {
    return updateIntent(db, intent.id, {
      status: "FAILED",
      failure_reason: input.reason ?? "Payment failed",
      providerTransactionId: input.providerTransactionId,
      completedAt: now,
    });
  }
  if (input.outcome === "cancelled") {
    return updateIntent(db, intent.id, {
      status: "CANCELLED",
      failure_reason: input.reason ?? "Cancelled by payer",
      completedAt: now,
    });
  }
  if (input.outcome === "expired") {
    return updateIntent(db, intent.id, {
      status: "EXPIRED",
      failure_reason: input.reason ?? "Payment time limit passed",
      completedAt: now,
    });
  }
  // pending / unknown -> stays PENDING
  return intent;
}

export function verifyResultToSettleInput(verify: VerifyResult): SettleInput {
  return {
    outcome: verify.outcome,
    amountMinor: verify.amountMinor,
    currency: verify.currency,
    feeMinor: verify.feeMinor,
    providerTransactionId: verify.providerTransactionId,
    payerPhone: verify.payerPhone,
    cardLast4: verify.cardLast4,
    reason: verify.outcome === "unknown" ? "Provider verification returned an unknown result" : undefined,
    raw: verify.raw,
  };
}

/**
 * Server-side verification against the provider that owns the intent.
 * DPO callbacks are not signed, so this is the source of truth before any
 * payment is confirmed.
 */
export async function reverifyIntent(db: DbClient, intentId: string): Promise<IntentRow> {
  const res = await db.query<IntentRow>(`SELECT * FROM payment_intents WHERE id = $1`, [intentId]);
  const intent = res.rows[0];
  if (!intent) throw new PaymentServiceError("Payment intent not found", 404);
  if (TERMINAL_STATUSES.has(intent.status)) return intent;

  if (intent.provider === "DPO") {
    const gateway = new DpoGateway();
    if (!gateway.isConfigured()) {
      return updateIntent(db, intent.id, {
        failure_reason: "Cannot verify: DPO gateway is not configured on this server",
      });
    }
    const verify = await gateway.verify({
      providerToken: intent.provider_token,
      companyRef: intent.company_ref,
    });
    return settleIntent(db, intent.id, verifyResultToSettleInput(verify));
  }

  // Simulated intents are settled by the authenticated internal checkout.
  return intent;
}

export async function refreshInvoiceStatus(db: DbClient, invoiceId: string): Promise<string> {
  const inv = await db.query<{ amount_minor: number; status: string }>(
    `SELECT amount_minor, status FROM invoices WHERE id = $1`,
    [invoiceId]
  );
  if (!inv.rows[0]) return "UNPAID";
  if (inv.rows[0].status === "VOID") return "VOID";
  const outstanding = await invoiceOutstanding(db, invoiceId);
  const paidMinor = inv.rows[0].amount_minor - outstanding;
  const status = outstanding <= 0 ? "PAID" : paidMinor > 0 ? "PARTIALLY_PAID" : "UNPAID";
  await db.query(`UPDATE invoices SET status = $2 WHERE id = $1`, [invoiceId, status]);
  return status;
}

async function nextDocumentNumberSafe(db: DbClient, businessId: string): Promise<string> {
  const { nextDocumentNumber } = await import("./numbering");
  return nextDocumentNumber(db, businessId, "RCP");
}

async function updateIntent(
  db: DbClient,
  id: string,
  patch: {
    status?: string;
    failure_reason?: string | null;
    providerTransactionId?: string | null;
    feeMinor?: number;
    payerPhone?: string | null;
    completedAt?: string | null;
  }
): Promise<IntentRow> {
  await db.query(
    `UPDATE payment_intents
     SET status = COALESCE($2, status),
         failure_reason = CASE WHEN $3::boolean THEN $4 ELSE failure_reason END,
         provider_ref = COALESCE($5, provider_ref),
         fee_minor = COALESCE($6, fee_minor),
         payer_phone = COALESCE($7, payer_phone),
         completed_at = COALESCE($8, completed_at),
         updated_at = $9
     WHERE id = $1`,
    [
      id,
      patch.status ?? null,
      patch.failure_reason !== undefined,
      patch.failure_reason ?? null,
      patch.providerTransactionId ?? null,
      patch.feeMinor ?? null,
      patch.payerPhone ?? null,
      patch.completedAt ?? null,
      nowIso(),
    ]
  );
  const res = await db.query<IntentRow>(`SELECT * FROM payment_intents WHERE id = $1`, [id]);
  return res.rows[0];
}