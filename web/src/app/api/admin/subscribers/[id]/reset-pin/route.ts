import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin } from "@/lib/auth/guard";
import { hashPin, validatePinFormat } from "@/lib/auth/pin";
import { nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

/** Resets a subscriber's PIN and forces a change at next login. */
export async function POST(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<{ newPin?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");
  const pinError = validatePinFormat(body.newPin);
  if (pinError) return jsonError(400, pinError);

  const db = await getDb();
  const res = await db.query(
    `UPDATE subscribers
     SET pin_hash = $3, pin_change_required = TRUE, updated_at = $4
     WHERE id = $1 AND business_id = $2`,
    [id, session.businessId, hashPin(body.newPin as string), nowIso()]
  );
  if (res.rowCount === 0) return jsonError(404, "Subscriber not found");
  return NextResponse.json({ ok: true });
}