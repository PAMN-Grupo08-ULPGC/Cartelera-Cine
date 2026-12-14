package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.UserPrincipal
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Solo los clientes reservan y pagan: sin token 401 y con otro rol 403 (specs 003 y 004, acceso). */
fun Route.bookingRoutes(bookings: BookingService) {
    authorizedFor(Role.CUSTOMER) {
        get("/showtimes/{showtimeId}/seats") { call.respond(bookings.seatMap(call.parameters["showtimeId"]!!)) }
        post("/bookings") {
            val request = call.receive<CreateBookingRequest>()
            call.respond(HttpStatusCode.Created, bookings.create(call.principal<UserPrincipal>()!!.userId, request))
        }
        delete("/bookings/{bookingId}") {
            bookings.cancel(call.principal<UserPrincipal>()!!.userId, call.parameters["bookingId"]!!)
            call.respond(HttpStatusCode.NoContent)
        }
        post("/bookings/{bookingId}/payment") {
            val result = bookings.pay(call.principal<UserPrincipal>()!!.userId, call.parameters["bookingId"]!!)
            call.respond(if (result.isNew) HttpStatusCode.Created else HttpStatusCode.OK, result.purchase)
        }
    }
}
