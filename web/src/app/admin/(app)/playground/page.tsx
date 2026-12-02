import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { PageHeader } from "@/components/ui";
import { PaymentPlayground } from "@/components/payment-playground";

export const dynamic = "force-dynamic";
export const metadata = { title: "Payment playground" };

export default async function PlaygroundPage() {
  const session = await getAdminSession();
  if (!session) return null;

  const db = await getDb();
  const res = await db.query<{
    id: string;
    full_name: string;
    phone: string;
    plan_name: string | null;
    amount_minor: number | null;
  }>(
    `SELECT s.id, s.full_name, s.phone, p.name AS plan_name, p.amount_minor
     FROM subscribers s
     LEFT JOIN plans p ON p.id = s.plan_id
     WHERE s.business_id = $1 AND s.status <> 'ARCHIVED'
     ORDER BY s.full_name
     LIMIT 200`,
    [session.businessId]
  );

  return (
    <div className="space-y-6">
      <PageHeader
        title="Payment playground"
        subtitle="Exercise the full pay → settle → renew chain without waiting on DPO merchant credentials. Real intents, real settlement pipeline — only the provider is simulated."
      />
      <PaymentPlayground
        paymentMode={process.env.PAYMENT_MODE?.trim().toLowerCase() === "dpo" ? "dpo" : "simulated"}
        subscribers={res.rows.map((r) => ({
          id: r.id,
          fullName: r.full_name,
          phone: r.phone,
          planName: r.plan_name,
          amountMinor: r.amount_minor,
        }))}
      />
    </div>
  );
}