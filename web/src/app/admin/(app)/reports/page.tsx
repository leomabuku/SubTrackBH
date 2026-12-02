import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { monthlyReport } from "@/lib/services/reports";
import {
  ChannelBadge,
  DataTable,
  EmptyState,
  PageHeader,
  StatCard,
  StatusBadge,
  formatMoney,
} from "@/components/ui";

export const dynamic = "force-dynamic";
export const metadata = { title: "Reports" };

export default async function ReportsPage({
  searchParams,
}: {
  searchParams: Promise<{ month?: string }>;
}) {
  const session = await getAdminSession();
  if (!session) return null;
  const sp = await searchParams;
  const month = /^\d{4}-\d{2}$/.test(sp.month ?? "") ? (sp.month as string) : new Date().toISOString().slice(0, 7);

  const db = await getDb();
  const report = await monthlyReport(db, session.businessId, month);

  const maxMethod = Math.max(1, ...report.byMethod.map((m) => m.totalMinor));
  const monthLabel = new Date(`${month}-01T00:00:00Z`).toLocaleDateString("en-GB", {
    month: "long",
    year: "numeric",
  });

  return (
    <div>
      <PageHeader title="Reports" subtitle={`Business summary for ${monthLabel}.`} />

      <form className="mb-6 flex items-center gap-2" action="/admin/reports">
        <input type="month" name="month" defaultValue={month} className="input w-auto" />
        <button className="btn-secondary">View</button>
      </form>

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Billed" value={formatMoney(report.billedMinor)} hint="invoices issued in month" />
        <StatCard label="Collected" value={formatMoney(report.collectedMinor)} accent="text-emerald-600" hint="confirmed payments" />
        <StatCard label="Expenses" value={formatMoney(report.expensesMinor)} accent="text-red-600" />
        <StatCard
          label="Net cash"
          value={formatMoney(report.netMinor)}
          accent={report.netMinor >= 0 ? "text-emerald-600" : "text-red-600"}
          hint={`${report.activeSubscribers} active · ${report.newSubscribers} new subscriber(s)`}
        />
      </div>

      <div className="mt-4 grid gap-4 sm:grid-cols-2">
        <StatCard
          label="Overdue right now"
          value={formatMoney(report.overdueInvoiceMinor)}
          accent="text-amber-600"
          hint={`${report.overdueInvoiceCount} unpaid invoice(s) past due date`}
        />
        <StatCard
          label="Collection rate"
          value={report.billedMinor > 0 ? `${Math.round((report.collectedMinor / report.billedMinor) * 100)}%` : "—"}
          hint="collected ÷ billed this month"
        />
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <section className="card p-5">
          <h2 className="mb-4 text-sm font-bold uppercase tracking-wide text-slate-500">Collected by method</h2>
          {report.byMethod.length === 0 ? (
            <EmptyState message="No payments this month." />
          ) : (
            <div className="space-y-3">
              {report.byMethod.map((m) => (
                <div key={m.method}>
                  <div className="mb-1 flex items-center justify-between text-sm">
                    <span className="flex items-center gap-2">
                      <ChannelBadge channel={m.method} />
                      <span className="text-xs text-slate-400">×{m.count}</span>
                    </span>
                    <span className="font-semibold">{formatMoney(m.totalMinor)}</span>
                  </div>
                  <div className="h-2 overflow-hidden rounded-full bg-slate-100">
                    <div
                      className="h-full rounded-full bg-brand-500"
                      style={{ width: `${Math.round((m.totalMinor / maxMethod) * 100)}%` }}
                    />
                  </div>
                </div>
              ))}
            </div>
          )}
        </section>

        <section>
          <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Online payment intents by channel</h2>
          <DataTable headers={["Channel", "Status", "Count", "Value"]}>
            {report.byChannel.length === 0 ? (
              <tr><td className="table-td" colSpan={4}><EmptyState message="No online payment intents this month." /></td></tr>
            ) : (
              report.byChannel.map((c, idx) => (
                <tr key={`${c.channel}-${c.status}-${idx}`}>
                  <td className="table-td"><ChannelBadge channel={c.channel} /></td>
                  <td className="table-td"><StatusBadge status={c.status} /></td>
                  <td className="table-td">{c.count}</td>
                  <td className="table-td font-semibold">{formatMoney(c.totalMinor)}</td>
                </tr>
              ))
            )}
          </DataTable>
        </section>
      </div>
    </div>
  );
}