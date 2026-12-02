import { loadEnvFile } from "./load-env";
import { getDb } from "../src/lib/db";
import { SCHEMA_STATEMENTS } from "../src/lib/db/schema";

async function main(): Promise<void> {
  loadEnvFile();
  const db = await getDb();
  for (const stmt of SCHEMA_STATEMENTS) {
    await db.query(stmt);
  }
  console.log(`[subtrack] schema applied on ${db.kind} (${SCHEMA_STATEMENTS.length} statements)`);
  // pglite keeps handles open; exit explicitly so the script terminates.
  process.exit(0);
}

main().catch((err) => {
  console.error("[subtrack] migration failed:", err);
  process.exit(1);
});