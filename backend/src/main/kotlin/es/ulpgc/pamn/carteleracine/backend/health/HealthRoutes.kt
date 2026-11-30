package es.ulpgc.pamn.carteleracine.backend.health

import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable

private const val STATUS_UP = "UP"

@Serializable
data class HealthResponse(val status: String)

fun Route.healthRoutes() {
    get("/health") {
        call.respond(HealthResponse(status = STATUS_UP))
    }
}
