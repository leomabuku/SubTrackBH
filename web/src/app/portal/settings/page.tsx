import { getSubscriberSession } from "@/lib/auth/session";
import { PageHeader } from "@/components/ui";
import { ChangePinForm } from "@/components/portal-forms";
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

  return (
    <div>
      <PageHeader title="Settings" subtitle="Manage your portal security." />
      <ChangePinForm forced={change === "1"} />
      <div className="mt-6 text-sm text-slate-500">
        Trouble signing in? <PortalLogoutButton /> then use the office-reset PIN flow, or contact
        your provider via a support ticket.
      </div>
    </div>
  );
}