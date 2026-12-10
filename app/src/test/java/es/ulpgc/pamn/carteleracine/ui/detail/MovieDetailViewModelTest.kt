package es.ulpgc.pamn.carteleracine.ui.detail

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCartelera
import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.detail.MovieDetailRepository
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class MovieDetailViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val cinema = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val summary = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "https://example.com/dune.jpg",
    )
    private val available = ShowtimeSummary("s1", "2026-12-10T19:30:00Z", "Sala 3", 750, false)
    private val soldOut = ShowtimeSummary("s2", "2026-12-11T18:00:00Z", "Sala 1", 800, true)

    private fun detail(showtimes: List<ShowtimeSummary> = listOf(available, soldOut)) =
        MovieDetail(
            summary.id, summary.title, summary.genre, summary.durationMinutes,
            summary.ageRating, summary.posterUrl, "Sinopsis", showtimes,
        )

    private val api = FakeApiService()
    private val cache = InMemoryCatalogCache()
    private val clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC)

    private fun viewModel() = MovieDetailViewModel(
        "m1",
        MovieDetailRepository(api, CatalogRepository(api, cache, FakeLocationProvider())),
        clock,
    )

    private fun cachedCatalog(withMovie: Boolean = true) {
        cache.saved = CachedCatalog(
            cinemas = listOf(cinema),
            selectedCinemaId = cinema.id,
            cartelera = if (withMovie) CachedCartelera(cinema.id, listOf(summary)) else null,
        )
    }

    @Test fun `carga el detalle y agrupa los dias`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail() }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(MovieDetailStatus.CONTENT, state.status)
        assertEquals(
            listOf(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 11)),
            state.days.map { it.date },
        )
        assertEquals(LocalDate.of(2026, 12, 10), state.selectedDay?.date)
        assertEquals(cinema, state.cinema)
    }

    @Test fun `pelicula sin sesiones queda vacia`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail(emptyList()) }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailStatus.EMPTY, viewModel.uiState.value.status)
    }

    @Test fun `sin conexion con cache avisa`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(MovieDetailStatus.OFFLINE, state.status)
        assertEquals(summary, state.fallback)
    }

    @Test fun `sin conexion ni cache muestra error`() = runTest {
        cachedCatalog(withMovie = false)
        api.onMovieDetail = { _, _ -> throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailStatus.ERROR, viewModel.uiState.value.status)
        assertEquals(MovieDetailUiError.NETWORK, viewModel.uiState.value.error)
    }

    @Test fun `un 404 informa de que no esta disponible`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(404, "/problems/not-found") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailUiError.NOT_FOUND, viewModel.uiState.value.error)
    }

    @Test fun `un 401 navega al inicio de sesion`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(401, "/problems/unauthenticated") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailNavigation.Login, viewModel.uiState.value.navigation)
    }

    @Test fun `un 403 navega al inicio del rol`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> throw problem(403, "/problems/forbidden") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailNavigation.RoleHome, viewModel.uiState.value.navigation)
    }

    @Test fun `cambiar de dia actualiza la seleccion`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail() }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onDaySelected(LocalDate.of(2026, 12, 11))
        assertEquals(LocalDate.of(2026, 12, 11), viewModel.uiState.value.selectedDay?.date)
    }

    @Test fun `una sesion agotada no navega`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail() }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onDaySelected(LocalDate.of(2026, 12, 11))
        viewModel.onShowtimeSelected("s2")
        assertNull(viewModel.uiState.value.navigation)
    }

    @Test fun `una sesion disponible navega y se consume`() = runTest {
        cachedCatalog()
        api.onMovieDetail = { _, _ -> detail() }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onShowtimeSelected("s1")
        assertEquals(MovieDetailNavigation.SeatMap("s1"), viewModel.uiState.value.navigation)
        viewModel.consumeNavigation()
        assertNull(viewModel.uiState.value.navigation)
    }

    @Test fun `reintentar tras un error carga el detalle`() = runTest {
        cachedCatalog(withMovie = false)
        api.onMovieDetail = { _, _ -> throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(MovieDetailStatus.ERROR, viewModel.uiState.value.status)
        api.onMovieDetail = { _, _ -> detail() }
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(MovieDetailStatus.CONTENT, viewModel.uiState.value.status)
    }
}
