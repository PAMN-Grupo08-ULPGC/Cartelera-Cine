package es.ulpgc.pamn.carteleracine.backend.auth

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import io.ktor.server.routing.route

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
    }
}
