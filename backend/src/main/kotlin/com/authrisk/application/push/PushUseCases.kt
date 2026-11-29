package com.authrisk.application.push

import com.authrisk.domain.port.PushSubscriptionRepository
import com.authrisk.domain.push.PushSubscription
import java.time.Clock
import java.util.UUID

/** Registra (o renueva) la suscripción push del navegador del usuario autenticado. */
class RegisterPushSubscriptionUseCase(private val subscriptions: PushSubscriptionRepository, private val clock: Clock) {
    fun execute(userId: UUID, endpoint: String, p256dh: String, auth: String) {
        subscriptions.save(PushSubscription(UUID.randomUUID(), userId, endpoint, p256dh, auth, clock.instant()))
    }
}

/** Da de baja un endpoint (el usuario desactivó las notificaciones o el navegador lo invalidó). */
class UnregisterPushSubscriptionUseCase(private val subscriptions: PushSubscriptionRepository) {
    fun execute(endpoint: String) {
        subscriptions.deleteByEndpoint(endpoint)
    }
}
