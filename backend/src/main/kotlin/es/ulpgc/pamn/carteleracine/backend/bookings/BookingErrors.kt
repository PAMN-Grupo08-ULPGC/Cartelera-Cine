package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.ApiException
import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import io.ktor.http.HttpStatusCode

const val SEATS_UNAVAILABLE = "/problems/seats-unavailable"
const val SHOWTIME_CLOSED = "/problems/showtime-closed"
const val BOOKING_ALREADY_PAID = "/problems/booking-already-paid"
const val BOOKING_EXPIRED = "/problems/booking-expired"

/** Algún asiento ya está en otra reserva: la app vuelve a pedir el mapa (CU-01 4a). */
class SeatsUnavailableException :
    ApiException(HttpStatusCode.Conflict, SEATS_UNAVAILABLE, "Some seats are no longer available")

class ShowtimeClosedException :
    ApiException(HttpStatusCode.Conflict, SHOWTIME_CLOSED, "The showtime has already started")

class BookingAlreadyPaidException :
    ApiException(HttpStatusCode.Conflict, BOOKING_ALREADY_PAID, "The booking is already paid")

/** Un asiento de otra sala es un error de datos, no un asiento ocupado (spec 003, decisión 1). */
class SeatsNotInHallException : ApiException(
    HttpStatusCode.BadRequest, ProblemTypes.VALIDATION_FAILED, "Invalid request body",
    errors = listOf(FieldError("seatIds", "All seats must belong to the showtime's hall")),
)

/** Han pasado los 8 minutos o se canceló: la app vuelve al mapa de asientos (CU-01 6a). */
class BookingExpiredException :
    ApiException(HttpStatusCode.Gone, BOOKING_EXPIRED, "The booking has expired or was cancelled")
