import type { User } from "firebase/auth";

export const businessId = String(import.meta.env.VITE_SUBTRACK_BUSINESS_ID || "").trim();
const baseUrl = String(import.meta.env.VITE_SUBTRACK_API_BASE_URL || "").replace(/\/$/, "");
export const platformConfigured = Boolean(baseUrl && businessId);

export async function api<T>(user: User, path: string, init: RequestInit = {}): Promise<T> {
  if (!baseUrl) throw new Error("VITE_SUBTRACK_API_BASE_URL is not configured");
  if (!businessId) throw new Error("VITE_SUBTRACK_BUSINESS_ID is not configured");
  const token = await user.getIdToken();
  const response = await fetch(`${baseUrl}${path}`, {
    ...init,
    headers: { authorization: `Bearer ${token}`, "content-type": "application/json", ...init.headers },
  });
  const payload: unknown = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(isRecord(payload) && typeof payload.message === "string" ? payload.message : `Request failed (${response.status})`);
  return payload as T;
}

export async function publicApi<T>(path: string): Promise<T> {
  if (!baseUrl) throw new Error("VITE_SUBTRACK_API_BASE_URL is not configured");
  const response = await fetch(`${baseUrl}${path}`); if (!response.ok) throw new Error(`Request failed (${response.status})`); return response.json() as Promise<T>;
}
export function isRecord(value: unknown): value is Record<string, unknown> { return typeof value === "object" && value !== null && !Array.isArray(value); }
