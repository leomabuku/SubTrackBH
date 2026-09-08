import { SELF } from "cloudflare:test";
import { describe, expect, it } from "vitest";

describe("payment Worker", () => {
  it("reports healthy without contacting external services", async () => {
    const response = await SELF.fetch("https://payments.test/");
    expect(response.status).toBe(200);
    await expect(response.json()).resolves.toMatchObject({
      status: "healthy",
      mtnMode: "MOCK",
      durablePaymentStore: true,
      productionPaymentsEnabled: false,
    });
  });

  it("rejects malformed intents before authentication", async () => {
    const response = await SELF.fetch("https://payments.test/v1/payment-intents", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: "{}",
    });
    expect(response.status).toBe(400);
    await expect(response.json()).resolves.toEqual({ message: "businessId is required" });
  });

  it("requires authentication for a valid intent", async () => {
    const response = await SELF.fetch("https://payments.test/v1/payment-intents", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({
        businessId: "BIZ-1",
        subscriberRemoteId: "SUB-1",
        amountMinor: 10000,
        currency: "ZMW",
        channel: "MTN_MOMO",
        payerMsisdn: "0966123456",
        idempotencyKey: "payment-123",
      }),
    });
    expect(response.status).toBe(401);
  });
});
