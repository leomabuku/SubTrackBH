import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatDateTime } from "@/components/ui";
import { CreateTicketForm } from "@/components/portal-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Support" };

export default async function PortalTicketsPage() {
  const session = await getSubscriberSession();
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
  }>(
    `SELECT id, kind, subject, body, status, created_at, updated_at
     FROM support_tickets WHERE subscriber_id = $1
     ORDER BY created_at DESC LIMIT 50`,
    [session.sub]
  );

  return (
    <div>
      <PageHeader title="Support" subtitle="Raise an issue and track the office's response." />
      <div className="grid gap-6 lg:grid-cols-[380px_1fr]">
        <CreateTicketForm />
        <div>
          <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">My tickets</h2>
          <DataTable headers={["Created", "Type", "Subject", "Status", "Updated"]}>
            {tickets.rows.length === 0 ? (
              <tr><td className="table-td" colSpan={5}><EmptyState message="No tickets yet." /></td></tr>
            ) : (
              tickets.rows.map((t) => (
                <tr key={t.id}>
                  <td className="table-td whitespace-nowrap text-xs">{formatDateTime(t.created_at)}</td>
                  <td className="table-td text-xs">{t.kind.replace(/_/g, " ")}</td>
                  <td className="table-td">
                    <div className="font-medium text-slate-900">{t.subject}</div>
                    {t.body ? <div className="text-xs text-slate-500">{t.body.slice(0, 80)}</div> : null}
                  </td>
                  <td className="table-td"><StatusBadge status={t.status} /></td>
                  <td className="table-td whitespace-nowrap text-xs">{formatDateTime(t.updated_at)}</td>
                </tr>
              ))
            )}
          </DataTable>
        </div>
      </div>
    </div>
  );
}