import type { HttpRequest } from "./http";

/** GET /api/push/public-key. */
export interface PushPublicKey {
  publicKey: string;
  /** false si el backend no tiene VAPID_PUBLIC_KEY/VAPID_PRIVATE_KEY configuradas. */
  enabled: boolean;
}

export type PushPublicKeyResult = { kind: "ok"; key: PushPublicKey } | { kind: "unauthorized" } | { kind: "error" };

/** Misma forma {kind} en los tres: así `session.withAuth` puede reintentar tras refrescar el token. */
export type PushActionResult = { kind: "ok" } | { kind: "unauthorized" } | { kind: "error" };

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === "object" && value !== null;
}

function parsePublicKey(body: unknown): PushPublicKey | null {
  if (!isRecord(body)) return null;
  const { publicKey, enabled } = body;
  if (typeof publicKey !== "string" || typeof enabled !== "boolean") return null;
  return { publicKey, enabled };
}

/** Endpoints de /api/push sobre la función HTTP base (suscripción a Web Push). */
export function createPushApi(http: HttpRequest) {
  return {
    async publicKey(token: string): Promise<PushPublicKeyResult> {
      try {
        const res = await http("/api/push/public-key", { token });
        if (res.status === 401) return { kind: "unauthorized" };
        if (!res.ok) return { kind: "error" };
        const body = await res.json().catch(() => null);
        const key = parsePublicKey(body);
        if (!key) return { kind: "error" };
        return { kind: "ok", key };
      } catch {
        return { kind: "error" };
      }
    },

    /** Idempotente: registrar dos veces el mismo endpoint solo renueva sus claves. */
    async subscribe(token: string, endpoint: string, p256dh: string, auth: string): Promise<PushActionResult> {
      try {
        const res = await http("/api/push/subscribe", { method: "POST", token, json: { endpoint, p256dh, auth } });
        if (res.status === 401) return { kind: "unauthorized" };
        if (res.ok || res.status === 204) return { kind: "ok" };
        return { kind: "error" };
      } catch {
        return { kind: "error" };
      }
    },

    async unsubscribe(token: string, endpoint: string): Promise<PushActionResult> {
      try {
        const res = await http("/api/push/unsubscribe", { method: "POST", token, json: { endpoint } });
        if (res.status === 401) return { kind: "unauthorized" };
        if (res.ok || res.status === 204) return { kind: "ok" };
        return { kind: "error" };
      } catch {
        return { kind: "error" };
      }
    },
  };
}

export type PushApi = ReturnType<typeof createPushApi>;
