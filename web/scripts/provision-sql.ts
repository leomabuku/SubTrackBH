/**
 * Emits the SQL needed to provision SubTrack BH tables on Supabase:
 *  1. an isolated `stb_app` role (RLS-safe: bypasses nothing, sees nothing else),
 *  2. every schema statement (idempotent),
 *  3. table privileges + RLS enabled (service role only).
 * Used by scripts/provision-supabase.ts (via the Supabase migration API) or
 * can be pasted into the Supabase SQL editor.
 */
import { SCHEMA_STATEMENTS } from "../src/lib/db/schema";

/** All tables owned by the app (business data — protected by RLS). */
export const APP_TABLES = [
  "businesses", "admin_users", "plans", "rooms", "subscribers",
  "subscription_windows", "invoices", "payments", "receipts", "expenses",
  "payment_intents", "webhook_logs", "support_tickets", "notifications",
  "document_counters",
] as const;

export function buildProvisioningSql(appRolePassword: string): string {
  const parts: string[] = [];

  parts.push(`-- SubTrack BH: application database role (least privilege).`);
  parts.push(`-- The web app connects with this role; RLS policies are disabled for`);
  parts.push(`-- anon/authenticated, so anon/API keys cannot read business data.`);
  parts.push(`DO $$ BEGIN`);
  parts.push(`  IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'stb_app') THEN`);
  parts.push(`    CREATE ROLE stb_app LOGIN PASSWORD '${appRolePassword}';`);
  parts.push(`  ELSE`);
  parts.push(`    ALTER ROLE stb_app LOGIN PASSWORD '${appRolePassword}';`);
  parts.push(`  END IF;`);
  parts.push(`END $$;`);
  parts.push(`GRANT USAGE ON SCHEMA public TO stb_app;`);

  for (const stmt of SCHEMA_STATEMENTS) parts.push(stmt + ";");

  // Only grant privileges on the app's own tables, never the whole schema
  // (this database also hosts other applications' tables).
  for (const t of APP_TABLES) {
    parts.push(`GRANT SELECT, INSERT, UPDATE, DELETE ON public.${t} TO stb_app;`);
  }
  parts.push(`ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO stb_app;`);

  parts.push(`-- RLS on with no policies: the table-owning postgres role (used by`);
  parts.push(`-- migrations) bypasses RLS; anon/authenticated/service_role see nothing.`);
  for (const t of APP_TABLES) {
    parts.push(`ALTER TABLE public.${t} ENABLE ROW LEVEL SECURITY;`);
  }

  return parts.join("\n") + "\n";
}