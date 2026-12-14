package es.ulpgc.pamn.carteleracine.data.remote.dto

import es.ulpgc.pamn.carteleracine.data.remote.ApiJson
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CatalogDtosTest {
    @Test fun `decodifica un cine del contrato`() {
        val json = """{"id":"c1","name":"Cine Las Arenas",
            "address":"Calle Ejemplo 1","latitude":28.1393,"longitude":-15.4371}"""
        val cinema = ApiJson.decodeFromString<Cinema>(json)
        assertEquals("Cine Las Arenas", cinema.name)
        assertEquals(28.1393, cinema.latitude, 0.0)
    }

    @Test fun `decodifica una pelicula del contrato`() {
        val json = """{"id":"m1","title":"Dune","genre":"Ciencia ficción",
            "durationMinutes":155,"ageRating":"12","posterUrl":"https://example.com/dune.jpg"}"""
        val movie = ApiJson.decodeFromString<MovieSummary>(json)
        assertEquals("Dune", movie.title)
        assertEquals(155, movie.durationMinutes)
    }

    @Test fun `ignora campos que el contrato no define`() {
        val json = """{"id":"c1","name":"Cine","address":"Calle",
            "latitude":1.0,"longitude":2.0,"extra":"ignorado"}"""
        assertEquals("Cine", ApiJson.decodeFromString<Cinema>(json).name)
    }

    @Test fun `un campo obligatorio ausente se detecta`() {
        val json = """{"id":"c1","name":"Cine","address":"Calle","latitude":1.0}"""
        assertThrows(SerializationException::class.java) {
            ApiJson.decodeFromString<Cinema>(json)
        }
    }

    @Test fun `decodifica el detalle de una pelicula con sesiones`() {
        val json = """{"id":"m1","title":"Dune","genre":"Ciencia ficción",
            "durationMinutes":155,"ageRating":"12","posterUrl":"https://example.com/dune.jpg",
            "synopsis":"Paul Atreides...","showtimes":[{"id":"s1",
            "startsAt":"2026-12-05T19:30:00Z","hallName":"Sala 3",
            "priceCents":750,"isSoldOut":false}]}"""
        val detail = ApiJson.decodeFromString<MovieDetail>(json)
        assertEquals("Paul Atreides...", detail.synopsis)
        assertEquals(750, detail.showtimes.single().priceCents)
    }

    @Test fun `una sesion incompleta se detecta`() {
        val json = """{"id":"m1","title":"Dune","genre":"Ciencia ficción",
            "durationMinutes":155,"ageRating":"12","posterUrl":"https://example.com/dune.jpg",
            "synopsis":"x","showtimes":[{"id":"s1","startsAt":"2026-12-05T19:30:00Z"}]}"""
        assertThrows(SerializationException::class.java) {
            ApiJson.decodeFromString<MovieDetail>(json)
        }
    }
}
