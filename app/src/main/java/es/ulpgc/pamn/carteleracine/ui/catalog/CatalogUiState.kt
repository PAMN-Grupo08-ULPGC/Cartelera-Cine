package es.ulpgc.pamn.carteleracine.ui.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary

enum class CatalogStatus { LOADING, CONTENT, NO_CACHE_FOR_CINEMA, ERROR }
enum class CatalogError { NETWORK, UNEXPECTED }

data class CatalogUiState(
    val status: CatalogStatus = CatalogStatus.LOADING,
    val cinemas: List<Cinema> = emptyList(),
    val selectedCinema: Cinema? = null,
    val movies: List<MovieSummary> = emptyList(),
    val query: String = "",
    val genre: String? = null,
    val isCached: Boolean = false,
    val error: CatalogError? = null,
) {
    val visibleMovies: List<MovieSummary> get() = filterMovies(movies, query, genre)
    val genres: List<String> get() = genresOf(movies)
    val hasNoMatches: Boolean get() = movies.isNotEmpty() && visibleMovies.isEmpty()
}
