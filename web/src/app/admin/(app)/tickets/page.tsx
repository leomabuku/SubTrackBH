import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatDateTime } from "@/components/ui";
import { TicketStatusForm } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Support tickets" };

export default async function TicketsPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();

  const tickets = await db.query<{
    id: string;
    kind: string;
    subject: string;
    body: string | null;
    status: string;
    created_at: string;
    updated_at: string;
    subscriber: string;
    subscriber_id: string;
  }>(
    `SELECT t.id, t.kind, t.subject, t.body, t.status, t.created_at, t.updated_at,
            s.full_name AS subscriber, s.id AS subscriber_id
     FROM support_tickets t
     JOIN subscribers s ON s.id = t.subscriber_id
     WHERE t.business_id = $1
     ORDER BY (CASE WHEN t.status IN ('OPEN','IN_PROGRESS') THEN 0 ELSE 1 END), t.created_at DESC
     LIMIT 100`,
    [session.businessId]
  );

  const openCount = tickets.rows.filter((t) => t.status === "OPEN" || t.status === "IN_PROGRESS").length;

  return (
    <div>
      <PageHeader
        title="Support tickets"
        subtitle={`${openCount} open / in-progress`}
      />
      <DataTable headers={["Created", "Subscriber", "Type", "Subject", "Details", "Status", "Update"]}>
        {tickets.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={7}><EmptyState message="No support tickets." /></td></tr>
        ) : (
          tickets.rows.map((t) => (
            <tr key={t.id}>
              <td className="table-td whitespace-nowrap text-xs">{formatDateTime(t.created_at)}</td>
              <td className="table-td font-medium text-slate-900">{t.subscriber}</td>
              <td className="table-td text-xs">{t.kind.replace(/_/g, " ")}</td>
              <td className="table-td">{t.subject}</td>
              <td className="table-td max-w-64 text-xs text-slate-500">{t.body ?? "—"}</td>
              <td className="table-td"><StatusBadge status={t.status} /></td>
              <td className="table-td"><TicketStatusForm ticketId={t.id} status={t.status} /></td>
            </tr>
          ))
        )}
      </DataTable>
    </div>
  );
}