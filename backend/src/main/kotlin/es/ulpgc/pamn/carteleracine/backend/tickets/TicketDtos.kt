package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import kotlinx.serialization.Serializable

@Serializable
enum class TicketStatus { VALID, USED }

/** usedAt solo en entradas USED: con explicitNulls = false, un null no aparece en el JSON. */
@Serializable
data class TicketResponse(
    val id: String, val movieTitle: String, val posterUrl: String, val cinemaName: String,
    val hallName: String, val startsAt: String, val seat: SeatLabel, val qrCode: String,
    val status: TicketStatus, val usedAt: String? = null,
)

/** Una compra es una reserva PAID (ADR-021): su id es el de la reserva. */
@Serializable
data class PurchaseResponse(
    val id: String, val purchasedAt: String, val movieTitle: String, val cinemaName: String,
    val startsAt: String, val totalCents: Int, val tickets: List<TicketResponse>,
)
