import { createRemoteJWKSet, jwtVerify } from "jose";
import type { FirestoreClient } from "./firestore";

const firebaseKeys = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));

export type PlatformRole = "OWNER" | "ADMIN" | "ACCOUNTANT" | "SUPPORT_AGENT" | "SUBSCRIBER";

export interface Principal {
  uid: string;
  email: string;
  emailVerified: boolean;
  roles: PlatformRole[];
  source: "FIREBASE" | "BACKEND_TOKEN";
}

export async function authenticate(request: Request, env: Env, firestore: FirestoreClient, businessId?: string): Promise<Principal | null> {
  const token = bearer(request);
  if (!token) return null;
  if (env.SUBTRACK_BACKEND_API_TOKEN && constantTimeEqual(token, env.SUBTRACK_BACKEND_API_TOKEN)) {
    return { uid: "backend", email: "", emailVerified: true, roles: ["OWNER", "ADMIN"], source: "BACKEND_TOKEN" };
  }
  try {
    const { payload } = await jwtVerify(token, firebaseKeys, {
      algorithms: ["RS256"],
      audience: env.FIREBASE_PROJECT_ID,
      issuer: `https://securetoken.google.com/${env.FIREBASE_PROJECT_ID}`,
    });
    const uid = typeof payload.sub === "string" ? payload.sub : "";
    const email = typeof payload.email === "string" ? payload.email.trim().toLowerCase() : "";
    if (!uid || !email || payload.email_verified !== true) return null;
    const claimRoles = normalizeRoles(payload.roles ?? payload.role);
    let roles = claimRoles;
    if (businessId) {
      const account = await firestore.get("businesses", businessId, "userAccounts", uid);
      if (account.exists && account.data.disabled !== true) roles = uniqueRoles([...roles, ...normalizeRoles(account.data.roles ?? account.data.role)]);
    }
    if (roles.length === 0) roles = ["SUBSCRIBER"];
    return { uid, email, emailVerified: true, roles, source: "FIREBASE" };
  } catch (error) {
    console.warn(JSON.stringify({ event: "authentication_failed", reason: error instanceof Error ? error.message : "unknown" }));
    return null;
  }
}

export function hasRole(principal: Principal, ...roles: PlatformRole[]): boolean {
  return roles.some((role) => principal.roles.includes(role));
}

export async function authorized(request: Request, env: Env, firestore: FirestoreClient, businessId: string, subscriberId: string): Promise<boolean> {
  const principal = await authenticate(request, env, firestore, businessId);
  if (!principal) return false;
  if (hasRole(principal, "OWNER", "ADMIN", "ACCOUNTANT")) return true;
  const link = await firestore.get("businesses", businessId, "subscriberAccountLinks", principal.uid);
  if (link.exists && link.data.status === "LINKED" && link.data.subscriberRemoteId === subscriberId) return true;
  const subscriber = await firestore.get("businesses", businessId, "subscribers", subscriberId);
  return subscriber.exists && typeof subscriber.data.subscriberEmail === "string" && subscriber.data.subscriberEmail.trim().toLowerCase() === principal.email;
}

export function adminAuthorized(request: Request, env: Env): boolean {
  const token = bearer(request);
  return Boolean(token && env.SUBTRACK_BACKEND_API_TOKEN && constantTimeEqual(token, env.SUBTRACK_BACKEND_API_TOKEN));
}

function bearer(request: Request): string | null {
  const header = request.headers.get("authorization");
  return header?.startsWith("Bearer ") ? header.slice(7).trim() || null : null;
}

function constantTimeEqual(left: string, right: string): boolean {
  const a = new TextEncoder().encode(left);
  const b = new TextEncoder().encode(right);
  let difference = a.length ^ b.length;
  const length = Math.max(a.length, b.length);
  for (let index = 0; index < length; index++) difference |= (a[index] ?? 0) ^ (b[index] ?? 0);
  return difference === 0;
}

function normalizeRoles(value: unknown): PlatformRole[] {
  const values = Array.isArray(value) ? value : typeof value === "string" ? [value] : [];
  return uniqueRoles(values.flatMap((item): PlatformRole[] => {
    const role = typeof item === "string" ? item.trim().toUpperCase() : "";
    return ["OWNER", "ADMIN", "ACCOUNTANT", "SUPPORT_AGENT", "SUBSCRIBER"].includes(role) ? [role as PlatformRole] : [];
  }));
}

function uniqueRoles(roles: PlatformRole[]): PlatformRole[] { return [...new Set(roles)]; }
