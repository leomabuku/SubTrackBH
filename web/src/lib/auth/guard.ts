import { NextResponse } from "next/server";
import {
  getAdminSession,
  getSubscriberSession,
  type SessionPayload,
} from "./session";

export function jsonError(status: number, message: string): NextResponse {
  return NextResponse.json({ error: message }, { status });
}

export function isErrorResponse(value: unknown): value is NextResponse {
  return value instanceof NextResponse;
}

export async function requireAdmin(): Promise<SessionPayload | NextResponse> {
  const session = await getAdminSession();
  if (!session || session.role !== "admin") {
    return jsonError(401, "Unauthorized — admin sign-in required");
  }
  return session;
}

export async function requireSubscriber(): Promise<SessionPayload | NextResponse> {
  const session = await getSubscriberSession();
  if (!session || session.role !== "subscriber") {
    return jsonError(401, "Unauthorized — subscriber sign-in required");
  }
  return session;
}

export async function readJson<T>(request: Request): Promise<T | null> {
  try {
    return (await request.json()) as T;
  } catch {
    return null;
  }
}

export function str(value: unknown, max = 500): string | null {
  if (typeof value !== "string") return null;
  const trimmed = value.trim();
  if (!trimmed) return null;
  return trimmed.slice(0, max);
}