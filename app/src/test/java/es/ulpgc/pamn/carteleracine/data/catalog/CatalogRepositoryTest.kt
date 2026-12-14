package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.ApiError
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class CatalogRepositoryTest {
    private val c1 = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val c2 = Cinema("c2", "Cine 2", "Calle 2", 28.2, -15.5)
    private val movie = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "https://example.com/dune.jpg",
    )

    private val api = FakeApiService()
    private val location = FakeLocationProvider()
    private val cache = InMemoryCatalogCache()
    private val repository = CatalogRepository(api, cache, location)

    private fun servedFromNetwork() {
        api.onCinemas = { listOf(c1, c2) }
        api.onMoviesByCinema = { listOf(movie) }
    }

    @Test fun `sin cache carga de red y guarda la cartelera`() = runBlocking {
        servedFromNetwork()
        val result = repository.load() as CatalogResult.Loaded
        assertEquals(c1, result.selectedCinema)
        assertFalse(result.isCached)
        assertEquals("c1", cache.saved?.selectedCinemaId)
        assertEquals(listOf(movie), cache.saved?.cartelera?.movies)
    }

    @Test fun `el cine guardado prevalece sobre la ubicacion`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c2", CachedCartelera("c2", listOf(movie)))
        servedFromNetwork()
        location.nearest = c1
        val result = repository.load() as CatalogResult.Loaded
        assertEquals(c2, result.selectedCinema)
        assertEquals(listOf("c2"), api.requestedCinemaIds)
    }

    @Test fun `un cine guardado retirado se sustituye por el mas cercano`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c3", CachedCartelera("c3", listOf(movie)))
        servedFromNetwork()
        location.nearest = c2
        val result = repository.load() as CatalogResult.Loaded
        assertEquals(c2, result.selectedCinema)
        assertEquals("c2", cache.saved?.selectedCinemaId)
    }

    @Test fun `sin cine guardado usa el mas cercano`() = runBlocking {
        servedFromNetwork()
        location.nearest = c2
        assertEquals(c2, (repository.load() as CatalogResult.Loaded).selectedCinema)
    }

    @Test fun `sin ubicacion usa el primer cine`() = runBlocking {
        servedFromNetwork()
        assertEquals(c1, (repository.load() as CatalogResult.Loaded).selectedCinema)
        assertEquals(1, location.calls)
    }

    @Test fun `sin red devuelve la cartelera guardada`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1), "c1", CachedCartelera("c1", listOf(movie)))
        api.onCinemas = { throw IOException("sin red") }
        val result = repository.load() as CatalogResult.Loaded
        assertTrue(result.isCached)
        assertEquals(listOf(movie), result.movies)
    }

    @Test fun `sin red ni cache falla`() = runBlocking {
        api.onCinemas = { throw IOException("sin red") }
        assertEquals(CatalogResult.Failed(ApiError.Network), repository.load())
    }

    @Test fun `cambiar de cine pide su cartelera y la guarda`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c1", CachedCartelera("c1", listOf(movie)))
        servedFromNetwork()
        val result = repository.selectCinema("c2") as CatalogResult.Loaded
        assertEquals(c2, result.selectedCinema)
        assertEquals(listOf("c2"), api.requestedCinemaIds)
        assertEquals("c2", cache.saved?.selectedCinemaId)
    }

    @Test fun `cambiar sin red a un cine sin cartelera guardada avisa`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c1", CachedCartelera("c1", listOf(movie)))
        api.onCinemas = { throw IOException("sin red") }
        val result = repository.selectCinema("c2") as CatalogResult.NotCached
        assertEquals(c2, result.selectedCinema)
    }

    @Test fun `cambiar a un cine que no existe falla`() = runBlocking {
        servedFromNetwork()
        assertEquals(CatalogResult.Failed(ApiError.Unexpected), repository.selectCinema("c9"))
    }

    @Test fun `la eleccion sin cartelera guardada se conserva para reintentar`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c1", CachedCartelera("c1", listOf(movie)))
        api.onCinemas = { listOf(c1, c2) }
        api.onMoviesByCinema = { throw IOException("sin red") }
        val result = repository.selectCinema("c2") as CatalogResult.NotCached
        assertEquals(c2, result.selectedCinema)
        assertEquals("c2", cache.saved?.selectedCinemaId)
        assertEquals("c1", cache.saved?.cartelera?.cinemaId)
    }

    @Test fun `el cine activo sale de la cache guardada`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c2", CachedCartelera("c2", listOf(movie)))
        assertEquals(c2, repository.activeCinema())
    }

    @Test fun `sin cache no hay cine activo`() = runBlocking {
        assertNull(repository.activeCinema())
    }

    @Test fun `la pelicula guardada se busca en el cine activo`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1), "c1", CachedCartelera("c1", listOf(movie)))
        assertEquals(movie, repository.cachedMovie("m1"))
        assertNull(repository.cachedMovie("m9"))
    }
}
