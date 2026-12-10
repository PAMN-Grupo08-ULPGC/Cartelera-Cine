package es.ulpgc.pamn.carteleracine.data.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class JsonCatalogCacheTest {
    @get:Rule val folder = TemporaryFolder()
    private val file get() = File(folder.root, "catalog.json")

    private val cinema = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1393, -15.4371)
    private val movie = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "https://example.com/dune.jpg",
    )

    @Test fun `guarda y recupera entre instancias`() = runBlocking {
        val expected = CachedCatalog(listOf(cinema), "c1", CachedCartelera("c1", listOf(movie)))
        JsonCatalogCache(file).save(expected)
        assertEquals(expected, JsonCatalogCache(file).load())
    }

    @Test fun `sin fichero no hay cache`() = runBlocking {
        assertNull(JsonCatalogCache(file).load())
    }

    @Test fun `un fichero corrupto no rompe la app`() = runBlocking {
        file.writeText("{esto no es json")
        assertNull(JsonCatalogCache(file).load())
    }

    @Test fun `se puede guardar sin cartelera`() = runBlocking {
        JsonCatalogCache(file).save(CachedCatalog(listOf(cinema), "c1"))
        val loaded = JsonCatalogCache(file).load()
        assertEquals("c1", loaded?.selectedCinemaId)
        assertNull(loaded?.cartelera)
    }
}
