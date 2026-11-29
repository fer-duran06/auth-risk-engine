package com.authrisk.domain.push

import java.time.Instant
import java.util.UUID

/**
 * Suscripción a notificaciones push de un navegador (Push API) para un usuario.
 * [endpoint] identifica al navegador/dispositivo concreto (es único); [p256dh] y [auth] son las
 * claves públicas que el navegador entregó al suscribirse y que harían falta para cifrar el
 * contenido de un push (no se usan aquí: los avisos se envían sin payload, ver WebPushNotifier).
 */
data class PushSubscription(
    val id: UUID,
    val userId: UUID,
    val endpoint: String,
    val p256dh: String,
    val auth: String,
    val createdAt: Instant,
)
