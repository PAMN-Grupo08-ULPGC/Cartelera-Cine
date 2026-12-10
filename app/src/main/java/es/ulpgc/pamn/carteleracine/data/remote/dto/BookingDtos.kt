package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de reserva de `docs/spec/openapi.yaml`. Las fechas llegan como texto ISO-8601 en UTC.

@Serializable
enum class SeatStatus { AVAILABLE, HELD, SOLD }

@Serializable
data class Seat(
    val id: String,
    val row: String,
    val number: Int,
    val gridRow: Int,
    val gridColumn: Int,
    val status: SeatStatus,
)

@Serializable
data class SeatMap(
    val showtimeId: String,
    val startsAt: String,
    val hallName: String,
    val priceCents: Int,
    val gridRows: Int,
    val gridColumns: Int,
    val seats: List<Seat>,
)

@Serializable
data class SeatLabel(val id: String, val row: String, val number: Int)

@Serializable
data class CreateBookingRequest(val showtimeId: String, val seatIds: List<String>)

@Serializable
data class Booking(
    val id: String,
    val showtimeId: String,
    val seats: List<SeatLabel>,
    val totalCents: Int,
    val expiresAt: String,
)
