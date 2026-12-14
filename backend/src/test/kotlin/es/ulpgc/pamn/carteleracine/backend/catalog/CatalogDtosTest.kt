package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CatalogDtosTest {

    @Test
    fun `a movie detail keeps the contract field names`() {
        val detail = MovieDetail(
            id = "5e2a8c1e-7a4d-4e9b-9c2a-1d5e6f708193",
            title = "Dune",
            genre = "Ciencia ficción",
            durationMinutes = 155,
            ageRating = "12",
            posterUrl = "https://example.com/dune.jpg",
            synopsis = "Sinopsis",
            showtimes = listOf(
                ShowtimeSummary(
                    id = "3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192",
                    startsAt = "2026-12-24T20:00:00Z",
                    hallName = "Sala 3",
                    priceCents = 750,
                    isSoldOut = false,
                ),
            ),
        )
        val json = AppJson.encodeToString(MovieDetail.serializer(), detail)
        assertTrue("\"durationMinutes\":155" in json, json)
        assertTrue("\"isSoldOut\":false" in json, json)
        assertTrue("\"posterUrl\":\"https://example.com/dune.jpg\"" in json, json)
        assertEquals(detail, AppJson.decodeFromString(MovieDetail.serializer(), json))
    }

    @Test
    fun `a cinema round trips`() {
        val cinema = Cinema("3f2b8c1e-7a4d-4e9b-9c2a-1d5e6f708192", "Cine 1", "Calle 1", 28.1, -15.4)
        val json = AppJson.encodeToString(Cinema.serializer(), cinema)
        assertEquals(cinema, AppJson.decodeFromString(Cinema.serializer(), json))
    }
}
