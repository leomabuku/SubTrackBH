import Link from "next/link";

export function formatMoney(minor: number): string {
  return `K${(minor / 100).toLocaleString("en-US", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  })}`;
}

export function formatDate(isoDate: string | null | undefined): string {
  if (!isoDate) return "—";
  const d = new Date(isoDate);
  if (Number.isNaN(d.getTime())) return "—";
  return d.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" });
}

export function formatDateTime(isoDate: string | null | undefined): string {
  if (!isoDate) return "—";
  const d = new Date(isoDate);
  if (Number.isNaN(d.getTime())) return "—";
  return (
    d.toLocaleDateString("en-GB", { day: "2-digit", month: "short" }) +
    " " +
    d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })
  );
}

const STATUS_STYLES: Record<string, string> = {
  // generic
  ACTIVE: "bg-emerald-100 text-emerald-700",
  CONFIRMED: "bg-emerald-100 text-emerald-700",
  SUCCESSFUL: "bg-emerald-100 text-emerald-700",
  PAID: "bg-emerald-100 text-emerald-700",
  RESOLVED: "bg-emerald-100 text-emerald-700",
  RECORDED: "bg-emerald-100 text-emerald-700",
  SUSPENDED: "bg-amber-100 text-amber-700",
  PENDING: "bg-amber-100 text-amber-700",
  PARTIALLY_PAID: "bg-amber-100 text-amber-700",
  UNPAID: "bg-amber-100 text-amber-800",
  OPEN: "bg-amber-100 text-amber-700",
  IN_PROGRESS: "bg-sky-100 text-sky-700",
  REVIEW_REQUIRED: "bg-orange-100 text-orange-700",
  EXPIRED: "bg-slate-200 text-slate-600",
  CANCELLED: "bg-slate-200 text-slate-600",
  VOID: "bg-slate-200 text-slate-600",
  VOIDED: "bg-slate-200 text-slate-600",
  ARCHIVED: "bg-slate-200 text-slate-600",
  FAILED: "bg-red-100 text-red-700",
  REVERSED: "bg-red-100 text-red-700",
};

export function StatusBadge({ status }: { status: string }) {
  const cls = STATUS_STYLES[status] ?? "bg-slate-100 text-slate-600";
  const label = status.replace(/_/g, " ").toLowerCase().replace(/^\w/, (c) => c.toUpperCase());
  return <span className={`badge ${cls}`}>{label}</span>;
}

export function StatCard({
  label,
  value,
  hint,
  accent = "text-slate-900",
}: {
  label: string;
  value: string;
  hint?: string;
  accent?: string;
}) {
  return (
    <div className="card p-5">
      <div className="text-xs font-semibold uppercase tracking-wide text-slate-500">{label}</div>
      <div className={`mt-2 text-2xl font-black ${accent}`}>{value}</div>
      {hint ? <div className="mt-1 text-xs text-slate-500">{hint}</div> : null}
    </div>
  );
}

export function PageHeader({
  title,
  subtitle,
  action,
}: {
  title: string;
  subtitle?: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="mb-6 flex flex-wrap items-start justify-between gap-4">
      <div>
        <h1 className="text-2xl font-black tracking-tight text-slate-900">{title}</h1>
        {subtitle ? <p className="mt-1 text-sm text-slate-500">{subtitle}</p> : null}
      </div>
      {action}
    </div>
  );
}

export function EmptyState({ message }: { message: string }) {
  return (
    <div className="px-4 py-10 text-center text-sm text-slate-500">{message}</div>
  );
}

export function DataTable({
  headers,
  children,
}: {
  headers: string[];
  children: React.ReactNode;
}) {
  return (
    <div className="card overflow-x-auto">
      <table className="min-w-full divide-y divide-slate-200">
        <thead className="bg-slate-50">
          <tr>
            {headers.map((h) => (
              <th key={h} className="table-th whitespace-nowrap">
                {h}
              </th>
            ))}
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100 bg-white">{children}</tbody>
      </table>
    </div>
  );
}

export function LinkButton({
  href,
  children,
  variant = "btn-secondary",
}: {
  href: string;
  children: React.ReactNode;
  variant?: string;
}) {
  return (
    <Link href={href} className={variant}>
      {children}
    </Link>
  );
}

export const CHANNEL_META: Record<
  string,
  { label: string; short: string; color: string; text: string }
> = {
  MTN_MOMO: { label: "MTN Mobile Money", short: "MTN", color: "bg-amber-400", text: "text-black" },
  AIRTEL_MONEY: { label: "Airtel Money", short: "Airtel", color: "bg-red-600", text: "text-white" },
  ZAMTEL: { label: "Zamtel Kwacha", short: "Zamtel", color: "bg-emerald-600", text: "text-white" },
  CARD: { label: "Debit / Credit Card", short: "Card", color: "bg-brand-600", text: "text-white" },
  CASH: { label: "Cash", short: "Cash", color: "bg-slate-500", text: "text-white" },
  BANK: { label: "Bank transfer", short: "Bank", color: "bg-slate-700", text: "text-white" },
  OTHER: { label: "Other", short: "Other", color: "bg-slate-400", text: "text-white" },
};

export function ChannelBadge({ channel }: { channel: string }) {
  const meta = CHANNEL_META[channel] ?? CHANNEL_META.OTHER;
  return (
    <span className="inline-flex items-center gap-2">
      <span
        className={`inline-flex h-6 w-6 items-center justify-center rounded-md text-[10px] font-black ${meta.color} ${meta.text}`}
      >
        {meta.short.slice(0, 2).toUpperCase()}
      </span>
      <span className="text-sm font-medium text-slate-700">{meta.label}</span>
    </span>
  );
}