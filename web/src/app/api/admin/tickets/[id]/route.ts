import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

const VALID_STATUSES = new Set(["OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"]);

export async function PUT(request: Request, ctx: { params: Promise<{ id: string }> }) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;
  const { id } = await ctx.params;

  const body = await readJson<{ status?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");
  const status = str(body.status, 20)?.toUpperCase() ?? "";
  if (!VALID_STATUSES.has(status)) {
    return jsonError(400, "Status must be OPEN, IN_PROGRESS, RESOLVED or CLOSED");
  }

  const db = await getDb();
  const res = await db.query(
    `UPDATE support_tickets SET status = $3, updated_at = $4
     WHERE id = $1 AND business_id = $2`,
    [id, session.businessId, status, nowIso()]
  );
  if (res.rowCount === 0) return jsonError(404, "Ticket not found");

  // Notify the subscriber when a ticket is resolved.
  if (status === "RESOLVED") {
    const ticket = await db.query<{ subscriber_id: string; subject: string }>(
      `SELECT subscriber_id, subject FROM support_tickets WHERE id = $1`,
      [id]
    );
    if (ticket.rows[0]) {
      await db.query(
        `INSERT INTO notifications (id, business_id, subscriber_id, title, body, kind, read_at, created_at)
         VALUES ($1,$2,$3,$4,$5,'SUPPORT',NULL,$6)`,
        [
          newId("ntf"),
          session.businessId,
          ticket.rows[0].subscriber_id,
          "Support ticket resolved",
          `Your ticket "${ticket.rows[0].subject}" has been marked resolved.`,
          nowIso(),
        ]
      );
    }
  }
  return NextResponse.json({ ok: true });
}

function newIdSafe(): string {
  // eslint-disable-next-line @typescript-eslint/no-require-imports
  return `ntf_${crypto.randomUUID()}`;
}