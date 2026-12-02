import Link from "next/link";
import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { subscriberOutstanding } from "@/lib/services/payments";
import {
  ChannelBadge,
  PageHeader,
  StatCard,
  StatusBadge,
  formatDate,
  formatMoney,
} from "@/components/ui";
import { MarkReadButton } from "@/components/portal-forms";
import { GRACE_DAYS, windowAccess } from "@/lib/billing";

export const dynamic = "force-dynamic";
export const metadata = { title: "My account" };

export default async function PortalHomePage() {
  const session = await getSubscriberSession();
  if (!session) return null;
  const db = await getDb();

  const [me, outstanding, windows, notifications, payments, openInvoices] = await Promise.all([
    db.query<{
      full_name: string;
      phone: string;
      status: string;
      pin_change_required: boolean;
      plan_name: string | null;
      plan_amount: number | null;
      room_name: string | null;
    }>(
      `SELECT s.full_name, s.phone, s.status, s.pin_change_required,
              p.name AS plan_name, p.amount_minor AS plan_amount, r.name AS room_name
       FROM subscribers s
       LEFT JOIN plans p ON p.id = s.plan_id
       LEFT JOIN rooms r ON r.id = s.room_id
       WHERE s.id = $1`,
      [session.sub]
    ),
    subscriberOutstanding(db, session.sub),
    db.query<{ id: string; starts_at: string; ends_at: string; status: string; amount_minor: number }>(
      `SELECT id, starts_at, ends_at, status, amount_minor
       FROM subscription_windows WHERE subscriber_id = $1
       ORDER BY ends_at DESC LIMIT 1`,
      [session.sub]
    ),
    db.query<{ id: string; title: string; body: string | null; kind: string; read_at: string | null; created_at: string }>(
      `SELECT id, title, body, kind, read_at, created_at FROM notifications
       WHERE subscriber_id = $1 ORDER BY (read_at IS NULL) DESC, created_at DESC LIMIT 5`,
      [session.sub]
    ),
    db.query<{ id: string; amount_minor: number; method: string; status: string; paid_at: string }>(
      `SELECT id, amount_minor, method, status, paid_at FROM payments
       WHERE subscriber_id = $1 AND status = 'CONFIRMED' ORDER BY paid_at DESC LIMIT 3`,
      [session.sub]
    ),
    db.query<{ n: number }>(
      `SELECT COUNT(*)::int AS n FROM invoices
       WHERE subscriber_id = $1 AND status IN ('UNPAID','PARTIALLY_PAID')`,
      [session.sub]
    ),
  ]);

  const subscriber = me.rows[0];
  if (!subscriber) return null;
  const window = windows.rows[0];
  const access = windowAccess(window);
  const unpaidCount = openInvoices.rows[0]?.n ?? 0;
  const accessAccent =
    access.state === "active"
      ? "text-emerald-600"
      : access.state === "grace"
        ? "text-amber-600"
        : "text-red-600";

  return (
    <div>
      <PageHeader
        title={`Hello, ${subscriber.full_name.split(" ")[0]}`}
        subtitle={subscriber.room_name ? `${subscriber.room_name} · ${subscriber.plan_name ?? "no plan"}` : subscriber.plan_name ?? undefined}
        action={
          <Link href="/portal/pay" className="btn-primary">
            💳 Pay now
          </Link>
        }
      />

      {subscriber.pin_change_required ? (
        <div className="mb-4 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800 ring-1 ring-amber-200">
          Your administrator asked you to set a new PIN.{" "}
          <Link href="/portal/settings?change=1" className="font-semibold underline">Do it here</Link>.
        </div>
      ) : null}

      <div className="grid gap-4 sm:grid-cols-3">
        <StatCard
          label="Balance due"
          value={formatMoney(outstanding)}
          accent={outstanding > 0 ? "text-amber-600" : "text-emerald-600"}
          hint={unpaidCount > 0 ? `${unpaidCount} unpaid invoice(s)` : "You are all settled 🎉"}
        />
        <StatCard
          label="Connection status"
          value={access.label}
          accent={accessAccent}
          hint={access.state === "active" ? "Service is running" : access.hint}
        />
        <StatCard
          label="Current window"
          value={window ? formatDate(window.ends_at) : "—"}
          hint={window ? `until ${formatDate(window.ends_at)} · ${formatMoney(window.amount_minor)}` : "No subscription window"}
        />
      </div>

      {access.state === "grace" ? (
        <div className="mt-4 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-900 ring-1 ring-amber-200">
          <span className="font-semibold">Your subscription window has ended.</span> You are in
          the {GRACE_DAYS}-day grace period — <span className="font-semibold">{access.daysLeft} day{access.daysLeft === 1 ? "" : "s"} left</span>. Pay now to keep your internet;
          after the grace period your access is cut until you resubscribe.
          <Link href="/portal/pay" className="ml-1 font-semibold underline">Pay now</Link>.
        </div>
      ) : null}

      {access.state === "suspended" ? (
        <div className="mt-4 rounded-xl bg-red-50 px-4 py-3 text-sm text-red-900 ring-1 ring-red-200">
          <span className="font-semibold">Your internet access is suspended.</span> The grace
          period ended on {access.graceEndsAt ? formatDate(access.graceEndsAt) : "—"}. Settle
          your outstanding balance to resubscribe — note that the days already used count
          towards your new subscription period.
          <Link href="/portal/pay" className="ml-1 font-semibold underline">Resubscribe now</Link>.
        </div>
      ) : null}

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <section>
          <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Notifications</h2>
          <div className="card divide-y divide-slate-100">
            {notifications.rows.length === 0 ? (
              <p className="px-4 py-6 text-center text-sm text-slate-400">No notifications.</p>
            ) : (
              notifications.rows.map((n) => (
                <div key={n.id} className={`px-4 py-3 ${n.read_at ? "" : "bg-brand-50/40"}`}>
                  <div className="flex items-start justify-between gap-2">
                    <div>
                      <div className="text-sm font-semibold text-slate-900">{n.title}</div>
                      {n.body ? <div className="mt-0.5 text-xs text-slate-500">{n.body}</div> : null}
                      <div className="mt-1 text-[11px] text-slate-400">{formatDate(n.created_at)}</div>
                    </div>
                    {!n.read_at ? <MarkReadButton notificationId={n.id} /> : null}
                  </div>
                </div>
              ))
            )}
          </div>
        </section>

        <section>
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-sm font-bold uppercase tracking-wide text-slate-500">Recent payments</h2>
            <Link href="/portal/payments" className="text-sm font-semibold text-brand-600 hover:underline">All history</Link>
          </div>
          <div className="card divide-y divide-slate-100">
            {payments.rows.length === 0 ? (
              <p className="px-4 py-6 text-center text-sm text-slate-400">No payments yet.</p>
            ) : (
              payments.rows.map((p) => (
                <div key={p.id} className="flex items-center justify-between gap-3 px-4 py-3">
                  <div>
                    <ChannelBadge channel={p.method} />
                    <div className="mt-0.5 text-[11px] text-slate-400">{formatDate(p.paid_at)}</div>
                  </div>
                  <div className="text-right">
                    <div className="text-sm font-bold text-slate-900">{formatMoney(p.amount_minor)}</div>
                    <StatusBadge status={p.status} />
                  </div>
                </div>
              ))
            )}
          </div>
        </section>
      </div>
    </div>
  );
}