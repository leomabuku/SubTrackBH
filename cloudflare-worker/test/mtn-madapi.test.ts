import { env } from "cloudflare:test";
import { describe, expect, it } from "vitest";
import { MobileMoneyGateway, type CollectionInput, type ProviderFetch } from "../src/providers";

const testEnv: Env = {
  ...env,
  MTN_MADAPI_CONSUMER_KEY: "consumer-key",
  MTN_MADAPI_CONSUMER_SECRET: "consumer-secret",
  MTN_MADAPI_MERCHANT_ID: "merchant-123",
  MTN_MADAPI_PARTNER_ID: "partner-123",
  MTN_MADAPI_TARGET_SYSTEM: "MOMO",
};

const input: CollectionInput = {
  providerReference: "bdca0c0d-b19c-4d57-9e7c-5c62b3e97d48",
  externalReference: "STB-123456",
  amountMinor: 10_000,
  payerMsisdn: "260966123456",
  payerMessage: "SubTrack BH invoice",
  callbackUrl: "https://payments.example/v1/webhooks/mtn/pi_123",
};

describe("MTN MADAPI Payments V1", () => {
  it("exchanges consumer credentials and initiates a service-provider payment", async () => {
    const calls: Array<{ url: string; init?: RequestInit }> = [];
    const providerFetch: ProviderFetch = async (request, init) => {
      const url = String(request);
      calls.push({ url, ...(init ? { init } : {}) });
      return url.includes("oauth/access_token")
        ? Response.json({ access_token: "access-token" })
        : Response.json({ transactionId: "mtn-transaction-1", statusMessage: "Accepted" });
    };

    const result = await new MobileMoneyGateway(testEnv, providerFetch).collect("MTN_MOMO", input);

    expect(result).toMatchObject({
      providerReference: input.providerReference,
      providerTransactionId: "mtn-transaction-1",
      status: "PENDING",
    });
    expect(calls).toHaveLength(2);
    expect(calls[0]?.url).toContain("/oauth/access_token?grant_type=client_credentials");
    expect(String(calls[0]?.init?.body)).toContain("client_id=consumer-key");
    expect(calls[1]?.url).toBe("https://api.mtn.com/v1/payments");
    expect(new Headers(calls[1]?.init?.headers).get("countryCode")).toBe("ZM");
    expect(new Headers(calls[1]?.init?.headers).get("authorization")).toBe("Bearer access-token");
    const body = JSON.parse(String(calls[1]?.init?.body)) as Record<string, unknown>;
    expect(body).toMatchObject({
      merchantId: "merchant-123",
      callbackURL: input.callbackUrl,
      externalTransactionId: input.externalReference,
      correlatorId: input.providerReference,
      amount: { amount: "100", units: "ZMW" },
      payer: { payerIdType: "MSISDN", payerId: input.payerMsisdn },
    });
  });

  it("uses the MADAPI transaction status endpoint as settlement proof", async () => {
    let call = 0;
    const providerFetch: ProviderFetch = async () => {
      call += 1;
      return call === 1
        ? Response.json({ access_token: "access-token" })
        : Response.json({
          data: JSON.stringify({
            transactionId: "mtn-transaction-1",
            transactionStatus: "COMPLETED",
            amount: { amount: "100", units: "ZMW" },
          }),
        });
    };

    await expect(new MobileMoneyGateway(testEnv, providerFetch).status("MTN_MOMO", input.providerReference)).resolves.toEqual({
      providerReference: input.providerReference,
      providerTransactionId: "mtn-transaction-1",
      status: "SUCCESS",
      returnedAmountMinor: 10_000,
      returnedCurrency: "ZMW",
    });
  });
});
