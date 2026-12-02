/** Money helpers. All amounts are stored in minor units (ZMW ngwee). */

export function formatZmw(minor: number): string {
  const value = (minor / 100).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  });
  return `K${value}`;
}

export function formatZmwCompact(minor: number): string {
  if (Math.abs(minor) >= 100_000_00) {
    return `K${(minor / 100 / 1000).toFixed(1)}k`;
  }
  return formatZmw(minor);
}

/** Parses "1,250.50" / "K1250.5" / "1250" into minor units. Returns null when invalid. */
export function parseAmountToMinor(input: string | number): number | null {
  if (typeof input === "number") {
    return Number.isFinite(input) ? Math.round(input * 100) : null;
  }
  const cleaned = input.replace(/[^0-9.\-]/g, "");
  if (!cleaned || cleaned === "-" || cleaned === ".") return null;
  const value = Number.parseFloat(cleaned);
  if (!Number.isFinite(value)) return null;
  return Math.round(value * 100);
}

/** Minor units -> plain decimal string with 2 places (for gateway payloads). */
export function minorToDecimal(minor: number): string {
  return (minor / 100).toFixed(2);
}