import {
  createHash,
  pbkdf2Sync,
  randomBytes,
  timingSafeEqual,
} from "node:crypto";

/**
 * Subscriber PIN hashing for the web platform.
 *
 * New hashes use PBKDF2-SHA256: pbkdf2$<iterations>$<salt-b64>$<hash-b64>.
 *
 * Verification additionally accepts hashes written by the Android apps'
 * `core/security/pin/PinHasher`, so one subscriber credential works in both
 * the mobile apps and the web platform:
 *  - Android salted format "<salt-b64>:<hash-b64>" — 1000 iterations of
 *    SHA-256 over salt||pin, then re-digesting the previous result
 *    ITERATIONS-1 more times (see PinHasher.performHash).
 *  - Legacy unsalted hex SHA-256 (Android transition format).
 * On successful login the route upgrades the stored hash to the PBKDF2 format.
 */
const ITERATIONS = 100_000;
const ANDROID_ITERATIONS = 1_000;

export function hashPin(pin: string): string {
  const salt = randomBytes(16).toString("base64");
  const hash = pbkdf2Sync(pin, salt, ITERATIONS, 32, "sha256").toString("base64");
  return `pbkdf2$${ITERATIONS}$${salt}$${hash}`;
}

/** Replicates Android PinHasher.performHash exactly (JDK update-then-digest semantics). */
function androidPerformHash(pin: string, salt: Buffer): Buffer {
  let md = createHash("sha256");
  md.update(salt);
  md.update(Buffer.from(pin, "utf8"));
  let result = md.digest();
  for (let i = 1; i < ANDROID_ITERATIONS; i++) {
    md = createHash("sha256");
    md.update(result);
    result = md.digest();
  }
  return result;
}

function verifyAndroidSalted(pin: string, stored: string): boolean {
  const parts = stored.split(":");
  if (parts.length !== 2) return false;
  const salt = Buffer.from(parts[0], "base64");
  const expected = Buffer.from(parts[1], "base64");
  if (salt.length === 0 || expected.length !== 32) return false;
  return timingSafeEqual(androidPerformHash(pin, salt), expected);
}

function verifyAndroidLegacy(pin: string, stored: string): boolean {
  if (!/^[0-9a-f]{64}$/i.test(stored)) return false;
  const actual = createHash("sha256").update(pin, "utf8").digest("hex");
  return actual === stored.toLowerCase();
}

export function verifyPin(pin: string, stored: string): boolean {
  try {
    if (stored.startsWith("pbkdf2$")) {
      const parts = stored.split("$");
      if (parts.length !== 4) return false;
      const iterations = Number.parseInt(parts[1], 10);
      const salt = parts[2];
      const expected = Buffer.from(parts[3], "base64");
      if (!Number.isFinite(iterations) || iterations <= 0 || expected.length === 0) return false;
      const actual = pbkdf2Sync(pin, salt, iterations, expected.length, "sha256");
      return actual.length === expected.length && timingSafeEqual(actual, expected);
    }
    // Android salted format contains a single ':' separator.
    if (stored.includes(":")) return verifyAndroidSalted(pin, stored);
    // Otherwise treat as the legacy unsalted hex digest.
    return verifyAndroidLegacy(pin, stored);
  } catch {
    return false;
  }
}

/** True when the stored hash still uses a legacy Android format and should be upgraded. */
export function needsPinUpgrade(stored: string): boolean {
  return !stored.startsWith("pbkdf2$");
}

export function validatePinFormat(pin: unknown): string | null {
  if (typeof pin !== "string" || !/^\d{4,8}$/.test(pin)) {
    return "PIN must be 4 to 8 digits";
  }
  return null;
}