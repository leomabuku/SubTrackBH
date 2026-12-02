import { NextResponse } from "next/server";
import { getBaseUrl } from "@/lib/app-url";
import {
  googleAuthUrl,
  googleConfigured,
  newOAuthState,
  OAUTH_STATE_COOKIE,
} from "@/lib/auth/google";

export const dynamic = "force-dynamic";

/** Begins the Google OAuth flow: redirects to accounts.google.com. */
export async function GET(request: Request) {
  const base = getBaseUrl(request);
  if (!googleConfigured()) {
    return NextResponse.redirect(
      new URL("/portal/login?error=google_not_configured", base)
    );
  }
  const state = newOAuthState();
  const res = NextResponse.redirect(
    googleAuthUrl(`${base}/api/auth/google/callback`, state)
  );
  res.cookies.set(OAUTH_STATE_COOKIE, state, {
    httpOnly: true,
    sameSite: "lax",
    secure: process.env.NODE_ENV === "production",
    path: "/",
    maxAge: 10 * 60,
  });
  return res;
}