import Link from "next/link";

export default function LandingPage() {
  return (
    <div className="flex min-h-screen flex-col bg-slate-950 text-white">
      <header className="mx-auto flex w-full max-w-5xl items-center justify-between px-6 py-6">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-600 text-lg font-black">
            S
          </div>
          <span className="text-lg font-bold tracking-tight">SubTrack BH</span>
        </div>
        <span className="badge bg-slate-800 text-slate-300">Web platform</span>
      </header>

      <main className="mx-auto flex w-full max-w-5xl flex-1 flex-col items-center justify-center gap-10 px-6 py-12">
        <div className="text-center">
          <h1 className="text-4xl font-black tracking-tight md:text-5xl">
            Manage boarding-house internet
            <span className="block text-brand-400">subscriptions &amp; payments</span>
          </h1>
          <p className="mx-auto mt-4 max-w-2xl text-slate-400">
            One platform for the business and its subscribers — manage plans, rooms,
            invoices and accounting, and let subscribers pay online with MTN Mobile
            Money, Airtel Money, Zamtel Kwacha or a debit/credit card through DPO Pay.
          </p>
        </div>

        <div className="grid w-full gap-6 md:grid-cols-2">
          <Link
            href="/admin"
            className="card group border border-slate-800 bg-slate-900 p-8 transition hover:border-brand-500"
          >
            <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl bg-brand-600/20 text-2xl">
              🏢
            </div>
            <h2 className="text-xl font-bold">Business dashboard</h2>
            <p className="mt-2 text-sm text-slate-400">
              Subscribers, rooms, plans, invoices, payments, expenses, reports, and the
              payment gateway console. For the business owner and staff.
            </p>
            <span className="mt-6 inline-flex items-center gap-2 text-sm font-semibold text-brand-400 group-hover:text-brand-300">
              Sign in as admin →
            </span>
          </Link>

          <Link
            href="/portal"
            className="card group border border-slate-800 bg-slate-900 p-8 transition hover:border-brand-500"
          >
            <div className="mb-4 flex h-12 w-12 items-center justify-center rounded-xl bg-emerald-600/20 text-2xl">
              📱
            </div>
            <h2 className="text-xl font-bold">Subscriber portal</h2>
            <p className="mt-2 text-sm text-slate-400">
              Check your plan and balance, view invoices and receipts, raise support
              tickets, and pay with mobile money or card — right from your phone.
            </p>
            <span className="mt-6 inline-flex items-center gap-2 text-sm font-semibold text-emerald-400 group-hover:text-emerald-300">
              Sign in with phone &amp; PIN →
            </span>
          </Link>
        </div>

        <div className="grid w-full gap-4 text-center text-sm text-slate-400 md:grid-cols-4">
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 px-4 py-3">
            <span className="block font-bold text-amber-400">MTN MoMo</span>
            mobile money
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 px-4 py-3">
            <span className="block font-bold text-red-400">Airtel Money</span>
            mobile money
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 px-4 py-3">
            <span className="block font-bold text-emerald-400">Zamtel Kwacha</span>
            mobile money
          </div>
          <div className="rounded-lg border border-slate-800 bg-slate-900/60 px-4 py-3">
            <span className="block font-bold text-brand-400">Cards</span>
            Visa / Mastercard
          </div>
        </div>
      </main>

      <footer className="border-t border-slate-800 px-6 py-6 text-center text-xs text-slate-500">
        <div className="mb-3 flex flex-wrap items-center justify-center gap-x-5 gap-y-2">
          <Link href="/terms" className="font-medium text-slate-400 hover:text-brand-400">
            Terms &amp; Conditions
          </Link>
          <Link href="/fair-use" className="font-medium text-slate-400 hover:text-brand-400">
            Fair Use Policy
          </Link>
          <Link href="/refund-policy" className="font-medium text-slate-400 hover:text-brand-400">
            Refund &amp; Cancellation Policy
          </Link>
        </div>
        SubTrack BH · Works on desktop, tablet and phone — installable as an app (PWA) ·
        Companion Android apps: SubTrack BH Admin &amp; SubTrack BH
      </footer>
    </div>
  );
}