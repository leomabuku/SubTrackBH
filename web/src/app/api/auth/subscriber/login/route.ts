import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, readJson } from "@/lib/auth/guard";
import { hashPin, needsPinUpgrade, verifyPin } from "@/lib/auth/pin";
import { normalizePhone } from "@/lib/auth/phone";
import {
  SESSION_MAX_AGE_SECONDS,
  SUBSCRIBER_COOKIE,
  signSession,
} from "@/lib/auth/session";

export const dynamic = "force-dynamic";

const MAX_FAILURES = 5;
const LOCK_MINUTES = 15;

export async function POST(request: Request) {
  const body = await readJson<{ phone?: string; pin?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const phone = normalizePhone(body.phone);
  const pin = typeof body.pin === "string" ? body.pin.trim() : "";
  if (!phone) return jsonError(400, "Enter a valid phone number");
  if (!pin) return jsonError(400, "Enter your PIN");

  const db = await getDb();
  const res = await db.query<{
    id: string;
    business_id: string;
    full_name: string;
    status: string;
    pin_hash: string;
    pin_change_required: boolean;
    login_failures: number;
    locked_until: string | null;
  }>(
    `SELECT id, business_id, full_name, status, pin_hash, pin_change_required,
            login_failures, locked_until
     FROM subscribers WHERE phone = $1`,
    [phone]
  );
  const subscriber = res.rows[0];
  const notFound = jsonError(401, "Invalid phone number or PIN");
  if (!subscriber) return notFound;

  if (subscriber.locked_until && subscriber.locked_until > new Date().toISOString()) {
    return jsonError(423, "Too many failed attempts. Account is temporarily locked — try again in 15 minutes.");
  }
  if (subscriber.status === "ARCHIVED") {
    return jsonError(403, "This account is archived. Please contact the office.");
  }

  if (!verifyPin(pin, subscriber.pin_hash)) {
    const failures = (subscriber.login_failures ?? 0) + 1;
    const lock = failures >= MAX_FAILURES;
    await db.query(
      `UPDATE subscribers
       SET login_failures = $2,
           locked_until = $3,
           updated_at = $4
       WHERE id = $1`,
      [
        subscriber.id,
        lock ? 0 : failures,
        lock ? new Date(Date.now() + LOCK_MINUTES * 60_000).toISOString() : null,
        new Date().toISOString(),
      ]
    );
    if (lock) {
      return jsonError(423, "Too many failed attempts. Account is temporarily locked for 15 minutes.");
    }
    return jsonError(401, `Invalid phone number or PIN (${MAX_FAILURES - failures} attempts left)`);
  }

  // Successful login clears the failure counters and transparently upgrades
  // legacy Android PIN hash formats to the web platform's PBKDF2 format.
  const pinHash = needsPinUpgrade(subscriber.pin_hash) ? hashPin(pin) : subscriber.pin_hash;
  await db.query(
    `UPDATE subscribers
     SET login_failures = 0, locked_until = NULL, pin_hash = $2, updated_at = $3
     WHERE id = $1`,
    [subscriber.id, pinHash, new Date().toISOString()]
  );

  const token = await signSession({
    sub: subscriber.id,
    role: "subscriber",
    businessId: subscriber.business_id,
    name: subscriber.full_name,
  });
  const response = NextResponse.json({
    ok: true,
    name: subscriber.full_name,
    pinChangeRequired: Boolean(subscriber.pin_change_required),
  });
  response.cookies.set(SUBSCRIBER_COOKIE, token, {
    httpOnly: true,
    sameSite: "lax",
    secure: process.env.NODE_ENV === "production",
    path: "/",
    maxAge: SESSION_MAX_AGE_SECONDS,
  });
  return response;
}