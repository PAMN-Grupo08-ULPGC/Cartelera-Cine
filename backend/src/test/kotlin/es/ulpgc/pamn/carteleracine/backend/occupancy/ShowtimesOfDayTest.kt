package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.catalog.MiniCinemaFixtures
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ShowtimesOfDayTest {

    private companion object {
        /** El reloj por defecto de los tests (TestClock): 2026-12-01 a las 10:00 UTC. */
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")

        /** Canary es UTC+0 en invierno y UTC+1 en verano. */
        val SUMMER_NIGHT: Instant = Instant.parse("2027-07-01T23:30:00Z")   // 00:30 del 2 de julio en el cine
    }

    private suspend fun ApplicationTestBuilder.showtimes(
        cinemaId: UUID,
        date: String? = null,
    ): List<CinemaShowtime> {
        val worker = ValidationFixtures.worker(client)
        val query = date?.let { "?date=$it" }.orEmpty()
        val response = client.get("/api/v1/cinemas/$cinemaId/showtimes$query") { bearerAuth(worker.token) }
        assertEquals(HttpStatusCode.OK, response.status)
        return AppJson.decodeFromString(response.bodyAsText())
    }

    @Test
    fun `without a date it returns today in the cinema`() = testApp {
        val mini = MiniCinemaFixtures.create()
        val today = MiniCinemaFixtures.addShowtime(mini, Instant.parse("2026-12-01T15:00:00Z"))
        MiniCinemaFixtures.addShowtime(mini, Instant.parse("2026-12-02T15:00:00Z"))
        val earlier = MiniCinemaFixtures.addShowtime(mini, Instant.parse("2026-12-01T08:00:00Z"))

        // Incluye la ya pasada (8:00) y ordena por hora
        assertEquals(listOf(earlier, today), showtimes(mini.cinemaId).map { UUID.fromString(it.id) })
    }

    @Test
    fun `a given date returns only that local day`() = testApp {
        val mini = MiniCinemaFixtures.create()
        MiniCinemaFixtures.addShowtime(mini, Instant.parse("2026-12-01T15:00:00Z"))
        val tomorrow = MiniCinemaFixtures.addShowtime(mini, Instant.parse("2026-12-02T15:00:00Z"))

        assertEquals(listOf(tomorrow), showtimes(mini.cinemaId, "2026-12-02").map { UUID.fromString(it.id) })
        assertEquals(emptyList(), showtimes(mini.cinemaId, "2026-12-03"))
    }

    @Test
    fun `the day is the cinema local day, not UTC`() = testApp {
        val mini = MiniCinemaFixtures.create()
        val lateNight = MiniCinemaFixtures.addShowtime(mini, SUMMER_NIGHT)

        // 23:30 UTC del 1 de julio es ya el 2 de julio en Canarias (UTC+1)
        assertEquals(listOf(lateNight), showtimes(mini.cinemaId, "2027-07-02").map { UUID.fromString(it.id) })
        assertTrue(showtimes(mini.cinemaId, "2027-07-01").none { UUID.fromString(it.id) == lateNight })
    }

    @Test
    fun `an unknown cinema is not found`() = testApp {
        val worker = ValidationFixtures.worker(client)
        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/api/v1/cinemas/${UUID.randomUUID()}/showtimes") { bearerAuth(worker.token) }.status,
        )
    }

    @Test
    fun `a malformed date or id is a bad request`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val mini = MiniCinemaFixtures.create()
        assertEquals(
            HttpStatusCode.BadRequest,
            client.get("/api/v1/cinemas/${mini.cinemaId}/showtimes?date=2026-13-45") { bearerAuth(worker.token) }.status,
        )
        assertEquals(
            HttpStatusCode.BadRequest,
            client.get("/api/v1/cinemas/no-es-uuid/showtimes") { bearerAuth(worker.token) }.status,
        )
    }
}
