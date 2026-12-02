import { redirect } from "next/navigation";
import Link from "next/link";
import { getSubscriberSession } from "@/lib/auth/session";
import { googleConfigured } from "@/lib/auth/google";
import { SubscriberLoginForm } from "@/components/portal-forms";

export const dynamic = "force-dynamic";
export const metadata = { title: "Subscriber sign-in" };

const ERROR_MESSAGES: Record<string, string> = {
  google_denied: "Google sign-in was cancelled.",
  google_state: "Google sign-in timed out or failed validation. Please try again.",
  google_failed: "Google sign-in failed. Please try again.",
  google_not_configured:
    "Google sign-in is not set up yet — please use your phone number and PIN, or ask your provider to finish the setup.",
};

function GoogleLogo() {
  return (
    <svg className="h-5 w-5 rounded-full bg-white p-0.5" viewBox="0 0 48 48" aria-hidden="true">
      <path fill="#FFC107" d="M43.6 20.1H42V20H24v8h11.3C33.7 32.7 29.2 36 24 36c-6.6 0-12-5.4-12-12s5.4-12 12-12c3.1 0 5.8 1.2 7.9 3l5.7-5.7C34.1 6.1 29.3 4 24 4 13 4 4 13 4 24s9 20 20 20 20-9 20-20c0-1.3-.1-2.6-.4-3.9z" />
      <path fill="#FF3D00" d="M6.3 14.7l6.6 4.8C14.7 15.1 19 12 24 12c3.1 0 5.8 1.2 7.9 3l5.7-5.7C34.1 6.1 29.3 4 24 4 16.3 4 9.7 8.3 6.3 14.7z" />
      <path fill="#4CAF50" d="M24 44c5.2 0 9.9-2 13.4-5.2l-6.2-5.2C29.2 35.1 26.7 36 24 36c-5.2 0-9.6-3.3-11.3-8l-6.5 5C9.5 39.6 16.2 44 24 44z" />
      <path fill="#1976D2" d="M43.6 20.1H42V20H24v8h11.3c-.8 2.2-2.2 4.2-4.1 5.6l6.2 5.2C36.9 39.2 44 34 44 24c0-1.3-.1-2.6-.4-3.9z" />
    </svg>
  );
}

export default async function PortalLoginPage({
  searchParams,
}: {
  searchParams: Promise<{ error?: string }>;
}) {
  const session = await getSubscriberSession();
  if (session) redirect("/portal");
  const { error } = await searchParams;
  const errorMessage = error ? ERROR_MESSAGES[error] ?? error : null;

  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-slate-100 p-4">
      <Link href="/" className="mb-6 flex items-center gap-2">
        <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-brand-600 text-lg font-black text-white">S</span>
        <span className="text-lg font-bold text-slate-900">SubTrack BH</span>
      </Link>

      {errorMessage ? (
        <p className="mb-4 w-full max-w-sm rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700">
          {errorMessage}
        </p>
      ) : null}

      {googleConfigured() ? (
        <div className="w-full max-w-sm">
          <a
            href="/api/auth/google/start"
            className="btn-primary flex w-full items-center justify-center gap-3"
          >
            <GoogleLogo />
            Continue with Google
          </a>
          <div className="my-4 flex items-center gap-3 text-xs text-slate-400">
            <span className="h-px flex-1 bg-slate-200" />
            or use phone &amp; PIN
            <span className="h-px flex-1 bg-slate-200" />
          </div>
        </div>
      ) : null}

      <SubscriberLoginForm />
      <p className="mt-4 text-xs text-slate-500">
        Not registered yet? Ask your internet provider&apos;s office to create your account.
      </p>
    </div>
  );
}