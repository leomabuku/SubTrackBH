import { buildRouterSyncResponse } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Machine endpoint the MikroTik router polls — NOT browser-facing.
 *
 *   GET /api/router/script?token=<ROUTER_SYNC_TOKEN>
 *
 * Returns a complete, self-contained RouterOS script. The router fetches it
 * with /tool fetch and runs it with /import, so nothing is parsed on the
 * router and there is no RouterOS 6 vs 7 divergence.
 *
 * The token lives in the router's fetch URL and in the hosting environment.
 * It grants read access to a list of subscriber phone numbers and nothing
 * else — no write path, no admin session. Rotate it if it ever leaks.
 *
 * /api/router/sync.rsc is an alias for the same handler, kept for routers
 * whose scripts were already written against that path.
 */
export async function GET(request: Request) {
  return buildRouterSyncResponse(request, "script");
}