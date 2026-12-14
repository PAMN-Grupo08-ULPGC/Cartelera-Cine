package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import kotlinx.serialization.Serializable

/**
 * Datos guardados en el dispositivo para abrir la app sin conexión (RF-04) y
 * recordar el cine elegido (RF-13). Es la última foto, no un histórico.
 */
@Serializable
data class CachedCatalog(
    val cinemas: List<Cinema> = emptyList(),
    val selectedCinemaId: String? = null,
    val cartelera: CachedCartelera? = null,
)

/** Última cartelera mostrada y el cine al que pertenece. */
@Serializable
data class CachedCartelera(
    val cinemaId: String,
    val movies: List<MovieSummary>,
)

/**
 * Guarda y recupera [CachedCatalog]. Las implementaciones no deben bloquear el
 * hilo principal y devuelven `null` si no hay datos legibles.
 */
interface CatalogCache {
    suspend fun load(): CachedCatalog?
    suspend fun save(catalog: CachedCatalog)
}
