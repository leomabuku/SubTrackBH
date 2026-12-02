import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { loadRouterRoster, renderHotspotDirective } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Machine endpoint the MikroTik router polls — NOT browser-facing.
 *
 *   GET /api/router/sync?token=<ROUTER_SYNC_TOKEN>
 *
 * Returns a newline-delimited directive file of hotspot usernames split into
 * ENABLE and DISABLE groups. The router fetches it with /tool fetch and
 * applies it with the scripts in docs/mikrotik/.
 *
 * The token lives in the router's fetch URL and in Vercel's environment. It
 * grants read access to a list of subscriber phone numbers and nothing else —
 * no write path, no admin session, no subscriber data beyond phone + name.
 * Treat it as a low-privilege credential: rotate it in Vercel and on the
 * router if it ever leaks.
 */
export async function GET(request: Request) {
  const url = new URL(request.url);
  const expected = process.env.ROUTER_SYNC_TOKEN?.trim();

  if (!expected) {
    return new Response("router sync not configured: set ROUTER_SYNC_TOKEN in the environment\n", {
      status: 503,
      headers: { "content-type": "text/plain; charset=utf-8" },
    });
  }

  const provided = url.searchParams.get("token") ?? "";
  // Constant-time-ish compare; both are short operator-controlled strings.
  if (provided.length !== expected.length || !safeEqual(provided, expected)) {
    return new Response("forbidden\n", {
      status: 403,
      headers: { "content-type": "text/plain; charset=utf-8" },
    });
  }

  const db = await getDb();

  // Every business in the deployment gets its own directive file so a single
  // router can serve more than one site (pass ?business=<id> if you need it).
  const businessFilter = url.searchParams.get("business")?.trim();
  const businesses = businessFilter
    ? [{ id: businessFilter }]
    : (
        await db.query<{ id: string }>(`SELECT id FROM businesses ORDER BY created_at`)
      ).rows;

  const bodies: string[] = [];
  for (const business of businesses) {
    const roster = await loadRouterRoster(db, business.id);
    bodies.push(renderHotspotDirective(roster, new Date().toISOString()));
  }

  return new Response(bodies.join("\n"), {
    status: 200,
    headers: {
      "content-type": "text/plain; charset=utf-8",
      "cache-control": "no-store",
    },
  });
}

function safeEqual(a: string, b: string): boolean {
  let diff = 0;
  for (let i = 0; i < a.length; i += 1) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}