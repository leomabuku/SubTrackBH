import type { Principal, PlatformRole } from "./auth";
import { hasRole } from "./auth";
import { FirestoreClient, type FirestoreSnapshot, type FirestoreWrite } from "./firestore";

export type AccountLinkStatus = "UNLINKED" | "PENDING_APPROVAL" | "LINKED" | "SUSPENDED" | "TERMINATED";
export type ConversationStatus = "OPEN" | "WAITING_FOR_ADMIN" | "WAITING_FOR_SUBSCRIBER" | "RESOLVED" | "CLOSED";
export type ServicePolicyState = "ACTIVE" | "GRACE_PERIOD" | "BLOCK_PENDING" | "BLOCKED" | "RESTORE_PENDING";
export type RouterMode = "MOCK" | "CONFIG_REQUIRED" | "REAL";

export interface PlatformConfiguration {
  environment: "DEVELOPMENT" | "SANDBOX" | "PRODUCTION";
  paymentMode: "MOCK" | "REAL" | "CONFIG_REQUIRED";
  routerMode: RouterMode;
  googleAuth: "REAL";
  appleAuth: "REAL" | "CONFIG_REQUIRED";
  gracePeriodDays: number;
  partialPaymentPolicy: "FULL_RENEWAL_REQUIRED_FOR_AUTO_ACTIVATION" | "ADMIN_OVERRIDE_ALLOWED";
  automaticAccessPolicyEnabled: boolean;
}

export class PlatformService {
  constructor(private readonly db: FirestoreClient, private readonly env: Env) {}

  configuration(): PlatformConfiguration {
    return {
      environment: normalizeEnvironment(this.env.SUBTRACK_ENVIRONMENT),
      paymentMode: normalizeProviderMode(this.env.PAYMENT_PROVIDER_MODE),
      routerMode: normalizeRouterMode(this.env.ROUTER_MODE),
      googleAuth: "REAL",
      appleAuth: String(this.env.APPLE_AUTH_ENABLED) === "true" ? "REAL" : "CONFIG_REQUIRED",
      gracePeriodDays: integer(this.env.DEFAULT_GRACE_PERIOD_DAYS, 7, 0, 30),
      partialPaymentPolicy: "FULL_RENEWAL_REQUIRED_FOR_AUTO_ACTIVATION",
      automaticAccessPolicyEnabled: this.liveRouterAccessEnabled(),
    };
  }

  async account(businessId: string, principal: Principal): Promise<Record<string, unknown>> {
    const snapshot = await this.db.get("businesses", businessId, "userAccounts", principal.uid);
    return snapshot.exists ? snapshot.data : {
      uid: principal.uid, email: principal.email, emailVerified: principal.emailVerified,
      roles: principal.roles, status: "UNLINKED", requiresRegistration: true,
    };
  }

  async subscriberSummary(businessId: string, principal: Principal): Promise<Record<string, unknown>> {
    const link = await this.db.get("businesses", businessId, "subscriberAccountLinks", principal.uid);
    if (!link.exists || link.data.status !== "LINKED" || typeof link.data.subscriberRemoteId !== "string") {
      return { linkStatus: link.exists ? link.data.status : "UNLINKED", subscriber: null, subscriptions: [], invoices: [], payments: [], receipts: [], announcements: [] };
    }
    const subscriberRemoteId = link.data.subscriberRemoteId;
    const subscriber = await this.db.get("businesses", businessId, "subscribers", subscriberRemoteId);
    if (!subscriber.exists) throw new ValidationError("Linked subscriber record is unavailable");
    const [windows, invoices, payments, receipts, announcements] = await Promise.all([
      this.db.list(["businesses", businessId, "subscriptionWindows"], 500),
      this.db.list(["businesses", businessId, "invoices"], 500),
      this.db.list(["businesses", businessId, "payments"], 500),
      this.db.list(["businesses", businessId, "receipts"], 500),
      this.db.list(["businesses", businessId, "announcements"], 100),
    ]);
    const own = (snapshot: FirestoreSnapshot) => snapshot.data.subscriberRemoteId === subscriberRemoteId && snapshot.data.isVoided !== true && snapshot.data.deletedAt == null;
    return {
      linkStatus: "LINKED", subscriber: subscriber.data,
      subscriptions: windows.filter(own).map((item) => item.data),
      invoices: invoices.filter(own).map((item) => item.data),
      payments: payments.filter(own).map((item) => item.data),
      receipts: receipts.filter(own).map((item) => item.data),
      announcements: announcements.filter((item) => ["ALL", "ACTIVE"].includes(String(item.data.audience)) || stringArray(item.data.targetIds).includes(subscriberRemoteId)).map((item) => item.data),
    };
  }

  async adminOverview(businessId: string, principal: Principal): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER", "ADMIN", "ACCOUNTANT", "SUPPORT_AGENT");
    const [subscribers, payments, invoices, conversations, devices, commands, periods] = await Promise.all([
      this.db.list(["businesses", businessId, "subscribers"], 1000), this.db.list(["businesses", businessId, "payments"], 1000),
      this.db.list(["businesses", businessId, "invoices"], 1000), this.db.list(["businesses", businessId, "conversations"], 500),
      this.db.list(["businesses", businessId, "accountDevices"], 1000), this.db.list([this.routerRoot(), businessId, "routerCommands"], 500),
      this.db.list(["businesses", businessId, "operatingPeriods"], 100),
    ]);
    const currentSubscribers = subscribers.filter((item) => item.data.lifecycleStatus !== "TERMINATED" && item.data.deletedAt == null);
    return {
      counts: {
        subscribers: currentSubscribers.length,
        blocked: currentSubscribers.filter((item) => item.data.accessStatus === "BLOCKED").length,
        grace: currentSubscribers.filter((item) => item.data.servicePolicyState === "GRACE_PERIOD").length,
        unpaidInvoices: invoices.filter((item) => ["UNPAID", "PARTIAL", "OVERDUE"].includes(String(item.data.status)) && item.data.isVoided !== true).length,
        openConversations: conversations.filter((item) => !["RESOLVED", "CLOSED"].includes(String(item.data.status))).length,
        registeredDevices: devices.filter((item) => item.data.sessionStatus === "ACTIVE").length,
      },
      recentPayments: payments.filter((item) => item.data.isVoided !== true).slice(0, 20).map((item) => item.data),
      support: conversations.slice(0, 20).map((item) => item.data),
      routerCommands: commands.slice(0, 20).map((item) => item.data),
      activeOperatingPeriod: periods.find((item) => item.data.status === "ACTIVE")?.data ?? null,
      environment: this.configuration(),
    };
  }

  async adminRecords(businessId: string, principal: Principal, resource: string): Promise<Record<string, unknown>[]> {
    const allowed: Record<string, { collection: string; roles: PlatformRole[] }> = {
      subscribers: { collection: "subscribers", roles: ["OWNER", "ADMIN", "ACCOUNTANT", "SUPPORT_AGENT"] },
      payments: { collection: "payments", roles: ["OWNER", "ADMIN", "ACCOUNTANT"] },
      invoices: { collection: "invoices", roles: ["OWNER", "ADMIN", "ACCOUNTANT"] },
      receipts: { collection: "receipts", roles: ["OWNER", "ADMIN", "ACCOUNTANT"] },
      accountLinks: { collection: "subscriberAccountLinks", roles: ["OWNER", "ADMIN"] },
      networkDevices: { collection: "networkDevices", roles: ["OWNER", "ADMIN", "SUPPORT_AGENT"] },
      routerCommands: { collection: "routerCommands", roles: ["OWNER", "ADMIN", "SUPPORT_AGENT"] },
      auditEvents: { collection: "platformAuditEvents", roles: ["OWNER", "ADMIN", "ACCOUNTANT"] },
    };
    const definition = allowed[resource];
    if (!definition) throw new ValidationError("Unknown admin resource");
    requireRole(principal, ...definition.roles);
    const root = resource === "routerCommands" ? this.routerRoot() : "businesses";
    return (await this.db.list([root, businessId, definition.collection], 1000))
      .map((item) => ({ id: documentId(item), ...item.data }));
  }

  async registerAccount(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    const fullName = requiredText(input, "fullName", 120);
    const phoneNumber = requiredText(input, "phoneNumber", 24);
    const now = Date.now();
    const existing = await this.db.get("businesses", businessId, "userAccounts", principal.uid);
    const accountRecord: Record<string, unknown> = {
      uid: principal.uid,
      email: principal.email,
      emailVerified: principal.emailVerified,
      fullName,
      phoneNumber,
      roles: existing.exists ? roles(existing.data.roles, principal.roles) : ["SUBSCRIBER"],
      status: existing.exists && typeof existing.data.status === "string" ? existing.data.status : "UNLINKED",
      authProviders: stringArray(input.authProviders).slice(0, 8),
      notificationPreferences: asRecord(input.notificationPreferences),
      createdAt: number(existing.data.createdAt) ?? now,
      updatedAt: now,
      disabled: false,
    };
    await this.db.set(["businesses", businessId, "userAccounts", principal.uid], accountRecord);
    await this.audit(businessId, principal, "ACCOUNT_REGISTERED", "UserAccount", principal.uid, "User completed account registration", {}, accountRecord);
    return accountRecord;
  }

  async requestAccountLink(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    const invitationCode = optionalText(input.invitationCode, 128);
    const claimedEmail = optionalText(input.email, 254) || principal.email;
    const claimedPhone = optionalText(input.phoneNumber, 24);
    if (!invitationCode && !claimedEmail && !claimedPhone) throw new ValidationError("Provide a verified email, phone number, or invitation code");
    const now = Date.now();
    const link = {
      id: principal.uid, userUid: principal.uid, subscriberRemoteId: null,
      status: "PENDING_APPROVAL" satisfies AccountLinkStatus,
      claimedEmail, claimedPhone, invitationCodeHash: invitationCode ? await digest(invitationCode) : null,
      requestedAt: now, approvedAt: null, approvedBy: null, updatedAt: now,
    };
    await this.db.set(["businesses", businessId, "subscriberAccountLinks", principal.uid], link);
    await this.audit(businessId, principal, "ACCOUNT_LINK_REQUESTED", "SubscriberAccountLink", principal.uid, "Account holder requested subscriber access", {}, { ...link, invitationCodeHash: invitationCode ? "REDACTED" : null });
    return { ...link, invitationCodeHash: undefined };
  }

  async approveAccountLink(businessId: string, principal: Principal, userUid: string, subscriberRemoteId: string, reason: string): Promise<void> {
    requireRole(principal, "OWNER", "ADMIN");
    const existing = await this.db.get("businesses", businessId, "subscriberAccountLinks", userUid);
    if (!existing.exists) throw new ValidationError("Account-link request not found");
    const subscriber = await this.db.get("businesses", businessId, "subscribers", subscriberRemoteId);
    if (!subscriber.exists) throw new ValidationError("Subscriber not found");
    const now = Date.now();
    const update = { subscriberRemoteId, status: "LINKED" satisfies AccountLinkStatus, approvedAt: now, approvedBy: principal.uid, updatedAt: now };
    await this.db.update(["businesses", businessId, "subscriberAccountLinks", userUid], update, existing.updateTime);
    await this.audit(businessId, principal, "ACCOUNT_LINK_APPROVED", "SubscriberAccountLink", userUid, requiredReason(reason), existing.data, { ...existing.data, ...update });
  }

  async registerDevice(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    const installationId = requiredText(input, "installationId", 128);
    const now = Date.now();
    const existing = await this.db.get("businesses", businessId, "accountDevices", installationId);
    if (existing.exists && existing.data.userUid !== principal.uid) throw new AuthorizationError("This installation is registered to another account");
    const device = {
      installationId, userUid: principal.uid,
      subscriberRemoteId: optionalText(input.subscriberRemoteId, 128),
      manufacturer: optionalText(input.manufacturer, 80), model: optionalText(input.model, 120),
      platform: optionalText(input.platform, 40) || "UNKNOWN", osVersion: optionalText(input.osVersion, 40),
      sdkVersion: optionalText(input.sdkVersion, 40), appVersion: optionalText(input.appVersion, 40),
      appBuild: optionalText(input.appBuild, 40), locale: optionalText(input.locale, 40), timezone: optionalText(input.timezone, 80),
      fcmToken: optionalText(input.fcmToken, 4096), sessionStatus: "ACTIVE",
      firstSeenAt: number(existing.data.firstSeenAt) ?? now, lastSeenAt: now, lastAuthenticatedAt: now,
      revokedAt: null, revokedBy: null, updatedAt: now,
    };
    await this.db.set(["businesses", businessId, "accountDevices", installationId], device);
    return redactDevice(device);
  }

  async devices(businessId: string, principal: Principal, requestedUid?: string): Promise<Record<string, unknown>[]> {
    const userUid = requestedUid && hasRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT") ? requestedUid : principal.uid;
    const snapshots = await this.db.list(["businesses", businessId, "accountDevices"], 500);
    return snapshots.filter((item) => item.data.userUid === userUid).map((item) => redactDevice(item.data));
  }

  async revokeDevice(businessId: string, principal: Principal, installationId: string): Promise<void> {
    const existing = await this.db.get("businesses", businessId, "accountDevices", installationId);
    if (!existing.exists) throw new ValidationError("Device not found");
    if (existing.data.userUid !== principal.uid && !hasRole(principal, "OWNER", "ADMIN")) throw new AuthorizationError("You cannot revoke this device");
    const update = { sessionStatus: "REVOKED", revokedAt: Date.now(), revokedBy: principal.uid, fcmToken: null, updatedAt: Date.now() };
    await this.db.update(["businesses", businessId, "accountDevices", installationId], update, existing.updateTime);
    await this.audit(businessId, principal, "DEVICE_REVOKED", "AccountDevice", installationId, "Account device session revoked", redactDevice(existing.data), { ...redactDevice(existing.data), ...update });
  }

  async conversations(businessId: string, principal: Principal): Promise<Record<string, unknown>[]> {
    const items = await this.db.list(["businesses", businessId, "conversations"], 500);
    return items.filter((item) => hasRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT") || item.data.userUid === principal.uid).map((item) => item.data);
  }

  async createConversation(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    const now = Date.now();
    const id = `conv_${crypto.randomUUID()}`;
    const message = requiredText(input, "message", 4000);
    const conversation = {
      id, userUid: principal.uid, subscriberRemoteId: optionalText(input.subscriberRemoteId, 128),
      category: optionalText(input.category, 60) || "GENERAL_QUESTION", priority: "NORMAL",
      subject: optionalText(input.subject, 160) || "Support request", status: "WAITING_FOR_ADMIN" satisfies ConversationStatus,
      unreadByAdmin: 1, unreadBySubscriber: 0, latestMessagePreview: message.slice(0, 180),
      createdAt: now, updatedAt: now, resolvedAt: null,
    };
    const messageId = `msg_${crypto.randomUUID()}`;
    await this.db.commit([
      this.db.write(this.db.name("businesses", businessId, "conversations", id), conversation, { exists: false }),
      this.db.write(this.db.name("businesses", businessId, "conversations", id, "messages", messageId), messageRecord(messageId, principal, message, input, now), { exists: false }),
    ]);
    console.log(JSON.stringify({ event: "conversation_created", businessId, conversationId: id, actor: principal.uid }));
    return conversation;
  }

  async conversationMessages(businessId: string, principal: Principal, conversationId: string): Promise<Record<string, unknown>[]> {
    const conversation = await this.authorizeConversation(businessId, principal, conversationId);
    const items = await this.db.list(["businesses", businessId, "conversations", conversationId, "messages"], 500);
    const unreadField = hasRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT") ? "unreadByAdmin" : "unreadBySubscriber";
    if (number(conversation.data[unreadField]) !== 0) await this.db.update(["businesses", businessId, "conversations", conversationId], { [unreadField]: 0, updatedAt: Date.now() });
    return items.map((item) => item.data).sort((left, right) => number(left.createdAt) - number(right.createdAt));
  }

  async sendMessage(businessId: string, principal: Principal, conversationId: string, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    const conversation = await this.authorizeConversation(businessId, principal, conversationId);
    if (["RESOLVED", "CLOSED"].includes(String(conversation.data.status))) throw new ValidationError("Reopen the conversation before replying");
    const message = requiredText(input, "message", 4000);
    const now = Date.now();
    const id = `msg_${crypto.randomUUID()}`;
    const staff = hasRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT");
    const recordValue = messageRecord(id, principal, message, input, now);
    const update = {
      latestMessagePreview: message.slice(0, 180), updatedAt: now,
      status: staff ? "WAITING_FOR_SUBSCRIBER" : "WAITING_FOR_ADMIN",
      unreadByAdmin: staff ? number(conversation.data.unreadByAdmin) : number(conversation.data.unreadByAdmin) + 1,
      unreadBySubscriber: staff ? number(conversation.data.unreadBySubscriber) + 1 : number(conversation.data.unreadBySubscriber),
    };
    await this.db.commit([
      this.db.write(this.db.name("businesses", businessId, "conversations", conversationId, "messages", id), recordValue, { exists: false }),
      this.db.write(this.db.name("businesses", businessId, "conversations", conversationId), update, { mask: Object.keys(update) }),
    ]);
    console.log(JSON.stringify({ event: "message_sent", businessId, conversationId, actorRole: principal.roles[0] ?? "SUBSCRIBER" }));
    return recordValue;
  }

  async resolveConversation(businessId: string, principal: Principal, conversationId: string, reason: string): Promise<void> {
    requireRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT");
    const existing = await this.authorizeConversation(businessId, principal, conversationId);
    const update = { status: "RESOLVED" satisfies ConversationStatus, resolvedAt: Date.now(), updatedAt: Date.now() };
    await this.db.update(["businesses", businessId, "conversations", conversationId], update, existing.updateTime);
    await this.audit(businessId, principal, "CONVERSATION_RESOLVED", "Conversation", conversationId, requiredReason(reason), existing.data, { ...existing.data, ...update });
  }

  async operatingPeriods(businessId: string, principal: Principal): Promise<Record<string, unknown>[]> {
    requireRole(principal, "OWNER", "ADMIN", "ACCOUNTANT");
    return (await this.db.list(["businesses", businessId, "operatingPeriods"], 100)).map((item) => item.data);
  }

  async startOperatingPeriod(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER");
    const reason = requiredText(input, "reason", 500);
    const backupId = requiredText(input, "backupId", 128);
    const backup = await this.db.get("businesses", businessId, "backups", backupId);
    if (!backup.exists || backup.data.status !== "COMPLETE" || number(backup.data.schemaVersion) < 2) {
      throw new ValidationError("A complete version-2 backup is required before starting a new operating period");
    }
    const now = Date.now();
    const periods = await this.db.list(["businesses", businessId, "operatingPeriods"], 100);
    const active = periods.find((item) => item.data.status === "ACTIVE");
    const id = `period_${crypto.randomUUID()}`;
    const period = {
      id, name: requiredText(input, "name", 120), status: "ACTIVE", startsAt: optionalNumber(input.startsAt) ?? now,
      endsAt: null, previousPeriodId: active ? documentId(active) : null, backupId,
      carrySubscribers: input.carrySubscribers === true, carryRooms: input.carryRooms !== false,
      carryPlans: input.carryPlans !== false, carryTemplates: input.carryTemplates !== false, carrySettings: input.carrySettings !== false,
      carryActiveSubscriptions: input.carryActiveSubscriptions === true,
      createdBy: principal.uid, createdAt: now, updatedAt: now,
    };
    const writes: FirestoreWrite[] = [this.db.write(this.db.name("businesses", businessId, "operatingPeriods", id), period, { exists: false })];
    if (active) {
      const close = { status: "CLOSED", endsAt: now, closedBy: principal.uid, updatedAt: now };
      writes.push(this.db.write(active.name, close, { mask: Object.keys(close), ...(active.updateTime ? { updateTime: active.updateTime } : {}) }));
    }
    writes.push(this.db.write(this.db.name("businesses", businessId), { activeOperatingPeriodId: id, updatedAt: now }, { mask: ["activeOperatingPeriodId", "updatedAt"] }));
    await this.db.commit(writes);
    await this.audit(businessId, principal, "OPERATING_PERIOD_STARTED", "OperatingPeriod", id, reason, active?.data ?? {}, period);
    return period;
  }

  async routerState(businessId: string, principal: Principal): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT");
    const state = await this.db.get(this.routerRoot(), businessId, "routerSimulator", "state");
    return { ...(state.exists ? state.data : defaultRouterState(this.configuration().routerMode)), dataScope: this.routerDataScope() };
  }

  async configureRouterSimulator(businessId: string, principal: Principal, input: Record<string, unknown>): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER", "ADMIN");
    if (this.configuration().routerMode !== "MOCK") throw new ValidationError("Router simulator is available only when Router Mode is MOCK");
    const next = {
      mode: "MOCK", online: input.online !== false, failNextCommand: input.failNextCommand === true,
      timeoutNextCommand: input.timeoutNextCommand === true, updatedAt: Date.now(), updatedBy: principal.uid,
      dataScope: "SANDBOX",
    };
    await this.db.set([this.routerRoot(), businessId, "routerSimulator", "state"], next);
    return next;
  }

  async issueRouterCommand(businessId: string, principal: Principal, subscriberRemoteId: string, action: "BLOCK" | "RESTORE", reason: string): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT");
    const mode = this.configuration().routerMode;
    if (mode === "REAL") throw new ValidationError("A certified real router adapter is not installed in this build");
    const root = this.routerRoot();
    const state = await this.routerState(businessId, principal);
    const now = Date.now();
    const commandId = `router_${crypto.randomUUID()}`;
    const status = mode === "CONFIG_REQUIRED" ? "FAILED" : state.online !== true ? "FAILED" : state.timeoutNextCommand === true ? "TIMED_OUT" : state.failNextCommand === true ? "FAILED" : "SUCCEEDED";
    const command = {
      id: commandId, subscriberRemoteId, action, status, mode, simulated: mode === "MOCK",
      dataScope: this.routerDataScope(),
      reason: requiredReason(reason), failureReason: mode === "CONFIG_REQUIRED" ? "Router adapter configuration is required" : status === "FAILED" ? "Simulated router failure/offline state" : status === "TIMED_OUT" ? "Simulated timeout" : null,
      requestedBy: principal.uid, requestedAt: now, completedAt: now,
    };
    const serviceState: ServicePolicyState = status === "SUCCEEDED" ? (action === "BLOCK" ? "BLOCKED" : "ACTIVE") : (action === "BLOCK" ? "BLOCK_PENDING" : "RESTORE_PENDING");
    const accessStatus = serviceState === "BLOCKED" || serviceState === "RESTORE_PENDING" ? "BLOCKED" : "CONNECTED";
    await this.db.commit([
      this.db.write(this.db.name(root, businessId, "routerCommands", commandId), command, { exists: false }),
      this.db.write(this.db.name(...this.routerSubscriberPath(businessId, subscriberRemoteId)), { servicePolicyState: serviceState, accessStatus, accessReason: reason, accessChangedAtMillis: now, updatedAt: now }, { mask: ["servicePolicyState", "accessStatus", "accessReason", "accessChangedAtMillis", "updatedAt"] }),
    ]);
    if (state.failNextCommand === true || state.timeoutNextCommand === true) {
      await this.db.update([root, businessId, "routerSimulator", "state"], { failNextCommand: false, timeoutNextCommand: false, updatedAt: now });
    }
    await this.audit(businessId, principal, `SERVICE_${action}`, "Subscriber", subscriberRemoteId, reason, {}, { servicePolicyState: serviceState, routerCommandId: commandId, dataScope: this.routerDataScope() }, root);
    return { ...command, servicePolicyState: serviceState, accessStatus };
  }

  async evaluateGracePolicy(businessId: string, principal: Principal): Promise<Record<string, unknown>> {
    requireRole(principal, "OWNER", "ADMIN");
    const subscribers = await this.db.list(["businesses", businessId, "subscribers"], 1000);
    const simulated = !this.liveRouterAccessEnabled();
    const shadowStates = simulated
      ? await this.db.list([this.routerRoot(), businessId, "routerSubscriberStates"], 1000)
      : [];
    const shadowById = new Map(shadowStates.map((item) => [documentId(item), item]));
    const now = Date.now();
    const graceDays = this.configuration().gracePeriodDays;
    let active = 0; let grace = 0; let pendingBlock = 0;
    for (const subscriber of subscribers) {
      const subscriberId = documentId(subscriber);
      const shadow = shadowById.get(subscriberId);
      const servicePolicyState = shadow?.data.servicePolicyState ?? subscriber.data.servicePolicyState;
      const targetPath = this.routerSubscriberPath(businessId, subscriberId);
      const targetUpdateTime = simulated ? shadow?.updateTime : subscriber.updateTime;
      if (subscriber.data.lifecycleStatus === "TERMINATED") {
        if (servicePolicyState !== "BLOCKED") {
          await this.issueRouterCommand(businessId, principal, subscriberId, "BLOCK", "Automatic block for terminated subscriber");
          pendingBlock++;
        }
        continue;
      }
      const due = number(subscriber.data.nextDueDateMillis);
      if (!due || due >= now) {
        if (servicePolicyState === "RESTORE_PENDING") {
          await this.issueRouterCommand(businessId, principal, subscriberId, "RESTORE", "Automatic restore after qualifying payment");
        } else if (servicePolicyState === "GRACE_PERIOD") {
          await this.db.update(targetPath, { servicePolicyState: "ACTIVE", graceEndsAtMillis: null, updatedAt: now }, targetUpdateTime);
        }
        active++;
        continue;
      }
      const graceEndsAt = due + graceDays * 86_400_000;
      if (now <= graceEndsAt) {
        grace++;
        await this.db.update(targetPath, { servicePolicyState: "GRACE_PERIOD", graceEndsAtMillis: graceEndsAt, updatedAt: now }, targetUpdateTime);
      } else if (servicePolicyState !== "BLOCKED") {
        pendingBlock++;
        await this.issueRouterCommand(businessId, principal, subscriberId, "BLOCK", "Automatic block after the configured grace period");
      }
    }
    console.log(JSON.stringify({ event: "grace_policy_evaluated", businessId, active, grace, pendingBlock, simulated }));
    return { evaluatedAt: now, active, grace, pendingBlock, gracePeriodDays: graceDays, simulated, dataScope: this.routerDataScope() };
  }

  private liveRouterAccessEnabled(): boolean {
    return this.env.SUBTRACK_ENVIRONMENT === "PRODUCTION" && normalizeRouterMode(this.env.ROUTER_MODE) === "REAL";
  }

  private routerRoot(): "businesses" | "sandboxBusinesses" {
    return this.liveRouterAccessEnabled() ? "businesses" : "sandboxBusinesses";
  }

  private routerDataScope(): "LIVE" | "SANDBOX" {
    return this.liveRouterAccessEnabled() ? "LIVE" : "SANDBOX";
  }

  private routerSubscriberPath(businessId: string, subscriberRemoteId: string): string[] {
    return [this.routerRoot(), businessId, this.liveRouterAccessEnabled() ? "subscribers" : "routerSubscriberStates", subscriberRemoteId];
  }

  private async authorizeConversation(businessId: string, principal: Principal, conversationId: string): Promise<FirestoreSnapshot> {
    const conversation = await this.db.get("businesses", businessId, "conversations", conversationId);
    if (!conversation.exists) throw new ValidationError("Conversation not found");
    if (!hasRole(principal, "OWNER", "ADMIN", "SUPPORT_AGENT") && conversation.data.userUid !== principal.uid) throw new AuthorizationError("You cannot access this conversation");
    return conversation;
  }

  private async audit(businessId: string, principal: Principal, operation: string, recordType: string, recordId: string, reason: string, oldState: Record<string, unknown>, newState: Record<string, unknown>, root: "businesses" | "sandboxBusinesses" = "businesses"): Promise<void> {
    const id = `audit_${crypto.randomUUID()}`;
    await this.db.create([root, businessId, "platformAudit", id], {
      id, actor: principal.uid, role: principal.roles[0] ?? "SUBSCRIBER", timestamp: Date.now(), recordType, recordId,
      operation, reason, oldState: sanitized(oldState), newState: sanitized(newState), source: "CLOUD_API", deviceSession: null,
    });
  }
}

export class ValidationError extends Error {}
export class AuthorizationError extends Error {}

export function requireRole(principal: Principal, ...required: PlatformRole[]): void {
  if (!hasRole(principal, ...required)) throw new AuthorizationError(`Requires ${required.join(" or ")} role`);
}

function messageRecord(id: string, principal: Principal, message: string, input: Record<string, unknown>, now: number): Record<string, unknown> {
  return {
    id, senderUid: principal.uid, senderRole: principal.roles[0] ?? "SUBSCRIBER", body: message,
      attachment: asRecord(input.attachment), createdAt: now, editedAt: null, deletedAt: null,
  };
}
function defaultRouterState(mode: RouterMode): Record<string, unknown> { return { mode, online: mode === "MOCK", failNextCommand: false, timeoutNextCommand: false, updatedAt: Date.now() }; }
function redactDevice(value: Record<string, unknown>): Record<string, unknown> { const { fcmToken: _token, ...safe } = value; return safe; }
function sanitized(value: Record<string, unknown>): Record<string, unknown> { const { fcmToken: _fcm, invitationCodeHash: _invite, ...safe } = value; return safe; }
function requiredText(input: Record<string, unknown>, field: string, max: number): string { const value = optionalText(input[field], max); if (!value) throw new ValidationError(`${field} is required`); return value; }
function requiredReason(value: string): string { const reason = value.trim(); if (reason.length < 3) throw new ValidationError("A meaningful reason is required"); return reason.slice(0, 500); }
function optionalText(value: unknown, max: number): string { return typeof value === "string" ? value.trim().slice(0, max) : ""; }
function optionalNumber(value: unknown): number | null { return typeof value === "number" && Number.isFinite(value) ? value : null; }
function number(value: unknown): number { return typeof value === "number" && Number.isFinite(value) ? value : 0; }
function asRecord(value: unknown): Record<string, unknown> { return typeof value === "object" && value !== null && !Array.isArray(value) ? value as Record<string, unknown> : {}; }
function stringArray(value: unknown): string[] { return Array.isArray(value) ? value.filter((item): item is string => typeof item === "string") : []; }
function roles(value: unknown, fallback: PlatformRole[]): PlatformRole[] { const allowed = new Set(["OWNER", "ADMIN", "ACCOUNTANT", "SUPPORT_AGENT", "SUBSCRIBER"]); const found = stringArray(value).filter((item): item is PlatformRole => allowed.has(item)); return found.length ? found : fallback; }
function integer(value: unknown, fallback: number, min: number, max: number): number { const parsed = typeof value === "number" ? value : typeof value === "string" ? Number(value) : Number.NaN; return Number.isInteger(parsed) ? Math.min(max, Math.max(min, parsed)) : fallback; }
function normalizeEnvironment(value: unknown): PlatformConfiguration["environment"] { return value === "PRODUCTION" || value === "DEVELOPMENT" ? value : "SANDBOX"; }
function normalizeProviderMode(value: unknown): PlatformConfiguration["paymentMode"] { return value === "REAL" || value === "CONFIG_REQUIRED" ? value : "MOCK"; }
function normalizeRouterMode(value: unknown): RouterMode { return value === "REAL" || value === "CONFIG_REQUIRED" ? value : "MOCK"; }
function documentId(snapshot: FirestoreSnapshot): string { return decodeURIComponent(snapshot.name.split("/").at(-1) ?? ""); }
async function digest(value: string): Promise<string> { const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value)); return [...new Uint8Array(bytes)].map((item) => item.toString(16).padStart(2, "0")).join(""); }
