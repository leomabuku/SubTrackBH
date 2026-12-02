import type {
  CreateIntentInput,
  CreateIntentResult,
  GatewayAdapter,
  PaymentChannel,
  VerifyOutcome,
  VerifyResult,
} from "./types";
import { getBaseUrl } from "../app-url";
import { minorToDecimal } from "../money";
import { parseFlatXml, rawTag, tag } from "./xml";

const MNO_BY_CHANNEL: Record<string, string> = {
  MTN_MOMO: "MTN",
  AIRTEL_MONEY: "Airtel",
  ZAMTEL: "Zamtel",
};

export class GatewayError extends Error {
  readonly code?: string;
  constructor(message: string, code?: string) {
    super(message);
    this.name = "GatewayError";
    this.code = code;
  }
}

/**
 * DPO Pay by Network (formerly 3G Direct Pay) v6 XML integration.
 *
 * Flow (per official docs, docs.dpopay.com):
 *  1. createToken  -> POST XML to the API endpoint, get TransToken back.
 *  2. Redirect the customer to the hosted payment page:
 *       https://secure.3gdirectpay.com/payv3.php?ID={TransToken}
 *  3. On completion DPO redirects the browser to RedirectURL and may also
 *     send a server-to-server pushPayments XML notification.
 *  4. DPO callbacks are NOT cryptographically signed, so the server always
 *     re-verifies with verifyToken before marking a payment successful.
 *
 * Sandbox: DPO publishes public test credentials (CompanyToken + service ids)
 * that work against the same endpoint — see web/.env.example. Test cards from
 * the docs always succeed; there is no decline simulation in sandbox.
 */
export class DpoGateway implements GatewayAdapter {
  readonly name = "DPO" as const;
  readonly channels: PaymentChannel[] = ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD"];

  private get endpoint(): string {
    return process.env.DPO_API_ENDPOINT?.trim() || "https://secure.3gdirectpay.com/API/v6/";
  }
  private get payPage(): string {
    return process.env.DPO_PAY_PAGE?.trim() || "https://secure.3gdirectpay.com/payv3.php?ID=";
  }
  private get companyToken(): string {
    return process.env.DPO_COMPANY_TOKEN?.trim() || "";
  }
  private get serviceTypeId(): string {
    return process.env.DPO_SERVICE_TYPE_ID?.trim() || "54841";
  }
  private get country(): string {
    return process.env.DPO_DEFAULT_PAYMENT_COUNTRY?.trim() || "Zambia";
  }
  private get ptl(): string {
    return process.env.DPO_PTL_MINUTES?.trim() || "30";
  }

  isConfigured(): boolean {
    return this.companyToken.length > 0;
  }

  private async postXml(xml: string): Promise<Record<string, string>> {
    const res = await fetch(this.endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/xml; charset=utf-8",
        Accept: "application/xml",
      },
      body: xml,
      cache: "no-store",
    });
    const text = await res.text();
    if (!res.ok && !text.includes("<")) {
      throw new GatewayError(`DPO API HTTP ${res.status}`, String(res.status));
    }
    return parseFlatXml(text);
  }

  async createIntent(
    input: CreateIntentInput,
    baseUrl?: string
  ): Promise<CreateIntentResult> {
    if (!this.isConfigured()) {
      throw new GatewayError("DPO is not configured — set DPO_COMPANY_TOKEN");
    }
    const base = baseUrl ?? getBaseUrl();
    const parts = input.subscriberName.trim().split(/\s+/);
    const firstName = parts[0] || "Customer";
    const lastName = parts.slice(1).join(" ") || "-";

    const channelTags =
      input.channel === "CARD"
        ? tag("DefaultPayment", "CC")
        : tag("DefaultPayment", "MO") +
          tag("DefaultPaymentCountry", this.country) +
          tag("DefaultPaymentMNO", MNO_BY_CHANNEL[input.channel] ?? "MTN");

    const transaction =
      tag("PaymentAmount", minorToDecimal(input.amountMinor)) +
      tag("PaymentCurrency", input.currency || "ZMW") +
      tag("CompanyRef", input.companyRef) +
      tag("OrderNumber", input.companyRef) +
      tag("RedirectURL", `${base}/api/payments/return`) +
      tag("BackURL", `${base}/portal/pay`) +
      tag("PTL", this.ptl) +
      tag("customerFirstName", firstName) +
      tag("customerLastName", lastName) +
      (input.subscriberEmail ? tag("customerEmail", input.subscriberEmail) : "") +
      channelTags +
      tag("TransactionSource", "Website");

    const service =
      tag("ServiceDescription", "Internet subscription payment") +
      tag("ServiceType", this.serviceTypeId) +
      tag("ServiceDate", formatDpoDate(new Date()));

    const xml =
      '<?xml version="1.0" encoding="utf-8"?>' +
      "<API3G>" +
      tag("CompanyToken", this.companyToken) +
      tag("Request", "createToken") +
      rawTag("Transaction", transaction) +
      rawTag("Services", rawTag("Service", service)) +
      "</API3G>";

    const parsed = await this.postXml(xml);
    const result = parsed.Result ?? "";
    if (result !== "000") {
      throw new GatewayError(
        parsed.ResultExplanation || `DPO createToken failed (Result ${result || "?"})`,
        result
      );
    }
    const token = parsed.TransToken || parsed.TransactionToken || "";
    if (!token) {
      throw new GatewayError("DPO createToken response is missing TransToken", result);
    }
    return {
      providerToken: token,
      providerRef: parsed.TransRef || parsed.TransactionRef || null,
      checkoutUrl: `${this.payPage}${token}`,
    };
  }

  async verify(input: {
    providerToken?: string | null;
    companyRef: string;
  }): Promise<VerifyResult> {
    if (!this.isConfigured()) {
      return { outcome: "unknown", raw: "DPO not configured" };
    }
    const identifier = input.providerToken
      ? tag("TransactionToken", input.providerToken)
      : tag("CompanyRef", input.companyRef);
    const xml =
      '<?xml version="1.0" encoding="utf-8"?>' +
      "<API3G>" +
      tag("CompanyToken", this.companyToken) +
      tag("Request", "verifyToken") +
      identifier +
      tag("VerifyTransaction", "1") +
      "</API3G>";

    const parsed = await this.postXml(xml);
    const code = parsed.Result ?? "";
    const amountRaw = parsed.TransactionAmount ?? parsed.PaymentAmount;
    return {
      outcome: mapVerifyCode(code),
      providerTransactionId: parsed.TransRef || parsed.TransactionRef || undefined,
      amountMinor: amountRaw ? Math.round(Number.parseFloat(amountRaw) * 100) : undefined,
      currency: parsed.TransactionCurrency || undefined,
      payerPhone: parsed.CustomerPhone || undefined,
      cardLast4: parsed.CustomerCredit || undefined,
      raw: JSON.stringify(parsed).slice(0, 4000),
    };
  }
}

/** Maps DPO verifyToken/pushPayments result codes to internal outcomes. */
export function mapVerifyCode(code: string): VerifyOutcome {
  switch (code) {
    case "000":
      return "paid";
    case "001":
      return "authorized";
    case "002":
      return "review_required";
    case "003":
    case "005":
    case "007":
    case "900":
      return "pending";
    case "901":
      return "failed";
    case "903":
      return "expired";
    case "904":
      return "cancelled";
    default:
      return "unknown";
  }
}

function formatDpoDate(date: Date): string {
  const p = (n: number) => String(n).padStart(2, "0");
  return (
    `${date.getUTCFullYear()}/${p(date.getUTCMonth() + 1)}/${p(date.getUTCDate())} ` +
    `${p(date.getUTCHours())}:${p(date.getUTCMinutes())}`
  );
}