import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { gatewayStatus } from "@/lib/gateway";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    const db = await getDb();
    return NextResponse.json({
      ok: true,
      service: "SubTrack BH Web Platform",
      database: db.kind,
      payments: gatewayStatus(),
      time: new Date().toISOString(),
    });
  } catch (err) {
    return NextResponse.json(
      { ok: false, error: err instanceof Error ? err.message : "database unavailable" },
      { status: 500 }
    );
  }
}