import { FirestoreClient, FirestoreError } from "./firestore";
import type { PaymentIntent } from "./models";

export class PaymentStore {
  constructor(private readonly firestore: FirestoreClient) {}

  async create(idempotencyKey: string, intent: PaymentIntent): Promise<PaymentIntent> {
    const keyHash = await sha256(`${intent.businessId}:${idempotencyKey}`);
    try {
      await this.firestore.commit([
        this.firestore.write(this.firestore.name("paymentIntents", intent.id), intentDocument(intent), { exists: false }),
        this.firestore.write(this.firestore.name("paymentIdempotency", keyHash), { intentId: intent.id, businessId: intent.businessId, createdAt: intent.createdAt }, { exists: false }),
      ]);
      return intent;
    } catch (error) {
      if (!(error instanceof FirestoreError) || ![400, 409].includes(error.status)) throw error;
      return await this.byIdempotencyKey(intent.businessId, idempotencyKey) ?? await this.byId(intent.id) ?? Promise.reject(error);
    }
  }

  async byId(id: string): Promise<PaymentIntent | null> {
    const snapshot = await this.firestore.get("paymentIntents", id);
    return snapshot.exists ? parseIntent(snapshot.data.payload) : null;
  }

  async byIdempotencyKey(businessId: string, key: string): Promise<PaymentIntent | null> {
    const snapshot = await this.firestore.get("paymentIdempotency", await sha256(`${businessId}:${key}`));
    return typeof snapshot.data.intentId === "string" ? this.byId(snapshot.data.intentId) : null;
  }

  async byProviderReference(reference: string): Promise<PaymentIntent | null> {
    const snapshots = await this.firestore.query("paymentIntents", {
      fieldFilter: { field: { fieldPath: "providerReference" }, op: "EQUAL", value: { stringValue: reference } },
    }, undefined, 1);
    return snapshots[0] ? parseIntent(snapshots[0].data.payload) : null;
  }

  async update(intent: PaymentIntent): Promise<void> {
    await this.firestore.set(["paymentIntents", intent.id], intentDocument(intent));
  }

  async markWebhook(eventId: string): Promise<boolean> {
    try {
      await this.firestore.create(["paymentWebhookEvents", await sha256(eventId)], { createdAt: Date.now() });
      return true;
    } catch (error) {
      if (error instanceof FirestoreError && [400, 409].includes(error.status)) return false;
      throw error;
    }
  }

  async all(): Promise<PaymentIntent[]> {
    const snapshots = await this.firestore.query("paymentIntents", undefined, [{ field: { fieldPath: "createdAt" }, direction: "DESCENDING" }], 1000);
    return snapshots.flatMap((snapshot) => {
      const intent = parseIntent(snapshot.data.payload);
      return intent ? [intent] : [];
    });
  }
}

function intentDocument(intent: PaymentIntent): Record<string, unknown> {
  return { payload: JSON.stringify(intent), businessId: intent.businessId, providerReference: intent.providerReference, status: intent.status, createdAt: intent.createdAt, updatedAt: intent.updatedAt };
}

function parseIntent(value: unknown): PaymentIntent | null {
  if (typeof value !== "string") return null;
  try {
    const parsed: unknown = JSON.parse(value);
    return typeof parsed === "object" && parsed !== null && "id" in parsed ? parsed as PaymentIntent : null;
  } catch { return null; }
}

export async function sha256(value: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return [...new Uint8Array(digest)].map((byte) => byte.toString(16).padStart(2, "0")).join("");
}
