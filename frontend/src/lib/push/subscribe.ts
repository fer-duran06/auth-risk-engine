/**
 * Suscripción del navegador a Web Push (lado cliente). El backend expone la clave pública VAPID
 * en GET /api/push/public-key; aquí solo se habla con las APIs del navegador (Notification,
 * ServiceWorker, PushManager) y se devuelven los tres valores que el backend necesita guardar.
 */

const SERVICE_WORKER_PATH = "/sw.js";

export type PushSupport = "unsupported" | "denied" | "available";

/** Soporte del navegador: service worker + Push API, y que el usuario no haya bloqueado ya el permiso. */
export function pushSupport(): PushSupport {
  if (typeof window === "undefined" || typeof navigator === "undefined") return "unsupported";
  if (!("serviceWorker" in navigator) || !("PushManager" in window) || !("Notification" in window)) return "unsupported";
  if (Notification.permission === "denied") return "denied";
  return "available";
}

export interface PushSubscriptionKeys {
  endpoint: string;
  p256dh: string;
  auth: string;
}

/** Convierte la clave pública VAPID (base64url, sin relleno) al formato que pide pushManager.subscribe. */
function urlBase64ToUint8Array(base64Url: string): Uint8Array<ArrayBuffer> {
  const padding = "=".repeat((4 - (base64Url.length % 4)) % 4);
  const base64 = (base64Url + padding).replace(/-/g, "+").replace(/_/g, "/");
  const raw = atob(base64);
  const bytes = new Uint8Array(new ArrayBuffer(raw.length));
  for (let i = 0; i < raw.length; i += 1) bytes[i] = raw.charCodeAt(i);
  return bytes;
}

function toKeys(subscription: PushSubscription): PushSubscriptionKeys | null {
  const json = subscription.toJSON();
  const endpoint = json.endpoint;
  const p256dh = json.keys?.p256dh;
  const auth = json.keys?.auth;
  if (!endpoint || !p256dh || !auth) return null;
  return { endpoint, p256dh, auth };
}

/** Lee la suscripción ya existente del navegador, si existe, sin pedir permiso ni crear una nueva. */
export async function currentPushSubscription(): Promise<PushSubscriptionKeys | null> {
  if (pushSupport() !== "available") return null;
  const registration = await navigator.serviceWorker.getRegistration(SERVICE_WORKER_PATH);
  const subscription = await registration?.pushManager.getSubscription();
  return subscription ? toKeys(subscription) : null;
}

/** Pide permiso, registra el service worker y suscribe este navegador con la VAPID key del backend. */
export async function subscribeToPush(vapidPublicKey: string): Promise<PushSubscriptionKeys | null> {
  const permission = await Notification.requestPermission();
  if (permission !== "granted") return null;

  const registration = await navigator.serviceWorker.register(SERVICE_WORKER_PATH);
  await navigator.serviceWorker.ready;
  const existing = await registration.pushManager.getSubscription();
  const subscription =
    existing ??
    (await registration.pushManager.subscribe({
      userVisibleOnly: true,
      applicationServerKey: urlBase64ToUint8Array(vapidPublicKey),
    }));
  return toKeys(subscription);
}

/** Cancela la suscripción en el navegador. Devuelve el endpoint cancelado para darlo de baja en el backend. */
export async function unsubscribeFromPush(): Promise<string | null> {
  const registration = await navigator.serviceWorker.getRegistration(SERVICE_WORKER_PATH);
  const subscription = await registration?.pushManager.getSubscription();
  if (!subscription) return null;
  const endpoint = subscription.endpoint;
  await subscription.unsubscribe();
  return endpoint;
}
