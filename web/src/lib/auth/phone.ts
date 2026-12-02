/**
 * Zambian phone number normalisation.
 *
 * Accepts "0977 100 001", "+260977100001", "260977100001" and stores/compares
 * the canonical digits-only form "260977100001".
 */
export function normalizePhone(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  let digits = raw.replace(/[^\d+]/g, "").replace(/^\+/, "");
  if (!digits) return null;
  if (digits.startsWith("260") && digits.length >= 12) {
    digits = digits.slice(0, 12);
  } else if (digits.startsWith("0") && digits.length === 10) {
    digits = `260${digits.slice(1)}`;
  } else if (!digits.startsWith("260")) {
    // Not recognisable as a Zambian number, but keep digits for comparison.
  }
  return digits.length >= 9 ? digits : null;
}

export function formatPhoneZm(phone: string): string {
  if (phone.startsWith("260") && phone.length === 12) {
    return `+260 ${phone.slice(3, 5)} ${phone.slice(5, 8)} ${phone.slice(8)}`;
  }
  return phone;
}