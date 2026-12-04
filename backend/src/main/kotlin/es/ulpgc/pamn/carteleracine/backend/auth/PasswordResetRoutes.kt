package es.ulpgc.pamn.carteleracine.backend.auth

import es.ulpgc.pamn.carteleracine.backend.email.EmailQueue
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route

/** Rutas de la recuperación de contraseña (HU-12). Sin sesión: las usa quien no puede entrar. */
fun Route.passwordResetRoutes(resetRequests: EmailQueue<String>, passwordResets: PasswordResetService) {
    route("/auth") {
        post("/password-reset-requests") {
            val request = call.receive<PasswordResetRequest>()   // aquí actúa validate(): 400 si el correo no vale
            resetRequests.offer(request.normalizedEmail)          // la respuesta no espera al trabajo de fondo
            call.respond(HttpStatusCode.Accepted)                 // 202 sin cuerpo, exista o no la cuenta (RF-15)
        }
        post("/password-resets") {
            passwordResets.resetPassword(call.receive<PasswordReset>())   // 400 antes de tocar el código
            call.respond(HttpStatusCode.NoContent)                         // la app pide después iniciar sesión
        }
    }
}
