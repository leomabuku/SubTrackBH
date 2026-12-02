import { redirect } from "next/navigation";
import { getAdminSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { AdminShell } from "@/components/shell";
import type { NavItem } from "@/components/nav";

export const dynamic = "force-dynamic";

const NAV_ITEMS: NavItem[] = [
  { href: "/admin", label: "Dashboard", icon: "📊" },
  { href: "/admin/subscribers", label: "Subscribers", icon: "👥" },
  { href: "/admin/invoices", label: "Invoices", icon: "🧾" },
  { href: "/admin/payments", label: "Payments", icon: "💰" },
  { href: "/admin/gateway", label: "Gateway", icon: "🏦" },
  { href: "/admin/playground", label: "Playground", icon: "🧪" },
  { href: "/admin/router", label: "Router", icon: "📡" },
  { href: "/admin/plans", label: "Plans", icon: "📶" },
  { href: "/admin/rooms", label: "Rooms", icon: "🚪" },
  { href: "/admin/expenses", label: "Expenses", icon: "🧮" },
  { href: "/admin/reports", label: "Reports", icon: "📈" },
  { href: "/admin/tickets", label: "Tickets", icon: "🎫" },
];

export default async function AdminLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  const session = await getAdminSession();
  if (!session) redirect("/admin/login");

  let businessName = "SubTrack BH";
  try {
    const db = await getDb();
    const res = await db.query<{ name: string }>(
      `SELECT name FROM businesses WHERE id = $1`,
      [session.businessId]
    );
    if (res.rows[0]) businessName = res.rows[0].name;
  } catch {
    // layout still renders without the business name
  }

  return (
    <AdminShell businessName={businessName} items={NAV_ITEMS}>
      {children}
    </AdminShell>
  );
}