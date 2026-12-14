package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de aforo de `docs/spec/openapi.yaml`.
// Las fechas llegan como texto ISO-8601 en UTC.

@Serializable
data class CinemaShowtime(
    val id: String,
    val movieTitle: String,
    val hallName: String,
    val startsAt: String,
)

@Serializable
data class Occupancy(
    val showtimeId: String,
    val capacity: Int,
    val soldCount: Int,
    val validatedCount: Int,
)
