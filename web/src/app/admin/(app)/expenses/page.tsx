import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { ChannelBadge, DataTable, EmptyState, PageHeader, StatusBadge, formatDate, formatMoney } from "@/components/ui";
import { CreateExpenseForm } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Expenses" };

export default async function ExpensesPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();

  const expenses = await db.query<{
    id: string;
    category: string;
    amount_minor: number;
    vendor: string | null;
    method: string;
    note: string | null;
    status: string;
    spent_on: string;
  }>(
    `SELECT id, category, amount_minor, vendor, method, note, status, spent_on
     FROM expenses WHERE business_id = $1
     ORDER BY spent_on DESC LIMIT 100`,
    [session.businessId]
  );

  const monthTotal = expenses.rows
    .filter((e) => e.spent_on.slice(0, 7) === new Date().toISOString().slice(0, 7) && e.status === "RECORDED")
    .reduce((sum, e) => sum + e.amount_minor, 0);

  return (
    <div>
      <PageHeader
        title="Expenses"
        subtitle={`Recorded this month: ${formatMoney(monthTotal)}`}
      />
      <div className="grid gap-6 lg:grid-cols-[1fr_420px]">
        <DataTable headers={["Date", "Category", "Vendor", "Method", "Amount", "Note", "Status"]}>
          {expenses.rows.length === 0 ? (
            <tr><td className="table-td" colSpan={7}><EmptyState message="No expenses recorded." /></td></tr>
          ) : (
            expenses.rows.map((e) => (
              <tr key={e.id}>
                <td className="table-td whitespace-nowrap">{formatDate(e.spent_on)}</td>
                <td className="table-td font-medium text-slate-900">{e.category}</td>
                <td className="table-td">{e.vendor ?? "—"}</td>
                <td className="table-td"><ChannelBadge channel={e.method} /></td>
                <td className="table-td font-semibold">{formatMoney(e.amount_minor)}</td>
                <td className="table-td text-xs text-slate-500">{e.note ?? "—"}</td>
                <td className="table-td"><StatusBadge status={e.status} /></td>
              </tr>
            ))
          )}
        </DataTable>
        <CreateExpenseForm />
      </div>
    </div>
  );
}