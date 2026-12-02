import { loadEnvFile } from "./load-env";
import { getDb } from "../src/lib/db";
import { seedIfEmpty } from "../src/lib/db/seed";

async function main(): Promise<void> {
  loadEnvFile();
  const db = await getDb();
  const result = await seedIfEmpty(db);
  if (result.seeded) {
    console.log(`[subtrack] demo data seeded on ${db.kind}`);
    console.log(`  business : ${result.businessName}`);
    console.log(`  admin    : ${result.adminEmail} (password from SEED_ADMIN_PASSWORD, default admin12345)`);
    console.log(`  portal   : subscriber phones 2609771000xx, PIN ${result.demoPin}`);
  } else {
    console.log("[subtrack] database already contains data — nothing to seed");
  }
}

main().catch((err) => {
  console.error("[subtrack] seed failed:", err);
  process.exit(1);
});