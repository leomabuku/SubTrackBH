import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import {
  ChannelBadge,
  DataTable,
  EmptyState,
  PageHeader,
  StatusBadge,
  formatDateTime,
  formatMoney,
} from "@/components/ui";
import { RecordPaymentForm } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Payments" };

export default async function PaymentsPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();
  const bid = session.businessId;

  const [payments, subscribers, openInvoices] = await Promise.all([
    db.query<{
      id: string;
      amount_minor: number;
      method: string;
      status: string;
      paid_at: string;
      subscriber: string;
      invoice_number: string | null;
      reference: string | null;
      recorded_by: string | null;
      receipt: string | null;
      provider: string | null;
    }>(
      `SELECT p.id, p.amount_minor, p.method, p.status, p.paid_at, p.reference, p.recorded_by,
              s.full_name AS subscriber, i.number AS invoice_number,
              (SELECT r.number FROM receipts r WHERE r.payment_id = p.id) AS receipt,
              (SELECT pi.provider FROM payment_intents pi WHERE pi.id = p.gateway_intent_id) AS provider
       FROM payments p
       JOIN subscribers s ON s.id = p.subscriber_id
       LEFT JOIN invoices i ON i.id = p.invoice_id
       WHERE p.business_id = $1
       ORDER BY p.paid_at DESC
       LIMIT 100`,
      [bid]
    ),
    db.query<{ id: string; full_name: string }>(
      `SELECT id, full_name FROM subscribers WHERE business_id = $1 AND status <> 'ARCHIVED' ORDER BY full_name`,
      [bid]
    ),
    db.query<{ id: string; number: string; subscriber_id: string; amount_minor: number }>(
      `SELECT i.id, i.number, i.subscriber_id, i.amount_minor FROM invoices i
       WHERE i.business_id = $1 AND i.status IN ('UNPAID','PARTIALLY_PAID')`,
      [bid]
    ),
  ]);

  const outstandingByInvoice = new Map<string, number>();
  for (const inv of openInvoices.rows) {
    const paid = payments.rows
      .filter((p) => p.invoice_number && inv.number === p.invoice_number && p.status === "CONFIRMED")
      .reduce((sum, p) => sum + p.amount_minor, 0);
    outstandingByInvoice.set(inv.id, Math.max(0, inv.amount_minor - paid));
  }

  return (
    <div>
      <PageHeader title="Payments" subtitle="Confirmed payments (office-recorded and subscriber online payments)." />

      <div className="mb-6">
        <RecordPaymentForm
          subscribers={subscribers.rows.map((s) => ({ id: s.id, name: s.full_name }))}
          invoices={openInvoices.rows.map((i) => ({
            id: i.id,
            number: i.number,
            subscriberId: i.subscriber_id,
            outstandingMinor: outstandingByInvoice.get(i.id) ?? i.amount_minor,
          }))}
        />
      </div>

      <DataTable headers={["When", "Subscriber", "Invoice", "Method", "Amount", "Receipt", "Source", "Status"]}>
        {payments.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={8}><EmptyState message="No payments recorded yet." /></td></tr>
        ) : (
          payments.rows.map((p) => (
            <tr key={p.id}>
              <td className="table-td whitespace-nowrap">{formatDateTime(p.paid_at)}</td>
              <td className="table-td font-medium text-slate-900">{p.subscriber}</td>
              <td className="table-td text-xs">{p.invoice_number ?? "—"}</td>
              <td className="table-td"><ChannelBadge channel={p.method} /></td>
              <td className="table-td font-semibold">{formatMoney(p.amount_minor)}</td>
              <td className="table-td text-xs">{p.receipt ?? "—"}</td>
              <td className="table-td text-xs">
                {p.provider === "DPO" ? "DPO online" : p.recorded_by === "SUBSCRIBER_ONLINE" ? "Online" : "Office"}
              </td>
              <td className="table-td"><StatusBadge status={p.status} /></td>
            </tr>
          ))
        )}
      </DataTable>
    </div>
  );
}