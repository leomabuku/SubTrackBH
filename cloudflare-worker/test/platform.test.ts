import { describe, expect, it, vi } from "vitest";
import type { Principal } from "../src/auth";
import { FirestoreClient, type FirestoreSnapshot } from "../src/firestore";
import { PlatformService } from "../src/platform";

const owner: Principal = {
  uid: "owner-1",
  email: "owner@example.com",
  emailVerified: true,
  roles: ["OWNER"],
  source: "FIREBASE",
};

function environment(overrides: Partial<Env> = {}): Env {
  return {
    FIREBASE_PROJECT_ID: "subtrackbh-b22f2",
    FIRESTORE_DATABASE_ID: "subtrackbh",
    SUBTRACK_ENVIRONMENT: "SANDBOX",
    PAYMENT_PROVIDER_MODE: "MOCK",
    ROUTER_MODE: "MOCK",
    APPLE_AUTH_ENABLED: "false",
    DEFAULT_GRACE_PERIOD_DAYS: "7",
    WEB_ALLOWED_ORIGINS: "https://subtrackbh-b22f2.web.app",
    SUBTRACK_PAYMENT_PRODUCTION_ENABLED: "false",
    MTN_API_MODE: "MADAPI_PAYMENTS_V1",
    MTN_MADAPI_BASE_URL: "https://api.mtn.com/v1",
    MTN_MADAPI_COUNTRY_CODE: "ZM",
    MTN_MADAPI_CURRENCY: "ZMW",
    MTN_MADAPI_PAYMENT_PATH: "/payments",
    MTN_MADAPI_CALLING_SYSTEM: "SUBTRACK_BH",
    MTN_MADAPI_CHANNEL_ID: "APP",
    MTN_MOMO_BASE_URL: "https://sandbox.momodeveloper.mtn.com",
    MTN_MOMO_TARGET_ENVIRONMENT: "sandbox",
    MTN_MOMO_CURRENCY: "EUR",
    AIRTEL_MONEY_BASE_URL: "https://openapiuat.airtel.africa",
    AIRTEL_MONEY_COUNTRY: "ZM",
    AIRTEL_MONEY_CURRENCY: "ZMW",
    FIREBASE_CLIENT_EMAIL: "firebase@example.test",
    FIREBASE_PRIVATE_KEY: "test",
    SUBTRACK_BACKEND_API_TOKEN: "test-token",
    MTN_MADAPI_CONSUMER_KEY: "",
    MTN_MADAPI_CONSUMER_SECRET: "",
    MTN_MADAPI_MERCHANT_ID: "",
    MTN_MADAPI_PARTNER_ID: "",
    MTN_MADAPI_TARGET_SYSTEM: "",
    MTN_MOMO_COLLECTION_SUBSCRIPTION_KEY: "",
    MTN_MOMO_API_USER: "",
    MTN_MOMO_API_KEY: "",
    AIRTEL_MONEY_CLIENT_ID: "",
    AIRTEL_MONEY_CLIENT_SECRET: "",
    ...overrides,
  } as Env;
}

describe("platform safety configuration", () => {
  it("addresses the registered named Firestore database", () => {
    const firestore = new FirestoreClient(environment());
    expect(firestore.name("businesses", "BIZ-1")).toBe(
      "projects/subtrackbh-b22f2/databases/subtrackbh/documents/businesses/BIZ-1",
    );
  });

  it("disables scheduled access automation while router mode is mock", () => {
    const service = new PlatformService({} as FirestoreClient, environment());
    expect(service.configuration()).toMatchObject({
      environment: "SANDBOX",
      routerMode: "MOCK",
      automaticAccessPolicyEnabled: false,
    });
  });

  it("writes mock router commands and access state only to the sandbox root", async () => {
    const state: FirestoreSnapshot = {
      exists: true,
      name: "router-state",
      data: { mode: "MOCK", online: true },
    };
    const committed: Array<Record<string, unknown>> = [];
    const created: string[][] = [];
    const db = {
      get: vi.fn(async (...segments: string[]) => {
        expect(segments[0]).toBe("sandboxBusinesses");
        return state;
      }),
      name: (...segments: string[]) => `projects/test/databases/subtrackbh/documents/${segments.join("/")}`,
      write: (name: string, data: Record<string, unknown>, options: Record<string, unknown>) => ({ update: { name, data }, options }),
      commit: vi.fn(async (writes: Array<Record<string, unknown>>) => { committed.push(...writes); }),
      create: vi.fn(async (segments: string[]) => { created.push(segments); }),
      update: vi.fn(),
    } as unknown as FirestoreClient;

    const result = await new PlatformService(db, environment()).issueRouterCommand(
      "BIZ-1", owner, "SUB-1", "BLOCK", "Sandbox verification",
    );

    expect(result).toMatchObject({ simulated: true, dataScope: "SANDBOX", accessStatus: "BLOCKED" });
    expect(JSON.stringify(committed)).toContain("documents/sandboxBusinesses/BIZ-1/routerCommands/");
    expect(JSON.stringify(committed)).toContain("documents/sandboxBusinesses/BIZ-1/routerSubscriberStates/SUB-1");
    expect(created[0]?.slice(0, 2)).toEqual(["sandboxBusinesses", "BIZ-1"]);
    expect(JSON.stringify(committed)).not.toContain("documents/businesses/BIZ-1/subscribers/SUB-1");
  });
});
