import { googleAccessToken, isRecord } from "./google-auth";

type FirestoreValue =
  | { nullValue: null }
  | { booleanValue: boolean }
  | { integerValue: string }
  | { doubleValue: number }
  | { stringValue: string }
  | { arrayValue: { values?: FirestoreValue[] } }
  | { mapValue: { fields?: Record<string, FirestoreValue> } };

interface FirestoreDocument {
  name: string;
  fields?: Record<string, FirestoreValue>;
  createTime?: string;
  updateTime?: string;
}

export interface FirestoreWrite {
  update?: FirestoreDocument;
  updateMask?: { fieldPaths: string[] };
  currentDocument?: { exists?: boolean; updateTime?: string };
}

export interface FirestoreSnapshot {
  exists: boolean;
  name: string;
  data: Record<string, unknown>;
  updateTime?: string;
}

export class FirestoreError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

export class FirestoreClient {
  private readonly root: string;
  private readonly databaseName: string;

  constructor(private readonly env: Env) {
    this.databaseName = env.FIRESTORE_DATABASE_ID?.trim() || "(default)";
    this.root = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(env.FIREBASE_PROJECT_ID)}/databases/${encodeURIComponent(this.databaseName)}`;
  }

  name(...segments: string[]): string {
    return `projects/${this.env.FIREBASE_PROJECT_ID}/databases/${this.databaseName}/documents/${segments.map(encodeURIComponent).join("/")}`;
  }

  async get(...segments: string[]): Promise<FirestoreSnapshot> {
    const name = this.name(...segments);
    const response = await this.request(`${this.root}/documents/${segments.map(encodeURIComponent).join("/")}`);
    if (response.status === 404) return { exists: false, name, data: {} };
    await ensureOk(response, "Firestore document read");
    return snapshot(await response.json(), name);
  }

  async commit(writes: FirestoreWrite[], transaction?: string): Promise<void> {
    const response = await this.request(`${this.root}/documents:commit`, {
      method: "POST",
      body: JSON.stringify(transaction ? { writes, transaction } : { writes }),
    });
    await ensureOk(response, "Firestore commit");
  }

  async create(segments: string[], data: Record<string, unknown>): Promise<void> {
    await this.commit([{ update: document(this.name(...segments), data), currentDocument: { exists: false } }]);
  }

  async set(segments: string[], data: Record<string, unknown>): Promise<void> {
    await this.commit([{ update: document(this.name(...segments), data) }]);
  }

  async update(segments: string[], data: Record<string, unknown>, updateTime?: string): Promise<void> {
    await this.commit([this.write(this.name(...segments), data, { mask: Object.keys(data), ...(updateTime ? { updateTime } : {}) })]);
  }

  async list(segments: string[], pageSize = 100): Promise<FirestoreSnapshot[]> {
    const url = new URL(`${this.root}/documents/${segments.map(encodeURIComponent).join("/")}`);
    url.searchParams.set("pageSize", String(Math.min(Math.max(pageSize, 1), 1000)));
    const response = await this.request(url.toString());
    if (response.status === 404) return [];
    await ensureOk(response, "Firestore collection read");
    const payload: unknown = await response.json();
    if (!isRecord(payload) || !Array.isArray(payload.documents)) return [];
    return payload.documents.flatMap((entry): FirestoreSnapshot[] => {
      if (!isRecord(entry) || typeof entry.name !== "string") return [];
      return [snapshot(entry, entry.name)];
    });
  }

  async beginTransaction(): Promise<string> {
    const response = await this.request(`${this.root}/documents:beginTransaction`, { method: "POST", body: "{}" });
    await ensureOk(response, "Firestore transaction start");
    const payload: unknown = await response.json();
    if (!isRecord(payload) || typeof payload.transaction !== "string") throw new Error("Firestore did not return a transaction ID");
    return payload.transaction;
  }

  async rollback(transaction: string): Promise<void> {
    const response = await this.request(`${this.root}/documents:rollback`, { method: "POST", body: JSON.stringify({ transaction }) });
    await ensureOk(response, "Firestore transaction rollback");
  }

  async batchGet(names: string[], transaction: string): Promise<Map<string, FirestoreSnapshot>> {
    const response = await this.request(`${this.root}/documents:batchGet`, {
      method: "POST",
      body: JSON.stringify({ documents: names, transaction }),
    });
    await ensureOk(response, "Firestore transactional read");
    const payload: unknown = await response.json();
    if (!Array.isArray(payload)) throw new Error("Unexpected Firestore batch response");
    const result = new Map<string, FirestoreSnapshot>();
    for (const entry of payload) {
      if (!isRecord(entry)) continue;
      if (isRecord(entry.found) && typeof entry.found.name === "string") result.set(entry.found.name, snapshot(entry.found, entry.found.name));
      if (typeof entry.missing === "string") result.set(entry.missing, { exists: false, name: entry.missing, data: {} });
    }
    for (const name of names) if (!result.has(name)) result.set(name, { exists: false, name, data: {} });
    return result;
  }

  async query(collectionId: string, where?: Record<string, unknown>, orderBy?: Record<string, unknown>[], limit = 1000): Promise<FirestoreSnapshot[]> {
    const structuredQuery: Record<string, unknown> = {
      from: [{ collectionId }],
      limit,
      ...(where ? { where } : {}),
      ...(orderBy ? { orderBy } : {}),
    };
    const response = await this.request(`${this.root}/documents:runQuery`, {
      method: "POST",
      body: JSON.stringify({ structuredQuery }),
    });
    await ensureOk(response, "Firestore query");
    const payload: unknown = await response.json();
    if (!Array.isArray(payload)) throw new Error("Unexpected Firestore query response");
    return payload.flatMap((entry): FirestoreSnapshot[] => {
      if (!isRecord(entry) || !isRecord(entry.document) || typeof entry.document.name !== "string") return [];
      return [snapshot(entry.document, entry.document.name)];
    });
  }

  write(name: string, data: Record<string, unknown>, options?: { exists?: boolean; updateTime?: string; mask?: string[] }): FirestoreWrite {
    const currentDocument = options?.updateTime ? { updateTime: options.updateTime } : options?.exists !== undefined ? { exists: options.exists } : undefined;
    return {
      update: document(name, data),
      ...(options?.mask ? { updateMask: { fieldPaths: options.mask } } : {}),
      ...(currentDocument ? { currentDocument } : {}),
    };
  }

  private async request(url: string, init: RequestInit = {}): Promise<Response> {
    const token = await googleAccessToken(this.env);
    return fetch(url, {
      ...init,
      headers: {
        authorization: `Bearer ${token}`,
        "content-type": "application/json",
        ...init.headers,
      },
    });
  }
}

function document(name: string, data: Record<string, unknown>): FirestoreDocument {
  return { name, fields: encodeFields(data) };
}

function encodeFields(data: Record<string, unknown>): Record<string, FirestoreValue> {
  return Object.fromEntries(Object.entries(data).filter(([, value]) => value !== undefined).map(([key, value]) => [key, encodeValue(value)]));
}

function encodeValue(value: unknown): FirestoreValue {
  if (value === null) return { nullValue: null };
  if (typeof value === "boolean") return { booleanValue: value };
  if (typeof value === "number") return Number.isSafeInteger(value) ? { integerValue: String(value) } : { doubleValue: value };
  if (typeof value === "string") return { stringValue: value };
  if (Array.isArray(value)) return { arrayValue: { values: value.map(encodeValue) } };
  if (isRecord(value)) return { mapValue: { fields: encodeFields(value) } };
  throw new Error(`Unsupported Firestore value: ${typeof value}`);
}

function snapshot(value: unknown, fallbackName: string): FirestoreSnapshot {
  if (!isRecord(value)) throw new Error("Invalid Firestore document");
  const fields = isRecord(value.fields) ? value.fields as Record<string, FirestoreValue> : {};
  const updateTime = typeof value.updateTime === "string" ? value.updateTime : undefined;
  return {
    exists: true,
    name: typeof value.name === "string" ? value.name : fallbackName,
    data: decodeFields(fields),
    ...(updateTime ? { updateTime } : {}),
  };
}

function decodeFields(fields: Record<string, FirestoreValue>): Record<string, unknown> {
  return Object.fromEntries(Object.entries(fields).map(([key, value]) => [key, decodeValue(value)]));
}

function decodeValue(value: FirestoreValue): unknown {
  if ("nullValue" in value) return null;
  if ("booleanValue" in value) return value.booleanValue;
  if ("integerValue" in value) return Number(value.integerValue);
  if ("doubleValue" in value) return value.doubleValue;
  if ("stringValue" in value) return value.stringValue;
  if ("arrayValue" in value) return (value.arrayValue.values ?? []).map(decodeValue);
  return decodeFields(value.mapValue.fields ?? {});
}

async function ensureOk(response: Response, operation: string): Promise<void> {
  if (response.ok) return;
  const detail = (await response.text()).slice(0, 500);
  throw new FirestoreError(response.status, `${operation} failed (${response.status})${detail ? `: ${detail}` : ""}`);
}
