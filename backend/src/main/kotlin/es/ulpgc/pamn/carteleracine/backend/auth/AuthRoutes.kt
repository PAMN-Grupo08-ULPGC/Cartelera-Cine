package es.ulpgc.pamn.carteleracine.backend.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

private val ANY_ROLE = Role.entries.toTypedArray()

/** Rutas de autenticación (HU-01, HU-03). */
fun Route.authRoutes(auth: AuthService) {
    route("/auth") {
        post("/register") {
            val request = call.receive<RegisterRequest>()   // aquí actúan la deserialización estricta y validate()
            call.respond(HttpStatusCode.Created, auth.register(request))
        }
        post("/login") {
            call.respond(auth.login(call.receive<LoginRequest>()))
        }
        authorizedFor(*ANY_ROLE) {
            post("/logout") {
                auth.logout(call.principal<UserPrincipal>()!!)
                call.respond(HttpStatusCode.NoContent)
            }
        }
    }
    authorizedFor(*ANY_ROLE) {
        get("/me") { call.respond(auth.currentUser(call.principal<UserPrincipal>()!!)) }
    }
}
