import { pbkdf2Sync, randomBytes, timingSafeEqual } from "node:crypto";

/**
 * Subscriber PIN hashing for the web platform.
 *
 * Mirrors the Android core module's salted-hash approach (per-user random
 * salt + iterated digest) but uses PBKDF2-SHA256, which is the modern
 * equivalent. Format: pbkdf2$<iterations>$<salt-b64>$<hash-b64>
 */
const ITERATIONS = 100_000;

export function hashPin(pin: string): string {
  const salt = randomBytes(16).toString("base64");
  const hash = pbkdf2Sync(pin, salt, ITERATIONS, 32, "sha256").toString("base64");
  return `pbkdf2$${ITERATIONS}$${salt}$${hash}`;
}

export function verifyPin(pin: string, stored: string): boolean {
  try {
    const parts = stored.split("$");
    if (parts.length !== 4 || parts[0] !== "pbkdf2") return false;
    const iterations = Number.parseInt(parts[1], 10);
    const salt = parts[2];
    const expected = Buffer.from(parts[3], "base64");
    if (!Number.isFinite(iterations) || iterations <= 0 || expected.length === 0) return false;
    const actual = pbkdf2Sync(pin, salt, iterations, expected.length, "sha256");
    return actual.length === expected.length && timingSafeEqual(actual, expected);
  } catch {
    return false;
  }
}

export function validatePinFormat(pin: unknown): string | null {
  if (typeof pin !== "string" || !/^\d{4,8}$/.test(pin)) {
    return "PIN must be 4 to 8 digits";
  }
  return null;
}