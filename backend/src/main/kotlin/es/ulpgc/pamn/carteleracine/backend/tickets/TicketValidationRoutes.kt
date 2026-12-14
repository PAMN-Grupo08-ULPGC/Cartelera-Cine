package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.UserPrincipal
import es.ulpgc.pamn.carteleracine.backend.auth.authorizedFor
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.principal
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.post

/** Solo el trabajador valida entradas (RF-10). */
fun Route.ticketValidationRoutes(validation: TicketValidationService) {
    authorizedFor(Role.WORKER) {
        post("/ticket-validations") {
            val request = call.receive<TicketValidationRequest>()
            val workerId = call.principal<UserPrincipal>()!!.userId
            call.respond(HttpStatusCode.Created, validation.validate(request.qrCode, workerId))
        }
    }
}
