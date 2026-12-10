package es.ulpgc.pamn.carteleracine.ui.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import java.text.Normalizer

/** Minúsculas y sin tildes ni diacríticos para comparar títulos (RF-05). */
fun normalizeSearchText(text: String): String =
    Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")

/** Películas que cumplen el texto y el género; las dos condiciones a la vez. */
fun filterMovies(
    movies: List<MovieSummary>,
    query: String,
    genre: String?,
): List<MovieSummary> {
    val needle = normalizeSearchText(query)
    return movies.filter { movie ->
        (genre == null || movie.genre == genre) &&
            (needle.isEmpty() || normalizeSearchText(movie.title).contains(needle))
    }
}

/** Géneros presentes en la cartelera cargada, ordenados y sin repetir. */
fun genresOf(movies: List<MovieSummary>): List<String> =
    movies.map { it.genre }.filter { it.isNotBlank() }.distinct().sorted()
