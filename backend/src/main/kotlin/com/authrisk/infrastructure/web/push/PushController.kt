package com.authrisk.infrastructure.web.push

import com.authrisk.application.push.RegisterPushSubscriptionUseCase
import com.authrisk.application.push.UnregisterPushSubscriptionUseCase
import com.authrisk.infrastructure.push.VapidProperties
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

data class PushPublicKeyResponse(val publicKey: String, val enabled: Boolean)

data class PushSubscribeRequest(
    @field:NotBlank val endpoint: String,
    @field:NotBlank val p256dh: String,
    @field:NotBlank val auth: String,
) {
    // El endpoint identifica al dispositivo: nunca debe aparecer en logs de acceso/errores.
    override fun toString(): String = "PushSubscribeRequest(***)"
}

data class PushUnsubscribeRequest(@field:NotBlank val endpoint: String) {
    override fun toString(): String = "PushUnsubscribeRequest(***)"
}

/** Suscripción del navegador a notificaciones push reales (Web Push + VAPID, ver WebPushNotifier). */
@Tag(name = "Notificaciones push")
@RestController
@RequestMapping("/api/push")
class PushController(
    private val vapid: VapidProperties,
    private val register: RegisterPushSubscriptionUseCase,
    private val unregister: UnregisterPushSubscriptionUseCase,
) {
    @Operation(
        summary = "Clave pública VAPID y si el push está habilitado en este backend.",
        security = [SecurityRequirement(name = "bearerAuth")],
    )
    @GetMapping("/public-key")
    fun publicKey(): PushPublicKeyResponse = PushPublicKeyResponse(vapid.publicKey, vapid.enabled)

    @Operation(summary = "Registra (o renueva) la suscripción push del navegador.", security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/subscribe")
    fun subscribe(@Valid @RequestBody body: PushSubscribeRequest, @AuthenticationPrincipal jwt: Jwt): ResponseEntity<Void> {
        register.execute(UUID.fromString(jwt.subject), body.endpoint, body.p256dh, body.auth)
        return ResponseEntity.noContent().build()
    }

    @Operation(summary = "Da de baja la suscripción push del navegador.", security = [SecurityRequirement(name = "bearerAuth")])
    @PostMapping("/unsubscribe")
    fun unsubscribe(@Valid @RequestBody body: PushUnsubscribeRequest): ResponseEntity<Void> {
        unregister.execute(body.endpoint)
        return ResponseEntity.noContent().build()
    }
}
