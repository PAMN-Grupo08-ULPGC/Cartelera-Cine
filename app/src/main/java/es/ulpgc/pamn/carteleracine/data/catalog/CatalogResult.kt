package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary

/** Lo que el repositorio devuelve a la pantalla. */
sealed interface CatalogResult {
    data class Loaded(
        val cinemas: List<Cinema>,
        val selectedCinema: Cinema,
        val movies: List<MovieSummary>,
        val isCached: Boolean,
    ) : CatalogResult

    /** Sin conexión y sin cartelera guardada para el cine elegido (escenario 10). */
    data class NotCached(val cinemas: List<Cinema>, val selectedCinema: Cinema) : CatalogResult

    /** Sin conexión y sin nada guardado (escenario 11). */
    data class Failed(val error: ApiError) : CatalogResult
}
