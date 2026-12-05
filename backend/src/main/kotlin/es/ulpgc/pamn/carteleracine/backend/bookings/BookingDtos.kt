package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.Validatable
import es.ulpgc.pamn.carteleracine.backend.errors.fieldRules
import kotlinx.serialization.Serializable
import java.time.Duration

const val MAX_SEATS_PER_BOOKING = 8

/** Tiempo que una reserva sin pagar bloquea sus asientos (RF-07). */
val BOOKING_HOLD: Duration = Duration.ofMinutes(8)

/** Los id llegan como texto y se validan aquí: un id mal escrito da 400 en su campo (plan, validación). */
@Serializable
data class CreateBookingRequest(val showtimeId: String, val seatIds: List<String>) : Validatable {
    override fun validate() = fieldRules {
        uuid("showtimeId", showtimeId)
        itemCount("seatIds", seatIds, 1, MAX_SEATS_PER_BOOKING)
        noDuplicates("seatIds", seatIds.map { it.lowercase() })   // un UUID en mayúsculas es el mismo asiento
        seatIds.forEachIndexed { index, seatId -> uuid("seatIds[$index]", seatId) }
    }
}

@Serializable
enum class SeatStatus { AVAILABLE, HELD, SOLD }

@Serializable
data class SeatLabel(val id: String, val row: String, val number: Int)

@Serializable
data class SeatResponse(
    val id: String, val row: String, val number: Int,
    val gridRow: Int, val gridColumn: Int, val status: SeatStatus,
)

/** startsAt en ISO-8601 UTC, como pide el contrato. */
@Serializable
data class SeatMapResponse(
    val showtimeId: String, val startsAt: String, val hallName: String, val priceCents: Int,
    val gridRows: Int, val gridColumns: Int, val seats: List<SeatResponse>,
)

@Serializable
data class BookingResponse(
    val id: String, val showtimeId: String, val seats: List<SeatLabel>,
    val totalCents: Int, val expiresAt: String,
)
