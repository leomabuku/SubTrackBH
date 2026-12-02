import Link from "next/link";
import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatMoney } from "@/components/ui";

export const dynamic = "force-dynamic";
export const metadata = { title: "Subscribers" };

interface SubscriberRow {
  id: string;
  full_name: string;
  phone: string;
  status: string;
  room_name: string | null;
  plan_name: string | null;
  outstanding: number;
}

export default async function SubscribersPage({
  searchParams,
}: {
  searchParams: Promise<{ q?: string; status?: string }>;
}) {
  const session = await getAdminSession();
  if (!session) return null;
  const { q, status } = await searchParams;

  const db = await getDb();
  const res = await db.query<SubscriberRow>(
    `SELECT s.id, s.full_name, s.phone, s.status,
            r.name AS room_name, p.name AS plan_name,
            COALESCE((SELECT SUM(i.amount_minor - COALESCE((
              SELECT SUM(pay.amount_minor) FROM payments pay
              WHERE pay.invoice_id = i.id AND pay.status = 'CONFIRMED'), 0))
            FROM invoices i
            WHERE i.subscriber_id = s.id AND i.status IN ('UNPAID','PARTIALLY_PAID')), 0)::int AS outstanding
     FROM subscribers s
     LEFT JOIN rooms r ON r.id = s.room_id
     LEFT JOIN plans p ON p.id = s.plan_id
     WHERE s.business_id = $1
       AND ($2::text IS NULL OR s.full_name ILIKE '%' || $2 || '%' OR s.phone ILIKE '%' || $2 || '%')
       AND ($3::text IS NULL OR s.status = $3)
     ORDER BY s.full_name`,
    [session.businessId, q?.trim() || null, status || null]
  );

  return (
    <div>
      <PageHeader
        title="Subscribers"
        subtitle={`${res.rows.length} subscriber(s)`}
        action={<Link href="/admin/subscribers/new" className="btn-primary">+ Add subscriber</Link>}
      />

      <form className="mb-4 flex flex-wrap gap-2" action="/admin/subscribers">
        <input
          name="q"
          defaultValue={q ?? ""}
          className="input max-w-xs"
          placeholder="Search name or phone…"
        />
        <select name="status" defaultValue={status ?? ""} className="input w-auto">
          <option value="">All statuses</option>
          <option value="ACTIVE">ACTIVE</option>
          <option value="SUSPENDED">SUSPENDED</option>
          <option value="ARCHIVED">ARCHIVED</option>
        </select>
        <button className="btn-secondary">Filter</button>
      </form>

      <DataTable headers={["Name", "Phone", "Room", "Plan", "Outstanding", "Status", ""]}>
        {res.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={7}><EmptyState message="No subscribers found." /></td></tr>
        ) : (
          res.rows.map((s) => (
            <tr key={s.id} className="hover:bg-slate-50">
              <td className="table-td font-medium text-slate-900">{s.full_name}</td>
              <td className="table-td whitespace-nowrap">{s.phone}</td>
              <td className="table-td">{s.room_name ?? "—"}</td>
              <td className="table-td">{s.plan_name ?? "—"}</td>
              <td className={`table-td font-semibold ${s.outstanding > 0 ? "text-amber-700" : "text-slate-500"}`}>
                {formatMoney(s.outstanding)}
              </td>
              <td className="table-td"><StatusBadge status={s.status} /></td>
              <td className="table-td">
                <Link href={`/admin/subscribers/${s.id}`} className="text-sm font-semibold text-brand-600 hover:underline">
                  Open →
                </Link>
              </td>
            </tr>
          ))
        )}
      </DataTable>
    </div>
  );
}