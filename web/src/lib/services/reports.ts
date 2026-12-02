import type { DbClient } from "../db";

export interface MonthlyReport {
  month: string;
  billedMinor: number;
  collectedMinor: number;
  expensesMinor: number;
  netMinor: number;
  byMethod: { method: string; count: number; totalMinor: number }[];
  byChannel: { channel: string; status: string; count: number; totalMinor: number }[];
  activeSubscribers: number;
  newSubscribers: number;
  overdueInvoiceCount: number;
  overdueInvoiceMinor: number;
}

/** month must be "YYYY-MM". All amounts in minor units. */
export async function monthlyReport(
  db: DbClient,
  businessId: string,
  month: string
): Promise<MonthlyReport> {
  const start = `${month}-01T00:00:00.000Z`;
  const [y, m] = month.split("-").map((n) => Number.parseInt(n, 10));
  const endDate = new Date(Date.UTC(y, m, 1)); // first day of next month
  const end = endDate.toISOString();
  const now = new Date().toISOString();

  const q = async <T>(sql: string, params: unknown[] = []): Promise<T> => {
    const res = await db.query<T>(sql, params);
    return res.rows[0];
  };

  const collected = await q<{ total: number }>(
    `SELECT COALESCE(SUM(amount_minor), 0)::int AS total
     FROM payments
     WHERE business_id = $1 AND status = 'CONFIRMED' AND paid_at >= $2 AND paid_at < $3`,
    [businessId, start, end]
  );
  const billed = await q<{ total: number }>(
    `SELECT COALESCE(SUM(amount_minor), 0)::int AS total
     FROM invoices
     WHERE business_id = $1 AND status <> 'VOID' AND issued_at >= $2 AND issued_at < $3`,
    [businessId, start, end]
  );
  const expenses = await q<{ total: number }>(
    `SELECT COALESCE(SUM(amount_minor), 0)::int AS total
     FROM expenses
     WHERE business_id = $1 AND status = 'RECORDED' AND spent_on >= $2 AND spent_on < $3`,
    [businessId, start, end]
  );
  const methods = await db.query<{ method: string; count: number; total: number }>(
    `SELECT method, COUNT(*)::int AS count, COALESCE(SUM(amount_minor), 0)::int AS total
     FROM payments
     WHERE business_id = $1 AND status = 'CONFIRMED' AND paid_at >= $2 AND paid_at < $3
     GROUP BY method ORDER BY total DESC`,
    [businessId, start, end]
  );
  const channels = await db.query<{ channel: string; status: string; count: number; total: number }>(
    `SELECT channel, status, COUNT(*)::int AS count, COALESCE(SUM(amount_minor), 0)::int AS total
     FROM payment_intents
     WHERE business_id = $1 AND created_at >= $2 AND created_at < $3
     GROUP BY channel, status ORDER BY total DESC`,
    [businessId, start, end]
  );
  const active = await q<{ n: number }>(
    `SELECT COUNT(*)::int AS n FROM subscribers WHERE business_id = $1 AND status = 'ACTIVE'`,
    [businessId]
  );
  const added = await q<{ n: number }>(
    `SELECT COUNT(*)::int AS n FROM subscribers
     WHERE business_id = $1 AND joined_at >= $2 AND joined_at < $3`,
    [businessId, start, end]
  );
  const overdue = await q<{ n: number; total: number }>(
    `SELECT COUNT(*)::int AS n, COALESCE(SUM(amount_minor), 0)::int AS total
     FROM invoices
     WHERE business_id = $1 AND status IN ('UNPAID', 'PARTIALLY_PAID') AND due_at < $2`,
    [businessId, now]
  );

  return {
    month,
    billedMinor: Number(billed?.total ?? 0),
    collectedMinor: Number(collected?.total ?? 0),
    expensesMinor: Number(expenses?.total ?? 0),
    netMinor:
      Number(collected?.total ?? 0) - Number(expenses?.total ?? 0),
    byMethod: methods.rows.map((r) => ({
      method: r.method,
      count: Number(r.count),
      totalMinor: Number(r.total),
    })),
    byChannel: channels.rows.map((r) => ({
      channel: r.channel,
      status: r.status,
      count: Number(r.count),
      totalMinor: Number(r.total),
    })),
    activeSubscribers: Number(active?.n ?? 0),
    newSubscribers: Number(added?.n ?? 0),
    overdueInvoiceCount: Number(overdue?.n ?? 0),
    overdueInvoiceMinor: Number(overdue?.total ?? 0),
  };
}

export function currentMonth(): string {
  return new Date().toISOString().slice(0, 7);
}