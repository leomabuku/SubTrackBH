import { FirestoreClient, type FirestoreSnapshot, type FirestoreWrite } from "./firestore";
import type { PaymentIntent } from "./models";

export class SettlementService {
  constructor(private readonly firestore: FirestoreClient) {}

  async settle(intent: PaymentIntent): Promise<void> {
    const transaction = await this.firestore.beginTransaction();
    try {
      const business = ["businesses", intent.businessId];
      const settlementBusiness = intent.environment === "PRODUCTION" && intent.providerMode === "REAL"
        ? business
        : ["sandboxBusinesses", intent.businessId];
      const subscriberName = this.firestore.name(...business, "subscribers", intent.subscriberRemoteId);
      const paymentName = this.firestore.name(...settlementBusiness, "payments", intent.id);
      const receiptName = this.firestore.name(...settlementBusiness, "receipts", `receipt_${intent.id}`);
      const invoiceName = intent.invoiceRemoteId && intent.environment === "PRODUCTION" ? this.firestore.name(...business, "invoices", intent.invoiceRemoteId) : null;
      const initialNames = [subscriberName, paymentName, ...(invoiceName ? [invoiceName] : [])];
      const initial = await this.firestore.batchGet(initialNames, transaction);
      if (required(initial, paymentName).exists) {
        await this.firestore.rollback(transaction);
        return;
      }

      const subscriber = required(initial, subscriberName);
      if (!subscriber.exists) throw new Error("Subscriber no longer exists");
      const subscriberEmail = text(subscriber, "subscriberEmail").toLowerCase();
      if (!subscriberEmail) throw new Error("Subscriber has no verified email link");
      const invoice = invoiceName ? required(initial, invoiceName) : null;
      const validInvoice = invoice?.exists ? invoice : null;
      const existingWindowId = validInvoice ? optionalText(validInvoice, "subscriptionWindowRemoteId") : null;
      const windowName = validInvoice ? this.firestore.name(...business, "subscriptionWindows", existingWindowId ?? `window_${intent.id}`) : null;
      const window = existingWindowId && windowName ? required(await this.firestore.batchGet([windowName], transaction), windowName) : null;

      const amount = intent.amountMinor / 100;
      const paidAt = intent.completedAt ?? Date.now();
      const previousBalance = number(validInvoice, "balance") ?? amount;
      const previousPaid = number(validInvoice, "amountPaid") ?? 0;
      const newBalance = Math.max(0, previousBalance - amount);
      const newPaid = previousPaid + amount;
      const periodStart = number(validInvoice, "billingPeriodStart") ?? paidAt;
      const periodEnd = number(validInvoice, "billingPeriodEnd") ?? paidAt;
      const cycleDays = Math.max(1, Math.round((startOfDay(periodEnd) - startOfDay(periodStart)) / 86_400_000));
      const method = ({ MTN_MOMO: "MTN_MONEY", AIRTEL_MONEY: "AIRTEL_MONEY", ZAMTEL_MONEY: "ZAMTEL_MONEY", BANK_CARD: "BANK_CARD" })[intent.channel];
      const providerReference = intent.providerTransactionId ?? intent.providerReference;
      const windowBase = number(window, "baseAmount") ?? number(validInvoice, "netAmount") ?? amount;
      const windowPaid = (number(window, "amountPaid") ?? 0) + amount;
      const windowDiscount = number(window, "discountAmount") ?? 0;
      const windowBalance = Math.max(0, windowBase - windowPaid - windowDiscount);

      const writes: FirestoreWrite[] = [
        this.firestore.write(paymentName, {
          subscriberRemoteId: intent.subscriberRemoteId, subscriberEmail, invoiceRemoteId: intent.invoiceRemoteId,
          amount, expectedAmount: amount, grossExpectedAmount: amount, discountAmount: 0, discountReason: "", netExpectedAmount: amount,
          periodStartMillis: periodStart, periodEndMillis: periodEnd, cycleDays, carriedBalanceBefore: previousBalance, balanceAfter: newBalance,
          method, paidAt, reference: providerReference, receivedBy: "MOBILE_MONEY_GATEWAY",
          oldExpiryDateMillis: number(subscriber, "nextDueDateMillis") ?? null, newExpiryDateMillis: periodEnd,
          periodLabel: billingPeriodLabel(periodStart, periodEnd), paymentDateSpecified: true, isConfirmed: true, isVoided: false,
          notes: `Confirmed server-side via ${intent.channel}`, ownerId: intent.businessId, createdAt: paidAt, updatedAt: paidAt,
          environment: intent.environment, providerMode: intent.providerMode, paymentIntentId: intent.id,
        }, { exists: false }),
        this.firestore.write(receiptName, {
          paymentRemoteId: intent.id, invoiceRemoteId: intent.invoiceRemoteId, subscriberRemoteId: intent.subscriberRemoteId,
          subscriberEmail, receiptNumber: `RCT-${intent.checkoutReference}`, amount, method, reference: providerReference,
          receivedBy: "MOBILE_MONEY_GATEWAY", receivedAt: paidAt, balanceAfterPayment: newBalance,
          notes: "Automatically issued after provider verification", isVoided: false, ownerId: intent.businessId, createdAt: paidAt, updatedAt: paidAt,
          environment: intent.environment, providerMode: intent.providerMode,
        }, { exists: false }),
      ];

      if (validInvoice && invoiceName && validInvoice.updateTime && windowName) {
        const invoiceUpdate: Record<string, unknown> = {
          amountPaid: newPaid,
          balance: newBalance,
          status: newBalance <= 0.005 ? "PAID" : "PARTIAL",
          updatedAt: paidAt,
          ...(existingWindowId ? {} : { subscriptionWindowRemoteId: `window_${intent.id}` }),
        };
        writes.push(this.firestore.write(invoiceName, invoiceUpdate, { updateTime: validInvoice.updateTime, mask: Object.keys(invoiceUpdate) }));
        const windowData = {
          subscriberRemoteId: intent.subscriberRemoteId, subscriberEmail,
          planName: optionalText(window, "planName") ?? "Subscription", startDateMillis: periodStart, endDateMillis: periodEnd,
          durationDays: cycleDays, baseAmount: windowBase, amountPaid: windowPaid, discountAmount: windowDiscount, balance: windowBalance,
          paymentStatus: windowBalance <= 0.005 ? "PAID" : "PARTIAL", dateStatus: Date.now() <= periodEnd ? "ACTIVE" : "EXPIRED",
          source: "PAYMENT", sourceNotes: `Mobile money ${intent.checkoutReference}`, isVoided: false, ownerId: intent.businessId,
          createdAt: number(window, "createdAt") ?? paidAt, updatedAt: paidAt,
        };
        writes.push(this.firestore.write(windowName, windowData, window?.exists && window.updateTime ? { updateTime: window.updateTime } : { exists: false }));
      }
      if (settlementBusiness[0] === "businesses" && newBalance <= 0.005 && subscriber.data.servicePolicyState === "BLOCKED" && subscriber.updateTime) {
        const accessUpdate = {
          servicePolicyState: "RESTORE_PENDING",
          accessReason: "Qualifying payment settled; router restore queued",
          accessChangedAtMillis: paidAt,
          updatedAt: paidAt,
        };
        writes.push(this.firestore.write(subscriberName, accessUpdate, { updateTime: subscriber.updateTime, mask: Object.keys(accessUpdate) }));
      }
      await this.firestore.commit(writes, transaction);
    } catch (error) {
      await this.firestore.rollback(transaction).catch((rollbackError: unknown) => {
        console.error(JSON.stringify({ event: "firestore_rollback_failed", reason: rollbackError instanceof Error ? rollbackError.message : "unknown" }));
      });
      throw error;
    }
  }
}

function required(map: Map<string, FirestoreSnapshot>, name: string): FirestoreSnapshot {
  const value = map.get(name);
  if (!value) throw new Error(`Firestore omitted transaction document ${name}`);
  return value;
}

function text(snapshot: FirestoreSnapshot | null, field: string): string {
  const value = snapshot?.data[field];
  return typeof value === "string" ? value : "";
}
function optionalText(snapshot: FirestoreSnapshot | null, field: string): string | null { return text(snapshot, field) || null; }
function number(snapshot: FirestoreSnapshot | null, field: string): number | null {
  const value = snapshot?.data[field];
  return typeof value === "number" && Number.isFinite(value) ? value : null;
}
function startOfDay(milliseconds: number): number {
  // Zambia is UTC+02:00 year-round. Shift first so the UTC date fields represent Lusaka's local date.
  const date = new Date(milliseconds + 2 * 60 * 60 * 1000);
  return Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate());
}
function billingPeriodLabel(start: number, end: number): string {
  const formatter = new Intl.DateTimeFormat("en-GB", { day: "2-digit", month: "short", year: "numeric", timeZone: "Africa/Lusaka" });
  return `${formatter.format(new Date(start))} - ${formatter.format(new Date(end))}`;
}
