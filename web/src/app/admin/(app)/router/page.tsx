import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { loadRouterRoster } from "@/lib/services/router-sync";
import { PageHeader, StatCard, EmptyState } from "@/components/ui";
import { RouterRoster } from "@/components/router-roster";

export const dynamic = "force-dynamic";
export const metadata = { title: "Router access" };

export default async function RouterPage() {
  const session = await getAdminSession();
  if (!session) return null;

  const db = await getDb();
  const roster = await loadRouterRoster(db, session.businessId);

  const enabled = roster.filter((r) => r.enabled);
  const cut = roster.filter((r) => !r.enabled);
  const configured = Boolean(process.env.ROUTER_SYNC_TOKEN?.trim());

  return (
    <div className="space-y-6">
      <PageHeader
        title="Router access"
        subtitle="Who the MikroTik hotspot is told to allow or cut. Derived from each subscriber's subscription window — active and grace keep access, everything else is cut."
      />

      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard label="Accounts on the roster" value={String(roster.length)} />
        <StatCard label="Internet allowed" value={String(enabled.length)} accent="text-emerald-600" />
        <StatCard
          label="Cut"
          value={String(cut.length)}
          accent={cut.length > 0 ? "text-red-600" : "text-slate-900"}
        />
      </div>

      {!configured && (
        <div className="rounded-xl border border-amber-300 bg-amber-50 p-4 text-sm text-amber-900">
          <p className="font-semibold">Router sync is not configured yet.</p>
          <p className="mt-1">
            Set <code className="rounded bg-amber-100 px-1">ROUTER_SYNC_TOKEN</code> in the hosting
            environment, then install{" "}
            <code className="rounded bg-amber-100 px-1">docs/mikrotik/stb-sync.rsc</code> on the
            router. Until then this page shows exactly what the router <em>would</em> be told.
          </p>
        </div>
      )}

      {roster.length === 0 ? (
        <EmptyState message="No subscribers yet." />
      ) : (
        <RouterRoster
          rows={roster.map((r) => ({
            username: r.username,
            fullName: r.fullName,
            accountStatus: r.accountStatus,
            accessState: r.accessState,
            enabled: r.enabled,
            endsAt: r.endsAt,
            graceEndsAt: r.graceEndsAt,
            graceDaysLeft: r.daysLeft,
          }))}
        />
      )}
    </div>
  );
}