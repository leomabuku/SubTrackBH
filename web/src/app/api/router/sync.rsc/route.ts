import { getDb } from "@/lib/db";
import { loadRouterRoster, renderRouterScript } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Same token gate as /api/router/sync, but returns an executable RouterOS
 * script instead of a data file:
 *
 *   GET /api/router/sync.rsc?token=<ROUTER_SYNC_TOKEN>
 *
 * The router pulls this with /tool fetch and runs it with /import, so no
 * parsing happens on the router at all. See docs/mikrotik/stb-sync.rsc for
 * the installer that wraps these two commands.
 */
export async function GET(request: Request) {
  const url = new URL(request.url);
  const expected = process.env.ROUTER_SYNC_TOKEN?.trim();

  if (!expected) {
    return new Response("# router sync not configured: set ROUTER_SYNC_TOKEN\n", {
      status: 503,
      headers: { "content-type": "text/plain; charset=utf-8" },
    });
  }

  const provided = url.searchParams.get("token") ?? "";
  if (provided.length !== expected.length || !safeEqual(provided, expected)) {
    return new Response("# forbidden\n", { status: 403, headers: { "content-type": "text/plain; charset=utf-8" } });
  }

  const db = await getDb();
  const businessFilter = url.searchParams.get("business")?.trim();
  const businesses = businessFilter
    ? [{ id: businessFilter }]
    : (await db.query<{ id: string }>(`SELECT id FROM businesses ORDER BY created_at`)).rows;

  const now = new Date().toISOString();
  const parts: string[] = [];
  for (const business of businesses) {
    const roster = await loadRouterRoster(db, business.id);
    parts.push(renderRouterScript(roster, now));
  }

  return new Response(parts.join("\n"), {
    status: 200,
    headers: { "content-type": "text/plain; charset=utf-8", "cache-control": "no-store" },
  });
}

function safeEqual(a: string, b: string): boolean {
  let diff = 0;
  for (let i = 0; i < a.length; i += 1) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}