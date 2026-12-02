import Link from "next/link";

const DOCS = [
  { href: "/terms", label: "Terms & Conditions" },
  { href: "/fair-use", label: "Fair Use Policy" },
  { href: "/refund-policy", label: "Refund & Cancellation Policy" },
];

/**
 * Public, unauthenticated chrome for the legal/policy documents that payment
 * providers and subscribers must be able to reach without signing in.
 */
export default function LegalLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-screen bg-slate-50">
      <header className="border-b border-slate-200 bg-white">
        <div className="mx-auto flex w-full max-w-3xl flex-wrap items-center justify-between gap-3 px-6 py-4">
          <Link href="/" className="flex items-center gap-2">
            <span className="flex h-8 w-8 items-center justify-center rounded-lg bg-brand-600 text-sm font-black text-white">
              S
            </span>
            <span className="font-bold tracking-tight text-slate-900">SubTrack BH</span>
          </Link>
          <nav className="flex flex-wrap gap-4 text-sm">
            {DOCS.map((d) => (
              <Link key={d.href} href={d.href} className="font-medium text-slate-600 hover:text-brand-600">
                {d.label}
              </Link>
            ))}
          </nav>
        </div>
      </header>

      <main className="mx-auto w-full max-w-3xl px-6 py-10">
        <div className="card p-6 sm:p-8">{children}</div>
        <p className="mt-6 text-center text-xs text-slate-400">
          <Link href="/" className="hover:text-brand-600">← Back to SubTrack BH</Link>
        </p>
      </main>
    </div>
  );
}