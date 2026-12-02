import { loadEnvFile } from "./load-env";
import { buildSeedRows } from "../src/lib/db/seed";

function sqlVal(v: unknown): string {
  if (v === null || v === undefined) return "NULL";
  if (typeof v === "number") return Number.isFinite(v) ? String(v) : "NULL";
  if (typeof v === "boolean") return v ? "TRUE" : "FALSE";
  return `'${String(v).replace(/'/g, "''")}'`;
}

function insert(table: string, row: Record<string, unknown>): string {
  const cols = Object.keys(row);
  return `INSERT INTO ${table} (${cols.join(", ")}) VALUES (${cols
    .map((c) => sqlVal(row[c]))
    .join(", ")}) ON CONFLICT (id) DO NOTHING;`;
}

async function main(): Promise<void> {
  loadEnvFile();
  const rows = await buildSeedRows();
  const out: string[] = [];
  out.push(insert("businesses", rows.business));
  out.push(insert("admin_users", rows.admin));
  rows.plans.forEach((p) => out.push(insert("plans", p)));
  rows.rooms.forEach((r) => out.push(insert("rooms", r)));
  rows.subscribers.forEach((s) => out.push(insert("subscribers", s)));
  rows.windows.forEach((w) => out.push(insert("subscription_windows", w)));
  rows.invoices.forEach((i) => out.push(insert("invoices", i)));
  rows.payments.forEach((p) => out.push(insert("payments", p)));
  rows.receipts.forEach((r) => out.push(insert("receipts", r)));
  rows.expenses.forEach((e) => out.push(insert("expenses", e)));
  rows.tickets.forEach((t) => out.push(insert("support_tickets", t)));
  rows.notifications.forEach((n) => out.push(insert("notifications", n)));
  rows.counters.forEach((c) =>
    out.push(
      `INSERT INTO document_counters (id, business_id, kind, next_number) VALUES ('biz_demo:${c.kind}', 'biz_demo', '${c.kind}', ${c.next}) ON CONFLICT (id) DO NOTHING;`
    )
  );
  process.stdout.write(out.join("\n") + "\n");
}

main().catch((err) => {
  console.error("[subtrack] export-seed-sql failed:", err);
  process.exit(1);
});