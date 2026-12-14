package es.ulpgc.pamn.carteleracine.backend.occupancy

import kotlinx.serialization.Serializable

// Esquemas de aforo de `docs/spec/openapi.yaml`.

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
