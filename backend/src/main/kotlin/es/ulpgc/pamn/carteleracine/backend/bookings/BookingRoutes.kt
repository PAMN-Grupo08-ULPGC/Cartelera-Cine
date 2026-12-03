package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Solo los clientes reservan: sin token 401 y con otro rol 403 (spec 003, acceso). */
fun Route.bookingRoutes(bookings: BookingService) {
    authorizedFor(Role.CUSTOMER) {
        get("/showtimes/{showtimeId}/seats") { call.respond(bookings.seatMap(call.parameters["showtimeId"]!!)) }
    }
}
