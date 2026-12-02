import { SignJWT, jwtVerify } from "jose";
import { randomBytes } from "node:crypto";

/**
 * Google OAuth 2.0 (authorization-code flow) for subscriber sign-in.
 *
 * Flow:
 *  1. /api/auth/google/start  — redirect to accounts.google.com with a state
 *     token kept in a short-lived httpOnly cookie (CSRF protection).
 *  2. /api/auth/google/callback — exchange the code for an access token at
 *     oauth2.googleapis.com, read the profile at openidconnect.googleapis.com,
 *     then resolve/link the subscriber (see lib/services/google-link.ts).
 *
 * Credentials come from GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET environment
 * variables (Google Cloud Console → APIs & Services → Credentials → OAuth client
 * ID, Web application). The redirect URI registered in Google Cloud must be
 *   https://<your-domain>/api/auth/google/callback
 * (and http://localhost:3000/api/auth/google/callback for local development).
 */

export const OAUTH_STATE_COOKIE = "stb_oauth_state";
export const OAUTH_LINK_COOKIE = "stb_oauth_link";
const LINK_TOKEN_TTL_SECONDS = 10 * 60;

export interface GoogleProfile {
  /** Stable Google account subject id ("sub" claim). */
  sub: string;
  email: string | null;
  emailVerified: boolean;
  name: string | null;
  picture: string | null;
}

function secret(): Uint8Array {
  const value = process.env.SESSION_SECRET?.trim() || "subtrack-dev-secret-change-me";
  return new TextEncoder().encode(value);
}

export function googleConfigured(): boolean {
  return Boolean(
    process.env.GOOGLE_CLIENT_ID?.trim() && process.env.GOOGLE_CLIENT_SECRET?.trim()
  );
}

export function newOAuthState(): string {
  return randomBytes(16).toString("hex");
}

export function googleAuthUrl(redirectUri: string, state: string): string {
  const params = new URLSearchParams({
    client_id: process.env.GOOGLE_CLIENT_ID!.trim(),
    redirect_uri: redirectUri,
    response_type: "code",
    scope: "openid email profile",
    state,
    prompt: "select_account",
  });
  return `https://accounts.google.com/o/oauth2/v2/auth?${params.toString()}`;
}

/** Exchanges the authorization code for an access token. */
export async function exchangeGoogleCode(code: string, redirectUri: string): Promise<string> {
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      client_id: process.env.GOOGLE_CLIENT_ID!.trim(),
      client_secret: process.env.GOOGLE_CLIENT_SECRET!.trim(),
      code,
      grant_type: "authorization_code",
      redirect_uri: redirectUri,
    }),
  });
  const data = (await res.json().catch(() => ({}))) as {
    access_token?: string;
    error_description?: string;
  };
  if (!res.ok || !data.access_token) {
    throw new Error(
      data.error_description ?? `Google token exchange failed (HTTP ${res.status})`
    );
  }
  return data.access_token;
}

/** Reads the user's basic profile (sub, name, email, picture). */
export async function fetchGoogleProfile(accessToken: string): Promise<GoogleProfile> {
  const res = await fetch("https://openidconnect.googleapis.com/v1/userinfo", {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  const data = (await res.json().catch(() => ({}))) as {
    sub?: string;
    email?: string;
    email_verified?: boolean | string;
    name?: string;
    picture?: string;
  };
  if (!res.ok || !data.sub) {
    throw new Error("Could not read your Google account information");
  }
  return {
    sub: data.sub,
    email: data.email ?? null,
    emailVerified: data.email_verified === true || data.email_verified === "true",
    name: data.name ?? null,
    picture: data.picture ?? null,
  };
}

/**
 * Short-lived signed token carrying the Google profile between the OAuth
 * callback and the phone+PIN confirmation step (/portal/link).
 */
export async function signLinkToken(profile: GoogleProfile): Promise<string> {
  return new SignJWT({ profile })
    .setProtectedHeader({ alg: "HS256" })
    .setIssuedAt()
    .setExpirationTime(`${LINK_TOKEN_TTL_SECONDS}s`)
    .sign(secret());
}

export async function verifyLinkToken(
  token: string | undefined | null
): Promise<GoogleProfile | null> {
  if (!token) return null;
  try {
    const { payload } = await jwtVerify(token, secret());
    const profile = payload.profile as GoogleProfile | undefined;
    if (!profile || typeof profile.sub !== "string") return null;
    return profile;
  } catch {
    return null;
  }
}