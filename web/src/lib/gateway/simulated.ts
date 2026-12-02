import type {
  CreateIntentInput,
  CreateIntentResult,
  GatewayAdapter,
  PaymentChannel,
  VerifyResult,
} from "./types";
import { getBaseUrl } from "../app-url";

/**
 * Built-in simulated gateway.
 *
 * Used when PAYMENT_MODE != "dpo" (the default). It powers a full end-to-end
 * checkout experience inside this web app — MTN MoMo, Airtel Money, Zamtel
 * Kwacha and card — without any external credentials. The internal checkout
 * page settles the intent through the same confirmation pipeline that the
 * DPO webhook/return flow uses, so the rest of the system behaves identically
 * whether the gateway is simulated or live.
 */
export class SimulatedGateway implements GatewayAdapter {
  readonly name = "SIMULATED" as const;
  readonly channels: PaymentChannel[] = ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL", "CARD"];

  async createIntent(
    input: CreateIntentInput,
    baseUrl?: string
  ): Promise<CreateIntentResult> {
    const base = baseUrl ?? getBaseUrl();
    return {
      providerToken: `sim_${input.companyRef}`,
      providerRef: null,
      checkoutUrl: `${base}/checkout/sim?ref=${encodeURIComponent(input.companyRef)}`,
    };
  }

  async verify(): Promise<VerifyResult> {
    // Simulated intents are settled by the authenticated internal checkout
    // (POST /api/payments/intents/{id}/simulate); there is no external
    // provider to poll.
    return { outcome: "pending", raw: "simulated gateway — settled by internal checkout" };
  }
}