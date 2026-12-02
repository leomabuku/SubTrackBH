import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    name?: string;
    description?: string;
    amountMinor?: number;
    billingCycleDays?: number;
    allowedDevices?: number;
    extraDeviceFeeMinor?: number;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const name = str(body.name, 80);
  if (!name) return jsonError(400, "Plan name is required");
  const amountMinor = Math.round(Number(body.amountMinor));
  if (!Number.isFinite(amountMinor) || amountMinor < 100 || amountMinor > 10_000_00) {
    return jsonError(400, "Amount must be between K1.00 and K100,000.00");
  }
  const cycleDays = Math.round(Number(body.billingCycleDays ?? 30));
  if (!Number.isFinite(cycleDays) || cycleDays < 1 || cycleDays > 366) {
    return jsonError(400, "Billing cycle must be 1-366 days");
  }

  const db = await getDb();
  const id = newId("pl");
  await db.query(
    `INSERT INTO plans (id, business_id, name, description, amount_minor, billing_cycle_days, allowed_devices, extra_device_fee_minor, is_active, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,$8,TRUE,$9)`,
    [
      id,
      session.businessId,
      name,
      str(body.description, 300),
      amountMinor,
      cycleDays,
      Math.max(1, Math.round(Number(body.allowedDevices ?? 1))),
      Math.max(0, Math.round(Number(body.extraDeviceFeeMinor ?? 0))),
      nowIso(),
    ]
  );
  return NextResponse.json({ ok: true, id }, { status: 201 });
}