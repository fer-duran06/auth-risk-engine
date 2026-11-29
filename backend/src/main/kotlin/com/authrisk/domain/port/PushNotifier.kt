package com.authrisk.domain.port

import java.util.UUID

/**
 * Avisos push reales (Web Push) al navegador del usuario, independientes de la notificación
 * in-app ya existente. Implementación best-effort: nunca debe lanzar (un push fallido o un
 * usuario sin dispositivos suscritos no debe interrumpir el login).
 */
interface PushNotifier {
    fun notifySuspiciousLogin(userId: UUID)
}
