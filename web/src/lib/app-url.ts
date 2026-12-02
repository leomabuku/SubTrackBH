/**
 * Resolves the public base URL of this app.
 *
 * Priority:
 *  1. APP_URL environment variable (explicit configuration).
 *  2. Request headers (x-forwarded-host / host), which covers the sandbox
 *     live preview proxy and Vercel deployments.
 */
export function getBaseUrl(request?: Request): string {
  const configured = process.env.APP_URL?.trim();
  if (configured) return configured.replace(/\/+$/, "");

  if (request) {
    const headers = request.headers;
    const host =
      headers.get("x-forwarded-host")?.split(",")[0]?.trim() ||
      headers.get("host")?.trim();
    if (host) {
      const proto =
        headers.get("x-forwarded-proto")?.split(",")[0]?.trim() ||
        (host.startsWith("localhost") || host.startsWith("127.0.0.1") ? "http" : "https");
      return `${proto}://${host}`;
    }
  }

  const vercelUrl = process.env.VERCEL_PROJECT_PRODUCTION_URL || process.env.VERCEL_URL;
  if (vercelUrl) return `https://${vercelUrl}`;

  return "http://localhost:3000";
}