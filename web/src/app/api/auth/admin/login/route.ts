import { NextResponse } from "next/server";
import { compare } from "bcryptjs";
import { getDb } from "@/lib/db";
import { jsonError, readJson, str } from "@/lib/auth/guard";
import {
  ADMIN_COOKIE,
  sessionCookieOptions,
  signSession,
} from "@/lib/auth/session";

export const dynamic = "force-dynamic";

export async function POST(request: Request) {
  const body = await readJson<{ email?: string; password?: string }>(request);
  if (!body) return jsonError(400, "Invalid request body");

  const email = str(body.email, 200)?.toLowerCase() ?? "";
  const password = typeof body.password === "string" ? body.password : "";
  if (!email || !password) return jsonError(400, "Email and password are required");

  const db = await getDb();
  const res = await db.query<{
    id: string;
    business_id: string;
    name: string;
    password_hash: string;
  }>(`SELECT id, business_id, name, password_hash FROM admin_users WHERE email = $1`, [email]);

  const admin = res.rows[0];
  const valid = admin ? await compare(password, admin.password_hash) : false;
  if (!admin || !valid) {
    return jsonError(401, "Invalid email or password");
  }

  const token = await signSession({
    sub: admin.id,
    role: "admin",
    businessId: admin.business_id,
    name: admin.name,
  });
  const response = NextResponse.json({ ok: true, name: admin.name });
  response.cookies.set(ADMIN_COOKIE, token, sessionCookieOptions());
  return response;
}