"use client";

import { useSearchParams } from "next/navigation";
import Link from "next/link";
import { Suspense, useEffect, useState } from "react";
import { formatMoney } from "@/components/ui";

interface IntentState {
  id: string;
  companyRef: string;
  status: string;
  amountMinor: number;
  channel: string;
  provider: string;
  failureReason: string | null;
  completedAt: string | null;
}

function ResultInner() {
  const params = useSearchParams();
  const ref = params.get("ref");
  const initialStatus = params.get("status");

  const [intent, setIntent] = useState<IntentState | null>(null);
  const [loading, setLoading] = useState(Boolean(ref) && !initialStatus);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!ref) return;
    let attempts = 0;
    let timer: ReturnType<typeof setInterval> | null = null;

    const poll = async () => {
      try {
        const res = await fetch(`/api/payments/intents/${encodeURIComponent(ref)}`, { cache: "no-store" });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) {
          setError((data as { error?: string }).error ?? "Could not load payment status");
          setLoading(false);
          return;
        }
        const intentData = (data as { intent: IntentState }).intent;
        setIntent(intentData);
        const terminal = ["SUCCESSFUL", "FAILED", "CANCELLED", "EXPIRED"].includes(intentData.status);
        if (terminal || intentData.status === "REVIEW_REQUIRED") {
          setLoading(false);
          if (timer) clearInterval(timer);
        }
      } catch {
        setError("Network error while checking status");
        setLoading(false);
      }
      attempts += 1;
      if (attempts >= 15 && timer) clearInterval(timer);
    };

    if (!initialStatus || initialStatus === "PENDING") {
      poll();
      timer = setInterval(poll, 2500);
    }
    return () => {
      if (timer) clearInterval(timer);
    };
  }, [ref, initialStatus]);

  const status = intent?.status ?? initialStatus ?? "PENDING";
  const isSuccess = status === "SUCCESSFUL";
  const isFailure = status === "FAILED" || status === "CANCELLED" || status === "EXPIRED";

  return (
    <div className="mx-auto max-w-md">
      <div className="card p-8 text-center">
        {loading ? (
          <>
            <div className="mx-auto mb-4 h-12 w-12 animate-spin rounded-full border-4 border-brand-200 border-t-brand-600" />
            <h1 className="text-lg font-bold text-slate-900">Checking your payment…</h1>
            <p className="mt-2 text-sm text-slate-500">
              Confirming with the payment provider. This usually takes a few seconds.
            </p>
          </>
        ) : isSuccess ? (
          <>
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-emerald-100 text-3xl">✅</div>
            <h1 className="text-xl font-black text-slate-900">Payment successful</h1>
            <p className="mt-2 text-sm text-slate-500">
              {intent ? formatMoney(intent.amountMinor) : "Your payment"} received via{" "}
              {intent?.channel?.replace(/_/g, " ") ?? "your selected channel"}.
            </p>
            {intent?.companyRef ? (
              <p className="mt-1 font-mono text-xs text-slate-400">Ref {intent.companyRef}</p>
            ) : null}
            <p className="mt-4 text-sm text-slate-600">
              A receipt has been issued — view it under <strong>History</strong>.
            </p>
          </>
        ) : isFailure ? (
          <>
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-red-100 text-3xl">❌</div>
            <h1 className="text-xl font-black text-slate-900">Payment not completed</h1>
            <p className="mt-2 text-sm text-slate-500">
              {intent?.failureReason ?? "The payment was not completed."} You have not been charged.
            </p>
            <Link href="/portal/pay" className="btn-primary mt-6 w-full">Try again</Link>
          </>
        ) : status === "REVIEW_REQUIRED" ? (
          <>
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-orange-100 text-3xl">🔍</div>
            <h1 className="text-xl font-black text-slate-900">Payment under review</h1>
            <p className="mt-2 text-sm text-slate-500">
              The provider reported something that needs a manual check (for example an amount
              mismatch). The office will confirm shortly — you will be notified.
            </p>
          </>
        ) : (
          <>
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-full bg-amber-100 text-3xl">⏳</div>
            <h1 className="text-xl font-black text-slate-900">Payment pending</h1>
            <p className="mt-2 text-sm text-slate-500">
              We&apos;re still waiting for confirmation from the provider. If you approved the
              payment on your phone, it should confirm within a few minutes.
            </p>
          </>
        )}

        {error ? (
          <p className="mt-4 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p>
        ) : null}

        <div className="mt-6 flex gap-2">
          <Link href="/portal" className="btn-secondary flex-1">Home</Link>
          <Link href="/portal/payments" className="btn-primary flex-1">History</Link>
        </div>
      </div>
    </div>
  );
}

export default function PayResultPage() {
  return (
    <Suspense fallback={<div className="py-20 text-center text-slate-400">Loading…</div>}>
      <ResultInner />
    </Suspense>
  );
}