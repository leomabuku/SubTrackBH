import { buildRouterSyncResponse } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Alias of /api/router/script — same token gate, same RouterOS script.
 *
 * Kept because docs/mikrotik/ and any router already configured against this
 * path refer to it. Prefer /api/router/script for new setups: a plain path is
 * less likely to be rewritten by a CDN than one ending in ".rsc".
 */
export async function GET(request: Request) {
  return buildRouterSyncResponse(request, "script");
}