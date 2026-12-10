package es.ulpgc.pamn.carteleracine.ui.catalog

import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogFiltersTest {
    private fun movie(title: String, genre: String) =
        MovieSummary("id-$title", title, genre, 100, "12", "https://example.com/$title.jpg")

    private val dune = movie("Dune", "Ciencia ficción")
    private val amelie = movie("Amélie", "Comedia")
    private val aliens = movie("Alien", "Ciencia ficción")

    @Test fun `normaliza mayusculas, tildes y espacios`() {
        assertEquals("dune", normalizeSearchText("  DUNÉ "))
        assertEquals("amelie", normalizeSearchText("Amélie"))
    }

    @Test fun `busca por titulo sin distinguir mayusculas ni tildes`() {
        assertEquals(listOf(dune), filterMovies(listOf(dune, amelie), "DUNÉ", null))
        assertEquals(listOf(amelie), filterMovies(listOf(dune, amelie), "amelie", null))
    }

    @Test fun `filtra por genero`() {
        assertEquals(
            listOf(dune, aliens),
            filterMovies(listOf(dune, amelie, aliens), "", "Ciencia ficción"),
        )
    }

    @Test fun `combina texto y genero`() {
        assertEquals(
            listOf(aliens),
            filterMovies(listOf(dune, amelie, aliens), "ali", "Ciencia ficción"),
        )
    }

    @Test fun `sin filtros devuelve todas`() {
        assertEquals(
            listOf(dune, amelie, aliens),
            filterMovies(listOf(dune, amelie, aliens), "", null),
        )
    }

    @Test fun `los generos salen sin repetir y ordenados`() {
        assertEquals(listOf("Ciencia ficción", "Comedia"), genresOf(listOf(dune, amelie, aliens)))
        assertTrue(genresOf(emptyList()).isEmpty())
    }
}
