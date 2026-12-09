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
