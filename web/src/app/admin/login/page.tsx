import { redirect } from "next/navigation";
import { getAdminSession } from "@/lib/auth/session";
import { AdminLoginForm } from "@/components/admin-forms";

export const dynamic = "force-dynamic";

export const metadata = { title: "Admin sign-in" };

export default async function AdminLoginPage() {
  const session = await getAdminSession();
  if (session) redirect("/admin");
  return (
    <div className="flex min-h-screen items-center justify-center bg-slate-100 p-4">
      <AdminLoginForm />
    </div>
  );
}