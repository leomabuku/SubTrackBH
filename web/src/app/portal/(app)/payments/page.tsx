import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { ChannelBadge, DataTable, EmptyState, PageHeader, StatusBadge, formatDateTime, formatMoney } from "@/components/ui";

export const dynamic = "force-dynamic";
export const metadata = { title: "Payment history" };

export default async function PortalPaymentsPage() {
  const session = await getSubscriberSession();
  if (!session) return null;
  const db = await getDb();

  const payments = await db.query<{
    id: string;
    amount_minor: number;
    method: string;
    status: string;
    paid_at: string;
    reference: string | null;
    invoice_number: string | null;
    receipt: string | null;
  }>(
    `SELECT p.id, p.amount_minor, p.method, p.status, p.paid_at, p.reference,
            i.number AS invoice_number,
            (SELECT r.number FROM receipts r WHERE r.payment_id = p.id) AS receipt
     FROM payments p
     LEFT JOIN invoices i ON i.id = p.invoice_id
     WHERE p.subscriber_id = $1
     ORDER BY p.paid_at DESC
     LIMIT 100`,
    [session.sub]
  );

  return (
    <div>
      <PageHeader title="Payment history" subtitle="Every confirmed payment and its receipt." />
      <DataTable headers={["When", "Amount", "Method", "Invoice", "Receipt", "Reference", "Status"]}>
        {payments.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={7}><EmptyState message="No payments yet — your Pay Now history will appear here." /></td></tr>
        ) : (
          payments.rows.map((p) => (
            <tr key={p.id}>
              <td className="table-td whitespace-nowrap">{formatDateTime(p.paid_at)}</td>
              <td className="table-td font-semibold">{formatMoney(p.amount_minor)}</td>
              <td className="table-td"><ChannelBadge channel={p.method} /></td>
              <td className="table-td text-xs">{p.invoice_number ?? "—"}</td>
              <td className="table-td text-xs font-medium text-slate-900">{p.receipt ?? "—"}</td>
              <td className="table-td font-mono text-[11px] text-slate-400">{p.reference ?? "—"}</td>
              <td className="table-td"><StatusBadge status={p.status} /></td>
            </tr>
          ))
        )}
      </DataTable>
    </div>
  );
}