import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { DataTable, EmptyState, PageHeader, StatusBadge, formatMoney } from "@/components/ui";
import { CreatePlanForm, PlanToggle } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Plans" };

export default async function PlansPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();

  const plans = await db.query<{
    id: string;
    name: string;
    description: string | null;
    amount_minor: number;
    billing_cycle_days: number;
    allowed_devices: number;
    extra_device_fee_minor: number;
    is_active: boolean;
    subscriber_count: number;
  }>(
    `SELECT p.id, p.name, p.description, p.amount_minor, p.billing_cycle_days, p.allowed_devices,
            p.extra_device_fee_minor, p.is_active,
            (SELECT COUNT(*)::int FROM subscribers s WHERE s.plan_id = p.id AND s.status = 'ACTIVE') AS subscriber_count
     FROM plans p
     WHERE p.business_id = $1
     ORDER BY p.is_active DESC, p.amount_minor`,
    [session.businessId]
  );

  return (
    <div>
      <PageHeader title="Plans" subtitle="Internet packages subscribers can be assigned and pay for." />

      <div className="grid gap-6 lg:grid-cols-[1fr_380px]">
        <DataTable headers={["Plan", "Price", "Cycle", "Devices", "Extra device", "Subscribers", "Active", ""]}>
          {plans.rows.length === 0 ? (
            <tr><td className="table-td" colSpan={8}><EmptyState message="No plans yet — create one." /></td></tr>
          ) : (
            plans.rows.map((p) => (
              <tr key={p.id}>
                <td className="table-td">
                  <div className="font-medium text-slate-900">{p.name}</div>
                  {p.description ? <div className="text-xs text-slate-500">{p.description}</div> : null}
                </td>
                <td className="table-td font-semibold">{formatMoney(p.amount_minor)}</td>
                <td className="table-td">{p.billing_cycle_days}d</td>
                <td className="table-td">{p.allowed_devices}</td>
                <td className="table-td">{formatMoney(p.extra_device_fee_minor)}</td>
                <td className="table-td">{p.subscriber_count}</td>
                <td className="table-td"><StatusBadge status={p.is_active ? "ACTIVE" : "ARCHIVED"} /></td>
                <td className="table-td"><PlanToggle planId={p.id} isActive={p.is_active} /></td>
              </tr>
            ))
          )}
        </DataTable>

        <CreatePlanForm />
      </div>
    </div>
  );
}