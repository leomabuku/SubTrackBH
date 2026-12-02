import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireSubscriber, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

const VALID_KINDS = new Set(["GENERAL", "INTERNET_DOWN", "RECONNECTION", "DEVICE_CHANGE", "PAYMENT_PROOF"]);

export async function POST(request: Request) {
  const session = await requireSubscriber();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{ kind?: string; subject?: string; body?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const kind = str(body.kind, 30)?.toUpperCase() ?? "GENERAL";
  if (!VALID_KINDS.has(kind)) return jsonError(400, "Unsupported ticket type");
  const subject = str(body.subject, 160);
  if (!subject || subject.length < 3) return jsonError(400, "Subject is required (min 3 characters)");

  const db = await getDb();
  const id = newId("tkt");
  const now = nowIso();
  await db.query(
    `INSERT INTO support_tickets (id, business_id, subscriber_id, kind, subject, body, status, created_at, updated_at)
     VALUES ($1,$2,$3,$4,$5,$6,'OPEN',$7,$7)`,
    [id, session.businessId, session.sub, kind, subject, str(body.body, 2000), now]
  );
  return NextResponse.json({ ok: true, id }, { status: 201 });
}