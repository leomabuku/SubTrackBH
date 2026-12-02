"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";

async function postJson(url: string, body: unknown): Promise<{ ok: boolean; error?: string; [k: string]: unknown }> {
  const res = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) return { ok: false, error: (data as { error?: string }).error ?? `Request failed (${res.status})` };
  return { ok: true, ...(data as object) };
}

async function putJson(url: string, body: unknown): Promise<{ ok: boolean; error?: string }> {
  const res = await fetch(url, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body),
  });
  const data = await res.json().catch(() => ({}));
  if (!res.ok) return { ok: false, error: (data as { error?: string }).error ?? `Request failed (${res.status})` };
  return { ok: true };
}

function ErrorNote({ message }: { message: string | null }) {
  if (!message) return null;
  return <p className="mt-2 rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">{message}</p>;
}

function OkNote({ message }: { message: string | null }) {
  if (!message) return null;
  return <p className="mt-2 rounded-lg bg-emerald-50 px-3 py-2 text-sm text-emerald-700">{message}</p>;
}

/* ─────────────────────────── Auth ─────────────────────────── */

export function AdminLoginForm() {
  const router = useRouter();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  return (
    <form
      className="card w-full max-w-sm p-6"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        const res = await postJson("/api/auth/admin/login", { email, password });
        setBusy(false);
        if (!res.ok) {
          setError(res.error ?? "Sign-in failed");
          return;
        }
        router.push("/admin");
        router.refresh();
      }}
    >
      <h1 className="text-xl font-black text-slate-900">Admin sign-in</h1>
      <p className="mt-1 text-sm text-slate-500">SubTrack BH business dashboard</p>
      <div className="mt-5 space-y-4">
        <div>
          <label className="label" htmlFor="email">Email</label>
          <input id="email" className="input" type="email" autoComplete="username" required
            value={email} onChange={(e) => setEmail(e.target.value)} />
        </div>
        <div>
          <label className="label" htmlFor="password">Password</label>
          <input id="password" className="input" type="password" autoComplete="current-password" required
            value={password} onChange={(e) => setPassword(e.target.value)} />
        </div>
        <button className="btn-primary w-full" disabled={busy}>
          {busy ? "Signing in…" : "Sign in"}
        </button>
        <ErrorNote message={error} />
      </div>
    </form>
  );
}

/* ─────────────────────── Subscribers ─────────────────────── */

export function CreateSubscriberForm({
  plans,
  rooms,
}: {
  plans: { id: string; name: string; amountMinor: number }[];
  rooms: { id: string; name: string }[];
}) {
  const router = useRouter();
  const [form, setForm] = useState({ fullName: "", phone: "", pin: "", planId: "", roomId: "", notes: "" });
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const set = (k: string, v: string) => setForm((f) => ({ ...f, [k]: v }));

  return (
    <form
      className="card max-w-xl space-y-4 p-6"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        const res = await postJson("/api/admin/subscribers", {
          ...form,
          planId: form.planId || null,
          roomId: form.roomId || null,
        });
        setBusy(false);
        if (!res.ok) {
          setError(res.error ?? "Could not create subscriber");
          return;
        }
        router.push(`/admin/subscribers/${res.subscriberId}`);
        router.refresh();
      }}
    >
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <label className="label">Full name</label>
          <input className="input" required value={form.fullName} onChange={(e) => set("fullName", e.target.value)} />
        </div>
        <div>
          <label className="label">Phone (login)</label>
          <input className="input" required placeholder="0977 100 001" value={form.phone} onChange={(e) => set("phone", e.target.value)} />
        </div>
        <div>
          <label className="label">Portal PIN (4-8 digits)</label>
          <input className="input" required inputMode="numeric" pattern="\d{4,8}" value={form.pin} onChange={(e) => set("pin", e.target.value)} />
        </div>
        <div>
          <label className="label">Plan</label>
          <select className="input" value={form.planId} onChange={(e) => set("planId", e.target.value)}>
            <option value="">— none yet —</option>
            {plans.map((p) => (
              <option key={p.id} value={p.id}>{p.name} (K{(p.amountMinor / 100).toFixed(0)}/mo)</option>
            ))}
          </select>
        </div>
        <div>
          <label className="label">Room</label>
          <select className="input" value={form.roomId} onChange={(e) => set("roomId", e.target.value)}>
            <option value="">— none —</option>
            {rooms.map((r) => (
              <option key={r.id} value={r.id}>{r.name}</option>
            ))}
          </select>
        </div>
        <div className="sm:col-span-2">
          <label className="label">Notes</label>
          <input className="input" value={form.notes} onChange={(e) => set("notes", e.target.value)} />
        </div>
      </div>
      <p className="text-xs text-slate-500">
        Choosing a plan starts a 30-day subscription window and raises the first invoice automatically.
      </p>
      <button className="btn-primary" disabled={busy}>{busy ? "Saving…" : "Create subscriber"}</button>
      <ErrorNote message={error} />
    </form>
  );
}

export function SubscriberStatusForm({ subscriberId, status }: { subscriberId: string; status: string }) {
  const router = useRouter();
  const [value, setValue] = useState(status);
  const [error, setError] = useState<string | null>(null);
  return (
    <form
      className="flex items-center gap-2"
      onSubmit={async (e) => {
        e.preventDefault();
        setError(null);
        const res = await putJson(`/api/admin/subscribers/${subscriberId}`, { status: value });
        if (!res.ok) setError(res.error ?? "Update failed");
        else router.refresh();
      }}
    >
      <select className="input w-auto" value={value} onChange={(e) => setValue(e.target.value)}>
        <option value="ACTIVE">ACTIVE</option>
        <option value="SUSPENDED">SUSPENDED</option>
        <option value="ARCHIVED">ARCHIVED</option>
      </select>
      <button className="btn-secondary">Update</button>
      {error ? <span className="text-xs text-red-600">{error}</span> : null}
    </form>
  );
}

export function ResetPinForm({ subscriberId }: { subscriberId: string }) {
  const router = useRouter();
  const [pin, setPin] = useState("");
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  return (
    <form
      className="space-y-2"
      onSubmit={async (e) => {
        e.preventDefault();
        setMsg(null);
        setError(null);
        const res = await postJson(`/api/admin/subscribers/${subscriberId}/reset-pin`, { newPin: pin });
        if (!res.ok) setError(res.error ?? "Reset failed");
        else {
          setMsg("PIN reset. The subscriber must change it at next login.");
          setPin("");
          router.refresh();
        }
      }}
    >
      <div className="flex gap-2">
        <input
          className="input w-36"
          placeholder="New PIN"
          inputMode="numeric"
          pattern="\d{4,8}"
          required
          value={pin}
          onChange={(e) => setPin(e.target.value)}
        />
        <button className="btn-secondary">Reset PIN</button>
      </div>
      <ErrorNote message={error} />
      <OkNote message={msg} />
    </form>
  );
}

/* ─────────────────────── Payments ─────────────────────── */

export interface PaymentFormSubscriber {
  id: string;
  name: string;
}
export interface PaymentFormInvoice {
  id: string;
  number: string;
  subscriberId: string;
  outstandingMinor: number;
}

export function RecordPaymentForm({
  subscribers,
  invoices,
  defaultSubscriberId,
}: {
  subscribers: PaymentFormSubscriber[];
  invoices: PaymentFormInvoice[];
  defaultSubscriberId?: string;
}) {
  const router = useRouter();
  const [subscriberId, setSubscriberId] = useState(defaultSubscriberId ?? "");
  const [invoiceId, setInvoiceId] = useState("");
  const [amount, setAmount] = useState("");
  const [method, setMethod] = useState("CASH");
  const [note, setNote] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [msg, setMsg] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const subscriberInvoices = invoices.filter((i) => i.subscriberId === subscriberId);

  return (
    <form
      className="card space-y-4 p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        setError(null);
        setMsg(null);
        const res = await postJson("/api/admin/payments", {
          subscriberId,
          invoiceId: invoiceId || null,
          amountMinor: Math.round(parseFloat(amount) * 100),
          method,
          note: note || null,
        });
        setBusy(false);
        if (!res.ok) {
          setError(res.error ?? "Could not record payment");
          return;
        }
        setMsg(`Payment recorded. Receipt ${res.receiptNumber} issued.`);
        setAmount("");
        setNote("");
        router.refresh();
      }}
    >
      <h2 className="text-sm font-bold text-slate-900">Record a payment</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        <div>
          <label className="label">Subscriber</label>
          <select
            className="input"
            required
            value={subscriberId}
            onChange={(e) => {
              setSubscriberId(e.target.value);
              setInvoiceId("");
              setAmount("");
            }}
          >
            <option value="">Select…</option>
            {subscribers.map((s) => (
              <option key={s.id} value={s.id}>{s.name}</option>
            ))}
          </select>
        </div>
        <div>
          <label className="label">Against invoice (optional)</label>
          <select className="input" value={invoiceId} onChange={(e) => {
            setInvoiceId(e.target.value);
            const inv = subscriberInvoices.find((i) => i.id === e.target.value);
            if (inv) setAmount((inv.outstandingMinor / 100).toFixed(2));
          }}>
            <option value="">— not linked —</option>
            {subscriberInvoices.map((i) => (
              <option key={i.id} value={i.id}>
                {i.number} — K{(i.outstandingMinor / 100).toFixed(2)} due
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="label">Amount (K)</label>
          <input className="input" required inputMode="decimal" placeholder="e.g. 250.00" value={amount}
            onChange={(e) => setAmount(e.target.value)} />
        </div>
        <div>
          <label className="label">Method</label>
          <select className="input" value={method} onChange={(e) => setMethod(e.target.value)}>
            <option value="CASH">Cash</option>
            <option value="MTN_MOMO">MTN Mobile Money (office)</option>
            <option value="AIRTEL_MONEY">Airtel Money (office)</option>
            <option value="ZAMTEL">Zamtel Kwacha (office)</option>
            <option value="CARD">Card</option>
            <option value="BANK">Bank transfer</option>
            <option value="OTHER">Other</option>
          </select>
        </div>
        <div className="sm:col-span-2">
          <label className="label">Note (optional)</label>
          <input className="input" value={note} onChange={(e) => setNote(e.target.value)} />
        </div>
      </div>
      <button className="btn-primary" disabled={busy}>{busy ? "Saving…" : "Record payment"}</button>
      <ErrorNote message={error} />
      <OkNote message={msg} />
    </form>
  );
}

export function GenerateInvoicesButton({ subscriberId }: { subscriberId?: string }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  return (
    <div className="flex items-center gap-3">
      <button
        className="btn-secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setMsg(null);
          setError(null);
          const res = await postJson("/api/admin/invoices/generate", subscriberId ? { subscriberId } : {});
          setBusy(false);
          if (!res.ok) setError(res.error ?? "Generation failed");
          else {
            setMsg(`Created ${res.created} invoice${Number(res.created) === 1 ? "" : "s"}.`);
            router.refresh();
          }
        }}
      >
        {busy ? "Generating…" : subscriberId ? "Generate invoices" : "Generate all missing invoices"}
      </button>
      {msg ? <span className="text-sm text-emerald-700">{msg}</span> : null}
      {error ? <span className="text-sm text-red-600">{error}</span> : null}
    </div>
  );
}

/* ─────────────────────── Plans & rooms ─────────────────────── */

export function RenewSubscriptionButton({ subscriberId }: { subscriberId: string }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  return (
    <div className="flex items-center gap-3">
      <button
        className="btn-secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setMsg(null);
          setError(null);
          const res = await postJson(`/api/admin/subscribers/${subscriberId}/renew`, {});
          setBusy(false);
          if (!res.ok) setError(res.error ?? "Renewal failed");
          else {
            setMsg(`New window raised — invoice ${String(res.invoiceNumber)}.`);
            router.refresh();
          }
        }}
      >
        {busy ? "Raising window…" : "Renew / resubscribe"}
      </button>
      {msg ? <span className="text-sm text-emerald-700">{msg}</span> : null}
      {error ? <span className="text-sm text-red-600">{error}</span> : null}
    </div>
  );
}

export function CreatePlanForm() {
  const router = useRouter();
  const [form, setForm] = useState({ name: "", description: "", amount: "", cycleDays: "30", devices: "1", extraFee: "" });
  const [error, setError] = useState<string | null>(null);
  const set = (k: string, v: string) => setForm((f) => ({ ...f, [k]: v }));
  return (
    <form
      className="card space-y-3 p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setError(null);
        const res = await postJson("/api/admin/plans", {
          name: form.name,
          description: form.description || null,
          amountMinor: Math.round(parseFloat(form.amount) * 100),
          billingCycleDays: parseInt(form.cycleDays, 10),
          allowedDevices: parseInt(form.devices, 10),
          extraDeviceFeeMinor: form.extraFee ? Math.round(parseFloat(form.extraFee) * 100) : 0,
        });
        if (!res.ok) setError(res.error ?? "Could not create plan");
        else {
          setForm({ name: "", description: "", amount: "", cycleDays: "30", devices: "1", extraFee: "" });
          router.refresh();
        }
      }}
    >
      <h2 className="text-sm font-bold text-slate-900">New plan</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        <div><label className="label">Name</label><input className="input" required value={form.name} onChange={(e) => set("name", e.target.value)} /></div>
        <div><label className="label">Monthly price (K)</label><input className="input" required inputMode="decimal" value={form.amount} onChange={(e) => set("amount", e.target.value)} /></div>
        <div><label className="label">Cycle (days)</label><input className="input" inputMode="numeric" value={form.cycleDays} onChange={(e) => set("cycleDays", e.target.value)} /></div>
        <div><label className="label">Allowed devices</label><input className="input" inputMode="numeric" value={form.devices} onChange={(e) => set("devices", e.target.value)} /></div>
        <div className="sm:col-span-2"><label className="label">Description</label><input className="input" value={form.description} onChange={(e) => set("description", e.target.value)} /></div>
      </div>
      <button className="btn-primary">Create plan</button>
      <ErrorNote message={error} />
    </form>
  );
}

export function PlanToggle({ planId, isActive }: { planId: string; isActive: boolean }) {
  const router = useRouter();
  return (
    <button
      className={isActive ? "btn-secondary" : "btn-primary"}
      onClick={async () => {
        await putJson(`/api/admin/plans/${planId}`, { isActive: !isActive });
        router.refresh();
      }}
    >
      {isActive ? "Deactivate" : "Activate"}
    </button>
  );
}

export function CreateRoomForm() {
  const router = useRouter();
  const [name, setName] = useState("");
  const [capacity, setCapacity] = useState("1");
  const [error, setError] = useState<string | null>(null);
  return (
    <form
      className="card flex flex-wrap items-end gap-3 p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setError(null);
        const res = await postJson("/api/admin/rooms", { name, capacity: parseInt(capacity, 10) });
        if (!res.ok) setError(res.error ?? "Could not create room");
        else {
          setName("");
          router.refresh();
        }
      }}
    >
      <div className="flex-1 min-w-40"><label className="label">Room name</label><input className="input" required value={name} onChange={(e) => setName(e.target.value)} /></div>
      <div className="w-24"><label className="label">Capacity</label><input className="input" inputMode="numeric" value={capacity} onChange={(e) => setCapacity(e.target.value)} /></div>
      <button className="btn-primary">Add room</button>
      {error ? <span className="text-sm text-red-600">{error}</span> : null}
    </form>
  );
}

export function RoomToggle({ roomId, isActive }: { roomId: string; isActive: boolean }) {
  const router = useRouter();
  return (
    <button
      className={isActive ? "btn-secondary" : "btn-primary"}
      onClick={async () => {
        await putJson(`/api/admin/rooms/${roomId}`, { isActive: !isActive });
        router.refresh();
      }}
    >
      {isActive ? "Deactivate" : "Activate"}
    </button>
  );
}

/* ─────────────────────── Expenses ─────────────────────── */

export function CreateExpenseForm() {
  const router = useRouter();
  const [form, setForm] = useState({ category: "UTILITIES", amount: "", vendor: "", method: "CASH", note: "", spentOn: "" });
  const [error, setError] = useState<string | null>(null);
  const set = (k: string, v: string) => setForm((f) => ({ ...f, [k]: v }));
  return (
    <form
      className="card space-y-3 p-5"
      onSubmit={async (e) => {
        e.preventDefault();
        setError(null);
        const res = await postJson("/api/admin/expenses", {
          category: form.category,
          amountMinor: Math.round(parseFloat(form.amount) * 100),
          vendor: form.vendor || null,
          method: form.method,
          note: form.note || null,
          spentOn: form.spentOn || undefined,
        });
        if (!res.ok) setError(res.error ?? "Could not record expense");
        else {
          setForm({ ...form, amount: "", vendor: "", note: "" });
          router.refresh();
        }
      }}
    >
      <h2 className="text-sm font-bold text-slate-900">Record expense</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        <div>
          <label className="label">Category</label>
          <select className="input" value={form.category} onChange={(e) => set("category", e.target.value)}>
            {["UTILITIES", "EQUIPMENT", "MAINTENANCE", "RENT", "MARKETING", "SALARIES", "OTHER"].map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
        </div>
        <div><label className="label">Amount (K)</label><input className="input" required inputMode="decimal" value={form.amount} onChange={(e) => set("amount", e.target.value)} /></div>
        <div><label className="label">Vendor</label><input className="input" value={form.vendor} onChange={(e) => set("vendor", e.target.value)} /></div>
        <div>
          <label className="label">Method</label>
          <select className="input" value={form.method} onChange={(e) => set("method", e.target.value)}>
            {["CASH", "MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD", "BANK"].map((m) => (
              <option key={m} value={m}>{m.replace(/_/g, " ")}</option>
            ))}
          </select>
        </div>
        <div><label className="label">Date (YYYY-MM-DD)</label><input className="input" type="date" value={form.spentOn} onChange={(e) => set("spentOn", e.target.value)} /></div>
        <div><label className="label">Note</label><input className="input" value={form.note} onChange={(e) => set("note", e.target.value)} /></div>
      </div>
      <button className="btn-primary">Record expense</button>
      <ErrorNote message={error} />
    </form>
  );
}

/* ─────────────────────── Tickets & gateway ─────────────────────── */

export function TicketStatusForm({ ticketId, status }: { ticketId: string; status: string }) {
  const router = useRouter();
  const [value, setValue] = useState(status);
  return (
    <form
      className="flex items-center gap-2"
      onSubmit={async (e) => {
        e.preventDefault();
        await fetch(`/api/admin/tickets/${ticketId}`, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ status: value }),
        });
        router.refresh();
      }}
    >
      <select className="input w-auto" value={value} onChange={(e) => setValue(e.target.value)}>
        {["OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED"].map((s) => (
          <option key={s} value={s}>{s.replace(/_/g, " ")}</option>
        ))}
      </select>
      <button className="btn-secondary">Save</button>
    </form>
  );
}

export function GatewayVerifyButton({ intentId }: { intentId: string }) {
  const router = useRouter();
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<string | null>(null);
  return (
    <div className="flex items-center gap-2">
      <button
        className="btn-secondary"
        disabled={busy}
        onClick={async () => {
          setBusy(true);
          setMsg(null);
          const res = await postJson("/api/admin/gateway/verify", { intentId });
          setBusy(false);
          if (!res.ok) setMsg(res.error ?? "Verify failed");
          else {
            setMsg(String((res.intent as { status?: string })?.status ?? "done"));
            router.refresh();
          }
        }}
      >
        {busy ? "Verifying…" : "Verify"}
      </button>
      {msg ? <span className="text-xs text-slate-500">{msg}</span> : null}
    </div>
  );
}