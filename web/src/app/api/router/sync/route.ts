import { buildRouterSyncResponse } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Machine endpoint for routers that are NOT driven by /import.
 *
 *   GET /api/router/sync?token=<ROUTER_SYNC_TOKEN>
 *
 * Returns a newline-delimited directive file of hotspot usernames split into
 * ENABLE and DISABLE groups — for a Raspberry Pi bridge, a custom script, or
 * reading the list by hand. Use /api/router/script for MikroTik.
 *
 * Same token gate as the script endpoint; see docs/mikrotik/README.md.
 */
export async function GET(request: Request) {
  return buildRouterSyncResponse(request, "directive");
}