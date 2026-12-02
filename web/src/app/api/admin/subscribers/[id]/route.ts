import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { normalizePhone } from "@/lib/auth/phone";
import { nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

const VALID_STATUSES = new Set(["ACTIVE", "SUSPENDED", "ARCHIVED"]);

export async function PUT(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<Record<string, unknown>>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const db = await getDb();
  const existing = await db.query<{ id: string }>(
    `SELECT id FROM subscribers WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  if (!existing.rows[0]) return jsonError(404, "Subscriber not found");

  // $1 is reserved for the subscriber id in the WHERE clause.
  const sets: string[] = [];
  const params: unknown[] = [];
  const add = (clause: string, value: unknown) => {
    params.push(value);
    sets.push(`${clause} = $${params.length + 1}`);
  };

  if (body.fullName !== undefined) {
    const name = str(body.fullName, 120);
    if (!name) return jsonError(400, "Full name cannot be empty");
    add("full_name", name);
  }
  if (body.phone !== undefined) {
    const phone = normalizePhone(body.phone);
    if (!phone) return jsonError(400, "A valid phone number is required");
    const dup = await db.query<{ id: string }>(
      `SELECT id FROM subscribers WHERE business_id = $1 AND phone = $2 AND id <> $3`,
      [session.businessId, phone, id]
    );
    if (dup.rows[0]) return jsonError(409, "Another subscriber already uses this phone number");
    add("phone", phone);
  }
  if (body.phoneAlt !== undefined) add("phone_alt", normalizePhone(body.phoneAlt));
  if (body.email !== undefined) add("email", str(body.email, 200));
  if (body.roomId !== undefined) add("room_id", str(body.roomId, 64));
  if (body.planId !== undefined) add("plan_id", str(body.planId, 64));
  if (body.notes !== undefined) add("notes", str(body.notes, 1000));
  if (body.status !== undefined) {
    const status = str(body.status, 20);
    if (!status || !VALID_STATUSES.has(status)) {
      return jsonError(400, "Status must be ACTIVE, SUSPENDED or ARCHIVED");
    }
    add("status", status);
  }

  if (sets.length === 0) return jsonError(400, "No changes supplied");
  add("updated_at", nowIso());

  await db.query(`UPDATE subscribers SET ${sets.join(", ")} WHERE id = $1`, [id, ...params]);
  return NextResponse.json({ ok: true });
}