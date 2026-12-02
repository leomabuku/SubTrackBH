import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, requireSubscriber } from "@/lib/auth/guard";

export const dynamic = "force-dynamic";

/** Self-service: a signed-in subscriber detaches their Google account. */
export async function POST() {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;

  const db = await getDb();
  await db.query(
    `UPDATE subscribers SET google_sub = NULL, updated_at = $2 WHERE id = $1`,
    [session.sub, new Date().toISOString()]
  );
  return NextResponse.json({ ok: true });
}