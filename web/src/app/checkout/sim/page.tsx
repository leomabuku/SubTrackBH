"use client";

import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { Suspense, useEffect, useState } from "react";
import { CHANNEL_META, formatMoney } from "@/components/ui";

interface SimIntent {
  id: string;
  companyRef: string;
  status: string;
  amountMinor: number;
  channel: string;
  provider: string;
}

function SimCheckoutInner() {
  const params = useSearchParams();
  const ref = params.get("ref");

  const [intent, setIntent] = useState<SimIntent | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [phone, setPhone] = useState("");
  const [card, setCard] = useState({ number: "", expiry: "", cvv: "" });
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!ref) return;
    (async () => {
      try {
        const res = await fetch(`/api/payments/intents/${encodeURIComponent(ref)}`, { cache: "no-store" });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
          setLoadError((data as { error?: string }).error ?? "Could not load this payment");
          return;
        }
        setIntent((data as { intent: SimIntent }).intent);
      } catch {
        setLoadError("Network error");
      }
    })();
  }, [ref]);

  async function simulate(outcome: "success" | "fail" | "cancel") {
    if (!intent) return;
    setBusy(outcome);
    setError(null);
    try {
      const res = await fetch(`/api/payments/intents/${intent.id}/simulate`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          outcome,
          payerPhone: phone || undefined,
          cardLast4: card.number.replace(/\D/g, "").slice(-4) || undefined,
        }),
      });
      const data = await res.json().catch(() => ({}));
      setBusy(null);
      if (!res.ok) {
        setError((data as { error?: string }).error ?? "Could not complete simulation");
        return;
      }
      const settled = (data as { intent: SimIntent }).intent;
      window.location.href = `/portal/pay/result?ref=${encodeURIComponent(settled.companyRef)}&status=${settled.status}`;
    } catch {
      setBusy(null);
      setError("Network error");
    }
  }

  const shell = (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-950 p-4">
      <div className="w-full max-w-md">
        <div className="mb-4 flex items-center justify-center gap-2 text-white">
          <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 text-sm font-black">S</span>
          <span className="font-bold">SubTrack BH Checkout</span>
        </div>

        <div className="card overflow-hidden">
          <div className="bg-amber-50 px-4 py-2 text-center text-xs font-semibold text-amber-800">
            SIMULATED CHECKOUT — demo mode. No real money moves.
          </div>

          {loadError ? (
            <div className="p-6 text-center">
              <p className="text-sm text-red-600">{loadError}</p>
              <Link href="/portal/pay" className="btn-secondary mt-4">Back to Pay Now</Link>
            </div>
          ) : !intent ? (
            <div className="p-10 text-center text-sm text-slate-400">Loading payment…</div>
          ) : intent.status !== "PENDING" ? (
            <div className="p-6 text-center">
              <p className="text-sm font-semibold text-slate-700">
                This payment is already {intent.status.toLowerCase().replace(/_/g, " ")}.
              </p>
              <Link href={`/portal/pay/result?ref=${encodeURIComponent(intent.companyRef)}&status=${intent.status}`} className="btn-primary mt-4">
                View result
              </Link>
            </div>
          ) : (
            <div className="p-6">
              <div className="text-center">
                <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">Amount due</div>
                <div className="mt-1 text-4xl font-black text-slate-900">{formatMoney(intent.amountMinor)}</div>
                <div className="mt-2 inline-flex items-center gap-2 rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-600">
                  Paying with {CHANNEL_META[intent.channel]?.label ?? intent.channel}
                </div>
                <div className="mt-1 font-mono text-[11px] text-slate-400">Ref {intent.companyRef}</div>
              </div>

              <div className="mt-6 space-y-3">
                {intent.channel === "CARD" ? (
                  <>
                    <div>
                      <label className="label">Card number</label>
                      <input
                        className="input font-mono"
                        inputMode="numeric"
                        placeholder="5436 8862 6984 8367"
                        value={card.number}
                        onChange={(e) => setCard({ ...card, number: e.target.value })}
                      />
                    </div>
                    <div className="grid grid-cols-2 gap-3">
                      <div>
                        <label className="label">Expiry</label>
                        <input
                          className="input font-mono"
                          placeholder="MM/YY"
                          value={card.expiry}
                          onChange={(e) => setCard({ ...card, expiry: e.target.value })}
                        />
                      </div>
                      <div>
                        <label className="label">CVV</label>
                        <input
                          className="input font-mono"
                          placeholder="123"
                          value={card.cvv}
                          onChange={(e) => setCard({ ...card, cvv: e.target.value })}
                        />
                      </div>
                    </div>
                    <p className="text-[11px] text-slate-400">
                      Demo: any card details work. In live DPO mode the customer pays on DPO&apos;s
                      PCI-compliant hosted page instead — card data never touches this system.
                    </p>
                  </>
                ) : (
                  <>
                    <div>
                      <label className="label">{CHANNEL_META[intent.channel]?.label} number</label>
                      <input
                        className="input font-mono"
                        inputMode="tel"
                        placeholder="e.g. 260977 100 001"
                        value={phone}
                        onChange={(e) => setPhone(e.target.value)}
                      />
                    </div>
                    <p className="text-[11px] text-slate-400">
                      Demo: in live mode you would receive a payment prompt on your phone
                      ({CHANNEL_META[intent.channel]?.label}) and approve it with your PIN.
                    </p>
                  </>
                )}
              </div>

              <button
                className="btn-primary mt-6 w-full py-3 text-base"
                disabled={busy !== null}
                onClick={() => simulate("success")}
              >
                {busy === "success" ? "Processing…" : `Pay ${formatMoney(intent.amountMinor)}`}
              </button>
              <div className="mt-3 grid grid-cols-2 gap-2">
                <button className="btn-secondary" disabled={busy !== null} onClick={() => simulate("fail")}>
                  {busy === "fail" ? "…" : "Simulate decline"}
                </button>
                <button className="btn-ghost" disabled={busy !== null} onClick={() => simulate("cancel")}>
                  {busy === "cancel" ? "…" : "Cancel"}
                </button>
              </div>
              {error ? <p className="mt-3 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
            </div>
          )}
        </div>

        <p className="mt-4 text-center text-xs text-slate-500">
          Powered by the SubTrack BH payment backend ·{" "}
          <Link href="/portal" className="underline">portal home</Link>
        </p>
      </div>
    </div>
  );

  return shell;
}

export default function SimulatedCheckoutPage() {
  return (
    <Suspense fallback={<div className="py-20 text-center text-slate-400">Loading…</div>}>
      <SimCheckoutInner />
    </Suspense>
  );
}