"use client";

import { useCallback, useEffect, useState } from "react";
import { ChannelBadge, StatusBadge, formatDateTime, formatMoney } from "@/components/ui";

interface Intent {
  id: string;
  companyRef: string;
  status: string;
  amountMinor: number;
  currency: string;
  channel: string;
  provider: string;
  checkoutUrl: string | null;
  createdAt: string;
  completedAt: string | null;
  failureReason: string | null;
  subscriberName?: string;
}

interface Chain {
  intent: {
    id: string;
    company_ref: string;
    amount_minor: number;
    channel: string;
    status: string;
    provider: string;
    failure_reason: string | null;
  };
  subscriber: {
    fullName: string;
    phone: string;
    hotspotUsername: string;
    accountStatus: string;
    planName: string | null;
    accessState: string;
    accessLabel: string;
    accessHint: string;
    graceDaysLeft: number;
  } | null;
  webhookLogs: { id: string; provider: string; event_key: string; processed: boolean; outcome: string | null; received_at: string }[];
  payments: { id: string; amount_minor: number; method: string; status: string; reference: string | null; paid_at: string }[];
  receipts: { id: string; number: string; amount_minor: number; issued_at: string }[];
  invoices: { id: string; number: string; amount_minor: number; status: string }[];
  windows: { id: string; starts_at: string; ends_at: string; status: string; amount_minor: number }[];
}

const CHANNELS = ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD"] as const;

/**
 * Payment playground — the admin-side harness for exercising the whole
 * pay → settle → renew chain while DPO merchant credentials are pending.
 *
 * Nothing here is a mock: intents are created by the same service the
 * subscriber portal uses, and settling runs the same settleIntent() the
 * provider webhook calls. When PAYMENT_MODE flips to "dpo" the only change is
 * which gateway answers, and this page keeps working for regression checks.
 */
export function PaymentPlayground({
  subscribers,
  paymentMode,
}: {
  subscribers: { id: string; fullName: string; phone: string; planName: string | null; amountMinor: number | null }[];
  paymentMode: string;
}) {
  const [subscriberId, setSubscriberId] = useState(subscribers[0]?.id ?? "");
  const [channel, setChannel] = useState<string>("MTN_MOMO");
  const [amount, setAmount] = useState<string>(
    subscribers[0]?.amountMinor != null ? String(subscribers[0].amountMinor / 100) : ""
  );
  const [intents, setIntents] = useState<Intent[]>([]);
  const [chain, setChain] = useState<Chain | null>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [message, setMessage] = useState<{ kind: "ok" | "err"; text: string } | null>(null);

  const selected = subscribers.find((s) => s.id === subscriberId);

  const refresh = useCallback(async () => {
    const res = await fetch("/api/admin/playground", { cache: "no-store" });
    const data = (await res.json().catch(() => ({}))) as { intents?: Intent[] };
    if (res.ok && data.intents) setIntents(data.intents);
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  useEffect(() => {
    if (selected?.amountMinor != null) setAmount(String(selected.amountMinor / 100));
  }, [selected]);

  async function call(path: string, body: unknown) {
    const res = await fetch(path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
    });
    const data = (await res.json().catch(() => ({}))) as { error?: string; intent?: Intent };
    if (!res.ok) throw new Error(data.error ?? `Request failed (${res.status})`);
    return data;
  }

  async function start() {
    if (!subscriberId) return setMessage({ kind: "err", text: "Pick a subscriber first." });
    setBusy("start");
    setMessage(null);
    try {
      const data = await call("/api/admin/playground", {
        action: "start",
        subscriberId,
        channel,
        amountMinor: amount ? Math.round(Number(amount) * 100) : undefined,
      });
      setMessage({ kind: "ok", text: `Intent ${data.intent?.companyRef} created (${data.intent?.status}).` });
      await refresh();
      if (data.intent) await openChain(data.intent.id);
    } catch (err) {
      setMessage({ kind: "err", text: err instanceof Error ? err.message : "Could not create the intent" });
    } finally {
      setBusy(null);
    }
  }

  async function settle(intentId: string, outcome: "success" | "fail" | "cancel") {
    setBusy(outcome);
    setMessage(null);
    try {
      const data = await call("/api/admin/playground", { action: "settle", intentId, outcome });
      setMessage({
        kind: "ok",
        text: `Settled as ${data.intent?.status}. Chain updated below.`,
      });
      await refresh();
      await openChain(intentId);
    } catch (err) {
      setMessage({ kind: "err", text: err instanceof Error ? err.message : "Settlement failed" });
    } finally {
      setBusy(null);
    }
  }

  async function openChain(intentId: string) {
    const res = await fetch(`/api/admin/playground/${encodeURIComponent(intentId)}`, { cache: "no-store" });
    const data = (await res.json().catch(() => ({}))) as Chain & { error?: string };
    if (res.ok) setChain(data);
    else setMessage({ kind: "err", text: data.error ?? "Could not load the payment chain" });
  }

  return (
    <div className="space-y-6">
      <section className="card p-5">
        <h2 className="text-sm font-black uppercase tracking-wide text-slate-500">1 · Start a test payment</h2>
        <div className="mt-4 grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          <label className="block">
            <span className="mb-1 block text-xs font-semibold text-slate-600">Subscriber</span>
            <select
              className="input w-full"
              value={subscriberId}
              onChange={(e) => setSubscriberId(e.target.value)}
            >
              {subscribers.length === 0 && <option value="">No subscribers</option>}
              {subscribers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.fullName} · {s.phone}
                </option>
              ))}
            </select>
          </label>

          <label className="block">
            <span className="mb-1 block text-xs font-semibold text-slate-600">Channel</span>
            <select className="input w-full" value={channel} onChange={(e) => setChannel(e.target.value)}>
              {CHANNELS.map((c) => (
                <option key={c} value={c}>
                  {c.replace("_", " ").toLowerCase()}
                </option>
              ))}
            </select>
          </label>

          <label className="block">
            <span className="mb-1 block text-xs font-semibold text-slate-600">Amount (K)</span>
            <input
              className="input w-full"
              inputMode="decimal"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder="150"
            />
            {selected?.planName ? (
              <span className="mt-1 block text-xs text-slate-500">Plan default: {selected.planName}</span>
            ) : null}
          </label>

          <div className="flex items-end">
            <button type="button" className="btn-primary w-full" disabled={busy !== null} onClick={start}>
              {busy === "start" ? "Creating…" : "Create intent"}
            </button>
          </div>
        </div>

        <p className="mt-3 text-xs text-slate-500">
          Gateway mode is <strong>{paymentMode}</strong>. In simulated mode the intent points at the
          built-in checkout at <code className="rounded bg-slate-100 px-1">/checkout/sim</code>; the
          buttons below settle it through the real confirmation pipeline, exactly as a provider
          webhook would.
        </p>
      </section>

      {message && (
        <div
          className={`rounded-xl border p-3 text-sm ${
            message.kind === "ok"
              ? "border-emerald-300 bg-emerald-50 text-emerald-900"
              : "border-red-300 bg-red-50 text-red-900"
          }`}
        >
          {message.text}
        </div>
      )}

      <section className="card p-5">
        <h2 className="text-sm font-black uppercase tracking-wide text-slate-500">2 · Recent intents</h2>
        {intents.length === 0 ? (
          <p className="mt-3 text-sm text-slate-500">No payment intents yet.</p>
        ) : (
          <div className="mt-3 overflow-x-auto">
            <table className="min-w-full divide-y divide-slate-200 text-sm">
              <thead className="bg-slate-50 text-left">
                <tr>
                  {["Ref", "Subscriber", "Amount", "Channel", "Status", "When", ""].map((h) => (
                    <th key={h} className="table-th whitespace-nowrap">
                      {h}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 bg-white">
                {intents.map((i) => (
                  <tr key={i.id} className="hover:bg-slate-50">
                    <td className="table-td font-mono text-xs">{i.companyRef}</td>
                    <td className="table-td">{i.subscriberName ?? "—"}</td>
                    <td className="table-td whitespace-nowrap">{formatMoney(i.amountMinor)}</td>
                    <td className="table-td">
                      <ChannelBadge channel={i.channel} />
                    </td>
                    <td className="table-td">
                      <StatusBadge status={i.status} />
                    </td>
                    <td className="table-td whitespace-nowrap text-slate-500">{formatDateTime(i.createdAt)}</td>
                    <td className="table-td whitespace-nowrap">
                      <div className="flex flex-wrap gap-2">
                        <button type="button" className="btn-secondary text-xs" onClick={() => void openChain(i.id)}>
                          Chain
                        </button>
                        {i.status === "PENDING" && i.provider === "SIMULATED" && (
                          <>
                            <button
                              type="button"
                              className="btn-primary text-xs"
                              disabled={busy !== null}
                              onClick={() => void settle(i.id, "success")}
                            >
                              Pay
                            </button>
                            <button
                              type="button"
                              className="btn-secondary text-xs"
                              disabled={busy !== null}
                              onClick={() => void settle(i.id, "fail")}
                            >
                              Decline
                            </button>
                          </>
                        )}
                        {i.checkoutUrl && i.status === "PENDING" && (
                          <a
                            className="btn-secondary text-xs"
                            href={i.checkoutUrl}
                            target="_blank"
                            rel="noreferrer"
                          >
                            Open checkout
                          </a>
                        )}
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {chain && (
        <section className="card p-5">
          <h2 className="text-sm font-black uppercase tracking-wide text-slate-500">
            3 · What the payment produced
          </h2>
          <div className="mt-4 grid gap-4 lg:grid-cols-2">
            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wide text-slate-400">Intent</h3>
              <ul className="space-y-1 text-sm">
                <li>Ref <span className="font-mono">{chain.intent.company_ref}</span></li>
                <li>Status <StatusBadge status={chain.intent.status} /></li>
                <li>Amount {formatMoney(chain.intent.amount_minor)}</li>
                <li>Provider {chain.intent.provider}</li>
                {chain.intent.failure_reason && <li className="text-red-700">{chain.intent.failure_reason}</li>}
              </ul>

              <h3 className="pt-2 text-xs font-bold uppercase tracking-wide text-slate-400">Subscriber after settlement</h3>
              {chain.subscriber ? (
                <ul className="space-y-1 text-sm">
                  <li>{chain.subscriber.fullName}</li>
                  <li>Hotspot user <span className="font-mono">{chain.subscriber.hotspotUsername}</span></li>
                  <li>
                    Access <strong>{chain.subscriber.accessLabel}</strong>
                    {chain.subscriber.accessState === "grace"
                      ? ` · ${chain.subscriber.graceDaysLeft} day(s) left`
                      : ""}
                  </li>
                  <li className="text-slate-500">{chain.subscriber.accessHint}</li>
                </ul>
              ) : (
                <p className="text-sm text-slate-500">Subscriber not found.</p>
              )}
            </div>

            <div className="space-y-3">
              <h3 className="text-xs font-bold uppercase tracking-wide text-slate-400">Webhook log</h3>
              {chain.webhookLogs.length === 0 ? (
                <p className="text-sm text-slate-500">None.</p>
              ) : (
                <ul className="space-y-1 text-sm">
                  {chain.webhookLogs.map((l) => (
                    <li key={l.id}>
                      <span className="font-mono text-xs">{l.provider}</span> · {l.outcome ?? "—"} ·{" "}
                      {l.processed ? "processed" : "unprocessed"} · {formatDateTime(l.received_at)}
                    </li>
                  ))}
                </ul>
              )}

              <h3 className="pt-2 text-xs font-bold uppercase tracking-wide text-slate-400">Payments & receipts</h3>
              {chain.payments.length === 0 ? (
                <p className="text-sm text-slate-500">No payment recorded.</p>
              ) : (
                <ul className="space-y-1 text-sm">
                  {chain.payments.map((p) => (
                    <li key={p.id}>
                      {formatMoney(p.amount_minor)} · {p.method} · <StatusBadge status={p.status} />
                    </li>
                  ))}
                  {chain.receipts.map((r) => (
                    <li key={r.id} className="text-slate-500">
                      Receipt <span className="font-mono text-xs">{r.number}</span> · {formatMoney(r.amount_minor)}
                    </li>
                  ))}
                </ul>
              )}

              <h3 className="pt-2 text-xs font-bold uppercase tracking-wide text-slate-400">Invoices & windows</h3>
              {chain.invoices.length === 0 && chain.windows.length === 0 ? (
                <p className="text-sm text-slate-500">None.</p>
              ) : (
                <ul className="space-y-1 text-sm">
                  {chain.invoices.map((v) => (
                    <li key={v.id}>
                      Invoice <span className="font-mono text-xs">{v.number}</span> · {formatMoney(v.amount_minor)} ·{" "}
                      <StatusBadge status={v.status} />
                    </li>
                  ))}
                  {chain.windows.map((w) => (
                    <li key={w.id} className="text-slate-500">
                      Window {new Date(w.starts_at).toLocaleDateString("en-GB")} →{" "}
                      {new Date(w.ends_at).toLocaleDateString("en-GB")} · <StatusBadge status={w.status} />
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </section>
      )}
    </div>
  );
}