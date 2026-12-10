package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de entradas y compras de `docs/spec/openapi.yaml`.
// Las fechas llegan como texto ISO-8601 en UTC.

@Serializable
enum class TicketStatus { VALID, USED }

@Serializable
data class Ticket(
    val id: String,
    val movieTitle: String,
    val posterUrl: String,
    val cinemaName: String,
    val hallName: String,
    val startsAt: String,
    val seat: SeatLabel,
    val qrCode: String,
    val status: TicketStatus,
    val usedAt: String? = null,
)

@Serializable
data class Purchase(
    val id: String,
    val purchasedAt: String,
    val movieTitle: String,
    val cinemaName: String,
    val startsAt: String,
    val totalCents: Int,
    val tickets: List<Ticket>,
)
