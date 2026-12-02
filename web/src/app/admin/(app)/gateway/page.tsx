import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { gatewayStatus } from "@/lib/gateway";
import {
  ChannelBadge,
  DataTable,
  EmptyState,
  PageHeader,
  StatusBadge,
  formatDateTime,
  formatMoney,
} from "@/components/ui";
import { GatewayVerifyButton } from "@/components/admin-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Payment gateway" };

export default async function GatewayPage() {
  const session = await getAdminSession();
  if (!session) return null;
  const db = await getDb();
  const bid = session.businessId;
  const status = gatewayStatus();

  const [intents, webhooks] = await Promise.all([
    db.query<{
      id: string;
      company_ref: string;
      amount_minor: number;
      channel: string;
      status: string;
      provider: string;
      created_at: string;
      completed_at: string | null;
      failure_reason: string | null;
      subscriber: string;
    }>(
      `SELECT pi.id, pi.company_ref, pi.amount_minor, pi.channel, pi.status, pi.provider,
              pi.created_at, pi.completed_at, pi.failure_reason, s.full_name AS subscriber
       FROM payment_intents pi JOIN subscribers s ON s.id = pi.subscriber_id
       WHERE pi.business_id = $1
       ORDER BY pi.created_at DESC LIMIT 50`,
      [bid]
    ),
    db.query<{
      id: string;
      provider: string;
      company_ref: string | null;
      outcome: string | null;
      processed: boolean;
      received_at: string;
    }>(
      `SELECT id, provider, company_ref, outcome, processed, received_at
       FROM webhook_logs WHERE provider <> 'SIMULATED' OR processed = FALSE
       ORDER BY received_at DESC LIMIT 30`
    ),
  ]);

  const summary = {
    total: intents.rows.length,
    successful: intents.rows.filter((i) => i.status === "SUCCESSFUL").length,
    pending: intents.rows.filter((i) => i.status === "PENDING").length,
    review: intents.rows.filter((i) => i.status === "REVIEW_REQUIRED").length,
    failed: intents.rows.filter((i) => i.status === "FAILED" || i.status === "CANCELLED" || i.status === "EXPIRED").length,
    collected: intents.rows
      .filter((i) => i.status === "SUCCESSFUL")
      .reduce((sum, i) => sum + i.amount_minor, 0),
  };

  return (
    <div>
      <PageHeader
        title="Payment gateway"
        subtitle="Online payment intents, provider verification and webhook activity."
      />

      <div className="card mb-6 grid gap-4 p-5 sm:grid-cols-2 lg:grid-cols-4">
        <div>
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Active mode</div>
          <div className="mt-1 text-sm font-bold text-slate-900">{status.provider}</div>
          <div className="mt-1 text-xs text-slate-500">
            {status.mode === "dpo"
              ? status.dpoUsingPublicSandboxCredentials
                ? "DPO sandbox credentials (public test tokens) — replace with your issued production credentials when onboarded."
                : "DPO integration configured."
              : "Set PAYMENT_MODE=dpo and DPO_COMPANY_TOKEN to switch to live DPO checkout."}
          </div>
        </div>
        <div>
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Channels</div>
          <div className="mt-2 flex flex-wrap gap-1">
            {status.channels.map((c) => (
              <span key={c} className="badge bg-slate-100 text-slate-600">{c.replace(/_/g, " ")}</span>
            ))}
          </div>
        </div>
        <div>
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Totals</div>
          <div className="mt-1 text-sm text-slate-700">
            {summary.total} intents · {summary.successful} successful · {formatMoney(summary.collected)}
          </div>
          <div className="mt-1 text-xs text-slate-500">
            {summary.pending} pending · {summary.review} need review · {summary.failed} failed/cancelled
          </div>
        </div>
        <div>
          <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Verification policy</div>
          <p className="mt-1 text-xs text-slate-500">
            Provider callbacks are treated as triggers only. Every intent is confirmed server-side
            with DPO <code className="rounded bg-slate-100 px-1">verifyToken</code> before a payment
            or receipt is created.
          </p>
        </div>
      </div>

      <h2 className="mb-3 text-sm font-bold uppercase tracking-wide text-slate-500">Recent intents</h2>
      <DataTable headers={["Created", "Subscriber", "Reference", "Channel", "Amount", "Provider", "Status", ""]}>
        {intents.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={8}><EmptyState message="No online payment intents yet. A subscriber Pay Now will appear here." /></td></tr>
        ) : (
          intents.rows.map((i) => (
            <tr key={i.id}>
              <td className="table-td whitespace-nowrap">{formatDateTime(i.created_at)}</td>
              <td className="table-td font-medium text-slate-900">{i.subscriber}</td>
              <td className="table-td font-mono text-xs">{i.company_ref}</td>
              <td className="table-td"><ChannelBadge channel={i.channel} /></td>
              <td className="table-td font-semibold">{formatMoney(i.amount_minor)}</td>
              <td className="table-td text-xs">{i.provider}</td>
              <td className="table-td">
                <StatusBadge status={i.status} />
                {i.failure_reason ? (
                  <div className="mt-1 max-w-48 text-[11px] text-slate-400">{i.failure_reason}</div>
                ) : null}
              </td>
              <td className="table-td">
                {i.status === "PENDING" || i.status === "REVIEW_REQUIRED" ? (
                  <GatewayVerifyButton intentId={i.id} />
                ) : (
                  <span className="text-xs text-slate-400">{i.completed_at ? formatDateTime(i.completed_at) : "—"}</span>
                )}
              </td>
            </tr>
          ))
        )}
      </DataTable>

      <h2 className="mb-3 mt-8 text-sm font-bold uppercase tracking-wide text-slate-500">Webhook activity (provider events)</h2>
      <DataTable headers={["Received", "Provider", "Reference", "Outcome", "Processed"]}>
        {webhooks.rows.length === 0 ? (
          <tr><td className="table-td" colSpan={5}><EmptyState message="No provider webhook events received yet." /></td></tr>
        ) : (
          webhooks.rows.map((w) => (
            <tr key={w.id}>
              <td className="table-td whitespace-nowrap">{formatDateTime(w.received_at)}</td>
              <td className="table-td font-medium">{w.provider}</td>
              <td className="table-td font-mono text-xs">{w.company_ref ?? "—"}</td>
              <td className="table-td text-xs">{w.outcome ?? "—"}</td>
              <td className="table-td">
                <StatusBadge status={w.processed ? "CONFIRMED" : "PENDING"} />
              </td>
            </tr>
          ))
        )}
      </DataTable>
    </div>
  );
}