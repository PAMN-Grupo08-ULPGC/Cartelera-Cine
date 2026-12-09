package es.ulpgc.pamn.carteleracine.ui.catalog

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCartelera
import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class CatalogViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val location = FakeLocationProvider()
    private val cache = InMemoryCatalogCache()
    private val c1 = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val c2 = Cinema("c2", "Cine 2", "Calle 2", 28.2, -15.5)
    private val dune = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "https://example.com/dune.jpg",
    )
    private val amelie = MovieSummary(
        "m2", "Amélie", "Comedia", 122, "7", "https://example.com/amelie.jpg",
    )

    private fun viewModel() = CatalogViewModel(CatalogRepository(api, cache, location))

    private fun servedFromNetwork() {
        api.onCinemas = { listOf(c1, c2) }
        api.onMoviesByCinema = { listOf(dune, amelie) }
    }

    @Test fun `abre con la cartelera`() = runTest {
        servedFromNetwork()
        val viewModel = viewModel()
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(CatalogStatus.CONTENT, state.status)
        assertEquals(c1, state.selectedCinema)
        assertEquals(listOf(dune, amelie), state.movies)
        assertFalse(state.isCached)
    }

    @Test fun `sin red usa la cache y avisa`() = runTest {
        cache.saved = CachedCatalog(listOf(c1), "c1", CachedCartelera("c1", listOf(dune)))
        api.onCinemas = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isCached)
        assertEquals(CatalogStatus.CONTENT, viewModel.uiState.value.status)
        assertEquals(listOf(dune), viewModel.uiState.value.movies)
    }

    @Test fun `sin red ni cache muestra error`() = runTest {
        api.onCinemas = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(CatalogStatus.ERROR, viewModel.uiState.value.status)
        assertEquals(CatalogError.NETWORK, viewModel.uiState.value.error)
    }

    @Test fun `cine sin cartelera guardada avisa`() = runTest {
        api.onCinemas = { listOf(c1) }
        api.onMoviesByCinema = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(CatalogStatus.NO_CACHE_FOR_CINEMA, viewModel.uiState.value.status)
        assertEquals(c1, viewModel.uiState.value.selectedCinema)
    }

    @Test fun `busca sin distinguir mayusculas ni tildes`() = runTest {
        servedFromNetwork()
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onQueryChange("DUNÉ")
        assertEquals(listOf(dune), viewModel.uiState.value.visibleMovies)
    }

    @Test fun `combina texto y genero`() = runTest {
        servedFromNetwork()
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onQueryChange("A")
        viewModel.onGenreChange("Comedia")
        assertEquals(listOf(amelie), viewModel.uiState.value.visibleMovies)
    }

    @Test fun `cambiar de cine limpia filtros y recarga`() = runTest {
        servedFromNetwork()
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onQueryChange("du")
        viewModel.onGenreChange("Ciencia ficción")
        viewModel.onCinemaSelected("c2")
        advanceUntilIdle()
        val state = viewModel.uiState.value
        assertEquals(c2, state.selectedCinema)
        assertEquals("", state.query)
        assertNull(state.genre)
        assertEquals(CatalogStatus.CONTENT, state.status)
    }

    @Test fun `reintentar tras un error carga la cartelera`() = runTest {
        api.onCinemas = { throw IOException("sin red") }
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(CatalogStatus.ERROR, viewModel.uiState.value.status)
        servedFromNetwork()
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(CatalogStatus.CONTENT, viewModel.uiState.value.status)
    }
}
