import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { isErrorResponse, requireAdmin } from "@/lib/auth/guard";
import { loadRouterRoster } from "@/lib/services/router-sync";

export const dynamic = "force-dynamic";

/**
 * Router access roster for the admin UI: who currently has internet allowed,
 * who is cut, and what the router would be told on its next poll.
 */
export async function GET() {
  const session = await requireAdmin();
  if (isErrorResponse(session)) return session;

  const db = await getDb();
  const roster = await loadRouterRoster(db, session.businessId);

  return NextResponse.json({
    ok: true,
    configured: Boolean(process.env.ROUTER_SYNC_TOKEN?.trim()),
    generatedAt: new Date().toISOString(),
    summary: {
      total: roster.length,
      enabled: roster.filter((r) => r.enabled).length,
      cut: roster.filter((r) => !r.enabled).length,
    },
    subscribers: roster.map((r) => ({
      username: r.username,
      fullName: r.fullName,
      accountStatus: r.accountStatus,
      accessState: r.accessState,
      enabled: r.enabled,
      endsAt: r.endsAt,
      graceEndsAt: r.graceEndsAt,
      graceDaysLeft: r.daysLeft,
      planName: r.planName,
    })),
  });
}