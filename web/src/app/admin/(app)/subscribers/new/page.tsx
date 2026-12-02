import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { PageHeader } from "@/components/ui";
import { CreateSubscriberForm } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "New subscriber" };

export default async function NewSubscriberPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();

  const [plans, rooms] = await Promise.all([
    db.query<{ id: string; name: string; amount_minor: number }>(
      `SELECT id, name, amount_minor FROM plans WHERE business_id = $1 AND is_active = TRUE ORDER BY amount_minor`,
      [session.businessId]
    ),
    db.query<{ id: string; name: string }>(
      `SELECT id, name FROM rooms WHERE business_id = $1 AND is_active = TRUE ORDER BY name`,
      [session.businessId]
    ),
  ]);

  return (
    <div>
      <PageHeader title="New subscriber" subtitle="Creates the portal login (phone + PIN) and optional first invoice." />
      <CreateSubscriberForm
        plans={plans.rows.map((p) => ({ id: p.id, name: p.name, amountMinor: p.amount_minor }))}
        rooms={rooms.rows.map((r) => ({ id: r.id, name: r.name }))}
      />
    </div>
  );
}