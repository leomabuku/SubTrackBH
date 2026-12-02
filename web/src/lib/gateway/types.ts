export type PaymentChannel = "MTN_MOMO" | "AIRTEL_MONEY" | "ZAMTEL" | "CARD";

export const PAYMENT_CHANNELS: PaymentChannel[] = [
  "MTN_MOMO",
  "AIRTEL_MONEY",
  "ZAMTEL",
  "CARD",
];

export const CHANNEL_LABELS: Record<PaymentChannel, string> = {
  MTN_MOMO: "MTN Mobile Money",
  AIRTEL_MONEY: "Airtel Money",
  ZAMTEL: "Zamtel Kwacha",
  CARD: "Debit / Credit Card",
};

export type IntentStatus =
  | "PENDING"
  | "SUCCESSFUL"
  | "FAILED"
  | "CANCELLED"
  | "EXPIRED"
  | "REVIEW_REQUIRED";

export type VerifyOutcome =
  | "paid"
  | "authorized"
  | "pending"
  | "failed"
  | "cancelled"
  | "expired"
  | "review_required"
  | "unknown";

export interface CreateIntentInput {
  companyRef: string;
  amountMinor: number;
  currency: string;
  channel: PaymentChannel;
  subscriberName: string;
  subscriberPhone: string;
  subscriberEmail?: string | null;
}

export interface CreateIntentResult {
  providerToken: string | null;
  providerRef: string | null;
  checkoutUrl: string;
}

export interface VerifyResult {
  outcome: VerifyOutcome;
  providerTransactionId?: string;
  amountMinor?: number;
  currency?: string;
  feeMinor?: number;
  payerPhone?: string;
  cardLast4?: string;
  raw: string;
}

export interface GatewayAdapter {
  readonly name: "SIMULATED" | "DPO";
  readonly channels: PaymentChannel[];
  createIntent(input: CreateIntentInput, baseUrl?: string): Promise<CreateIntentResult>;
  verify(input: { providerToken?: string | null; companyRef: string }): Promise<VerifyResult>;
}