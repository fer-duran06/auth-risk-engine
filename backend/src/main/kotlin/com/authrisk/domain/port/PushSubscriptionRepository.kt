package com.authrisk.domain.port

import com.authrisk.domain.push.PushSubscription
import java.util.UUID

/** Persistencia de suscripciones push del navegador. */
interface PushSubscriptionRepository {
    /** Crea la suscripción o, si el endpoint ya existía, actualiza su dueño y sus claves. */
    fun save(subscription: PushSubscription)

    fun findByUserId(userId: UUID): List<PushSubscription>

    /** No falla si el endpoint no existía (desuscribirse dos veces es inofensivo). */
    fun deleteByEndpoint(endpoint: String)
}
