// Service worker para notificaciones push reales (Web Push + VAPID).
//
// No depende de event.data: el backend envía el push sin payload cifrado a propósito (ver
// WebPushNotifier en el backend) para no tener que implementar a mano el cifrado aes128gcm del
// contenido. El único aviso que existe hoy (actividad sospechosa) usa siempre este mismo texto.

const NOTIFICATION_TITLE = "Actividad sospechosa en tu cuenta";
const NOTIFICATION_OPTIONS = {
  body: "Detectamos un inicio de sesión con actividad inusual. Revisa la seguridad de tu cuenta.",
  icon: "/favicon.ico",
  badge: "/favicon.ico",
  tag: "suspicious-login",
  renotify: true,
};

self.addEventListener("push", (event) => {
  event.waitUntil(self.registration.showNotification(NOTIFICATION_TITLE, NOTIFICATION_OPTIONS));
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((windowClients) => {
      for (const client of windowClients) {
        if ("focus" in client) return client.focus();
      }
      if (self.clients.openWindow) return self.clients.openWindow("/account/security");
      return undefined;
    }),
  );
});
