package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Aforo: solo el trabajador consulta sesiones y cifras (RF-14). */
fun Route.occupancyRoutes(occupancy: OccupancyService) {
    authorizedFor(Role.WORKER) {
        get("/cinemas/{cinemaId}/showtimes") {
            call.respond(
                occupancy.showtimes(
                    call.parameters["cinemaId"]!!,
                    call.request.queryParameters["date"],
                ),
            )
        }
        get("/showtimes/{showtimeId}/occupancy") {
            call.respond(occupancy.occupancy(call.parameters["showtimeId"]!!))
        }
    }
}
