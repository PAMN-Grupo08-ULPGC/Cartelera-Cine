package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.ApiService
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.toApiError
import kotlin.coroutines.cancellation.CancellationException

class CatalogRepository(
    private val api: ApiService,
    private val cache: CatalogCache,
    private val location: LocationProvider,
) {
    /** Abre la cartelera: cine guardado, más cercano o el primero, y sus películas. */
    suspend fun load(): CatalogResult {
        val cached = cache.load()
        return try {
            val cinemas = api.getCinemas()
            if (cinemas.isEmpty()) return CatalogResult.Failed(ApiError.Unexpected)
            loadMovies(cinemas, resolveCinema(cinemas, cached?.selectedCinemaId), cached)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            fromCache(cached, error.toApiError())
        }
    }

    /** Cambio manual de cine: prevalece y se guarda (RF-13). */
    suspend fun selectCinema(cinemaId: String): CatalogResult {
        val cached = cache.load()
        val cinemas = try {
            api.getCinemas()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            cached?.cinemas ?: return CatalogResult.Failed(error.toApiError())
        }
        val selected = cinemas.firstOrNull { it.id == cinemaId }
            ?: return CatalogResult.Failed(ApiError.Unexpected)
        return loadMovies(cinemas, selected, cached)
    }

    /** Cine activo guardado, para pantallas que solo reciben el id de película. */
    suspend fun activeCinema(): Cinema? {
        val cached = cache.load() ?: return null
        val id = activeCinemaId(cached) ?: return null
        return cached.cinemas.first { it.id == id }
    }

    /** Película de la cartelera guardada del cine activo (sin conexión). */
    suspend fun cachedMovie(movieId: String): MovieSummary? {
        val cached = cache.load() ?: return null
        val cinemaId = activeCinemaId(cached) ?: return null
        return cached.cartelera?.takeIf { it.cinemaId == cinemaId }
            ?.movies?.firstOrNull { it.id == movieId }
    }

    private fun activeCinemaId(cached: CachedCatalog): String? =
        cached.cinemas.firstOrNull { it.id == cached.selectedCinemaId }?.id
            ?: cached.cinemas.firstOrNull()?.id

    private suspend fun resolveCinema(cinemas: List<Cinema>, savedId: String?): Cinema =
        cinemas.firstOrNull { it.id == savedId }
            ?: location.nearestCinema(cinemas)
            ?: cinemas.first()

    private suspend fun loadMovies(
        cinemas: List<Cinema>,
        selected: Cinema,
        cached: CachedCatalog?,
    ): CatalogResult {
        return try {
            val movies = api.getMoviesByCinema(selected.id)
            cache.save(CachedCatalog(cinemas, selected.id, CachedCartelera(selected.id, movies)))
            CatalogResult.Loaded(cinemas, selected, movies, isCached = false)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val saved = cached?.cartelera?.takeIf { it.cinemaId == selected.id }
            if (saved == null) {
                // La elección manual se guarda aunque no haya cartelera: el reintento
                // y la siguiente apertura siguen apuntando a este cine (decisión 2).
                cache.save(CachedCatalog(cinemas, selected.id, cached?.cartelera))
                CatalogResult.NotCached(cinemas, selected)
            } else {
                CatalogResult.Loaded(cinemas, selected, saved.movies, isCached = true)
            }
        }
    }

    private fun fromCache(cached: CachedCatalog?, error: ApiError): CatalogResult {
        if (cached == null || cached.cinemas.isEmpty()) return CatalogResult.Failed(error)
        val selected = cached.cinemas.firstOrNull { it.id == cached.selectedCinemaId }
            ?: cached.cinemas.first()
        val movies = cached.cartelera?.takeIf { it.cinemaId == selected.id }?.movies
            ?: return CatalogResult.NotCached(cached.cinemas, selected)
        return CatalogResult.Loaded(cached.cinemas, selected, movies, isCached = true)
    }
}
