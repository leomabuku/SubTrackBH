import { NextResponse } from "next/server";
import { SUBSCRIBER_COOKIE } from "@/lib/auth/session";

export const dynamic = "force-dynamic";

export async function POST() {
  const response = NextResponse.json({ ok: true });
  response.cookies.set(SUBSCRIBER_COOKIE, "", { path: "/", maxAge: 0 });
  return response;
}