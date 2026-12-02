"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { SideNav, useLogout, type NavItem } from "./nav";

function MobileNav({ items, onLogout }: { items: NavItem[]; onLogout: () => void }) {
  const pathname = usePathname();
  return (
    <div className="sticky top-0 z-20 border-b border-slate-800 bg-slate-900 md:hidden">
      <div className="flex items-center gap-1 overflow-x-auto px-2 py-2">
        {items.map((item) => {
          const active =
            pathname === item.href ||
            (item.href !== "/admin" && item.href !== "/portal" && pathname.startsWith(item.href));
          return (
            <Link
              key={item.href}
              href={item.href}
              className={`whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold ${
                active ? "bg-brand-600 text-white" : "text-slate-300"
              }`}
            >
              <span className="mr-1" aria-hidden>{item.icon}</span>
              {item.label}
            </Link>
          );
        })}
        <button
          type="button"
          onClick={onLogout}
          className="whitespace-nowrap rounded-lg px-3 py-1.5 text-xs font-semibold text-slate-400"
        >
          Sign out
        </button>
      </div>
    </div>
  );
}

export function AdminShell({
  businessName,
  items,
  children,
}: {
  businessName: string;
  items: NavItem[];
  children: React.ReactNode;
}) {
  const logout = useLogout("/admin/login", "/api/auth/admin/logout");
  return (
    <div className="min-h-screen bg-slate-100 md:flex">
      <aside className="sticky top-0 hidden h-screen w-60 shrink-0 bg-slate-900 md:block">
        <SideNav
          items={items}
          title={businessName}
          subtitle="SubTrack BH Admin"
          onLogout={logout}
          logoutLabel="Sign out"
        />
      </aside>
      <div className="min-w-0 flex-1">
        <MobileNav items={items} onLogout={logout} />
        <main className="p-4 md:p-8">{children}</main>
      </div>
    </div>
  );
}

export function PortalHeader({
  subscriberName,
  items,
}: {
  subscriberName: string;
  items: NavItem[];
}) {
  const pathname = usePathname();
  return (
    <header className="sticky top-0 z-20 border-b border-slate-200 bg-white/95 backdrop-blur">
      <div className="mx-auto flex max-w-4xl items-center justify-between gap-3 px-4 py-3">
        <Link href="/portal" className="flex items-center gap-2">
          <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-brand-600 text-xs font-black text-white">S</span>
          <span className="hidden text-sm font-bold text-slate-900 sm:block">
            SubTrack BH · {subscriberName.split(" ")[0]}
          </span>
        </Link>
        <nav className="flex items-center gap-1 overflow-x-auto">
          {items.map((item) => {
            const active =
              pathname === item.href ||
              (item.href !== "/portal" && pathname.startsWith(item.href));
            return (
              <Link
                key={item.href}
                href={item.href}
                className={`whitespace-nowrap rounded-lg px-2.5 py-1.5 text-xs font-semibold sm:px-3 sm:text-sm ${
                  active ? "bg-brand-600 text-white" : "text-slate-600 hover:bg-slate-100"
                }`}
              >
                <span className="mr-1" aria-hidden>{item.icon}</span>
                <span className="hidden sm:inline">{item.label}</span>
              </Link>
            );
          })}
        </nav>
      </div>
    </header>
  );
}

export function PortalLogoutButton() {
  const logout = useLogout("/portal/login", "/api/auth/subscriber/logout");
  return (
    <button type="button" onClick={logout} className="text-xs font-semibold text-slate-500 hover:text-red-600">
      Sign out
    </button>
  );
}