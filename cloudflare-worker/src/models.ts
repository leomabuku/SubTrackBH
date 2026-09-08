export type PaymentChannel = "MTN_MOMO" | "AIRTEL_MONEY" | "ZAMTEL_MONEY" | "BANK_CARD";
export type IntentStatus =
  | "CREATED"
  | "PENDING"
  | "PROVIDER_PENDING"
  | "SUCCESS"
  | "FAILED"
  | "CANCELLED"
  | "TIMED_OUT"
  | "REVIEW_REQUIRED"
  | "REFUNDED";
export type PlatformEnvironment = "DEVELOPMENT" | "SANDBOX" | "PRODUCTION";
export type ProviderMode = "MOCK" | "REAL" | "CONFIG_REQUIRED";

export interface CreatePaymentIntentRequest {
  businessId: string;
  subscriberRemoteId: string;
  invoiceRemoteId?: string | null;
  amountMinor: number;
  currency?: string;
  channel: PaymentChannel;
  payerMsisdn: string;
  idempotencyKey: string;
  payerMessage?: string;
}

export interface PaymentIntent {
  id: string;
  businessId: string;
  subscriberRemoteId: string;
  invoiceRemoteId: string | null;
  amountMinor: number;
  currency: string;
  channel: PaymentChannel;
  payerMsisdnMasked: string;
  checkoutReference: string;
  providerReference: string;
  status: IntentStatus;
  liveMode: boolean;
  environment: PlatformEnvironment;
  providerMode: ProviderMode;
  attemptCount: number;
  promptMessage: string;
  providerTransactionId: string | null;
  providerFeeMinor: number;
  failureReason: string | null;
  createdAt: number;
  updatedAt: number;
  completedAt: number | null;
}

export interface ProviderResult {
  providerReference: string;
  providerTransactionId?: string | undefined;
  status: IntentStatus;
  failureReason?: string | undefined;
  returnedAmountMinor?: number | undefined;
  returnedCurrency?: string | undefined;
}

export function normalizeZambianMsisdn(value: string): string | null {
  const digits = value.replace(/\D/g, "");
  const normalized = digits.startsWith("260") ? digits : digits.startsWith("0") ? `260${digits.slice(1)}` : digits.length === 9 ? `260${digits}` : digits;
  return normalized.length === 12 && normalized.startsWith("260") ? normalized : null;
}

export function maskMsisdn(value: string): string {
  return value.length >= 7 ? `${value.slice(0, 5)}***${value.slice(-4)}` : "***";
}

export function terminal(status: IntentStatus): boolean {
  return !["CREATED", "PENDING", "PROVIDER_PENDING"].includes(status);
}

export function providerStatus(value: unknown): IntentStatus {
  const status = typeof value === "string" ? value.trim().toUpperCase().replaceAll("_", " ").replaceAll("-", " ") : "";
  if (/\b(CANCELLED|CANCELED)\b/.test(status)) return "CANCELLED";
  if (/\b(EXPIRED|TIMED OUT|TIMEOUT)\b/.test(status)) return "TIMED_OUT";
  if (/\b(FAILED|FAILURE|REJECTED|DECLINED|ERROR|TF)\b/.test(status)) return "FAILED";
  if (/\b(SUCCESS|SUCCESSFUL|COMPLETED|PROCESSED|TS)\b/.test(status)) return "SUCCESS";
  return "PROVIDER_PENDING";
}

export function validateRequest(value: unknown): { value?: CreatePaymentIntentRequest; error?: string } {
  if (typeof value !== "object" || value === null) return { error: "Invalid payment intent request" };
  const request = value as Record<string, unknown>;
  if (typeof request.businessId !== "string" || !request.businessId.trim()) return { error: "businessId is required" };
  if (typeof request.subscriberRemoteId !== "string" || !request.subscriberRemoteId.trim()) return { error: "subscriberRemoteId is required" };
  if (typeof request.amountMinor !== "number" || !Number.isSafeInteger(request.amountMinor) || request.amountMinor <= 0) return { error: "amountMinor must be greater than zero" };
  const currency = typeof request.currency === "string" ? request.currency : "ZMW";
  if (currency !== "ZMW") return { error: "Only ZMW is supported" };
  if (!["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL_MONEY", "BANK_CARD"].includes(String(request.channel))) {
    return { error: "channel must be MTN_MOMO, AIRTEL_MONEY, ZAMTEL_MONEY, or BANK_CARD" };
  }
  if (typeof request.payerMsisdn !== "string" || !normalizeZambianMsisdn(request.payerMsisdn)) return { error: "payerMsisdn must be a valid Zambian mobile number" };
  if (typeof request.idempotencyKey !== "string" || request.idempotencyKey.length < 8 || request.idempotencyKey.length > 128) return { error: "idempotencyKey must contain 8 to 128 characters" };
  const payerMessage = typeof request.payerMessage === "string" ? request.payerMessage : "SubTrack BH subscription payment";
  if (payerMessage.length > 160) return { error: "payerMessage must not exceed 160 characters" };
  return { value: {
    businessId: request.businessId,
    subscriberRemoteId: request.subscriberRemoteId,
    invoiceRemoteId: typeof request.invoiceRemoteId === "string" ? request.invoiceRemoteId : null,
    amountMinor: request.amountMinor,
    currency,
    channel: request.channel as PaymentChannel,
    payerMsisdn: request.payerMsisdn,
    idempotencyKey: request.idempotencyKey,
    payerMessage,
  } };
}
