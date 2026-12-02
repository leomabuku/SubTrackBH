import Link from "next/link";
import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { currentMonth } from "@/lib/services/reports";
import {
  ChannelBadge,
  DataTable,
  EmptyState,
  PageHeader,
  StatCard,
  StatusBadge,
  formatDate,
  formatMoney,
} from "@/components/ui";

export const dynamic = "force-dynamic";
export const metadata = { title: "Dashboard" };

interface PaymentRow {
  id: string;
  amount_minor: number;
  method: string;
  paid_at: string;
  subscriber: string;
  status: string;
}

interface WindowRow {
  id: string;
  ends_at: string;
  amount_minor: number;
  subscriber: string;
  plan: string | null;
  subscriber_id: string;
}

export default async function AdminDashboardPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();
  const bid = session.businessId;

  const month = currentMonth();
  const start = `${month}-01T00:00:00.000Z`;
  const endDate = new Date();
  endDate.setUTCMonth(endDate.getUTCMonth() + 1, 1);
  endDate.setUTCDate(1);
  endDate.setUTCHours(0, 0, 0, 0);
  const end = endDate.toISOString();
  const now = new Date().toISOString();
  const soon = new Date(Date.now() + 7 * 86_400_000).toISOString();

  const [
    activeSubs,
    collected,
    outstanding,
    overdue,
    expensesMonth,
    pendingIntents,
    openTickets,
    recentPayments,
    expiringSoon,
  ] = await Promise.all([
    db.query<{ n: number }>(
      `SELECT COUNT(*)::int AS n FROM subscribers WHERE business_id = $1 AND status = 'ACTIVE'`,
      [bid]
    ),
    db.query<{ total: number }>(
      `SELECT COALESCE(SUM(amount_minor),0)::int AS total FROM payments
       WHERE business_id = $1 AND status = 'CONFIRMED' AND paid_at >= $2 AND paid_at < $3`,
      [bid, start, end]
    ),
    db.query<{ total: number }>(
      `SELECT COALESCE(SUM(i.amount_minor - COALESCE((
         SELECT SUM(p.amount_minor) FROM payments p
         WHERE p.invoice_id = i.id AND p.status = 'CONFIRMED'), 0)), 0)::int AS total
       FROM invoices i
       WHERE i.business_id = $1 AND i.status IN ('UNPAID','PARTIALLY_PAID')`,
      [bid]
    ),
    db.query<{ n: number; total: number }>(
      `SELECT COUNT(*)::int AS n, COALESCE(SUM(i.amount_minor),0)::int AS total
       FROM invoices i
       WHERE i.business_id = $1 AND i.status IN ('UNPAID','PARTIALLY_PAID') AND i.due_at < $2`,
      [bid, now]
    ),
    db.query<{ total: number }>(
      `SELECT COALESCE(SUM(amount_minor),0)::int AS total FROM expenses
       WHERE business_id = $1 AND status = 'RECORDED' AND spent_on >= $2 AND spent_on < $3`,
      [bid, start, end]
    ),
    db.query<{ n: number }>(
      `SELECT COUNT(*)::int AS n FROM payment_intents
       WHERE business_id = $1 AND status IN ('PENDING','REVIEW_REQUIRED')`,
      [bid]
    ),
    db.query<{ n: number }>(
      `SELECT COUNT(*)::int AS n FROM support_tickets
       WHERE business_id = $1 AND status IN ('OPEN','IN_PROGRESS')`,
      [bid]
    ),
    db.query<PaymentRow>(
      `SELECT p.id, p.amount_minor, p.method, p.paid_at, p.status, s.full_name AS subscriber
       FROM payments p JOIN subscribers s ON s.id = p.subscriber_id
       WHERE p.business_id = $1 AND p.status = 'CONFIRMED'
       ORDER BY p.paid_at DESC LIMIT 8`,
      [bid]
    ),
    db.query<WindowRow>(
      `SELECT w.id, w.ends_at, w.amount_minor, w.subscriber_id, s.full_name AS subscriber, p.name AS plan
       FROM subscription_windows w
       JOIN subscribers s ON s.id = w.subscriber_id
       LEFT JOIN plans p ON p.id = w.plan_id
       WHERE w.business_id = $1 AND w.status = 'ACTIVE' AND w.ends_at <= $2
       ORDER BY w.ends_at LIMIT 8`,
      [bid, soon]
    ),
  ]);

  const num = (r: { total?: number } | undefined) => Number(r?.total ?? 0);

  return (
    <div>
      <PageHeader
        title="Dashboard"
        subtitle={`Business overview for ${month}`}
        action={
          <Link href="/admin/payments" className="btn-secondary">
            Record payment
          </Link>
        }
      />

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard label="Active subscribers" value={String(activeSubs.rows[0]?.n ?? 0)} />
        <StatCard
          label="Collected this month"
          value={formatMoney(num(collected.rows[0]))}
          accent="text-emerald-600"
          hint={`Expenses ${formatMoney(num(expensesMonth.rows[0]))}`}
        />
        <StatCard
          label="Outstanding"
          value={formatMoney(num(outstanding.rows[0]))}
          accent="text-amber-600"
          hint={`${overdue.rows[0]?.n ?? 0} overdue invoice(s) · ${formatMoney(num(overdue.rows[0]))}`}
        />
        <StatCard
          label="Online payments"
          value={String(pendingIntents.rows[0]?.n ?? 0)}
          accent="text-brand-600"
          hint={`pending / review intents · open tickets: ${openTickets.rows[0]?.n ?? 0}`}
        />
      </div>

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <section>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">Recent payments</h2>
            <Link href="/admin/payments" className="text-sm font-semibold text-brand-600 hover:underline">View all</Link>
          </div>
          <DataTable headers={["When", "Subscriber", "Method", "Amount"]}>
            {recentPayments.rows.length === 0 ? (
              <tr><td className="table-td" colSpan={4}><EmptyState message="No payments recorded yet." /></td></tr>
            ) : (
              recentPayments.rows.map((p) => (
                <tr key={p.id}>
                  <td className="table-td whitespace-nowrap">{formatDate(p.paid_at)}</td>
                  <td className="table-td font-medium text-slate-900">{p.subscriber}</td>
                  <td className="table-td"><ChannelBadge channel={p.method} /></td>
                  <td className="table-td font-semibold">{formatMoney(p.amount_minor)}</td>
                </tr>
              ))
            )}
          </DataTable>
        </section>

        <section>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">Windows ending within 7 days</h2>
            <Link href="/admin/subscribers" className="text-sm font-semibold text-brand-600 hover:underline">Subscribers</Link>
          </div>
          <DataTable headers={["Ends", "Subscriber", "Plan", "Amount", "Status"]}>
            {expiringSoon.rows.length === 0 ? (
              <tr><td className="table-td" colSpan={5}><EmptyState message="No subscription windows ending soon." /></td></tr>
            ) : (
              expiringSoon.rows.map((w) => (
                <tr key={w.id}>
                  <td className="table-td whitespace-nowrap">{formatDate(w.ends_at)}</td>
                  <td className="table-td">
                    <Link href={`/admin/subscribers/${w.subscriber_id}`} className="font-medium text-brand-700 hover:underline">
                      {w.subscriber}
                    </Link>
                  </td>
                  <td className="table-td">{w.plan ?? "—"}</td>
                  <td className="table-td font-semibold">{formatMoney(w.amount_minor)}</td>
                  <td className="table-td"><StatusBadge status="PENDING" /></td>
                </tr>
              ))
            )}
          </DataTable>
        </section>
      </div>
    </div>
  );
}