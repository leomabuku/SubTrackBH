import { describe, expect, it } from "vitest";
import { maskMsisdn, normalizeZambianMsisdn, providerStatus, validateRequest } from "../src/models";

describe("payment model validation", () => {
  it("normalizes and masks Zambian MSISDNs", () => {
    expect(normalizeZambianMsisdn("0966 123 456")).toBe("260966123456");
    expect(maskMsisdn("260966123456")).toBe("26096***3456");
  });

  it("maps provider statuses conservatively", () => {
    expect(providerStatus("TS")).toBe("SUCCESS");
    expect(providerStatus("TF")).toBe("FAILED");
    expect(providerStatus("unknown")).toBe("PROVIDER_PENDING");
  });

  it("rejects unsupported currencies and invalid numbers", () => {
    const common = { businessId: "B", subscriberRemoteId: "S", amountMinor: 100, channel: "MTN_MOMO", idempotencyKey: "payment-123" };
    expect(validateRequest({ ...common, currency: "USD", payerMsisdn: "0966123456" }).error).toBe("Only ZMW is supported");
    expect(validateRequest({ ...common, currency: "ZMW", payerMsisdn: "123" }).error).toContain("valid Zambian");
  });

  it("accepts every production-shaped checkout channel", () => {
    const common = { businessId: "B", subscriberRemoteId: "S", amountMinor: 100, idempotencyKey: "payment-123", payerMsisdn: "0966123456" };
    for (const channel of ["MTN_MOMO", "AIRTEL_MONEY", "ZAMTEL_MONEY", "BANK_CARD"]) {
      expect(validateRequest({ ...common, channel }).value?.channel).toBe(channel);
    }
  });
});
