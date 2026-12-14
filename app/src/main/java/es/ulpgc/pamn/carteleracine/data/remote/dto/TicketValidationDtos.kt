package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de validación de entradas de `docs/spec/openapi.yaml`.
// Las fechas llegan como texto ISO-8601 en UTC.

@Serializable
data class TicketValidationRequest(val qrCode: String)

@Serializable
data class TicketValidation(
    val ticketId: String,
    val showtimeId: String,
    val movieTitle: String,
    val cinemaName: String,
    val hallName: String,
    val startsAt: String,
    val seat: SeatLabel,
    val validatedAt: String,
)
