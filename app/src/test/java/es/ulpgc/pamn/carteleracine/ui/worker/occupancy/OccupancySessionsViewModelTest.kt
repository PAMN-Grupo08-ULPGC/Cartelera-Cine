package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class OccupancySessionsViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val c1 = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val c2 = Cinema("c2", "Cine 2", "Calle 2", 28.2, -15.5)
    private val late = CinemaShowtime("sh2", "Dune", "Sala 1", "2026-12-10T21:30:00Z")
    private val early = CinemaShowtime("sh1", "Dune", "Sala 3", "2026-12-10T18:00:00Z")
    private val clock = Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC)

    private val api = FakeApiService()
    private val cache = InMemoryCatalogCache()
    private val repository = OccupancyRepository(
        api,
        CatalogRepository(api, cache, FakeLocationProvider()),
    )

    private fun viewModel() = OccupancySessionsViewModel(repository, clock)

    @Test fun `carga el cine activo y ordena las sesiones`() = runTest {
        cache.saved = CachedCatalog(listOf(c1, c2), "c2", null)
        api.onCinemas = { listOf(c1, c2) }
        api.onCinemaShowtimes = { _, _ -> listOf(late, early) }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(OccupancySessionsStatus.CONTENT, state.status)
        assertEquals(c2, state.selectedCinema)
        assertEquals(listOf(early, late), state.sessions)
        assertEquals(LocalDate.of(2026, 12, 10), state.selectedDate)
        assertEquals(c2.id to "2026-12-10", api.requestedShowtimeQueries.single())
    }

    @Test fun `cambiar de cine mantiene el dia y no repite los cines`() = runTest {
        var cinemaCalls = 0
        cache.saved = CachedCatalog(listOf(c1, c2), "c1", null)
        api.onCinemas = { cinemaCalls++; listOf(c1, c2) }
        api.onCinemaShowtimes = { _, _ -> listOf(early) }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onCinemaSelected(c2.id)
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(c2, state.selectedCinema)
        assertEquals(LocalDate.of(2026, 12, 10), state.selectedDate)
        assertEquals(1, cinemaCalls)
        assertEquals(c2.id to "2026-12-10", api.requestedShowtimeQueries.last())
    }

    @Test fun `las flechas mueven un dia y recargan`() = runTest {        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> listOf(early) }
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onNextDay()
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 11), viewModel.uiState.value.selectedDate)
        assertEquals(c1.id to "2026-12-11", api.requestedShowtimeQueries.last())
        viewModel.onPreviousDay()
        viewModel.onPreviousDay()
        advanceUntilIdle()
        assertEquals(LocalDate.of(2026, 12, 9), viewModel.uiState.value.selectedDate)
        assertEquals(c1.id to "2026-12-09", api.requestedShowtimeQueries.last())
    }

    @Test fun `ordena por hora real aunque cambie el desfase`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        // 21:00Z escrito antes que 20:00Z si se compara el texto
        val later = CinemaShowtime("sh2", "Dune", "Sala 1", "2026-12-10T19:00:00-02:00")
        val earlier = CinemaShowtime("sh1", "Dune", "Sala 3", "2026-12-10T20:00:00Z")
        api.onCinemaShowtimes = { _, _ -> listOf(later, earlier) }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(listOf(earlier, later), viewModel.uiState.value.sessions)
    }

    @Test fun `una lista vacia queda vacia y no es un error`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> emptyList() }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(OccupancySessionsStatus.EMPTY, state.status)
        assertNull(state.error)
    }

    @Test fun `el fallo de red se muestra y retry lo repite`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        var failing = true
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> if (failing) throw IOException() else listOf(early) }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(OccupancySessionsStatus.ERROR, viewModel.uiState.value.status)
        assertEquals(OccupancyError.NETWORK, viewModel.uiState.value.error)
        failing = false
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(OccupancySessionsStatus.CONTENT, viewModel.uiState.value.status)
        assertNull(viewModel.uiState.value.error)
    }

    @Test fun `401 y 403 piden navegar sin dejar error`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(SessionsNavigation.Login, viewModel.uiState.value.navigation)
        assertNull(viewModel.uiState.value.error)
        viewModel.consumeNavigation()
        assertNull(viewModel.uiState.value.navigation)
        api.onCinemaShowtimes = { _, _ -> throw problem(403, "/problems/forbidden") }
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(SessionsNavigation.RoleHome, viewModel.uiState.value.navigation)
    }

    @Test fun `un 404 de cine se conserva para elegir otro`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> throw problem(404, ProblemTypes.NOT_FOUND) }
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(OccupancySessionsStatus.ERROR, state.status)
        assertEquals(OccupancyError.NOT_FOUND, state.error)
        assertEquals(listOf(c1), state.cinemas)
    }

    @Test fun `una recarga fallida conserva la lista anterior`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", null)
        api.onCinemas = { listOf(c1) }
        api.onCinemaShowtimes = { _, _ -> listOf(early) }
        val viewModel = viewModel()
        advanceUntilIdle()
        api.onCinemaShowtimes = { _, _ -> throw IOException() }
        viewModel.onNextDay()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(listOf(early), state.sessions)
        assertEquals(OccupancySessionsStatus.ERROR, state.status)
        assertFalse(state.isRefreshing)
    }
}
