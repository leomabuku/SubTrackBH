import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";

export const dynamic = "force-dynamic";

export async function PUT(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<{
    name?: string;
    description?: string;
    amountMinor?: number;
    billingCycleDays?: number;
    allowedDevices?: number;
    extraDeviceFeeMinor?: number;
    isActive?: boolean;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const db = await getDb();
  const existing = await db.query<{ id: string }>(
    `SELECT id FROM plans WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  if (!existing.rows[0]) return jsonError(404, "Plan not found");

  const sets: string[] = [];
  const params: unknown[] = [];
  const add = (clause: string, value: unknown) => {
    params.push(value);
    sets.push(`${clause} = $${params.length + 1}`);
  };

  if (body.name !== undefined) {
    const name = str(body.name, 80);
    if (!name) return jsonError(400, "Plan name cannot be empty");
    add("name", name);
  }
  if (body.description !== undefined) add("description", str(body.description, 300));
  if (body.amountMinor !== undefined) {
    const amountMinor = Math.round(Number(body.amountMinor));
    if (!Number.isFinite(amountMinor) || amountMinor < 100 || amountMinor > 10_000_00) {
      return jsonError(400, "Amount must be between K1.00 and K100,000.00");
    }
    add("amount_minor", amountMinor);
  }
  if (body.billingCycleDays !== undefined) {
    const cycleDays = Math.round(Number(body.billingCycleDays));
    if (!Number.isFinite(cycleDays) || cycleDays < 1 || cycleDays > 366) {
      return jsonError(400, "Billing cycle must be 1-366 days");
    }
    add("billing_cycle_days", cycleDays);
  }
  if (body.allowedDevices !== undefined) {
    add("allowed_devices", Math.max(1, Math.round(Number(body.allowedDevices))));
  }
  if (body.extraDeviceFeeMinor !== undefined) {
    add("extra_device_fee_minor", Math.max(0, Math.round(Number(body.extraDeviceFeeMinor))));
  }
  if (body.isActive !== undefined) add("is_active", Boolean(body.isActive));

  if (sets.length === 0) return jsonError(400, "No changes supplied");
  await db.query(`UPDATE plans SET ${sets.join(", ")} WHERE id = $1`, [id, ...params]);
  return NextResponse.json({ ok: true });
}

/** Deactivates a plan (plans are never hard-deleted so history stays intact). */
export async function DELETE(_request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;
  const db = await getDb();
  const res = await db.query(
    `UPDATE plans SET is_active = FALSE WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  if (res.rowCount === 0) return jsonError(404, "Plan not found");
  return NextResponse.json({ ok: true });
}