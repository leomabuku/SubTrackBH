import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, requireSubscriber } from "@/lib/auth/guard";
import { nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

export async function POST(_request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const db = await getDb();
  await db.query(
    `UPDATE notifications SET read_at = $3 WHERE id = $1 AND subscriber_id = $2 AND read_at IS NULL`,
    [id, session.sub, nowIso()]
  );
  return NextResponse.json({ ok: true });
}