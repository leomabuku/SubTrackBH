import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{ name?: string; capacity?: number; notes?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const name = str(body.name, 80);
  if (!name) return jsonError(400, "Room name is required");

  const db = await getDb();
  const id = newId("rm");
  await db.query(
    `INSERT INTO rooms (id, business_id, name, capacity, notes, is_active, created_at)
     VALUES ($1,$2,$3,$4,$5,TRUE,$6)`,
    [
      id,
      session.businessId,
      name,
      Math.max(1, Math.round(Number(body.capacity ?? 1))),
      str(body.notes, 300),
      nowIso(),
    ]
  );
  return NextResponse.json({ ok: true, id }, { status: 201 });
}