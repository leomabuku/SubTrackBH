import { redirect } from "next/navigation";
import Link from "next/link";
import { cookies } from "next/headers";
import { getSubscriberSession } from "@/lib/auth/session";
import { OAUTH_LINK_COOKIE, verifyLinkToken } from "@/lib/auth/google";
import { GoogleLinkForm } from "@/components/portal-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Link Google account" };

/**
 * One-time confirmation page shown after Google sign-in when the Google
 * account is not yet attached to a subscriber record: the user proves
 * ownership with the phone number + PIN the office registered.
 */
export default async function GoogleLinkPage() {
  const session = await getSubscriberSession();
  if (session) redirect("/portal");

  const jar = await cookies();
  const profile = await verifyLinkToken(jar.get(OAUTH_LINK_COOKIE)?.value);
  if (!profile) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center bg-slate-100 p-4">
        <div className="card w-full max-w-sm p-6 text-center">
          <h1 className="text-xl font-black text-slate-900">Session expired</h1>
          <p className="mt-2 text-sm text-slate-500">
            Your Google sign-in session expired. Please try signing in with Google again.
          </p>
          <Link href="/portal/login" className="btn-primary mt-5 inline-block">
            Back to sign-in
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-100 p-4">
      <GoogleLinkForm email={profile.email} name={profile.name} />
    </div>
  );
}