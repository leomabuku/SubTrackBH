import type { IntentRow } from "@/lib/services/payments";

/**
 * Shared serialiser for payment intents returned to clients.
 * (Kept in a separate module — Next.js route files may only export handlers
 * and route config, not arbitrary helpers.)
 */
export function publicIntent(row: IntentRow) {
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