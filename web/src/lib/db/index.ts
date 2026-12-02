import fs from "node:fs";
import path from "node:path";
import { SCHEMA_STATEMENTS } from "./schema";

export type DbKind = "pglite" | "pg";

export interface DbClient {
  kind: DbKind;
  query<T = Record<string, unknown>>(
    sql: string,
    params?: unknown[]
  ): Promise<{ rows: T[]; rowCount: number }>;
}

interface DbCache {
  __subtrackDb?: Promise<DbClient>;
}

const cache = globalThis as unknown as DbCache;

/**
 * Returns the database client for the current environment.
 *
 * - If SUPABASE_DB_URL is set (production / Vercel), connects to Supabase
 *   Postgres over the wire with node-postgres.
 * - Otherwise (local development / sandbox preview), runs an embedded
 *   WASM Postgres (pglite) stored under web/.pglite, and applies the schema
 *   automatically on first use.
 */
export function getDb(): Promise<DbClient> {
  if (!cache.__subtrackDb) {
    cache.__subtrackDb = createDb().catch((err) => {
      cache.__subtrackDb = undefined;
      throw err;
    });
  }
  return cache.__subtrackDb;
}

async function createDb(): Promise<DbClient> {
  const url = process.env.SUPABASE_DB_URL?.trim();
  if (url) return createPgClient(url);
  return createPgliteClient();
}

async function createPgClient(url: string): Promise<DbClient> {
  const { Pool } = await import("pg");
  // Strip query params (e.g. ?pgbouncer=true) that node-postgres does not understand.
  const cleanUrl = url.split("?")[0];
  const pool = new Pool({
    connectionString: cleanUrl,
    ssl: { rejectUnauthorized: false },
    max: 4,
    connectionTimeoutMillis: 15_000,
  });
  await pool.query("SELECT 1");
  return {
    kind: "pg",
    async query<T>(sql: string, params: unknown[] = []) {
      const res = await pool.query(sql, params as never[]);
      return { rows: res.rows as T[], rowCount: res.rowCount ?? res.rows.length };
    },
  };
}

async function createPgliteClient(): Promise<DbClient> {
  const { PGlite } = await import("@electric-sql/pglite");
  const dataDir = path.join(process.cwd(), ".pglite", "data");
  fs.mkdirSync(dataDir, { recursive: true });
  const db = new PGlite(dataDir);
  for (const stmt of SCHEMA_STATEMENTS) {
    await db.exec(stmt);
  }
  const client: DbClient = {
    kind: "pglite",
    async query<T>(sql: string, params: unknown[] = []) {
      const res = await db.query(sql, params as never[]);
      return { rows: res.rows as T[], rowCount: res.affectedRows ?? res.rows.length };
    },
  };

  // First run on an empty local database: apply demo seed data so the app is
  // immediately usable. Skipped automatically once any business exists.
  const { seedIfEmpty } = await import("./seed");
  const result = await seedIfEmpty(client);
  if (result.seeded) {
    console.log(
      `[subtrack] seeded demo data — admin: ${result.adminEmail}, subscriber PIN: ${result.demoPin}`
    );
  }
  return client;
}