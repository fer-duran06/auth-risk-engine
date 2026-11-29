package com.authrisk.infrastructure.push

import com.authrisk.domain.port.PushNotifier
import com.authrisk.domain.port.PushSubscriptionRepository
import com.authrisk.domain.push.PushSubscription
import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.ECDSASigner
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.math.BigInteger
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPrivateKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.Date
import java.util.UUID

/**
 * Envía avisos Web Push reales al navegador (RFC 8030 + VAPID/RFC 8292), sin proveedor de pago:
 * el "servidor push" es el del propio navegador (FCM para Chrome/Edge, Mozilla para Firefox), al
 * que cualquier aplicación puede enviarle si firma la solicitud con sus propias claves VAPID.
 *
 * Se envía sin payload cifrado (el Push API lo permite: el evento `push` llega sin `event.data`).
 * Esto evita implementar a mano el cifrado aes128gcm del contenido (RFC 8291), bastante más
 * delicado de acertar sin un compilador a mano; el texto del aviso queda fijo en el service worker
 * del frontend. Trade-off consciente: no se puede variar el mensaje por push, pero el único caso de
 * uso hoy (aviso de actividad sospechosa) no lo necesita.
 *
 * Best-effort por diseño: ningún fallo de red o de un service worker individual debe tumbar el
 * login. Si [VapidProperties] no tiene claves configuradas, no hace nada (deja solo el aviso in-app).
 */
@Component
class WebPushNotifier(
    private val subscriptions: PushSubscriptionRepository,
    private val vapid: VapidProperties,
) : PushNotifier {
    private val log = LoggerFactory.getLogger(javaClass)
    private val httpClient: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build()

    private val jwsSigner: ECDSASigner? by lazy {
        if (!vapid.enabled) {
            null
        } else {
            try {
                ECDSASigner(decodePrivateKey(vapid.privateKey))
            } catch (e: Exception) {
                log.error("VAPID_PRIVATE_KEY inválida: no se podrán enviar avisos push reales", e)
                null
            }
        }
    }

    override fun notifySuspiciousLogin(userId: UUID) {
        val signer = jwsSigner ?: return
        val subs = try {
            subscriptions.findByUserId(userId)
        } catch (e: Exception) {
            log.warn("No se pudieron leer las suscripciones push del usuario", e)
            return
        }
        for (sub in subs) {
            try {
                send(sub, signer)
            } catch (e: ExpiredPushSubscriptionException) {
                runCatching { subscriptions.deleteByEndpoint(sub.endpoint) }
            } catch (e: Exception) {
                log.warn("No se pudo enviar el push a {}: {}", redactedHost(sub.endpoint), e.message)
            }
        }
    }

    private fun send(sub: PushSubscription, signer: ECDSASigner) {
        val audience = originOf(sub.endpoint)
        val jwt = vapidJwt(audience, signer)
        val request = HttpRequest.newBuilder(URI.create(sub.endpoint))
            .timeout(Duration.ofSeconds(5))
            .header("TTL", "3600")
            .header("Authorization", "vapid t=$jwt, k=${vapid.publicKey}")
            .POST(HttpRequest.BodyPublishers.noBody())
            .build()
        val response = httpClient.send(request, HttpResponse.BodyHandlers.discarding())
        when (response.statusCode()) {
            404, 410 -> throw ExpiredPushSubscriptionException()
            in 200..299 -> Unit
            else -> log.warn("El servicio de push respondió {} para un envío", response.statusCode())
        }
    }

    private fun vapidJwt(audience: String, signer: ECDSASigner): String {
        val now = Instant.now()
        val claims = JWTClaimsSet.Builder()
            .audience(audience)
            .subject(vapid.subject)
            .issueTime(Date.from(now))
            .expirationTime(Date.from(now.plus(Duration.ofHours(1))))
            .build()
        val signedJwt = SignedJWT(JWSHeader.Builder(JWSAlgorithm.ES256).build(), claims)
        signedJwt.sign(signer)
        return signedJwt.serialize()
    }

    private fun originOf(endpoint: String): String {
        val uri = URI.create(endpoint)
        return if (uri.port == -1) "${uri.scheme}://${uri.host}" else "${uri.scheme}://${uri.host}:${uri.port}"
    }

    /** Nunca se registra el endpoint completo (identifica al dispositivo): solo el host del servicio de push. */
    private fun redactedHost(endpoint: String): String = runCatching { URI.create(endpoint).host }.getOrNull() ?: "?"

    private fun decodePrivateKey(base64Url: String): ECPrivateKey {
        val d = BigInteger(1, decodeBase64Url(base64Url))
        val params = AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }
        val curve = params.getParameterSpec(ECParameterSpec::class.java)
        return KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(d, curve)) as ECPrivateKey
    }

    private fun decodeBase64Url(value: String): ByteArray {
        val padded = when (value.length % 4) {
            2 -> "$value=="
            3 -> "$value="
            else -> value
        }
        return Base64.getUrlDecoder().decode(padded)
    }

    private class ExpiredPushSubscriptionException : RuntimeException()
}
