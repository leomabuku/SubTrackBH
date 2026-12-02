import Link from "next/link";
import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatDate, formatMoney } from "@/components/ui";

export const dynamic = "force-dynamic";
export const metadata = { title: "My invoices" };

export default async function PortalInvoicesPage() {
  const session = await getSubscriberSession();
  if (!session) return null;
  const db = await getDb();

  const invoices = await db.query<{
    id: string;
    number: string;
    amount_minor: number;
    issued_at: string;
    due_at: string;
    status: string;
    paid_minor: number;
  }>(
    `SELECT i.id, i.number, i.amount_minor, i.issued_at, i.due_at, i.status,
            COALESCE((SELECT SUM(p.amount_minor) FROM payments p
                      WHERE p.invoice_id = i.id AND p.status = 'CONFIRMED'), 0)::int AS paid_minor
     FROM invoices i
     WHERE i.subscriber_id = $1
     ORDER BY i.issued_at DESC
     LIMIT 100`,
    [session.sub]
  );

  return (
    <div>
      <PageHeader title="My invoices" subtitle="Amounts still due can be paid online in seconds." />
      <DataTable headers={["Invoice", "Amount", "Issued", "Due", "Balance", "Status", ""]}>
        {invoices.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={7}><EmptyState message="No invoices yet." /></td></tr>
        ) : (
          invoices.rows.map((i) => {
            const outstanding = Math.max(0, i.amount_minor - i.paid_minor);
            const payable = i.status !== "VOID" && i.status !== "PAID" && outstanding > 0;
            return (
              <tr key={i.id}>
                <td className="table-td font-medium text-slate-900">{i.number}</td>
                <td className="table-td font-semibold">{formatMoney(i.amount_minor)}</td>
                <td className="table-td">{formatDate(i.issued_at)}</td>
                <td className={`table-td ${payable && i.due_at < new Date().toISOString() ? "font-semibold text-red-600" : ""}`}>
                  {formatDate(i.due_at)}
                </td>
                <td className={`table-td font-semibold ${outstanding > 0 && i.status !== "VOID" ? "text-amber-700" : "text-slate-400"}`}>
                  {i.status === "VOID" ? "—" : outstanding > 0 ? formatMoney(outstanding) : "Settled"}
                </td>
                <td className="table-td"><StatusBadge status={i.status} /></td>
                <td className="table-td">
                  {payable ? (
                    <Link href={`/portal/pay?invoice=${i.id}`} className="btn-primary px-3 py-1.5 text-xs">
                      Pay {formatMoney(outstanding)}
                    </Link>
                  ) : null}
                </td>
              </tr>
            );
          })
        )}
      </DataTable>
    </div>
  );
}