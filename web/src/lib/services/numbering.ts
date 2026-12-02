import type { DbClient } from "../db";

/**
 * Allocates the next document number for a business (INV-xxxxxx / RCP-xxxxxx),
 * mirroring the Android app's DocumentCounter behaviour. Atomic via
 * UPSERT ... RETURNING, works on pglite and Supabase Postgres alike.
 */
export async function nextDocumentNumber(
  db: DbClient,
  businessId: string,
  kind: "INV" | "RCP"
): Promise<string> {
  const counterId = `${businessId}:${kind}`;
  const { rows } = await db.query<{ next_number: number }>(
    `INSERT INTO document_counters (id, business_id, kind, next_number)
     VALUES ($1, $2, $3, 1001)
     ON CONFLICT (id) DO UPDATE SET next_number = document_counters.next_number + 1
     RETURNING next_number`,
    [counterId, businessId, kind]
  );
  const n = rows[0]?.next_number ?? 1001;
  return `${kind}-${String(n).padStart(6, "0")}`;
}