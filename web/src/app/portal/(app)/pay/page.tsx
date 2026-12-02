import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { getGatewayMode } from "@/lib/gateway";
import { PageHeader } from "@/components/ui";
import { PayNowFlow } from "@/components/portal-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Pay now" };

export default async function PortalPayPage({
  searchParams,
}: {
  searchParams: Promise<{ invoice?: string }>;
}) {
  const session = await getSubscriberSession();
  if (!session) return null;
  const { invoice } = await searchParams;
  const db = await getDb();

  const invoices = await db.query<{
    id: string;
    number: string;
    amount_minor: number;
    due_at: string;
    paid_minor: number;
  }>(
    `SELECT i.id, i.number, i.amount_minor, i.due_at,
            COALESCE((SELECT SUM(p.amount_minor) FROM payments p
                      WHERE p.invoice_id = i.id AND p.status = 'CONFIRMED'), 0)::int AS paid_minor
     FROM invoices i
     WHERE i.subscriber_id = $1 AND i.status IN ('UNPAID','PARTIALLY_PAID')
     ORDER BY i.due_at
     LIMIT 50`,
    [session.sub]
  );

  const options = invoices.rows
    .map((i) => ({
      id: i.id,
      number: i.number,
      amountMinor: i.amount_minor,
      outstandingMinor: Math.max(0, i.amount_minor - i.paid_minor),
      dueAt: i.due_at,
    }))
    .filter((i) => i.outstandingMinor > 0);

  return (
    <div>
      <PageHeader
        title="Pay now"
        subtitle="MTN Mobile Money, Airtel Money, Zamtel Kwacha or card — confirmed by the provider before your invoice updates."
      />
      <PayNowFlow
        invoices={options}
        gatewayMode={getGatewayMode()}
        defaultInvoiceId={invoice}
      />
    </div>
  );
}