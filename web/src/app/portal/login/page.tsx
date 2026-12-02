import { redirect } from "next/navigation";
import Link from "next/link";
import { getSubscriberSession } from "@/lib/auth/session";
import { SubscriberLoginForm } from "@/components/portal-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Subscriber sign-in" };

export default async function PortalLoginPage() {
  const session = await getSubscriberSession();
  if (session) redirect("/portal");
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-100 p-4">
      <Link href="/" className="mb-6 flex items-center gap-2">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-600 text-lg font-black text-white">S</span>
        <span className="text-lg font-bold text-slate-900">SubTrack BH</span>
      </Link>
      <SubscriberLoginForm />
      <p className="mt-4 text-xs text-slate-500">
        Not registered yet? Ask your internet provider&apos;s office to create your account.
      </p>
    </div>
  );
}