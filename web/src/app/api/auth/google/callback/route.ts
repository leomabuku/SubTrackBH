import { NextResponse } from "next/server";
import { cookies } from "next/headers";
import { getDb } from "@/lib/db";
import { getBaseUrl } from "@/lib/app-url";
import {
  exchangeGoogleCode,
  fetchGoogleProfile,
  googleConfigured,
  OAUTH_LINK_COOKIE,
  OAUTH_STATE_COOKIE,
  signLinkToken,
} from "@/lib/auth/google";
import { resolveGoogleProfile } from "@/lib/services/google-link";
import {
  SUBSCRIBER_COOKIE,
  sessionCookieOptions,
  signSession,
} from "@/lib/auth/session";

export const dynamic = "force-dynamic";

function backToLogin(request: Request, query: string): NextResponse {
  return NextResponse.redirect(new URL(`/portal/login${query}`, getBaseUrl(request)));
}

function clearStateCookie(res: NextResponse): NextResponse {
  res.cookies.set(OAUTH_STATE_COOKIE, "", { path: "/", maxAge: 0 });
  return res;
}

/** Receives the authorization code from Google and signs the subscriber in. */
export async function GET(request: Request) {
  const jar = await cookies();
  const url = new URL(request.url);
  const code = url.searchParams.get("code");
  const state = url.searchParams.get("state");
  const oauthError = url.searchParams.get("error");
  const expectedState = jar.get(OAUTH_STATE_COOKIE)?.value;

  if (oauthError) {
    return clearStateCookie(
      backToLogin(request, oauthError === "access_denied" ? "?error=google_denied" : "?error=google_failed")
    );
  }
  if (!code || !state || !expectedState || state !== expectedState) {
    return clearStateCookie(backToLogin(request, "?error=google_state"));
  }
  if (!googleConfigured()) {
    return clearStateCookie(backToLogin(request, "?error=google_not_configured"));
  }

  const redirectUri = `${getBaseUrl(request)}/api/auth/google/callback`;
  try {
    const accessToken = await exchangeGoogleCode(code, redirectUri);
    const profile = await fetchGoogleProfile(accessToken);
    const db = await getDb();
    const result = await resolveGoogleProfile(db, profile);

    if (result.kind === "authenticated") {
      const token = await signSession({
        sub: result.subscriber.id,
        role: "subscriber",
        businessId: result.subscriber.business_id,
        name: result.subscriber.full_name,
      });
      const res = NextResponse.redirect(new URL("/portal", getBaseUrl(request)));
      res.cookies.set(SUBSCRIBER_COOKIE, token, sessionCookieOptions());
      return clearStateCookie(res);
    }

    if (result.kind === "needs_link") {
      // Unknown/unmatched Google account: ask for a one-time phone+PIN
      // confirmation on /portal/link before attaching the identity.
      const linkToken = await signLinkToken(profile);
      const res = NextResponse.redirect(new URL("/portal/link", getBaseUrl(request)));
      res.cookies.set(OAUTH_LINK_COOKIE, linkToken, {
        httpOnly: true,
        sameSite: "lax",
        secure: process.env.NODE_ENV === "production",
        path: "/",
        maxAge: 10 * 60,
      });
      return clearStateCookie(res);
    }

    return clearStateCookie(backToLogin(request, `?error=${encodeURIComponent(result.message)}`));
  } catch {
    return clearStateCookie(backToLogin(request, "?error=google_failed"));
  }
}