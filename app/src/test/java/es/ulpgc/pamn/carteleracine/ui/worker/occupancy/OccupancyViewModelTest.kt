package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyRepository
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Occupancy
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class OccupancyViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val repository = OccupancyRepository(
        api,
        CatalogRepository(api, InMemoryCatalogCache(), FakeLocationProvider()),
    )
    private val context = OccupancyContext("Dune", "Cine 1", "Sala 3", "2026-12-10T20:30:00Z")
    private val now = Instant.parse("2026-12-10T20:00:00Z")

    private fun viewModel() = OccupancyViewModel("sh1", repository, context) { now }

    @Test fun `carga las cifras y calcula las que faltan`() = runTest {
        api.onOccupancy = { Occupancy("sh1", 180, 124, 87) }
        val viewModel = viewModel()
        viewModel.refresh()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(OccupancyStatus.CONTENT, state.status)
        assertEquals(180, state.figures?.capacity)
        assertEquals(37, state.figures?.remaining)
        assertEquals(now, state.lastUpdatedAt)
        assertEquals(context, state.context)
        assertEquals(listOf("sh1"), api.requestedOccupancyIds)
    }

    @Test fun `por llegar nunca es negativo`() = runTest {
        api.onOccupancy = { Occupancy("sh1", 180, 80, 81) }
        val viewModel = viewModel()
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(0, viewModel.uiState.value.figures?.remaining)
    }

    @Test fun `no lanza dos peticiones a la vez`() = runTest {
        var calls = 0
        api.onOccupancy = { calls++; Occupancy("sh1", 180, 1, 0) }
        val viewModel = viewModel()
        viewModel.refresh()
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(1, calls)
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(2, calls)
    }

    @Test fun `el ciclo actualiza cada 30 segundos`() = runTest {
        api.onOccupancy = { Occupancy("sh1", 180, 5, 1) }
        val viewModel = viewModel()
        viewModel.start()
        runCurrent()
        assertEquals(1, api.requestedOccupancyIds.size)
        advanceTimeBy(OccupancyViewModel.REFRESH_INTERVAL_MILLIS)
        runCurrent()
        assertEquals(2, api.requestedOccupancyIds.size)
        viewModel.stop()
    }

    @Test fun `al parar el ciclo se detiene y al arrancar vuelve`() = runTest {
        var calls = 0
        api.onOccupancy = { calls++; Occupancy("sh1", 180, 5, 1) }
        val viewModel = viewModel()
        viewModel.start()
        runCurrent()
        assertEquals(1, calls)
        viewModel.stop()
        advanceTimeBy(90_000)
        runCurrent()
        assertEquals(1, calls)
        viewModel.start()
        runCurrent()
        assertEquals(2, calls)
        viewModel.stop()
    }

    @Test fun `un 404 detiene el ciclo de refresco`() = runTest {
        api.onOccupancy = { throw problem(404, ProblemTypes.NOT_FOUND) }
        val viewModel = viewModel()
        viewModel.start()
        runCurrent()
        assertEquals(OccupancyStatus.NOT_FOUND, viewModel.uiState.value.status)
        advanceTimeBy(90_000)
        runCurrent()
        assertEquals(1, api.requestedOccupancyIds.size)
        viewModel.stop()
    }

    @Test fun `un fallo sin cifras muestra error y retry lo repite`() = runTest {
        var failing = true
        api.onOccupancy = { if (failing) throw IOException() else Occupancy("sh1", 180, 124, 87) }
        val viewModel = viewModel()
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(OccupancyStatus.ERROR, viewModel.uiState.value.status)
        assertEquals(OccupancyError.NETWORK, viewModel.uiState.value.error)
        failing = false
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(OccupancyStatus.CONTENT, viewModel.uiState.value.status)
        assertNull(viewModel.uiState.value.error)
    }

    @Test fun `un fallo con cifras conserva los datos y avisa`() = runTest {
        api.onOccupancy = { Occupancy("sh1", 180, 124, 87) }
        val viewModel = viewModel()
        viewModel.refresh()
        advanceUntilIdle()
        api.onOccupancy = { throw IOException() }
        viewModel.refresh()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(OccupancyStatus.CONTENT, state.status)
        assertEquals(37, state.figures?.remaining)
        assertFalse(state.isRefreshing)
        assertEquals(true, state.refreshWarning)
        api.onOccupancy = { Occupancy("sh1", 180, 130, 90) }
        viewModel.refresh()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.refreshWarning)
    }

    @Test fun `401 y 403 piden navegar y paran el ciclo`() = runTest {
        api.onOccupancy = { throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        val viewModel = viewModel()
        viewModel.start()
        runCurrent()
        assertEquals(OccupancyNavigation.Login, viewModel.uiState.value.navigation)
        api.onOccupancy = { throw problem(403, "/problems/forbidden") }
        viewModel.start()
        runCurrent()
        assertEquals(OccupancyNavigation.RoleHome, viewModel.uiState.value.navigation)
    }

    @Test fun `la hora de actualizacion incluye los segundos`() {
        assertEquals(
            "21:00:05",
            formatUpdatedAt(Instant.parse("2026-12-10T21:00:05Z"), ZoneId.of("UTC")),
        )
    }
}
