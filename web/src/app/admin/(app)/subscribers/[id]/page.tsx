import Link from "next/link";
import { notFound } from "next/navigation";
import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { subscriberOutstanding } from "@/lib/services/payments";
import {
  ChannelBadge,
  DataTable,
  EmptyState,
  PageHeader,
  StatCard,
  StatusBadge,
  formatDate,
  formatDateTime,
  formatMoney,
} from "@/components/ui";
import {
  RecordPaymentForm,
  RenewSubscriptionButton,
  ResetPinForm,
  SubscriberStatusForm,
} from "@/components/admin-forms";
import { GRACE_DAYS, windowAccess } from "@/lib/billing";

export const dynamic = "force-dynamic";

interface SubscriberDetail {
  id: string;
  full_name: string;
  phone: string;
  phone_alt: string | null;
  email: string | null;
  status: string;
  joined_at: string;
  notes: string | null;
  room_name: string | null;
  plan_name: string | null;
  plan_id: string | null;
}

export default async function SubscriberDetailPage({
  params,
}: {
  params: Promise<{ id: string }>;
}) {
  const session = await getAdminSession();
  if (!session) return null;
  const { id } = await params;
  const db = await getDb();
  const bid = session.businessId;

  const subRes = await db.query<SubscriberDetail>(
    `SELECT s.id, s.full_name, s.phone, s.phone_alt, s.email, s.status, s.joined_at, s.notes,
            s.plan_id, r.name AS room_name, p.name AS plan_name
     FROM subscribers s
     LEFT JOIN rooms r ON r.id = s.room_id
     LEFT JOIN plans p ON p.id = s.plan_id
     WHERE s.id = $1 AND s.business_id = $2`,
    [id, bid]
  );
  const subscriber = subRes.rows[0];
  if (!subscriber) notFound();

  const [windows, invoices, payments, tickets, allSubscribers, openInvoices, outstanding] =
    await Promise.all([
      db.query<{ id: string; starts_at: string; ends_at: string; amount_minor: number; status: string; plan_name: string | null }>(
        `SELECT w.id, w.starts_at, w.ends_at, w.amount_minor, w.status, p.name AS plan_name
         FROM subscription_windows w LEFT JOIN plans p ON p.id = w.plan_id
         WHERE w.subscriber_id = $1 ORDER BY w.starts_at DESC LIMIT 24`,
        [id]
      ),
      db.query<{ id: string; number: string; amount_minor: number; issued_at: string; due_at: string; status: string }>(
        `SELECT id, number, amount_minor, issued_at, due_at, status
         FROM invoices WHERE subscriber_id = $1 ORDER BY issued_at DESC LIMIT 24`,
        [id]
      ),
      db.query<{ id: string; invoice_id: string | null; amount_minor: number; method: string; status: string; paid_at: string; reference: string | null; notes: string | null; receipt: string | null }>(
        `SELECT p.id, p.invoice_id, p.amount_minor, p.method, p.status, p.paid_at, p.reference, p.notes,
                (SELECT r.number FROM receipts r WHERE r.payment_id = p.id) AS receipt
         FROM payments p WHERE p.subscriber_id = $1 ORDER BY p.paid_at DESC LIMIT 24`,
        [id]
      ),
      db.query<{ id: string; kind: string; subject: string; status: string; created_at: string }>(
        `SELECT id, kind, subject, status, created_at FROM support_tickets
         WHERE subscriber_id = $1 ORDER BY created_at DESC LIMIT 10`,
        [id]
      ),
      db.query<{ id: string; full_name: string }>(
        `SELECT id, full_name FROM subscribers WHERE business_id = $1 AND status <> 'ARCHIVED' ORDER BY full_name`,
        [bid]
      ),
      db.query<{ id: string; number: string; subscriber_id: string; amount_minor: number }>(
        `SELECT id, number, subscriber_id, amount_minor FROM invoices
         WHERE subscriber_id = $1 AND status IN ('UNPAID','PARTIALLY_PAID')`,
        [id]
      ),
      subscriberOutstanding(db, id),
    ]);

  const outstandingByInvoice = new Map<string, number>();
  for (const inv of openInvoices.rows) {
    const paid = payments.rows
      .filter((p) => p.invoice_id === inv.id && p.status === "CONFIRMED")
      .reduce((sum, p) => sum + p.amount_minor, 0);
    outstandingByInvoice.set(inv.id, Math.max(0, inv.amount_minor - paid));
  }

  // Newest window wins regardless of the query's ordering.
  const latestWindow =
    windows.rows.length > 0
      ? windows.rows.reduce((a, b) => (new Date(b.ends_at) > new Date(a.ends_at) ? b : a))
      : undefined;
  const access = windowAccess(latestWindow);
  const accessAccent =
    access.state === "active"
      ? "text-emerald-600"
      : access.state === "grace"
        ? "text-amber-600"
        : "text-red-600";

  return (
    <div>
      <div className="mb-2 text-sm">
        <Link href="/admin/subscribers" className="text-brand-600 hover:underline">← Subscribers</Link>
      </div>
      <PageHeader
        title={subscriber.full_name}
        subtitle={`Joined ${formatDate(subscriber.joined_at)} · ${subscriber.room_name ?? "no room"} · ${subscriber.plan_name ?? "no plan"}`}
        action={<SubscriberStatusForm subscriberId={subscriber.id} status={subscriber.status} />}
      />

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <StatCard label="Portal login" value={subscriber.phone} hint={subscriber.phone_alt ? `alt ${subscriber.phone_alt}` : undefined} />
        <StatCard
          label="Outstanding"
          value={formatMoney(outstanding)}
          accent={outstanding > 0 ? "text-amber-600" : "text-emerald-600"}
        />
        <StatCard label="Account status" value={subscriber.status} />
        <StatCard
          label="Service access"
          value={access.label}
          accent={accessAccent}
          hint={
            access.state === "grace"
              ? `${access.daysLeft} day${access.daysLeft === 1 ? "" : "s"} of the ${GRACE_DAYS}-day grace period left`
              : access.hint
          }
        />
      </div>

      {access.state !== "active" ? (
        <div
          className={`mt-4 rounded-xl px-4 py-3 text-sm ring-1 ${
            access.state === "grace"
              ? "bg-amber-50 text-amber-800 ring-amber-200"
              : "bg-red-50 text-red-800 ring-red-200"
          }`}
        >
          <div className="font-semibold">{access.label}: {access.hint}</div>
          <div className="mt-2 flex flex-wrap items-center gap-3">
            <RenewSubscriptionButton subscriberId={subscriber.id} />
            <span className="text-xs opacity-80">
              Raises the next window anchored to the previous window&rsquo;s end date, so the
              grace days already used count towards the new period.
            </span>
          </div>
        </div>
      ) : null}

      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <div className="space-y-6">
          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Record a payment</h2>
            <RecordPaymentForm
              subscribers={allSubscribers.rows.map((s) => ({ id: s.id, name: s.full_name }))}
              invoices={openInvoices.rows.map((i) => ({
                id: i.id,
                number: i.number,
                subscriberId: i.subscriber_id,
                outstandingMinor: outstandingByInvoice.get(i.id) ?? i.amount_minor,
              }))}
              defaultSubscriberId={subscriber.id}
            />
          </section>

          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Portal PIN</h2>
            <div className="card p-5">
              <p className="mb-2 text-sm text-slate-500">
                Reset the subscriber&apos;s portal PIN. They will be asked to set a new one at next login.
              </p>
              <ResetPinForm subscriberId={subscriber.id} />
            </div>
          </section>

          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Subscription windows</h2>
            <DataTable headers={["Plan", "Starts", "Ends", "Amount", "Status"]}>
              {windows.rows.length === 0 ? (
                <tr><td className="table-td" colSpan={5}><EmptyState message="No subscription windows." /></td></tr>
              ) : (
                windows.rows.map((w) => (
                  <tr key={w.id}>
                    <td className="table-td">{w.plan_name ?? "—"}</td>
                    <td className="table-td">{formatDate(w.starts_at)}</td>
                    <td className="table-td">{formatDate(w.ends_at)}</td>
                    <td className="table-td font-semibold">{formatMoney(w.amount_minor)}</td>
                    <td className="table-td"><StatusBadge status={w.status} /></td>
                  </tr>
                ))
              )}
            </DataTable>
          </section>
        </div>

        <div className="space-y-6">
          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Invoices</h2>
            <DataTable headers={["Number", "Amount", "Due", "Status"]}>
              {invoices.rows.length === 0 ? (
                <tr><td className="table-td" colSpan={4}><EmptyState message="No invoices." /></td></tr>
              ) : (
                invoices.rows.map((i) => (
                  <tr key={i.id}>
                    <td className="table-td font-medium">{i.number}</td>
                    <td className="table-td font-semibold">{formatMoney(i.amount_minor)}</td>
                    <td className="table-td">{formatDate(i.due_at)}</td>
                    <td className="table-td"><StatusBadge status={i.status} /></td>
                  </tr>
                ))
              )}
            </DataTable>
          </section>

          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Payments</h2>
            <DataTable headers={["When", "Amount", "Method", "Receipt", "Status"]}>
              {payments.rows.length === 0 ? (
                <tr><td className="table-td" colSpan={5}><EmptyState message="No payments." /></td></tr>
              ) : (
                payments.rows.map((p) => (
                  <tr key={p.id}>
                    <td className="table-td whitespace-nowrap">{formatDateTime(p.paid_at)}</td>
                    <td className="table-td font-semibold">{formatMoney(p.amount_minor)}</td>
                    <td className="table-td"><ChannelBadge channel={p.method} /></td>
                    <td className="table-td text-xs">{p.receipt ?? "—"}</td>
                    <td className="table-td"><StatusBadge status={p.status} /></td>
                  </tr>
                ))
              )}
            </DataTable>
          </section>

          <section>
            <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Support tickets</h2>
            <div className="card divide-y divide-slate-100">
              {tickets.rows.length === 0 ? (
                <EmptyState message="No tickets." />
              ) : (
                tickets.rows.map((t) => (
                  <div key={t.id} className="flex items-center justify-between gap-3 px-4 py-3">
                    <div>
                      <div className="text-sm font-medium text-slate-900">{t.subject}</div>
                      <div className="text-xs text-slate-500">{t.kind.replace(/_/g, " ")} · {formatDate(t.created_at)}</div>
                    </div>
                    <StatusBadge status={t.status} />
                  </div>
                ))
              )}
            </div>
          </section>
        </div>
      </div>
    </div>
  );
}