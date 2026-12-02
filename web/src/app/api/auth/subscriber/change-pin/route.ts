import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireSubscriber } from "@/lib/auth/guard";
import { hashPin, validatePinFormat, verifyPin } from "@/lib/auth/pin";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{ currentPin?: string; newPin?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const currentPin = typeof body.currentPin === "string" ? body.currentPin.trim() : "";
  const newPin = typeof body.newPin === "string" ? body.newPin.trim() : "";

  const pinError = validatePinFormat(newPin);
  if (pinError) return jsonError(400, pinError);
  if (newPin === currentPin) return jsonError(400, "New PIN must be different from the current PIN");

  const db = await getDb();
  const res = await db.query<{ id: string; pin_hash: string; pin_change_required: boolean }>(
    `SELECT id, pin_hash, pin_change_required FROM subscribers WHERE id = $1`,
    [session.sub]
  );
  const subscriber = res.rows[0];
  if (!subscriber) return jsonError(404, "Subscriber not found");
  if (!verifyPin(currentPin, subscriber.pin_hash)) {
    return jsonError(401, "Current PIN is incorrect");
  }

  await db.query(
    `UPDATE subscribers
     SET pin_hash = $2, pin_change_required = FALSE, updated_at = $3
     WHERE id = $1`,
    [subscriber.id, hashPin(newPin), new Date().toISOString()]
  );
  return NextResponse.json({ ok: true });
}