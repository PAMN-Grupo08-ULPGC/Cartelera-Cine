package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import io.ktor.http.HttpStatusCode
import java.time.Instant

/** QR falso, alterado o de una entrada que no existe: 422 (se responde igual en los tres casos). */
class TicketInvalidException : ApiException(
    HttpStatusCode.UnprocessableEntity, "/problems/ticket-invalid", "Ticket QR is not valid",
)

/** Entrada ya validada: 409 con la hora del primer uso. */
class TicketAlreadyUsedException(private val firstUsedAt: Instant) : ApiException(
    HttpStatusCode.Conflict, "/problems/ticket-already-used", "Ticket already used",
) {
    override fun toProblemDetail(instance: String) =
        super.toProblemDetail(instance).copy(firstUsedAt = firstUsedAt.toString())
}

/** Fuera de la ventana de validación: 409 con el inicio de la sesión. */
class TicketOutsideTimeWindowException(private val showtimeStartsAt: Instant) : ApiException(
    HttpStatusCode.Conflict, "/problems/ticket-outside-time-window", "Ticket outside its time window",
) {
    override fun toProblemDetail(instance: String) =
        super.toProblemDetail(instance).copy(showtimeStartsAt = showtimeStartsAt.toString())
}
