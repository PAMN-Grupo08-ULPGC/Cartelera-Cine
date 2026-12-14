package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.UserPrincipal
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.server.auth.principal
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** Mis entradas e historial: solo el cliente ve lo suyo (RF-09). */
fun Route.ticketRoutes(tickets: TicketService) {
    authorizedFor(Role.CUSTOMER) {
        get("/me/tickets") {
            call.respond(tickets.upcoming(call.principal<UserPrincipal>()!!.userId))
        }
        get("/me/purchases") {
            call.respond(tickets.purchases(call.principal<UserPrincipal>()!!.userId))
        }
    }
}
