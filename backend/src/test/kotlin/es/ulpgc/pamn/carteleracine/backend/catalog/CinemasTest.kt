package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CinemasTest {
    @Test
    fun `lists every seed cinema with its location`() = testApp {
        val response = client.get("/api/v1/cinemas")
        assertEquals(HttpStatusCode.OK, response.status)
        val cinemas = AppJson.decodeFromString<List<Cinema>>(response.bodyAsText())
        // La base de datos de los tests es compartida: puede haber cines creados por otros tests
        assertTrue(cinemas.map { it.name }.containsAll(listOf(
            "OCINE Premium 7 Palmas", "Yelmo Cines Las Arenas", "Yelmo Cines Premium Alisios",
        )))
        assertEquals(cinemas.sortedBy { it.name }, cinemas)
        assertTrue(cinemas.all { it.address.isNotBlank() && it.latitude != 0.0 })
    }
}
