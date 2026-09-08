import { isRecord } from "./google-auth";
import type { PaymentChannel, ProviderResult } from "./models";
import { providerStatus } from "./models";

export interface CollectionInput {
  providerReference: string;
  externalReference: string;
  amountMinor: number;
  payerMsisdn: string;
  payerMessage: string;
  callbackUrl: string;
}

export type ProviderFetch = (input: RequestInfo | URL, init?: RequestInit) => Promise<Response>;

export class ProviderError extends Error {}

export interface PaymentGateway {
  configured(channel: PaymentChannel): boolean;
  isLive(channel: PaymentChannel): boolean;
  settlementCurrency(channel: PaymentChannel): string;
  collect(channel: PaymentChannel, input: CollectionInput): Promise<ProviderResult>;
  status(channel: PaymentChannel, reference: string): Promise<ProviderResult>;
  diagnostics(): Record<string, unknown>;
}

/** Selects a production-shaped mock or real gateway without changing checkout/accounting code. */
export function paymentGateway(env: Env, providerFetch: ProviderFetch = fetch): PaymentGateway {
  return String(env.PAYMENT_PROVIDER_MODE) === "REAL"
    ? new MobileMoneyGateway(env, providerFetch)
    : new MockPaymentGateway(env);
}

export class MockPaymentGateway implements PaymentGateway {
  constructor(private readonly env: Env) {}

  configured(_channel: PaymentChannel): boolean { return true; }
  isLive(_channel: PaymentChannel): boolean { return false; }
  settlementCurrency(_channel: PaymentChannel): string { return "ZMW"; }
  diagnostics(): Record<string, unknown> {
    return { mode: "MOCK", environment: this.env.SUBTRACK_ENVIRONMENT, channels: ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL_MONEY", "BANK_CARD"] };
  }
  async collect(_channel: PaymentChannel, input: CollectionInput): Promise<ProviderResult> {
    return { providerReference: input.providerReference, status: "PROVIDER_PENDING" };
  }
  async status(_channel: PaymentChannel, reference: string): Promise<ProviderResult> {
    return { providerReference: reference, status: "PROVIDER_PENDING" };
  }
}

export class MobileMoneyGateway implements PaymentGateway {
  constructor(private readonly env: Env, private readonly providerFetch: ProviderFetch = fetch) {}

  mtnMode(): string {
    return this.mtnMadapiEnabled() ? "MADAPI_PAYMENTS_V1" : "MOMO_OPEN_API";
  }

  configured(channel: PaymentChannel): boolean {
    if (channel === "ZAMTEL_MONEY" || channel === "BANK_CARD") return false;
    return channel === "MTN_MOMO"
      ? this.mtnMadapiEnabled()
        ? Boolean(this.env.MTN_MADAPI_CONSUMER_KEY && this.env.MTN_MADAPI_CONSUMER_SECRET && this.env.MTN_MADAPI_MERCHANT_ID)
        : Boolean(this.env.MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY && this.env.MTN_MOMO_API_USER && this.env.MTN_MOMO_API_KEY)
      : Boolean(this.env.AIRTEL_MONEY_CLIENT_ID && this.env.AIRTEL_MONEY_CLIENT_SECRET);
  }

  isLive(channel: PaymentChannel): boolean {
    if (channel === "ZAMTEL_MONEY" || channel === "BANK_CARD") return false;
    return channel === "MTN_MOMO"
      ? this.mtnMadapiEnabled() || this.env.MTN_MOMO_TARGET_ENVIRONMENT.toLowerCase() !== "sandbox"
      : !this.env.AIRTEL_MONEY_BASE_URL.toLowerCase().includes("uat");
  }

  settlementCurrency(channel: PaymentChannel): string {
    if (channel === "ZAMTEL_MONEY" || channel === "BANK_CARD") return "ZMW";
    return channel === "MTN_MOMO"
      ? this.mtnMadapiEnabled() ? this.env.MTN_MADAPI_CURRENCY : this.env.MTN_MOMO_CURRENCY
      : this.env.AIRTEL_MONEY_CURRENCY;
  }

  async collect(channel: PaymentChannel, input: CollectionInput): Promise<ProviderResult> {
    if (channel === "ZAMTEL_MONEY" || channel === "BANK_CARD") throw new ProviderError(`${channel} real provider is not configured`);
    return channel === "MTN_MOMO"
      ? this.mtnMadapiEnabled() ? this.collectMtnMadapi(input) : this.collectMtnOpenApi(input)
      : this.collectAirtel(input);
  }

  async status(channel: PaymentChannel, reference: string): Promise<ProviderResult> {
    if (channel === "ZAMTEL_MONEY" || channel === "BANK_CARD") throw new ProviderError(`${channel} real provider is not configured`);
    return channel === "MTN_MOMO"
      ? this.mtnMadapiEnabled() ? this.statusMtnMadapi(reference) : this.statusMtnOpenApi(reference)
      : this.statusAirtel(reference);
  }

  private mtnMadapiEnabled(): boolean {
    return this.env.MTN_API_MODE === "MADAPI_PAYMENTS_V1";
  }

  diagnostics(): Record<string, unknown> {
    return {
      mode: "REAL",
      environment: this.env.SUBTRACK_ENVIRONMENT,
      mtnMode: this.mtnMode(),
      mtnConfigured: this.configured("MTN_MOMO"),
      airtelConfigured: this.configured("AIRTEL_MONEY"),
      zamtelConfigured: false,
      cardConfigured: false,
    };
  }

  private async mtnMadapiToken(): Promise<string> {
    const tokenUrl = new URL(`${trimEnd(this.env.MTN_MADAPI_BASE_URL)}/oauth/access_token`);
    tokenUrl.searchParams.set("grant_type", "client_credentials");
    const response = await this.providerFetch(tokenUrl, {
      method: "POST",
      headers: { "content-type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "client_credentials",
        client_id: this.env.MTN_MADAPI_CONSUMER_KEY,
        client_secret: this.env.MTN_MADAPI_CONSUMER_SECRET,
      }),
    });
    const payload = await providerJson(response, "MTN MADAPI token request");
    const token = stringAt(payload, "access_token");
    if (!token) throw new ProviderError("MTN MADAPI token response did not contain an access token");
    return token;
  }

  private async collectMtnMadapi(input: CollectionInput): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.MTN_MADAPI_BASE_URL)}${normalizedPath(this.env.MTN_MADAPI_PAYMENT_PATH)}`, {
      method: "POST",
      headers: this.mtnMadapiHeaders(await this.mtnMadapiToken(), input.providerReference),
      body: JSON.stringify({
        channel: this.env.MTN_MADAPI_CHANNEL_ID,
        description: input.payerMessage,
        payer: {
          payerRef: input.externalReference,
          payerIdType: "MSISDN",
          payerId: input.payerMsisdn,
          payerNote: input.payerMessage,
        },
        payee: [{
          payeeName: "SubTrack BH",
          payeeIdType: "MERCHANT",
          payeeId: this.env.MTN_MADAPI_MERCHANT_ID,
          payeeNote: `SubTrack BH ${input.externalReference}`,
          amount: { amount: minorToMajor(input.amountMinor), units: this.env.MTN_MADAPI_CURRENCY },
          totalAmount: { amount: minorToMajor(input.amountMinor), units: this.env.MTN_MADAPI_CURRENCY },
        }],
        merchantId: this.env.MTN_MADAPI_MERCHANT_ID,
        countryCode: this.env.MTN_MADAPI_COUNTRY_CODE,
        callbackURL: input.callbackUrl,
        externalTransactionId: input.externalReference,
        amount: { amount: minorToMajor(input.amountMinor), units: this.env.MTN_MADAPI_CURRENCY },
        transactionId: input.providerReference,
        correlatorId: input.providerReference,
        referenceid: input.externalReference,
        transactionType: "PAYMENT",
        callingSystem: this.env.MTN_MADAPI_CALLING_SYSTEM,
        ...(this.env.MTN_MADAPI_PARTNER_ID ? { partnerId: this.env.MTN_MADAPI_PARTNER_ID } : {}),
        ...(this.env.MTN_MADAPI_TARGET_SYSTEM ? { targetSystem: this.env.MTN_MADAPI_TARGET_SYSTEM } : {}),
      }),
    });
    const payload = await providerJson(response, "MTN MADAPI payment request");
    return {
      providerReference: input.providerReference,
      providerTransactionId: providerTransactionId(payload) ?? input.providerReference,
      // Initiation success is not settlement proof. The status endpoint remains authoritative.
      status: "PENDING",
    };
  }

  private async statusMtnMadapi(reference: string): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.MTN_MADAPI_BASE_URL)}/${encodeURIComponent(reference)}/transactionStatus`, {
      headers: this.mtnMadapiHeaders(await this.mtnMadapiToken(), reference),
    });
    const payload = await providerJson(response, "MTN MADAPI payment status");
    const data = nestedData(payload);
    const status = providerStatus(statusValue(data) ?? statusValue(payload));
    return compact({
      providerReference: reference,
      providerTransactionId: providerTransactionId(data) ?? providerTransactionId(payload) ?? reference,
      status,
      failureReason: status === "FAILED" ? failureMessage(data) ?? failureMessage(payload) : undefined,
      returnedAmountMinor: moneyAmount(data) ?? moneyAmount(payload),
      returnedCurrency: moneyCurrency(data) ?? moneyCurrency(payload),
    });
  }

  private mtnMadapiHeaders(token: string, transactionId: string): Record<string, string> {
    return {
      authorization: `Bearer ${token}`,
      "content-type": "application/json",
      countryCode: this.env.MTN_MADAPI_COUNTRY_CODE,
      transactionId,
      ...(this.env.MTN_MADAPI_CHANNEL_ID ? { channelId: this.env.MTN_MADAPI_CHANNEL_ID, "x-origin-channelid": this.env.MTN_MADAPI_CHANNEL_ID } : {}),
      ...(this.env.MTN_MADAPI_TARGET_SYSTEM ? { targetSystem: this.env.MTN_MADAPI_TARGET_SYSTEM } : {}),
    };
  }

  private async mtnOpenApiToken(): Promise<string> {
    const basic = btoa(`${this.env.MTN_MOMO_API_USER}:${this.env.MTN_MOMO_API_KEY}`);
    const response = await this.providerFetch(`${trimEnd(this.env.MTN_MOMO_BASE_URL)}/collection/token/`, {
      method: "POST",
      headers: {
        authorization: `Basic ${basic}`,
        "Ocp-Apim-Subscription-Key": this.env.MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY,
        "content-type": "application/json",
      },
    });
    const payload = await providerJson(response, "MTN token request");
    const token = at(payload, "access_token");
    if (typeof token !== "string" || !token) throw new ProviderError("MTN token response did not contain an access token");
    return token;
  }

  private async collectMtnOpenApi(input: CollectionInput): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.MTN_MOMO_BASE_URL)}/collection/v1_0/requesttopay`, {
      method: "POST",
      headers: {
        authorization: `Bearer ${await this.mtnOpenApiToken()}`,
        "X-Reference-Id": input.providerReference,
        "X-Target-Environment": this.env.MTN_MOMO_TARGET_ENVIRONMENT,
        "Ocp-Apim-Subscription-Key": this.env.MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY,
        "X-Callback-Url": input.callbackUrl,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        amount: minorToMajor(input.amountMinor),
        currency: this.env.MTN_MOMO_CURRENCY,
        externalId: input.externalReference,
        payer: { partyIdType: "MSISDN", partyId: input.payerMsisdn },
        payerMessage: input.payerMessage,
        payeeNote: `SubTrack BH ${input.externalReference}`,
      }),
    });
    if (response.status !== 202) await providerJson(response, "MTN request-to-pay");
    return { providerReference: input.providerReference, status: "PENDING" };
  }

  private async statusMtnOpenApi(reference: string): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.MTN_MOMO_BASE_URL)}/collection/v1_0/requesttopay/${encodeURIComponent(reference)}`, {
      headers: {
        authorization: `Bearer ${await this.mtnOpenApiToken()}`,
        "X-Target-Environment": this.env.MTN_MOMO_TARGET_ENVIRONMENT,
        "Ocp-Apim-Subscription-Key": this.env.MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY,
      },
    });
    const payload = await providerJson(response, "MTN status check");
    return compact({
      providerReference: reference,
      providerTransactionId: stringAt(payload, "financialTransactionId"),
      status: providerStatus(at(payload, "status")),
      failureReason: stringAt(payload, "reason", "message"),
      returnedAmountMinor: majorToMinor(at(payload, "amount")),
      returnedCurrency: stringAt(payload, "currency"),
    });
  }

  private async airtelToken(): Promise<string> {
    const response = await this.providerFetch(`${trimEnd(this.env.AIRTEL_MONEY_BASE_URL)}/auth/oauth2/token`, {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ client_id: this.env.AIRTEL_MONEY_CLIENT_ID, client_secret: this.env.AIRTEL_MONEY_CLIENT_SECRET, grant_type: "client_credentials" }),
    });
    const payload = await providerJson(response, "Airtel Money token request");
    const token = at(payload, "access_token");
    if (typeof token !== "string" || !token) throw new ProviderError("Airtel Money token response did not contain an access token");
    return token;
  }

  private async collectAirtel(input: CollectionInput): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.AIRTEL_MONEY_BASE_URL)}/merchant/v1/payments/`, {
      method: "POST",
      headers: {
        authorization: `Bearer ${await this.airtelToken()}`,
        "X-Country": this.env.AIRTEL_MONEY_COUNTRY,
        "X-Currency": this.env.AIRTEL_MONEY_CURRENCY,
        "content-type": "application/json",
      },
      body: JSON.stringify({
        reference: input.externalReference,
        subscriber: { country: this.env.AIRTEL_MONEY_COUNTRY, currency: this.env.AIRTEL_MONEY_CURRENCY, msisdn: input.payerMsisdn },
        transaction: { amount: minorToMajor(input.amountMinor), id: input.providerReference },
      }),
    });
    const payload = await providerJson(response, "Airtel Money collection");
    const providerId = stringAt(payload, "data", "transaction", "id") ?? input.providerReference;
    return { providerReference: providerId, providerTransactionId: providerId, status: providerStatus(at(payload, "data", "transaction", "status") ?? at(payload, "status")) };
  }

  private async statusAirtel(reference: string): Promise<ProviderResult> {
    const response = await this.providerFetch(`${trimEnd(this.env.AIRTEL_MONEY_BASE_URL)}/standard/v1/payments/${encodeURIComponent(reference)}`, {
      headers: {
        authorization: `Bearer ${await this.airtelToken()}`,
        "X-Country": this.env.AIRTEL_MONEY_COUNTRY,
        "X-Currency": this.env.AIRTEL_MONEY_CURRENCY,
      },
    });
    const payload = await providerJson(response, "Airtel Money status check");
    const rawStatus = at(payload, "data", "transaction", "status") ?? at(payload, "data", "status") ?? at(payload, "status");
    const status = providerStatus(rawStatus);
    return compact({
      providerReference: reference,
      providerTransactionId: stringAt(payload, "data", "transaction", "id") ?? reference,
      status,
      failureReason: status === "FAILED" ? stringAt(payload, "status", "message") ?? stringAt(payload, "message") : undefined,
      returnedAmountMinor: majorToMinor(at(payload, "data", "transaction", "amount")),
      returnedCurrency: stringAt(payload, "data", "transaction", "currency"),
    });
  }
}

async function providerJson(response: Response, operation: string): Promise<unknown> {
  const text = await limitedText(response, 65_536);
  if (!response.ok) throw new ProviderError(`${operation} failed (${response.status})${text ? `: ${text.slice(0, 500)}` : ""}`);
  if (!text) return {};
  try { return JSON.parse(text) as unknown; } catch { throw new ProviderError(`${operation} returned invalid JSON`); }
}

async function limitedText(response: Response, limit: number): Promise<string> {
  if (!response.body) return "";
  const reader = response.body.getReader();
  const chunks: Uint8Array[] = [];
  let size = 0;
  try {
    while (size < limit) {
      const { done, value } = await reader.read();
      if (done) break;
      const remaining = limit - size;
      chunks.push(value.byteLength <= remaining ? value : value.slice(0, remaining));
      size += Math.min(value.byteLength, remaining);
    }
  } finally {
    await reader.cancel().catch(() => undefined);
  }
  const output = new Uint8Array(size);
  let offset = 0;
  for (const chunk of chunks) { output.set(chunk, offset); offset += chunk.byteLength; }
  return new TextDecoder().decode(output);
}

function at(value: unknown, ...path: string[]): unknown {
  let current = value;
  for (const key of path) {
    if (!isRecord(current)) return undefined;
    current = current[key];
  }
  return current;
}

function stringAt(value: unknown, ...path: string[]): string | undefined {
  const found = at(value, ...path);
  return typeof found === "string" && found ? found : undefined;
}

function nestedData(payload: unknown): unknown {
  const data = at(payload, "data");
  if (typeof data !== "string") return data ?? payload;
  try { return JSON.parse(data) as unknown; } catch { return payload; }
}

function providerTransactionId(payload: unknown): string | undefined {
  return stringAt(payload, "transactionId") ?? stringAt(payload, "transaction", "id") ?? stringAt(payload, "id") ?? stringAt(payload, "correlatorId");
}

function statusValue(payload: unknown): unknown {
  return at(payload, "transactionStatus") ?? at(payload, "paymentStatus") ?? at(payload, "status") ?? at(payload, "statusMessage");
}

function failureMessage(payload: unknown): string | undefined {
  return stringAt(payload, "error", "statusMessage") ?? stringAt(payload, "error", "supportMessage") ?? stringAt(payload, "statusMessage") ?? stringAt(payload, "supportMessage");
}

function moneyAmount(payload: unknown): number | undefined {
  return majorToMinor(at(payload, "amount", "amount") ?? at(payload, "totalAmount", "amount") ?? at(payload, "amount"));
}

function moneyCurrency(payload: unknown): string | undefined {
  return stringAt(payload, "amount", "units") ?? stringAt(payload, "totalAmount", "units") ?? stringAt(payload, "currency");
}

function minorToMajor(value: number): string { return (value / 100).toFixed(2).replace(/\.00$/, ""); }
function majorToMinor(value: unknown): number | undefined {
  const numeric = typeof value === "number" ? value : typeof value === "string" ? Number(value) : Number.NaN;
  return Number.isFinite(numeric) ? Math.round(numeric * 100) : undefined;
}
function trimEnd(value: string): string { return value.replace(/\/$/, ""); }
function normalizedPath(value: string): string { return value.startsWith("/") ? value : `/${value}`; }
function compact<T extends object>(value: T): T { return Object.fromEntries(Object.entries(value).filter(([, item]) => item !== undefined)) as T; }
