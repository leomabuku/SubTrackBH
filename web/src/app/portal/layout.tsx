import { redirect } from "next/navigation";
import { getSubscriberSession } from "@/lib/auth/session";
import { PortalHeader, PortalLogoutButton } from "@/components/shell";
import type { NavItem } from "@/components/nav";

export const dynamic = "force-dynamic";

const NAV_ITEMS: NavItem[] = [
  { href: "/portal", label: "Home", icon: "🏠" },
  { href: "/portal/pay", label: "Pay", icon: "💳" },
  { href: "/portal/invoices", label: "Invoices", icon: "🧾" },
  { href: "/portal/payments", label: "History", icon: "🕘" },
  { href: "/portal/tickets", label: "Support", icon: "🎫" },
  { href: "/portal/settings", label: "Settings", icon: "⚙️" },
];

export default async function PortalLayout({
  children,
}: Readonly<{ children: React.ReactNode }>) {
  const session = await getSubscriberSession();
  if (!session) redirect("/portal/login");
  return (
    <div className="min-h-screen bg-slate-100">
      <div className="sticky top-0 z-30 flex justify-end bg-white px-4 pt-1.5 text-xs">
        <PortalLogoutButton />
      </div>
      <PortalHeader subscriberName={session.name} items={NAV_ITEMS} />
      <main className="mx-auto max-w-4xl p-4 md:p-8">{children}</main>
    </div>
  );
}