import { DataTable, EmptyState, StatusBadge, formatDate } from "@/components/ui";

export interface RouterRosterRow {
  username: string;
  fullName: string;
  accountStatus: string;
  accessState: string;
  enabled: boolean;
  endsAt: string | null;
  graceEndsAt: string | null;
  graceDaysLeft: number;
}

const ACCESS_LABEL: Record<string, string> = {
  active: "Active",
  grace: "Grace period",
  suspended: "Suspended",
  none: "Not subscribed",
};

const ACCESS_BADGE: Record<string, string> = {
  active: "bg-emerald-100 text-emerald-700",
  grace: "bg-amber-100 text-amber-700",
  suspended: "bg-red-100 text-red-700",
  none: "bg-slate-100 text-slate-600",
};

/**
 * Read-only view of the access list the router receives. Server-rendered;
 * the router pulls the machine-readable version from /api/router/sync.rsc.
 */
export function RouterRoster({ rows }: { rows: RouterRosterRow[] }) {
  const sorted = [...rows].sort((a, b) => Number(b.enabled) - Number(a.enabled) || a.username.localeCompare(b.username));

  return (
    <DataTable headers={["Hotspot user", "Subscriber", "Account", "Access", "Window ends", "Grace", "Router"]}>
      {sorted.map((r) => (
        <tr key={r.username} className="hover:bg-slate-50">
          <td className="table-td font-mono text-sm">{r.username}</td>
          <td className="table-td">
            <div className="font-medium text-slate-900">{r.fullName}</div>
          </td>
          <td className="table-td">
            <StatusBadge status={r.accountStatus} />
          </td>
          <td className="table-td">
            <span className={`badge ${ACCESS_BADGE[r.accessState] ?? "bg-slate-100 text-slate-600"}`}>
              {ACCESS_LABEL[r.accessState] ?? r.accessState}
            </span>
          </td>
          <td className="table-td whitespace-nowrap text-sm text-slate-600">
            {r.endsAt ? formatDate(r.endsAt) : "—"}
          </td>
          <td className="table-td whitespace-nowrap text-sm text-slate-600">
            {r.accessState === "grace"
              ? `${r.graceDaysLeft} day${r.graceDaysLeft === 1 ? "" : "s"} left`
              : r.graceEndsAt
                ? formatDate(r.graceEndsAt)
                : "—"}
          </td>
          <td className="table-td">
            {r.enabled ? (
              <span className="badge bg-emerald-100 text-emerald-700">Allowed</span>
            ) : (
              <span className="badge bg-red-100 text-red-700">Cut</span>
            )}
          </td>
        </tr>
      ))}
      {sorted.length === 0 && (
        <tr>
          <td colSpan={7}>
            <EmptyState message="Nothing to send to the router yet." />
          </td>
        </tr>
      )}
    </DataTable>
  );
}