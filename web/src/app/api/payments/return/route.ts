import { NextResponse } from "next/server";
import { getDb } from "@/lib/db";
import { reverifyIntent, type IntentRow } from "@/lib/services/payments";

export const dynamic = "force-dynamic";

/**
 * Browser return leg of the DPO hosted checkout.
 *
 * DPO redirects the customer here (GET) with TransID, CCDapproval, PnrID,
 * TransactionToken and CompanyRef query parameters. Because DPO callbacks are
 * not signed, the server re-verifies the transaction with verifyToken before
 * anything is confirmed, then shows the subscriber the result page.
 */
export async function GET(request: Request) {
  const url = new URL(request.url);
  const companyRef = url.searchParams.get("CompanyRef") ?? url.searchParams.get("companyRef");
  const transactionToken =
    url.searchParams.get("TransactionToken") ?? url.searchParams.get("transactionToken");

  const target = (status: string, ref?: string | null) =>
    NextResponse.redirect(
      new URL(
        `/portal/pay/result?status=${encodeURIComponent(status)}${ref ? `&ref=${encodeURIComponent(ref)}` : ""}`,
        url.origin
      )
    );

  if (!companyRef && !transactionToken) return target("unknown");

  const db = await getDb();
  const res = await db.query<IntentRow>(
    `SELECT * FROM payment_intents
     WHERE ($1::text IS NOT NULL AND company_ref = $1)
        OR ($2::text IS NOT NULL AND provider_token = $2)
     LIMIT 1`,
    [companyRef, transactionToken]
  );
  const intent = res.rows[0];
  if (!intent) return target("unknown");

  try {
    const settled = await reverifyIntent(db, intent.id);
    return target(settled.status, settled.company_ref);
  } catch {
    return target(intent.status, intent.company_ref);
  }
}