/**
 * Minimal XML helpers for the DPO Pay by Network (v6) integration.
 *
 * DPO request/response payloads are small and flat, so a hand-rolled builder
 * and leaf-element parser are used instead of a heavyweight XML dependency.
 */

export function xmlText(value: unknown): string {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&apos;");
}

/** Escaped leaf element: <Name>value</Name> */
export function tag(name: string, value: unknown): string {
  return `<${name}>${xmlText(value)}</${name}>`;
}

/** Raw element whose inner content is already-built XML: <Name>...</Name> */
export function rawTag(name: string, inner: string): string {
  return `<${name}>${inner}</${name}>`;
}

/**
 * Parses leaf elements (text or CDATA content) from a flat XML document.
 * Container elements (content contains child tags) are skipped, which is
 * exactly what DPO responses need.
 */
export function parseFlatXml(xml: string): Record<string, string> {
  const out: Record<string, string> = {};
  const re = /<([A-Za-z_][A-Za-z0-9_]*)\s*>(?:<!\[CDATA\[([\s\S]*?)\]\]>|([^<]*))<\/\1>/g;
  let match: RegExpExecArray | null;
  while ((match = re.exec(xml)) !== null) {
    const name = match[1];
    const value = (match[2] ?? match[3] ?? "").trim();
    if (!(name in out)) out[name] = value;
  }
  return out;
}