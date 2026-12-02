import { getSubscriberSession } from "@/lib/auth/session";
import { getDb } from "@/lib/db";
import { PageHeader } from "@/components/ui";
import { ChangePinForm, UnlinkGoogleButton } from "@/components/portal-forms";
import { PortalLogoutButton } from "@/components/shell";

export const dynamic = "force-dynamic";
export const metadata = { title: "Settings" };

export default async function PortalSettingsPage({
  searchParams,
}: {
  searchParams: Promise<{ change?: string }>;
}) {
  const session = await getSubscriberSession();
  if (!session) return null;
  const { change } = await searchParams;

  const db = await getDb();
  const res = await db.query<{
    google_sub: string | null;
    avatar_url: string | null;
    email: string | null;
  }>(`SELECT google_sub, avatar_url, email FROM subscribers WHERE id = $1`, [session.sub]);
  const account = res.rows[0];

  return (
    <div>
      <PageHeader title="Settings" subtitle="Manage your portal security." />
      <ChangePinForm forced={change === "1"} />

      <div className="card mt-6 p-6">
        <h2 className="text-sm font-bold text-slate-900">Google sign-in</h2>
        {account?.google_sub ? (
          <div className="mt-3 flex flex-wrap items-center justify-between gap-4">
            <div className="flex items-center gap-3">
              {account.avatar_url ? (
                // Plain img: Google avatar URLs vary per account and change over
                // time, so next/image remote patterns would need constant edits.
                // eslint-disable-next-line @next/next/no-img-element
                <img
                  src={account.avatar_url}
                  alt=""
                  className="h-10 w-10 rounded-full"
                  referrerPolicy="no-referrer"
                />
              ) : null}
              <div>
                <p className="text-sm font-semibold text-emerald-700">Linked ✓</p>
                <p className="text-xs text-slate-500">
                  {account.email ?? "Your Google account"} — you can sign in with Google.
                </p>
              </div>
            </div>
            <UnlinkGoogleButton />
          </div>
        ) : (
          <p className="mt-2 text-sm text-slate-500">
            Not linked yet. Sign out and choose <span className="font-semibold">&ldquo;Continue with
            Google&rdquo;</span> on the sign-in page — you&apos;ll confirm once with your phone
            number and PIN, then Google becomes your sign-in method.
          </p>
        )}
      </div>

      <div className="mt-6 text-sm text-slate-500">
        Trouble signing in? <PortalLogoutButton /> then use the office-reset PIN flow, or contact
        your provider via a support ticket.
      </div>
    </div>
  );
}