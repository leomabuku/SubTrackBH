"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";

export interface NavItem {
  href: string;
  label: string;
  icon: string;
}

export function SideNav({
  items,
  title,
  subtitle,
  onLogout,
  logoutLabel,
}: {
  items: NavItem[];
  title: string;
  subtitle?: string;
  onLogout: () => Promise<void> | void;
  logoutLabel: string;
}) {
  const pathname = usePathname();
  return (
    <div className="flex h-full flex-col">
      <div className="px-4 py-5">
        <div className="flex items-center gap-2">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-brand-600 text-sm font-black text-white">
            S
          </div>
          <div>
            <div className="text-sm font-bold text-white">{title}</div>
            {subtitle ? <div className="text-[11px] text-slate-400">{subtitle}</div> : null}
          </div>
        </div>
      </div>
      <nav className="flex-1 space-y-1 overflow-y-auto px-2">
        {items.map((item) => {
          const active =
            pathname === item.href ||
            (item.href !== "/admin" && item.href !== "/portal" && pathname.startsWith(item.href));
          return (
            <Link
              key={item.href}
              href={item.href}
              className={`nav-link ${active ? "nav-link-active" : ""}`}
            >
              <span aria-hidden>{item.icon}</span>
              {item.label}
            </Link>
          );
        })}
      </nav>
      <div className="border-t border-slate-800 p-3">
        <button type="button" onClick={onLogout} className="nav-link w-full">
          <span aria-hidden>🚪</span>
          {logoutLabel}
        </button>
      </div>
    </div>
  );
}

export function useLogout(href: string, apiPath: string) {
  const router = useRouter();
  return async () => {
    try {
      await fetch(apiPath, { method: "POST" });
    } catch {
      // ignore — clear locally regardless
    }
    router.push(href);
    router.refresh();
  };
}