import { randomUUID } from "node:crypto";

export function newId(prefix: string): string {
  return `${prefix}_${randomUUID()}`;
}

/**
 * DPO-compatible company reference: max 15 characters.
 * Format: STB + 12 uppercase hex characters (e.g. STB-1A2B3C4D5E6F).
 */
export function newCompanyRef(): string {
  const hex = randomUUID().replace(/-/g, "").slice(0, 12).toUpperCase();
  return `STB${hex}`;
}

export function nowIso(): string {
  return new Date().toISOString();
}