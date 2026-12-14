package es.ulpgc.pamn.carteleracine.backend.catalog

import kotlinx.serialization.Serializable

// Esquemas de catálogo de `docs/spec/openapi.yaml`.

@Serializable
data class Cinema(
    val id: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
)

@Serializable
data class MovieSummary(
    val id: String,
    val title: String,
    val genre: String,
    val durationMinutes: Int,
    val ageRating: String,
    val posterUrl: String,
)

@Serializable
data class ShowtimeSummary(
    val id: String,
    val startsAt: String,
    val hallName: String,
    val priceCents: Int,
    val isSoldOut: Boolean,
)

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
