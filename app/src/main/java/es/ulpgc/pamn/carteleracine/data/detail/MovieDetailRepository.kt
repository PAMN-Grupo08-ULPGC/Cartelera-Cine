package es.ulpgc.pamn.carteleracine.data.detail

import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import retrofit2.HttpException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/** Lo que el detalle devuelve a la pantalla. */
sealed interface MovieDetailResult {
    data class Loaded(val movie: MovieDetail, val cinema: Cinema) : MovieDetailResult
    data class Offline(val movie: MovieSummary, val cinema: Cinema) : MovieDetailResult
    data class Failed(val error: MovieDetailError) : MovieDetailResult
}

enum class MovieDetailError { NETWORK, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, UNEXPECTED }

class MovieDetailRepository(
    private val api: ApiService,
    private val catalog: CatalogRepository,
) {
    suspend fun load(movieId: String): MovieDetailResult {
        val cinema = catalog.activeCinema()
            ?: return MovieDetailResult.Failed(MovieDetailError.UNEXPECTED)
        return try {
            MovieDetailResult.Loaded(api.getMovieDetail(cinema.id, movieId), cinema)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val mapped = error.toMovieDetailError()
            if (mapped != MovieDetailError.NETWORK) return MovieDetailResult.Failed(mapped)
            val saved = catalog.cachedMovie(movieId)
                ?: return MovieDetailResult.Failed(MovieDetailError.NETWORK)
            MovieDetailResult.Offline(saved, cinema)
        }
    }
}

/** `401/403/404` se distinguen para que la pantalla navegue o informe. */
private fun Throwable.toMovieDetailError(): MovieDetailError = when (this) {
    is IOException -> MovieDetailError.NETWORK
    is HttpException -> when (code()) {
        401 -> MovieDetailError.UNAUTHORIZED
        403 -> MovieDetailError.FORBIDDEN
        404 -> MovieDetailError.NOT_FOUND
        else -> MovieDetailError.UNEXPECTED
    }
    else -> MovieDetailError.UNEXPECTED
}
