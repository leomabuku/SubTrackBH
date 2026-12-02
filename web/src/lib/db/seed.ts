import { hash as bcryptHash } from "bcryptjs";
import type { DbClient } from "./index";
import { hashPin } from "../auth/pin";

/**
 * Demo seed data for first run.
 *
 * Mirrors the kind of data the Android admin app keeps in Room: a boarding
 * house business with plans, rooms, subscribers, subscription windows,
 * invoices, confirmed payments, receipts, expenses, tickets and notifications.
 *
 * Only used when the database is empty. Never put real subscriber data here.
 */

export interface SeedResult {
  seeded: boolean;
  businessId: string;
  businessName: string;
  adminEmail: string;
  adminPassword: string;
  demoPin: string;
}

const DEMO_PIN = "1234";

function iso(daysFromNow: number, hour = 9): string {
  const d = new Date();
  d.setUTCDate(d.getUTCDate() + daysFromNow);
  d.setUTCHours(hour, 0, 0, 0);
  return d.toISOString();
}

interface PlanSeed {
  id: string;
  name: string;
  description: string;
  amountMinor: number;
  devices: number;
}

interface SubscriberSeed {
  id: string;
  name: string;
  phone: string;
  room: string;
  plan: string;
  status: "ACTIVE" | "SUSPENDED";
  joinedDays: number;
  windowStart: number;
  windowEnd: number;
  invoice?: { paidMinor: number; paidDaysAgo: number; method: string; note?: string };
  pinChangeRequired?: boolean;
}

export function planSeeds(): PlanSeed[] {
  return [
    // One package only: K150 unlimited per 30-day window, subject to the
    // Fair Use Policy. The retired speed tiers are kept out of fresh installs.
    {
      id: "pl_unlimited_k150",
      name: "Unlimited K150",
      description:
        "Unlimited internet for one 30-day subscription window. K150 flat rate. Subject to the Fair Use Policy.",
      amountMinor: 15_000,
      devices: 1,
    },
  ];
}

export function subscriberSeeds(): SubscriberSeed[] {
  return [
    { id: "sub_s1", name: "Chanda Mwansa", phone: "260977100001", room: "rm_r1", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -120, windowStart: -10, windowEnd: 20 },
    { id: "sub_s2", name: "Bwalya Kapinga", phone: "260977100002", room: "rm_r2", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -200, windowStart: -45, windowEnd: -15, invoice: undefined },
    { id: "sub_s3", name: "Mulenga Chileshe", phone: "260966100003", room: "rm_r3", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -90, windowStart: -25, windowEnd: 5, invoice: { paidMinor: 15_000, paidDaysAgo: 24, method: "MTN_MOMO" } },
    { id: "sub_s4", name: "Natason Kalaba", phone: "260955100004", room: "rm_r4", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -60, windowStart: -5, windowEnd: 25, invoice: { paidMinor: 15_000, paidDaysAgo: 4, method: "AIRTEL_MONEY" } },
    { id: "sub_s5", name: "Grace Mutale", phone: "260977100005", room: "rm_r5", plan: "pl_unlimited_k150", status: "SUSPENDED", joinedDays: -300, windowStart: -60, windowEnd: -30 },
    { id: "sub_s6", name: "Emmanuel Banda", phone: "260966100006", room: "rm_r6", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -150, windowStart: -15, windowEnd: 15, invoice: { paidMinor: 10_000, paidDaysAgo: 10, method: "CASH", note: "Part payment at office" } },
    { id: "sub_s7", name: "Jessica Zulu", phone: "260955100007", room: "rm_r1", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -3, windowStart: -3, windowEnd: 27 },
    { id: "sub_s8", name: "Peter Mwape", phone: "260977100008", room: "rm_r2", plan: "pl_unlimited_k150", status: "ACTIVE", joinedDays: -80, windowStart: -20, windowEnd: 10, pinChangeRequired: true },
  ];
}

export async function buildSeedRows(): Promise<{
  business: Record<string, unknown>;
  admin: Record<string, unknown>;
  plans: Record<string, unknown>[];
  rooms: Record<string, unknown>[];
  subscribers: Record<string, unknown>[];
  windows: Record<string, unknown>[];
  invoices: Record<string, unknown>[];
  payments: Record<string, unknown>[];
  receipts: Record<string, unknown>[];
  expenses: Record<string, unknown>[];
  tickets: Record<string, unknown>[];
  notifications: Record<string, unknown>[];
  counters: { kind: string; next: number }[];
}> {
  const businessId = "biz_demo";
  const businessName = process.env.SEED_BUSINESS_NAME?.trim() || "Kitwe Demo Boarding House";
  const adminEmail = process.env.SEED_ADMIN_EMAIL?.trim() || "admin@subtrack.test";
  const adminPassword = process.env.SEED_ADMIN_PASSWORD?.trim() || "admin12345";
  const adminName = process.env.SEED_ADMIN_NAME?.trim() || "Business Admin";
  const now = new Date().toISOString();

  const plans = planSeeds().map((p) => ({
    id: p.id,
    business_id: businessId,
    name: p.name,
    description: p.description,
    amount_minor: p.amountMinor,
    billing_cycle_days: 30,
    allowed_devices: p.devices,
    extra_device_fee_minor: 5_000,
    is_active: true,
    created_at: now,
  }));

  const rooms = [1, 2, 3, 4, 5, 6].map((n) => ({
    id: `rm_r${n}`,
    business_id: businessId,
    name: `Room ${n}`,
    capacity: n % 2 === 0 ? 2 : 1,
    notes: null,
    is_active: true,
    created_at: now,
  }));

  const planById = new Map(plans.map((p) => [p.id as string, p]));
  const pinHash = hashPin(DEMO_PIN);

  const subscribers: Record<string, unknown>[] = [];
  const windows: Record<string, unknown>[] = [];
  const invoices: Record<string, unknown>[] = [];
  const payments: Record<string, unknown>[] = [];
  const receipts: Record<string, unknown>[] = [];

  let invNo = 1001;
  let rcpNo = 1001;

  for (const s of subscriberSeeds()) {
    const plan = planById.get(s.plan)!;
    subscribers.push({
      id: s.id,
      business_id: businessId,
      full_name: s.name,
      phone: s.phone,
      phone_alt: null,
      email: null,
      room_id: s.room,
      plan_id: s.plan,
      status: s.status,
      pin_hash: pinHash,
      pin_change_required: s.pinChangeRequired ?? false,
      login_failures: 0,
      locked_until: null,
      notes: null,
      joined_at: iso(s.joinedDays),
      created_at: iso(s.joinedDays),
      updated_at: now,
    });

    const windowId = `win_${s.id}`;
    windows.push({
      id: windowId,
      business_id: businessId,
      subscriber_id: s.id,
      plan_id: s.plan,
      starts_at: iso(s.windowStart),
      ends_at: iso(s.windowEnd),
      amount_minor: plan.amount_minor,
      status: s.windowEnd < 0 ? "EXPIRED" : "ACTIVE",
      created_at: iso(s.windowStart),
    });

    const invoiceId = `inv_${s.id}`;
    const invoiceNumber = `INV-${String(invNo++).padStart(6, "0")}`;
    const dueAt = iso(s.windowEnd);
    let invoiceStatus = "UNPAID";
    invoices.push({
      id: invoiceId,
      business_id: businessId,
      subscriber_id: s.id,
      number: invoiceNumber,
      window_id: windowId,
      amount_minor: plan.amount_minor,
      currency: "ZMW",
      issued_at: iso(s.windowStart),
      due_at: dueAt,
      status: invoiceStatus,
      notes: null,
      created_at: iso(s.windowStart),
    });

    if (s.invoice && s.invoice.paidMinor > 0) {
      const paidAt = iso(-s.invoice.paidDaysAgo);
      const paymentId = `pay_${s.id}`;
      payments.push({
        id: paymentId,
        business_id: businessId,
        subscriber_id: s.id,
        invoice_id: invoiceId,
        amount_minor: s.invoice.paidMinor,
        currency: "ZMW",
        method: s.invoice.method,
        status: "CONFIRMED",
        reference: s.invoice.method === "CASH" ? null : `SEED-${s.id.toUpperCase()}`,
        gateway_intent_id: null,
        recorded_by: s.invoice.method === "CASH" ? "adm_demo" : "SUBSCRIBER_ONLINE",
        notes: s.invoice.note ?? null,
        paid_at: paidAt,
        created_at: paidAt,
      });
      if (s.invoice.method !== "CASH") {
        receipts.push({
          id: `rcp_${s.id}`,
          business_id: businessId,
          payment_id: paymentId,
          number: `RCP-${String(rcpNo++).padStart(6, "0")}`,
          amount_minor: s.invoice.paidMinor,
          issued_at: paidAt,
          created_at: paidAt,
        });
      }
      const outstanding = plan.amount_minor - s.invoice.paidMinor;
      invoiceStatus = outstanding <= 0 ? "PAID" : "PARTIALLY_PAID";
      const inv = invoices[invoices.length - 1];
      inv.status = invoiceStatus;
    }
  }

  const expenses = [
    { id: "exp_e1", business_id: businessId, category: "UTILITIES", amount_minor: 85_000, vendor: "ZESCO", method: "BANK", note: "Electricity top-up", status: "RECORDED", spent_on: iso(-5), created_at: now },
    { id: "exp_e2", business_id: businessId, category: "EQUIPMENT", amount_minor: 120_000, vendor: "Lusaka Tech Store", method: "MTN_MOMO", note: "Replacement router", status: "RECORDED", spent_on: iso(-20), created_at: now },
    { id: "exp_e3", business_id: businessId, category: "MAINTENANCE", amount_minor: 30_000, vendor: null, method: "CASH", note: "Fiber repair", status: "RECORDED", spent_on: iso(-10), created_at: now },
    { id: "exp_e4", business_id: businessId, category: "UTILITIES", amount_minor: 85_000, vendor: "ZESCO", method: "BANK", note: "Electricity top-up (previous month)", status: "RECORDED", spent_on: iso(-35), created_at: now },
  ];

  const tickets = [
    { id: "tkt_t1", business_id: businessId, subscriber_id: "sub_s2", kind: "INTERNET_DOWN", subject: "Internet down since last night", body: "No connection since 21:00.", status: "RESOLVED", created_at: iso(-2), updated_at: iso(-1) },
    { id: "tkt_t2", business_id: businessId, subscriber_id: "sub_s4", kind: "DEVICE_CHANGE", subject: "Request to swap router", body: "Current router has no 5GHz.", status: "OPEN", created_at: iso(-1), updated_at: iso(-1) },
    { id: "tkt_t3", business_id: businessId, subscriber_id: "sub_s7", kind: "GENERAL", subject: "How do I pay online?", body: "First month here, saw Pay Now in the app.", status: "IN_PROGRESS", created_at: iso(-3), updated_at: iso(-2) },
  ];

  const notifications = [
    { id: "ntf_n1", business_id: businessId, subscriber_id: "sub_s3", title: "Payment received", body: "We received your payment of K700.00. Thank you!", kind: "PAYMENT", read_at: null, created_at: iso(-24) },
    { id: "ntf_n2", business_id: businessId, subscriber_id: "sub_s2", title: "Subscription expired", body: "Your subscription window has ended. Please settle your balance to avoid interruption.", kind: "WARNING", read_at: null, created_at: iso(-14) },
    { id: "ntf_n3", business_id: businessId, subscriber_id: "sub_s6", title: "Part payment received", body: "We received K200.00 of your K400.00 invoice.", kind: "PAYMENT", read_at: null, created_at: iso(-10) },
  ];

  return {
    business: {
      id: businessId,
      name: businessName,
      currency: "ZMW",
      phone: "260977000000",
      address: "Kitwe, Copperbelt Province, Zambia",
      created_at: now,
    },
    admin: {
      id: "adm_demo",
      business_id: businessId,
      email: adminEmail,
      name: adminName,
      password_hash: await bcryptHash(adminPassword, 10),
      created_at: now,
    },
    plans,
    rooms,
    subscribers,
    windows,
    invoices,
    payments,
    receipts,
    expenses,
    tickets,
    notifications,
    counters: [
      { kind: "INV", next: invNo },
      { kind: "RCP", next: rcpNo },
    ],
  };
}

export async function seedIfEmpty(db: DbClient): Promise<SeedResult> {
  const count = await db.query<{ n: number }>(`SELECT COUNT(*)::int AS n FROM businesses`);
  if (Number(count.rows[0]?.n ?? 0) > 0) {
    return {
      seeded: false,
      businessId: "",
      businessName: "",
      adminEmail: "",
      adminPassword: "",
      demoPin: DEMO_PIN,
    };
  }

  const rows = await buildSeedRows();

  await db.query(
    `INSERT INTO businesses (id, name, currency, phone, address, created_at)
     VALUES ($1,$2,$3,$4,$5,$6)
     ON CONFLICT (id) DO NOTHING`,
    [rows.business.id, rows.business.name, rows.business.currency, rows.business.phone, rows.business.address, rows.business.created_at]
  );
  await db.query(
    `INSERT INTO admin_users (id, business_id, email, name, password_hash, created_at)
     VALUES ($1,$2,$3,$4,$5,$6) ON CONFLICT (id) DO NOTHING`,
    [rows.admin.id, rows.admin.business_id, rows.admin.email, rows.admin.name, rows.admin.password_hash, rows.admin.created_at]
  );

  for (const p of rows.plans) {
    await db.query(
      `INSERT INTO plans (id, business_id, name, description, amount_minor, billing_cycle_days, allowed_devices, extra_device_fee_minor, is_active, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) ON CONFLICT (id) DO NOTHING`,
      [p.id, p.business_id, p.name, p.description, p.amount_minor, p.billing_cycle_days, p.allowed_devices, p.extra_device_fee_minor, p.is_active, p.created_at]
    );
  }
  for (const r of rows.rooms) {
    await db.query(
      `INSERT INTO rooms (id, business_id, name, capacity, notes, is_active, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7) ON CONFLICT (id) DO NOTHING`,
      [r.id, r.business_id, r.name, r.capacity, r.notes, r.is_active, r.created_at]
    );
  }
  for (const s of rows.subscribers) {
    await db.query(
      `INSERT INTO subscribers (id, business_id, full_name, phone, phone_alt, email, room_id, plan_id, status, pin_hash, pin_change_required, login_failures, locked_until, notes, joined_at, created_at, updated_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14,$15,$16,$17) ON CONFLICT (id) DO NOTHING`,
      [s.id, s.business_id, s.full_name, s.phone, s.phone_alt, s.email, s.room_id, s.plan_id, s.status, s.pin_hash, s.pin_change_required, s.login_failures, s.locked_until, s.notes, s.joined_at, s.created_at, s.updated_at]
    );
  }
  for (const w of rows.windows) {
    await db.query(
      `INSERT INTO subscription_windows (id, business_id, subscriber_id, plan_id, starts_at, ends_at, amount_minor, status, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9) ON CONFLICT (id) DO NOTHING`,
      [w.id, w.business_id, w.subscriber_id, w.plan_id, w.starts_at, w.ends_at, w.amount_minor, w.status, w.created_at]
    );
  }
  for (const i of rows.invoices) {
    await db.query(
      `INSERT INTO invoices (id, business_id, subscriber_id, number, window_id, amount_minor, currency, issued_at, due_at, status, notes, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12) ON CONFLICT (id) DO NOTHING`,
      [i.id, i.business_id, i.subscriber_id, i.number, i.window_id, i.amount_minor, i.currency, i.issued_at, i.due_at, i.status, i.notes, i.created_at]
    );
  }
  for (const p of rows.payments) {
    await db.query(
      `INSERT INTO payments (id, business_id, subscriber_id, invoice_id, amount_minor, currency, method, status, reference, gateway_intent_id, recorded_by, notes, paid_at, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10,$11,$12,$13,$14) ON CONFLICT (id) DO NOTHING`,
      [p.id, p.business_id, p.subscriber_id, p.invoice_id, p.amount_minor, p.currency, p.method, p.status, p.reference, p.gateway_intent_id, p.recorded_by, p.notes, p.paid_at, p.created_at]
    );
  }
  for (const r of rows.receipts) {
    await db.query(
      `INSERT INTO receipts (id, business_id, payment_id, number, amount_minor, issued_at, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7) ON CONFLICT (id) DO NOTHING`,
      [r.id, r.business_id, r.payment_id, r.number, r.amount_minor, r.issued_at, r.created_at]
    );
  }
  for (const e of rows.expenses) {
    await db.query(
      `INSERT INTO expenses (id, business_id, category, amount_minor, vendor, method, note, status, spent_on, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9,$10) ON CONFLICT (id) DO NOTHING`,
      [e.id, e.business_id, e.category, e.amount_minor, e.vendor, e.method, e.note, e.status, e.spent_on, e.created_at]
    );
  }
  for (const t of rows.tickets) {
    await db.query(
      `INSERT INTO support_tickets (id, business_id, subscriber_id, kind, subject, body, status, created_at, updated_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8,$9) ON CONFLICT (id) DO NOTHING`,
      [t.id, t.business_id, t.subscriber_id, t.kind, t.subject, t.body, t.status, t.created_at, t.updated_at]
    );
  }
  for (const n of rows.notifications) {
    await db.query(
      `INSERT INTO notifications (id, business_id, subscriber_id, title, body, kind, read_at, created_at)
       VALUES ($1,$2,$3,$4,$5,$6,$7,$8) ON CONFLICT (id) DO NOTHING`,
      [n.id, n.business_id, n.subscriber_id, n.title, n.body, n.kind, n.read_at, n.created_at]
    );
  }
  for (const c of rows.counters) {
    await db.query(
      `INSERT INTO document_counters (id, business_id, kind, next_number)
       VALUES ($1,$2,$3,$4) ON CONFLICT (id) DO NOTHING`,
      [`biz_demo:${c.kind}`, "biz_demo", c.kind, c.next]
    );
  }

  return {
    seeded: true,
    businessId: "biz_demo",
    businessName: String(rows.business.name),
    adminEmail: String(rows.admin.email),
    adminPassword: process.env.SEED_ADMIN_PASSWORD?.trim() || "admin12345",
    demoPin: DEMO_PIN,
  };
}