package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import es.ulpgc.pamn.carteleracine.backend.errors.FieldError
import es.ulpgc.pamn.carteleracine.backend.errors.Validatable
import es.ulpgc.pamn.carteleracine.backend.errors.fieldRules
import kotlinx.serialization.Serializable

const val QR_MAX_LENGTH = 500

@Serializable
data class TicketValidationRequest(val qrCode: String) : Validatable {
    override fun validate(): List<FieldError> = fieldRules {
        notBlank("qrCode", qrCode)
        maxLength("qrCode", qrCode, QR_MAX_LENGTH)
    }
}

@Serializable
data class TicketValidationResponse(
    val ticketId: String,
    val showtimeId: String,
    val movieTitle: String,
    val cinemaName: String,
    val hallName: String,
    val startsAt: String,
    val seat: SeatLabel,
    val validatedAt: String,
)
