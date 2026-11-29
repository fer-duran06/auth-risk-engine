package com.authrisk.infrastructure.push

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Claves VAPID (prefijo `app.push`) para firmar los avisos Web Push. A diferencia de JWT_SECRET o
 * TOTP_ENCRYPTION_KEY, son opcionales: sin ellas la app arranca igual y [WebPushNotifier] simplemente
 * no envía nada (solo queda la notificación in-app). Formato: base64url sin relleno, el mismo que
 * usan los navegadores y la librería `web-push` de Node (ver docs/fase-8-hardening.md).
 */
@ConfigurationProperties(prefix = "app.push")
data class VapidProperties(
    /** 65 bytes (punto EC P-256 sin comprimir) en base64url. Se envía tal cual al navegador. */
    val publicKey: String = "",
    /** 32 bytes (escalar privado EC P-256) en base64url. Nunca se expone fuera del backend. */
    val privateKey: String = "",
    /** Claim "sub" del JWT VAPID: contacto del remitente, "mailto:..." o una URL https. */
    val subject: String = "mailto:authshield@example.com",
) {
    val enabled: Boolean get() = publicKey.isNotBlank() && privateKey.isNotBlank()

    override fun toString(): String = "VapidProperties(enabled=$enabled, subject=$subject)"
}
