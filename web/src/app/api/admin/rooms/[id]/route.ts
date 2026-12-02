import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";

export const dynamic = "force-dynamic";

export async function PUT(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<{ name?: string; capacity?: number; notes?: string; isActive?: boolean }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const db = await getDb();
  const existing = await db.query<{ id: string }>(
    `SELECT id FROM rooms WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  if (!existing.rows[0]) return jsonError(404, "Room not found");

  const sets: string[] = [];
  const params: unknown[] = [];
  const add = (clause: string, value: unknown) => {
    params.push(value);
    sets.push(`${clause} = $${params.length + 1}`);
  };

  if (body.name !== undefined) {
    const name = str(body.name, 80);
    if (!name) return jsonError(400, "Room name cannot be empty");
    add("name", name);
  }
  if (body.capacity !== undefined) add("capacity", Math.max(1, Math.round(Number(body.capacity))));
  if (body.notes !== undefined) add("notes", str(body.notes, 300));
  if (body.isActive !== undefined) add("is_active", Boolean(body.isActive));

  if (sets.length === 0) return jsonError(400, "No changes supplied");
  await db.query(`UPDATE rooms SET ${sets.join(", ")} WHERE id = $1`, [id, ...params]);
  return NextResponse.json({ ok: true });
}

export async function DELETE(_request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;
  const db = await getDb();
  const res = await db.query(
    `UPDATE rooms SET is_active = FALSE WHERE id = $1 AND business_id = $2`,
    [id, session.businessId]
  );
  if (res.rowCount === 0) return jsonError(404, "Room not found");
  return NextResponse.json({ ok: true });
}