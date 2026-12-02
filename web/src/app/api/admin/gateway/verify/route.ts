import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { reverifyIntent } from "@/lib/services/payments";

export const dynamic = "force-dynamic";

/**
 * Admin-triggered server-side verification of a payment intent against the
 * provider (DPO verifyToken). Used for intents stuck in PENDING and as the
 * safety net for unsigned provider callbacks.
 */
export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{ intentId?: string }>(request);
  const intentId = str(body?.intentId, 64);
  if (!intentId) return jsonError(400, "intentId is required");

  const db = await getDb();
  try {
    const intent = await reverifyIntent(db, intentId);
    return NextResponse.json({
      ok: true,
      intent: {
        id: intent.id,
        companyRef: intent.company_ref,
        status: intent.status,
        provider: intent.provider,
        amountMinor: intent.amount_minor,
        failureReason: intent.failure_reason,
      },
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Verification failed";
    return jsonError(502, message);
  }
}