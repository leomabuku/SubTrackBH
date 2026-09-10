import { Hono } from "hono";
import { cors } from "hono/cors";
import { adminAuthorized, authenticate, authorized, hasRole, type Principal } from "./auth";
import { FirestoreClient } from "./firestore";
import { isRecord } from "./google-auth";
import { maskMsisdn, normalizeZambianMsisdn, terminal, validateRequest, type IntentStatus, type PaymentChannel, type PaymentIntent } from "./models";
import { paymentGateway, type PaymentGateway } from "./providers";
import { AuthorizationError, PlatformService, ValidationError } from "./platform";
import { SettlementService } from "./settlement";
import { PaymentStore, sha256 } from "./store";

type Variables = {
  firestore: FirestoreClient;
  store: PaymentStore;
  gateway: PaymentGateway;
  settlement: SettlementService;
  platform: PlatformService;
};

const app = new Hono<{ Bindings: Env; Variables: Variables }>();

app.use("*", cors({
  origin: (origin, context) => {
    const allowed = String(context.env.WEB_ALLOWED_ORIGINS || "")
      .split(",")
      .map((value) => value.trim())
      .filter(Boolean);
    return allowed.includes(origin) ? origin : "";
  },
  allowHeaders: ["Authorization", "Content-Type", "Idempotency-Key"],
  allowMethods: ["GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"],
  maxAge: 86400,
}));

app.use("*", async (context, next) => {
  const firestore = new FirestoreClient(context.env);
  context.set("firestore", firestore);
  context.set("store", new PaymentStore(firestore));
  context.set("gateway", paymentGateway(context.env));
  context.set("settlement", new SettlementService(firestore));
  context.set("platform", new PlatformService(firestore, context.env));
  await next();
});

app.get("/", (context) => {
  const gateway = context.get("gateway");
  return context.json({
    status: "healthy",
    service: "SubTrack BH Cloud Authority",
    architectureVersion: 2,
    environment: context.get("platform").configuration().environment,
    providerMode: context.get("platform").configuration().paymentMode,
    routerMode: context.get("platform").configuration().routerMode,
    gateway: gateway.diagnostics(),
    mtnMode: "mtnMode" in gateway && typeof gateway.mtnMode === "function" ? gateway.mtnMode() : "MOCK",
    mtnConfigured: gateway.configured("MTN_MOMO"),
    airtelConfigured: gateway.configured("AIRTEL_MONEY"),
    productionPaymentsEnabled: String(context.env.SUBTRACK_PAYMENT_PRODUCTION_ENABLED) === "true",
    durablePaymentStore: true,
  });
});

app.get("/v2/config", (context) => context.json(context.get("platform").configuration()));

app.get("/v2/me", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json({ principal, account: await context.get("platform").account(businessId, principal) });
});

app.get("/v2/subscriber/summary", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").subscriberSummary(businessId, principal));
});

app.get("/v2/admin/overview", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").adminOverview(businessId, principal));
});

app.get("/v2/admin/records/:resource", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").adminRecords(businessId, principal, context.req.param("resource")));
});

app.post("/v2/accounts/register", async (context) => {
  const body = await jsonBody(context.req.raw);
  const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").registerAccount(businessId, principal, body), 201);
});

app.post("/v2/account-links", async (context) => {
  const body = await jsonBody(context.req.raw);
  const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").requestAccountLink(businessId, principal, body), 201);
});

app.post("/v2/admin/account-links/:uid/approve", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  await context.get("platform").approveAccountLink(businessId, principal, context.req.param("uid"), textField(body, "subscriberRemoteId"), textField(body, "reason"));
  return context.json({ status: "LINKED" });
});

app.post("/v2/devices/register", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").registerDevice(businessId, principal, body), 201);
});

app.get("/v2/devices", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").devices(businessId, principal, context.req.query("userUid")));
});

app.post("/v2/devices/:installationId/revoke", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  await context.get("platform").revokeDevice(businessId, principal, context.req.param("installationId"));
  return context.json({ status: "REVOKED" });
});

app.get("/v2/conversations", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").conversations(businessId, principal));
});

app.post("/v2/conversations", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").createConversation(businessId, principal, body), 201);
});

app.get("/v2/conversations/:id/messages", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").conversationMessages(businessId, principal, context.req.param("id")));
});

app.post("/v2/conversations/:id/messages", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").sendMessage(businessId, principal, context.req.param("id"), body), 201);
});

app.post("/v2/admin/conversations/:id/resolve", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  await context.get("platform").resolveConversation(businessId, principal, context.req.param("id"), textField(body, "reason"));
  return context.json({ status: "RESOLVED" });
});

app.get("/v2/admin/operating-periods", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").operatingPeriods(businessId, principal));
});

app.post("/v2/admin/operating-periods/start", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").startOperatingPeriod(businessId, principal, body), 201);
});

app.get("/v2/admin/router-simulator", async (context) => {
  const businessId = businessIdFrom(context.req.query("businessId"));
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").routerState(businessId, principal));
});

app.post("/v2/admin/router-simulator", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").configureRouterSimulator(businessId, principal, body));
});

app.post("/v2/admin/router-commands", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  const action = body.action === "RESTORE" ? "RESTORE" : body.action === "BLOCK" ? "BLOCK" : null;
  if (!action) throw new ValidationError("action must be BLOCK or RESTORE");
  return context.json(await context.get("platform").issueRouterCommand(businessId, principal, textField(body, "subscriberRemoteId"), action, textField(body, "reason")), 201);
});

app.post("/v2/admin/access-policy/evaluate", async (context) => {
  const body = await jsonBody(context.req.raw); const businessId = businessIdFrom(body.businessId);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), businessId);
  return context.json(await context.get("platform").evaluateGracePolicy(businessId, principal));
});

app.post("/v1/payment-intents", async (context) => {
  let body: unknown;
  try { body = await context.req.json(); } catch { return context.json({ message: "Invalid payment intent request" }, 400); }
  const validation = validateRequest(body);
  if (!validation.value) return context.json({ message: validation.error ?? "Invalid payment intent request" }, 400);
  const request = validation.value;
  if (!await authorized(context.req.raw, context.env, context.get("firestore"), request.businessId, request.subscriberRemoteId)) return context.json({ message: "Unauthorized" }, 401);
  const platformConfiguration = context.get("platform").configuration();
  if (platformConfiguration.environment === "PRODUCTION" && platformConfiguration.paymentMode !== "REAL") {
    return context.json({ message: "Production payments are unavailable until a real provider is configured" }, 503);
  }
  const gateway = context.get("gateway");
  if (!gateway.configured(request.channel)) return context.json({ message: `${displayName(request.channel)} is not configured` }, 503);
  const production = gateway.isLive(request.channel);
  if (production && String(context.env.SUBTRACK_PAYMENT_PRODUCTION_ENABLED) !== "true") return context.json({ message: "Production payments are disabled" }, 503);

  const store = context.get("store");
  const existing = await store.byIdempotencyKey(request.businessId, request.idempotencyKey);
  if (existing) return context.json(existing);

  const deterministicUuid = await deterministicReference(`${request.businessId}:${request.idempotencyKey}`);
  const intentId = `pi_${deterministicUuid}`;
  const checkoutReference = `STB-${crypto.randomUUID().replaceAll("-", "").slice(0, 12).toUpperCase()}`;
  const msisdn = normalizeZambianMsisdn(request.payerMsisdn);
  if (!msisdn) return context.json({ message: "payerMsisdn must be a valid Zambian mobile number" }, 400);
  const providerCallbackPath = callbackPath(request.channel);
  const callbackUrl = `${new URL(context.req.url).origin}/v1/webhooks/${providerCallbackPath}/${intentId}`;
  let providerResult;
  try {
    providerResult = await gateway.collect(request.channel, {
      providerReference: deterministicUuid,
      externalReference: checkoutReference,
      amountMinor: request.amountMinor,
      payerMsisdn: msisdn,
      payerMessage: request.payerMessage ?? "SubTrack BH subscription payment",
      callbackUrl,
    });
  } catch (initiationError) {
    console.warn(JSON.stringify({ event: "payment_initiation_uncertain", intentId, channel: request.channel, reason: errorMessage(initiationError) }));
    try {
      providerResult = await gateway.status(request.channel, deterministicUuid);
    } catch (verificationError) {
      console.error(JSON.stringify({ event: "payment_initiation_failed", intentId, channel: request.channel, reason: errorMessage(verificationError) }));
      return context.json({ message: "The mobile money provider could not start this payment. Please try again." }, 502);
    }
  }

  const now = Date.now();
  const intent: PaymentIntent = {
    id: intentId,
    businessId: request.businessId,
    subscriberRemoteId: request.subscriberRemoteId,
    invoiceRemoteId: request.invoiceRemoteId ?? null,
    amountMinor: request.amountMinor,
    currency: request.currency ?? "ZMW",
    channel: request.channel,
    payerMsisdnMasked: maskMsisdn(msisdn),
    checkoutReference,
    providerReference: providerResult.providerReference,
    status: providerResult.status,
    liveMode: production,
    environment: production ? "PRODUCTION" : context.get("platform").configuration().environment,
    providerMode: production ? "REAL" : "MOCK",
    attemptCount: 1,
    promptMessage: production ? `Approve the ${displayName(request.channel)} prompt on ${maskMsisdn(msisdn)}.` : `Sandbox request started for ${displayName(request.channel)}; no real money will be collected.`,
    providerTransactionId: providerResult.providerTransactionId ?? null,
    providerFeeMinor: 0,
    failureReason: providerResult.failureReason ?? null,
    createdAt: now,
    updatedAt: now,
    completedAt: providerResult.status === "SUCCESS" ? now : null,
  };
  const stored = await store.create(request.idempotencyKey, intent);
  return context.json(stored, stored.id === intent.id && stored.checkoutReference === checkoutReference ? 201 : 200);
});

app.get("/v1/payment-intents/:id", async (context) => {
  const intent = await context.get("store").byId(context.req.param("id"));
  if (!intent) return context.json({ message: "Payment intent not found" }, 404);
  if (!await authorized(context.req.raw, context.env, context.get("firestore"), intent.businessId, intent.subscriberRemoteId)) return context.json({ message: "Unauthorized" }, 401);
  return context.json(await refresh(intent, context.get("store"), context.get("gateway"), context.get("settlement")));
});

app.post("/v1/payment-intents/:id/verify", async (context) => {
  const intent = await context.get("store").byId(context.req.param("id"));
  if (!intent) return context.json({ message: "Payment intent not found" }, 404);
  if (!await authorized(context.req.raw, context.env, context.get("firestore"), intent.businessId, intent.subscriberRemoteId)) return context.json({ message: "Unauthorized" }, 401);
  return context.json(await refresh(intent, context.get("store"), context.get("gateway"), context.get("settlement")));
});

app.post("/v2/admin/payment-simulator/:id", async (context) => {
  const intent = await context.get("store").byId(context.req.param("id"));
  if (!intent) return context.json({ message: "Payment intent not found" }, 404);
  const principal = await authenticated(context.req.raw, context.env, context.get("firestore"), intent.businessId);
  if (!hasRole(principal, "OWNER", "ADMIN")) throw new AuthorizationError("Requires OWNER or ADMIN role");
  if (intent.providerMode !== "MOCK" || intent.environment === "PRODUCTION") throw new ValidationError("Only sandbox mock payments can be simulated");
  const body = await jsonBody(context.req.raw);
  const allowed: IntentStatus[] = ["PENDING", "PROVIDER_PENDING", "SUCCESS", "FAILED", "CANCELLED", "TIMED_OUT", "REVIEW_REQUIRED", "REFUNDED"];
  const requested = typeof body.status === "string" && allowed.includes(body.status as IntentStatus) ? body.status as IntentStatus : null;
  if (!requested) throw new ValidationError(`status must be one of ${allowed.join(", ")}`);
  const now = Date.now();
  const updated = { ...intent, status: requested, attemptCount: intent.attemptCount + 1, updatedAt: now, completedAt: requested === "SUCCESS" ? now : intent.completedAt };
  if (requested === "SUCCESS") await context.get("settlement").settle(updated);
  await context.get("store").update(updated);
  console.log(JSON.stringify({ event: "mock_payment_transition", intentId: intent.id, status: requested, actor: principal.uid }));
  return context.json(updated);
});

app.post("/v1/webhooks/:provider/:intentId", async (context) => {
  const intent = await context.get("store").byId(context.req.param("intentId"));
  const provider = context.req.param("provider");
  if (!intent || callbackPath(intent.channel) !== provider) return context.json({ status: "received", duplicate: false, message: "Unknown payment reference" }, 202);
  const rawBody = await context.req.text();
  if (!await context.get("store").markWebhook(`${intent.providerReference}:${await sha256(rawBody)}`)) return context.json({ status: "received", duplicate: true, message: "Processed" });
  await refresh(intent, context.get("store"), context.get("gateway"), context.get("settlement"));
  return context.json({ status: "received", duplicate: false, message: "Processed" });
});

app.post("/v1/webhooks/airtel", async (context) => {
  const rawBody = await context.req.text();
  let payload: unknown;
  try { payload = JSON.parse(rawBody) as unknown; } catch { payload = null; }
  const reference = findString(payload, new Set(["transactionId", "transaction_id", "id", "reference"]));
  const intent = reference ? await context.get("store").byProviderReference(reference) : null;
  if (!intent || intent.channel !== "AIRTEL_MONEY") return context.json({ status: "received", duplicate: false, message: "Unknown payment reference" }, 202);
  if (!await context.get("store").markWebhook(`${intent.providerReference}:${await sha256(rawBody)}`)) return context.json({ status: "received", duplicate: true, message: "Processed" });
  await refresh(intent, context.get("store"), context.get("gateway"), context.get("settlement"));
  return context.json({ status: "received", duplicate: false, message: "Processed" });
});

app.get("/v1/admin/reconciliation", async (context) => {
  if (!context.env.SUBTRACK_BACKEND_API_TOKEN) return context.json({ message: "Backend admin authentication is not configured" }, 503);
  if (!adminAuthorized(context.req.raw, context.env)) return context.json({ message: "Unauthorized" }, 401);
  const intents = await context.get("store").all();
  const successful = intents.filter((intent) => intent.status === "SUCCESS");
  return context.json({
    pending: intents.filter((intent) => ["CREATED", "PENDING", "PROVIDER_PENDING"].includes(intent.status)),
    reviewRequired: intents.filter((intent) => intent.status === "REVIEW_REQUIRED"),
    successfulCount: successful.length,
    grossSuccessfulMinor: successful.reduce((total, intent) => total + intent.amountMinor, 0),
    feeMinor: successful.reduce((total, intent) => total + intent.providerFeeMinor, 0),
  });
});

app.notFound((context) => context.json({ message: "Not found" }, 404));
app.onError((error, context) => {
  console.error(JSON.stringify({ event: "worker_request_failed", path: context.req.path, reason: errorMessage(error) }));
  if (error instanceof ValidationError) return context.json({ message: error.message }, 400);
  if (error instanceof AuthorizationError) return context.json({ message: error.message }, 403);
  return context.json({ message: "SubTrack cloud service temporarily unavailable" }, 500);
});

async function refresh(intent: PaymentIntent, store: PaymentStore, gateway: PaymentGateway, settlement: SettlementService): Promise<PaymentIntent> {
  if (terminal(intent.status)) return intent;
  try {
    const result = await gateway.status(intent.channel, intent.providerReference);
    const mismatch = (result.returnedAmountMinor !== undefined && result.returnedAmountMinor !== intent.amountMinor)
      || (result.returnedCurrency !== undefined && result.returnedCurrency !== gateway.settlementCurrency(intent.channel));
    const status = mismatch ? "REVIEW_REQUIRED" : result.status;
    const now = Date.now();
    const updated: PaymentIntent = {
      ...intent,
      status,
      providerTransactionId: result.providerTransactionId ?? intent.providerTransactionId ?? null,
      failureReason: mismatch ? "Provider amount/currency mismatch" : result.failureReason ?? intent.failureReason ?? null,
      updatedAt: now,
      attemptCount: intent.attemptCount + 1,
      completedAt: status === "SUCCESS" ? now : intent.completedAt ?? null,
    };
    if (status === "SUCCESS") await settlement.settle(updated);
    await store.update(updated);
    return updated;
  } catch (error) {
    console.warn(JSON.stringify({ event: "payment_refresh_failed", intentId: intent.id, reason: errorMessage(error) }));
    return intent;
  }
}

async function deterministicReference(value: string): Promise<string> {
  const bytes = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value))).slice(0, 16);
  bytes[6] = ((bytes[6] ?? 0) & 0x0f) | 0x50;
  bytes[8] = ((bytes[8] ?? 0) & 0x3f) | 0x80;
  const hex = [...bytes].map((byte) => byte.toString(16).padStart(2, "0")).join("");
  return `${hex.slice(0, 8)}-${hex.slice(8, 12)}-${hex.slice(12, 16)}-${hex.slice(16, 20)}-${hex.slice(20)}`;
}

function findString(value: unknown, keys: Set<string>): string | null {
  if (Array.isArray(value)) {
    for (const item of value) { const found = findString(item, keys); if (found) return found; }
    return null;
  }
  if (!isRecord(value)) return null;
  for (const [key, item] of Object.entries(value)) if (keys.has(key) && typeof item === "string" && item) return item;
  for (const item of Object.values(value)) { const found = findString(item, keys); if (found) return found; }
  return null;
}

function displayName(channel: PaymentChannel): string { return ({ MTN_MOMO: "MTN MoMo", AIRTEL_MONEY: "Airtel Money", ZAMTEL_MONEY: "Zamtel Money", BANK_CARD: "Bank Card" })[channel]; }
function callbackPath(channel: PaymentChannel): string { return ({ MTN_MOMO: "mtn", AIRTEL_MONEY: "airtel", ZAMTEL_MONEY: "zamtel", BANK_CARD: "card" })[channel]; }
function errorMessage(error: unknown): string { return error instanceof Error ? error.message : "unknown"; }

async function authenticated(request: Request, env: Env, firestore: FirestoreClient, businessId: string): Promise<Principal> {
  const principal = await authenticate(request, env, firestore, businessId);
  if (!principal) throw new AuthorizationError("Authenticated, verified account required");
  return principal;
}
async function jsonBody(request: Request): Promise<Record<string, unknown>> {
  try { const value: unknown = await request.json(); return isRecord(value) ? value : Promise.reject(new ValidationError("JSON object required")); }
  catch (error) { if (error instanceof ValidationError) throw error; throw new ValidationError("Valid JSON body required"); }
}
function businessIdFrom(value: unknown): string { const id = typeof value === "string" ? value.trim() : ""; if (!id || id.length > 128) throw new ValidationError("businessId is required"); return id; }
function textField(input: Record<string, unknown>, field: string): string { const value = input[field]; if (typeof value !== "string" || !value.trim()) throw new ValidationError(`${field} is required`); return value.trim(); }

const worker: ExportedHandler<Env> = {
  fetch: app.fetch,
  async scheduled(_controller, env, executionContext) {
    const firestore = new FirestoreClient(env);
    const platform = new PlatformService(firestore, env);
    if (!platform.configuration().automaticAccessPolicyEnabled) {
      console.log(JSON.stringify({ event: "scheduled_access_policy_skipped", reason: "LIVE_ROUTER_NOT_ENABLED" }));
      return;
    }
    const businesses = await firestore.list(["businesses"], 500);
    const systemPrincipal: Principal = {
      uid: "SYSTEM_SCHEDULER",
      email: "system@subtrack.invalid",
      emailVerified: true,
      roles: ["OWNER", "ADMIN"],
      source: "BACKEND_TOKEN",
    };
    for (const business of businesses) {
      const businessId = business.name.split("/").pop();
      if (!businessId) continue;
      executionContext.waitUntil(
        platform.evaluateGracePolicy(businessId, systemPrincipal).catch((error: unknown) => {
          console.error(JSON.stringify({ event: "scheduled_access_policy_failed", businessId, reason: errorMessage(error) }));
        })
      );
    }
  },
};

export default worker;
