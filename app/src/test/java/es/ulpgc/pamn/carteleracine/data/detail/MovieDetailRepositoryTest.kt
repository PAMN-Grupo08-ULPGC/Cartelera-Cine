package es.ulpgc.pamn.carteleracine.data.detail

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCartelera
import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class MovieDetailRepositoryTest {
    private val cinema = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val summary = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "https://example.com/dune.jpg",
    )
    private val detail = MovieDetail(
        summary.id, summary.title, summary.genre, summary.durationMinutes,
        summary.ageRating, summary.posterUrl, "Paul Atreides...",
        listOf(ShowtimeSummary("s1", "2026-12-05T19:30:00Z", "Sala 3", 750, false)),
    )

    private val api = FakeApiService()
    private val cache = InMemoryCatalogCache()
    private val repository = MovieDetailRepository(
        api,
        CatalogRepository(api, cache, FakeLocationProvider()),
    )

    private fun cachedCatalog(withMovie: Boolean = true) {
        cache.saved = CachedCatalog(
            cinemas = listOf(cinema),
            selectedCinemaId = cinema.id,
            cartelera = if (withMovie) CachedCartelera(cinema.id, listOf(summary)) else null,
        )
    }

    @Test fun `carga el detalle del cine activo`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail }
        assertEquals(MovieDetailResult.Loaded(detail, cinema), repository.load("m1"))
        assertEquals(listOf("c1" to "m1"), api.requestedMovieDetailIds)
    }

    @Test fun `sin conexion reutiliza la pelicula guardada`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw IOException("sin red") }
        assertEquals(MovieDetailResult.Offline(summary, cinema), repository.load("m1"))
    }

    @Test fun `sin conexion ni pelicula guardada falla`() = runBlocking {
        cachedCatalog(withMovie = false)
        api.onMovieDetail = { _, _ -> throw IOException("sin red") }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.NETWORK), repository.load("m1"))
    }

    @Test fun `sin cine activo falla`() = runBlocking {
        api.onMovieDetail = { _, _ -> detail }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.UNEXPECTED), repository.load("m1"))
    }

    @Test fun `un 401 no cae a la cache`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(401, "/problems/unauthenticated") }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.UNAUTHORIZED), repository.load("m1"))
    }

    @Test fun `un 403 no cae a la cache`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(403, "/problems/forbidden") }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.FORBIDDEN), repository.load("m1"))
    }

    @Test fun `un 404 no cae a la cache`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(404, "/problems/not-found") }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.NOT_FOUND), repository.load("m1"))
    }

    @Test fun `un error inesperado se informa`() = runBlocking {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw IllegalStateException("boom") }
        assertEquals(MovieDetailResult.Failed(MovieDetailError.UNEXPECTED), repository.load("m1"))
    }
}
