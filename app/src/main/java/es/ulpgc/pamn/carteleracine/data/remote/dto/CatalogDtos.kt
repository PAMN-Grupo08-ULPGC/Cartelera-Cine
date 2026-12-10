package es.ulpgc.pamn.carteleracine.data.remote.dto

import kotlinx.serialization.Serializable

// Esquemas de cine y cartelera de `docs/spec/openapi.yaml`. Los nombres de los
// campos coinciden con los del JSON, así que no hace falta @SerialName.

@Serializable
data class Cinema(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

/** Película tal como aparece en la cartelera de un cine (RF-04). */
@Serializable
data class MovieSummary(
    val id: String,
    val title: String,
    val genre: String,
    val durationMinutes: Int,
    val ageRating: String,
    val posterUrl: String,
)

/** Película con sinopsis y sesiones futuras en un cine (RF-06). */
@Serializable
data class MovieDetail(
    val id: String,
    val title: String,
    val genre: String,
    val durationMinutes: Int,
    val ageRating: String,
    val posterUrl: String,
    val synopsis: String,
    val showtimes: List<ShowtimeSummary>,
)

/** Sesión futura de una película; [startsAt] es ISO-8601 del contrato. */
@Serializable
data class ShowtimeSummary(
    val id: String,
    val startsAt: String,
    val hallName: String,
    val priceCents: Int,
    val isSoldOut: Boolean,
)
