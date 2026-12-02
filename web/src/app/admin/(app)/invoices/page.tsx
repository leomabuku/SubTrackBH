import Link from "next/link";
import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatDate, formatMoney } from "@/components/ui";
import { GenerateInvoicesButton } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Invoices" };

const FILTERS = ["", "UNPAID", "PARTIALLY_PAID", "PAID", "VOID"] as const;

export default async function InvoicesPage({
  searchParams,
}: {
  searchParams: Promise<{ status?: string }>;
}) {
  const session = await getAdminSession();
  if (!session) return null;
  const { status } = await searchParams;
  const filter = FILTERS.includes(status as (typeof FILTERS)[number]) ? status : "";
  const db = await getDb();

  const invoices = await db.query<{
    id: string;
    number: string;
    subscriber: string;
    subscriber_id: string;
    amount_minor: number;
    issued_at: string;
    due_at: string;
    status: string;
    paid_minor: number;
  }>(
    `SELECT i.id, i.number, i.amount_minor, i.issued_at, i.due_at, i.status,
            s.full_name AS subscriber, s.id AS subscriber_id,
            COALESCE((SELECT SUM(p.amount_minor) FROM payments p
                      WHERE p.invoice_id = i.id AND p.status = 'CONFIRMED'), 0)::int AS paid_minor
     FROM invoices i
     JOIN subscribers s ON s.id = i.subscriber_id
     WHERE i.business_id = $1
       AND ($2::text IS NULL OR i.status = $2)
     ORDER BY i.issued_at DESC
     LIMIT 200`,
    [session.businessId, filter || null]
  );

  return (
    <div>
      <PageHeader
        title="Invoices"
        subtitle="Raised from subscription windows; settled by office payments or online checkout."
        action={<GenerateInvoicesButton />}
      />

      <div className="mb-4 flex flex-wrap gap-2">
        {FILTERS.map((f) => (
          <Link
            key={f || "all"}
            href={f ? `/admin/invoices?status=${f}` : "/admin/invoices"}
            className={`rounded-full px-3 py-1.5 text-xs font-semibold ${
              (filter || "") === f ? "bg-brand-600 text-white" : "bg-white text-slate-600 ring-1 ring-slate-300 hover:bg-slate-50"
            }`}
          >
            {f ? f.replace(/_/g, " ") : "All"}
          </Link>
        ))}
      </div>

      <DataTable headers={["Number", "Subscriber", "Amount", "Paid", "Issued", "Due", "Status"]}>
        {invoices.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={7}><EmptyState message="No invoices match this filter." /></td></tr>
        ) : (
          invoices.rows.map((i) => {
            const outstanding = Math.max(0, i.amount_minor - i.paid_minor);
            return (
              <tr key={i.id} className="hover:bg-slate-50">
                <td className="table-td font-medium text-slate-900">{i.number}</td>
                <td className="table-td">
                  <Link href={`/admin/subscribers/${i.subscriber_id}`} className="text-brand-700 hover:underline">
                    {i.subscriber}
                  </Link>
                </td>
                <td className="table-td font-semibold">{formatMoney(i.amount_minor)}</td>
                <td className={`table-td ${outstanding > 0 && i.status !== "VOID" ? "text-amber-700 font-semibold" : "text-slate-500"}`}>
                  {i.status === "VOID" ? "—" : outstanding > 0 ? formatMoney(outstanding) : "settlement"}
                </td>
                <td className="table-td">{formatDate(i.issued_at)}</td>
                <td className="table-td">{formatDate(i.due_at)}</td>
                <td className="table-td"><StatusBadge status={i.status} /></td>
              </tr>
            );
          })
        )}
      </DataTable>
    </div>
  );
}