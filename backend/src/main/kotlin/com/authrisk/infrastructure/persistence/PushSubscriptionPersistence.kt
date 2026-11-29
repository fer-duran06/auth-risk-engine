package com.authrisk.infrastructure.persistence

import com.authrisk.domain.port.PushSubscriptionRepository
import com.authrisk.domain.push.PushSubscription
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "push_subscriptions")
class PushSubscriptionJpaEntity(
    @Id
    var id: UUID,
    @Column(name = "user_id", nullable = false)
    var userId: UUID,
    @Column(nullable = false, columnDefinition = "text")
    var endpoint: String,
    @Column(nullable = false, length = 128)
    var p256dh: String,
    @Column(nullable = false, length = 64)
    var auth: String,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant,
) {
    fun toDomain() = PushSubscription(id, userId, endpoint, p256dh, auth, createdAt)

    companion object {
        fun from(s: PushSubscription) = PushSubscriptionJpaEntity(s.id, s.userId, s.endpoint, s.p256dh, s.auth, s.createdAt)
    }
}

interface PushSubscriptionJpaRepository : JpaRepository<PushSubscriptionJpaEntity, UUID> {
    fun findByEndpoint(endpoint: String): PushSubscriptionJpaEntity?

    fun findByUserId(userId: UUID): List<PushSubscriptionJpaEntity>

    fun deleteByEndpoint(endpoint: String)
}

/**
 * A diferencia de `JpaNotificationRepositoryAdapter`, usa los métodos del `JpaRepository` (no
 * `EntityManager` directo): cada llamada abre su propia transacción, así que los casos de uso no
 * necesitan `TransactionRunner` para esta persistencia.
 */
@Component
class JpaPushSubscriptionRepositoryAdapter(
    private val jpa: PushSubscriptionJpaRepository,
) : PushSubscriptionRepository {

    override fun save(subscription: PushSubscription) {
        val existing = jpa.findByEndpoint(subscription.endpoint)
        if (existing != null) {
            existing.userId = subscription.userId
            existing.p256dh = subscription.p256dh
            existing.auth = subscription.auth
            jpa.save(existing)
        } else {
            jpa.save(PushSubscriptionJpaEntity.from(subscription))
        }
    }

    override fun findByUserId(userId: UUID): List<PushSubscription> = jpa.findByUserId(userId).map { it.toDomain() }

    override fun deleteByEndpoint(endpoint: String) = jpa.deleteByEndpoint(endpoint)
}
