import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { jsonError, isErrorResponse, readJson, requireAdmin, str } from "@/lib/auth/guard";
import { newId, nowIso } from "@/lib/ids";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const body = await readJson<{
    category?: string;
    amountMinor?: number;
    vendor?: string;
    method?: string;
    note?: string;
    spentOn?: string;
  }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const category = str(body.category, 60);
  if (!category) return jsonError(400, "Category is required");
  const amountMinor = Math.round(Number(body.amountMinor));
  if (!Number.isFinite(amountMinor) || amountMinor <= 0 || amountMinor > 100_000_00) {
    return jsonError(400, "Amount must be between K0.01 and K100,000.00");
  }

  const db = await getDb();
  const id = newId("exp");
  await db.query(
    `INSERT INTO expenses (id, business_id, category, amount_minor, vendor, method, note, status, spent_on, created_at)
     VALUES ($1,$2,$3,$4,$5,$6,$7,'RECORDED',$8,$9)`,
    [
      id,
      session.businessId,
      category.toUpperCase(),
      amountMinor,
      str(body.vendor, 120),
      (str(body.method, 20)?.toUpperCase() ?? "CASH"),
      str(body.note, 500),
      str(body.spentOn, 40) ?? nowIso().slice(0, 10),
      nowIso(),
    ]
  );
  return NextResponse.json({ ok: true, id }, { status: 201 });
}