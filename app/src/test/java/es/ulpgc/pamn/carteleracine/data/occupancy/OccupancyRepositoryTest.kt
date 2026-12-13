package es.ulpgc.pamn.carteleracine.data.occupancy

import es.ulpgc.pamn.carteleracine.data.catalog.CachedCatalog
import es.ulpgc.pamn.carteleracine.data.catalog.CatalogRepository
import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.data.remote.dto.Occupancy
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.FakeLocationProvider
import es.ulpgc.pamn.carteleracine.support.InMemoryCatalogCache
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

class OccupancyRepositoryTest {
    private val c1 = Cinema("c1", "Cine 1", "Calle 1", 28.1, -15.4)
    private val c2 = Cinema("c2", "Cine 2", "Calle 2", 28.2, -15.5)
    private val showtime = CinemaShowtime("sh1", "Dune", "Sala 3", "2026-12-05T20:30:00Z")
    private val occupancy = Occupancy("sh1", 180, 124, 87)

    private val api = FakeApiService()
    private val cache = InMemoryCatalogCache()
    private val repository = OccupancyRepository(
        api,
        CatalogRepository(api, cache, FakeLocationProvider()),
    )

    @Test fun `los cines usan el cine activo guardado`() = runBlocking {
        cache.saved = CachedCatalog(listOf(c1, c2), "c2", null)
        api.onCinemas = { listOf(c1, c2) }
        val result = repository.cinemas() as CinemasResult.Loaded
        assertEquals(listOf(c1, c2), result.cinemas)
        assertEquals(c2, result.selected)
    }

    @Test fun `sin cine activo se usa el primero`() = runBlocking {
        api.onCinemas = { listOf(c1, c2) }
        val result = repository.cinemas() as CinemasResult.Loaded
        assertEquals(c1, result.selected)
    }

    @Test fun `sin cines es un fallo de recurso no encontrado`() = runBlocking {
        api.onCinemas = { emptyList() }
        assertEquals(CinemasResult.Failed(OccupancyError.NOT_FOUND), repository.cinemas())
    }

    @Test fun `las sesiones envian la fecha ISO y pueden venir vacias`() = runBlocking {
        api.onCinemaShowtimes = { _, _ -> listOf(showtime) }
        val result = repository.showtimes("c1", LocalDate.of(2026, 12, 5))
        assertEquals(ShowtimesResult.Loaded(listOf(showtime)), result)
        assertEquals("c1" to "2026-12-05", api.requestedShowtimeQueries.single())
        api.onCinemaShowtimes = { _, _ -> emptyList() }
        assertEquals(ShowtimesResult.Loaded(emptyList()), repository.showtimes("c1", LocalDate.of(2026, 12, 5)))
    }

    @Test fun `el aforo devuelve las cifras del contrato`() = runBlocking {
        api.onOccupancy = { occupancy }
        assertEquals(OccupancyResult.Loaded(occupancy), repository.occupancy("sh1"))
        assertEquals(listOf("sh1"), api.requestedOccupancyIds)
    }

    @Test fun `los errores HTTP se traducen a errores de la pantalla`() = runBlocking {
        api.onOccupancy = { throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        assertEquals(OccupancyResult.Failed(OccupancyError.UNAUTHORIZED), repository.occupancy("sh1"))
        api.onOccupancy = { throw problem(403, "/problems/forbidden") }
        assertEquals(OccupancyResult.Failed(OccupancyError.FORBIDDEN), repository.occupancy("sh1"))
        api.onOccupancy = { throw problem(404, ProblemTypes.NOT_FOUND) }
        assertEquals(OccupancyResult.Failed(OccupancyError.NOT_FOUND), repository.occupancy("sh1"))
        api.onOccupancy = { throw IOException() }
        assertEquals(OccupancyResult.Failed(OccupancyError.NETWORK), repository.occupancy("sh1"))
    }
}
