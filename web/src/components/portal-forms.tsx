"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { CHANNEL_META, formatMoney } from "./ui";
import type { PaymentChannel } from "@/lib/gateway";

/* ─────────────────────────── Auth ─────────────────────────── */

export function SubscriberLoginForm() {
  const router = useRouter();
  const [phone, setPhone] = useState("");
  const [pin, setPin] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <form
      className="card w-full max-w-sm p-6"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        const res = await fetch("/api/auth/subscriber/login", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ phone, pin }),
        });
        const data = await res.json().catch(() => ({}));
        setBusy(false);
        if (!res.ok) {
          setError((data as { error?: string }).error ?? "Sign-in failed");
          return;
        }
        if ((data as { pinChangeRequired?: boolean }).pinChangeRequired) {
          router.push("/portal/settings?change=1");
        } else {
          router.push("/portal");
        }
        router.refresh();
      }}
    >
      <h1 className="text-xl font-black text-slate-900">Subscriber sign-in</h1>
      <p className="mt-1 text-sm text-slate-500">Use the phone number and PIN registered with your provider.</p>
      <div className="mt-5 space-y-4">
        <div>
          <label className="label" htmlFor="phone">Phone number</label>
          <input id="phone" className="input" inputMode="tel" autoComplete="tel" required placeholder="0977 100 001"
            value={phone} onChange={(e) => setPhone(e.target.value)} />
        </div>
        <div>
          <label className="label" htmlFor="pin">PIN</label>
          <input id="pin" className="input" type="password" inputMode="numeric" autoComplete="current-password" required
            value={pin} onChange={(e) => setPin(e.target.value)} />
        </div>
        <button className="btn-primary w-full" disabled={busy}>{busy ? "Signing in…" : "Sign in"}</button>
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
      </div>
    </form>
  );
}

export function ChangePinForm({ forced }: { forced: boolean }) {
  const router = useRouter();
  const [currentPin, setCurrentPin] = useState("");
  const [newPin, setNewPin] = useState("");
  const [confirm, setConfirm] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <form
      className="card max-w-md space-y-4 p-6"
      onSubmit={async (e) => {
        e.preventDefault();
        if (newPin !== confirm) {
          setError("New PIN and confirmation do not match");
          return;
        }
        setBusy(true);
        setError(null);
        const res = await fetch("/api/auth/subscriber/change-pin", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ currentPin, newPin }),
        });
        const data = await res.json().catch(() => ({}));
        setBusy(false);
        if (!res.ok) {
          setError((data as { error?: string }).error ?? "Could not change PIN");
          return;
        }
        router.push("/portal");
        router.refresh();
      }}
    >
      {forced ? (
        <p className="rounded-lg bg-amber-50 px-3 py-2 text-sm text-amber-800">
          Your administrator asked you to set a new PIN before continuing.
        </p>
      ) : null}
      <div>
        <label className="label">Current PIN</label>
        <input className="input" type="password" inputMode="numeric" required value={currentPin} onChange={(e) => setCurrentPin(e.target.value)} />
      </div>
      <div>
        <label className="label">New PIN (4-8 digits)</label>
        <input className="input" type="password" inputMode="numeric" required value={newPin} onChange={(e) => setNewPin(e.target.value)} />
      </div>
      <div>
        <label className="label">Confirm new PIN</label>
        <input className="input" type="password" inputMode="numeric" required value={confirm} onChange={(e) => setConfirm(e.target.value)} />
      </div>
      <button className="btn-primary" disabled={busy}>{busy ? "Saving…" : "Update PIN"}</button>
      {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
    </form>
  );
}

/* ─────────────────────────── Pay Now ─────────────────────────── */

export interface PayInvoiceOption {
  id: string;
  number: string;
  amountMinor: number;
  outstandingMinor: number;
  dueAt: string;
}

export function PayNowFlow({
  invoices,
  gatewayMode,
  defaultInvoiceId,
}: {
  invoices: PayInvoiceOption[];
  gatewayMode: "simulated" | "dpo";
  defaultInvoiceId?: string;
}) {
  const router = useRouter();
  const totalOutstanding = invoices.reduce((sum, i) => sum + i.outstandingMinor, 0);
  const [invoiceId, setInvoiceId] = useState<string>(
    defaultInvoiceId && invoices.some((i) => i.id === defaultInvoiceId) ? defaultInvoiceId : invoices[0]?.id ?? ""
  );
  const [customAmount, setCustomAmount] = useState("");
  const [channel, setChannel] = useState<PaymentChannel>("MTN_MOMO");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const selectedInvoice = invoices.find((i) => i.id === invoiceId);
  const amountMinor = customAmount
    ? Math.round(parseFloat(customAmount) * 100)
    : selectedInvoice?.outstandingMinor ?? 0;

  return (
    <div className="card max-w-xl space-y-5 p-6">
      <div>
        <h2 className="text-sm font-bold text-slate-900">1 · What are you paying?</h2>
        <div className="mt-2 space-y-2">
          {invoices.map((inv) => (
            <label
              key={inv.id}
              className={`flex cursor-pointer items-center justify-between rounded-lg border px-3 py-2 text-sm ${
                invoiceId === inv.id && !customAmount ? "border-brand-500 bg-brand-50" : "border-slate-200"
              }`}
            >
              <span className="flex items-center gap-2">
                <input
                  type="radio"
                  name="invoice"
                  checked={invoiceId === inv.id && !customAmount}
                  onChange={() => {
                    setInvoiceId(inv.id);
                    setCustomAmount("");
                  }}
                />
                <span>
                  <span className="font-medium">{inv.number}</span>
                  <span className="block text-xs text-slate-500">due {new Date(inv.dueAt).toLocaleDateString("en-GB")}</span>
                </span>
              </span>
              <span className="font-semibold">{formatMoney(inv.outstandingMinor)}</span>
            </label>
          ))}
          <label
            className={`flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-2 text-sm ${
              customAmount ? "border-brand-500 bg-brand-50" : "border-slate-200"
            }`}
          >
            <input
              type="radio"
              name="invoice"
              checked={Boolean(customAmount)}
              onChange={() => setCustomAmount((totalOutstanding / 100 || 100).toString())}
            />
            <span>Pay a custom amount</span>
            <input
              className="input ml-auto w-32"
              inputMode="decimal"
              placeholder="K amount"
              value={customAmount}
              onClick={(e) => e.preventDefault()}
              onChange={(e) => setCustomAmount(e.target.value)}
            />
          </label>
        </div>
      </div>

      <div>
        <h2 className="text-sm font-bold text-slate-900">2 · How would you like to pay?</h2>
        <div className="mt-2 grid grid-cols-2 gap-2">
          {(Object.keys(CHANNEL_META) as string[])
            .filter((c): c is PaymentChannel =>
              ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD"].includes(c)
            )
            .map((c) => {
              const meta = CHANNEL_META[c];
              const selected = channel === c;
              return (
                <button
                  key={c}
                  type="button"
                  onClick={() => setChannel(c)}
                  className={`flex items-center gap-3 rounded-xl border px-3 py-3 text-left transition ${
                    selected ? "border-brand-500 bg-brand-50 ring-1 ring-brand-500" : "border-slate-200 hover:border-slate-300"
                  }`}
                >
                  <span className={`flex h-9 w-9 items-center justify-center rounded-lg text-[11px] font-black ${meta.color} ${meta.text}`}>
                    {meta.short.slice(0, 3).toUpperCase()}
                  </span>
                  <span className="text-sm font-semibold text-slate-800">{meta.label}</span>
                </button>
              );
            })}
        </div>
      </div>

      <div className="rounded-lg bg-slate-50 px-4 py-3 text-sm text-slate-600">
        {gatewayMode === "dpo" ? (
          <>You will be redirected to the <strong>DPO secure checkout</strong> to complete payment.</>
        ) : (
          <>
            <strong>Demo mode:</strong> checkout is simulated inside this app — no real money
            moves. When DPO credentials are configured, the same button takes you to DPO&apos;s
            secure hosted page instead.
          </>
        )}
      </div>

      <button
        className="btn-primary w-full py-3 text-base"
        disabled={busy || amountMinor <= 0}
        onClick={async () => {
          setBusy(true);
          setError(null);
          const res = await fetch("/api/payments/intents", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
              invoiceId: customAmount ? null : invoiceId || null,
              amountMinor: customAmount ? amountMinor : undefined,
              channel,
              idempotencyKey: `pay_${Date.now()}_${Math.random().toString(36).slice(2, 10)}`,
            }),
          });
          const data = await res.json().catch(() => ({}));
          setBusy(false);
          if (!res.ok) {
            setError((data as { error?: string }).error ?? "Could not start payment");
            return;
          }
          const checkoutUrl = (data as { intent?: { checkoutUrl?: string } }).intent?.checkoutUrl;
          if (!checkoutUrl) {
            setError("Gateway did not return a checkout URL");
            return;
          }
          window.location.assign(checkoutUrl);
        }}
      >
        {busy ? "Starting payment…" : amountMinor > 0 ? `Pay ${formatMoney(amountMinor)}` : "Pay"}
      </button>
      {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
      <p className="text-center text-xs text-slate-400">
        Payments are confirmed by the server with the provider before your invoice is updated.
      </p>
    </div>
  );
}

/* ─────────────────────────── Tickets ─────────────────────────── */

export function CreateTicketForm() {
  const router = useRouter();
  const [kind, setKind] = useState("GENERAL");
  const [subject, setSubject] = useState("");
  const [body, setBody] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  return (
    <form
      className="card space-y-3 p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        const res = await fetch("/api/portal/tickets", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ kind, subject, body }),
        });
        const data = await res.json().catch(() => ({}));
        setBusy(false);
        if (!res.ok) {
          setError((data as { error?: string }).error ?? "Could not submit ticket");
          return;
        }
        setSubject("");
        setBody("");
        router.refresh();
      }}
    >
      <h2 className="text-sm font-bold text-slate-900">New support request</h2>
      <div>
        <label className="label">Type</label>
        <select className="input" value={kind} onChange={(e) => setKind(e.target.value)}>
          <option value="GENERAL">General question</option>
          <option value="INTERNET_DOWN">Internet is down</option>
          <option value="RECONNECTION">Request reconnection</option>
          <option value="DEVICE_CHANGE">Device change</option>
          <option value="PAYMENT_PROOF">Payment proof</option>
        </select>
      </div>
      <div>
        <label className="label">Subject</label>
        <input className="input" required minLength={3} value={subject} onChange={(e) => setSubject(e.target.value)} />
      </div>
      <div>
        <label className="label">Details</label>
        <textarea className="input min-h-24" value={body} onChange={(e) => setBody(e.target.value)} />
      </div>
      <button className="btn-primary" disabled={busy}>{busy ? "Submitting…" : "Submit ticket"}</button>
      {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
    </form>
  );
}

export function MarkReadButton({ notificationId }: { notificationId: string }) {
  const router = useRouter();
  return (
    <button
      className="text-xs font-semibold text-brand-600 hover:underline"
      onClick={async () => {
        await fetch(`/api/portal/notifications/${notificationId}/read`, { method: "POST" });
        router.refresh();
      }}
    >
      Mark read
    </button>
  );
}
export function GoogleLinkForm({
  email,
  name,
}: {
  email: string | null;
  name: string | null;
}) {
  const router = useRouter();
  const [phone, setPhone] = useState("");
  const [pin, setPin] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <form
      className="card w-full max-w-sm p-6"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        const res = await fetch("/api/auth/google/link", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ phone, pin }),
        });
        const data = await res.json().catch(() => ({}));
        setBusy(false);
        if (!res.ok) {
          setError((data as { error?: string }).error ?? "Could not link your account");
          return;
        }
        if ((data as { pinChangeRequired?: boolean }).pinChangeRequired) {
          router.push("/portal/settings?change=1");
        } else {
          router.push("/portal");
        }
        router.refresh();
      }}
    >
      <h1 className="text-xl font-black text-slate-900">Link your account</h1>
      <p className="mt-2 text-sm text-slate-600">
        You signed in with Google
        {name ? <> as <span className="font-semibold">{name}</span></> : null}
        {email ? <> (<span className="font-semibold">{email}</span>)</> : null}.
      </p>
      <p className="mt-2 text-sm text-slate-500">
        Confirm it&apos;s you by entering the phone number and PIN registered with your
        provider. This is a one-time step — after that, Google sign-in goes straight in.
      </p>
      <div className="mt-5 space-y-4">
        <div>
          <label className="label" htmlFor="link-phone">Phone number</label>
          <input id="link-phone" className="input" inputMode="tel" autoComplete="tel" required placeholder="0977 100 001"
            value={phone} onChange={(e) => setPhone(e.target.value)} />
        </div>
        <div>
          <label className="label" htmlFor="link-pin">PIN</label>
          <input id="link-pin" className="input" type="password" inputMode="numeric" autoComplete="current-password" required
            value={pin} onChange={(e) => setPin(e.target.value)} />
        </div>
        <button className="btn-primary w-full" disabled={busy}>
          {busy ? "Linking…" : "Link & sign in"}
        </button>
        {error ? <p className="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{error}</p> : null}
      </div>
    </form>
  );
}

export function UnlinkGoogleButton() {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  return (
    <div>
      <button
        className="btn-secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setError(null);
          const res = await fetch("/api/auth/subscriber/unlink-google", { method: "POST" });
          setBusy(false);
          if (!res.ok) {
            const data = await res.json().catch(() => ({}));
            setError((data as { error?: string }).error ?? "Could not unlink");
            return;
          }
          router.refresh();
        }}
      >
        {busy ? "Unlinking…" : "Unlink Google"}
      </button>
      {error ? <p className="mt-2 text-sm text-red-700">{error}</p> : null}
    </div>
  );
}
