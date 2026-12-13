package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BillboardTest {
    private val cinema = "c0000000-0000-0000-0000-000000000001"

    private suspend fun ApplicationTestBuilder.billboard(): List<MovieSummary> {
        val response = client.get("/api/v1/cinemas/$cinema/movies")
        assertEquals(HttpStatusCode.OK, response.status)
        return AppJson.decodeFromString(response.bodyAsText())
    }

    @Test
    fun `offers each movie once sorted by title`() = testApp {
        val movies = billboard()
        assertTrue(movies.isNotEmpty())
        assertEquals(movies.distinctBy { it.id }, movies)
        assertEquals(movies.sortedBy { it.title }, movies)
    }

    @Test
    fun `a cinema without future showtimes offers an empty list`() =
        testApp(clock = TestClock(Instant.parse("2100-01-01T00:00:00Z"))) {
            assertEquals(emptyList<MovieSummary>(), billboard())
        }

    @Test
    fun `an unknown cinema is not found`() = testApp {
        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/api/v1/cinemas/${UUID.randomUUID()}/movies").status,
        )
    }

    @Test
    fun `a malformed id is a bad request`() = testApp {
        assertEquals(HttpStatusCode.BadRequest, client.get("/api/v1/cinemas/not-a-uuid/movies").status)
    }

    private suspend fun ApplicationTestBuilder.billboardOf(cinemaId: UUID): List<MovieSummary> =
        AppJson.decodeFromString(client.get("/api/v1/cinemas/$cinemaId/movies").bodyAsText())

    @Test
    fun `a movie is not offered when all its future sessions are sold out`() = testApp {
        val mini = MiniCinemaFixtures.create()
        val showtime = MiniCinemaFixtures.addShowtime(mini)
        assertTrue(billboardOf(mini.cinemaId).any { it.id == mini.movieId.toString() })
        MiniCinemaFixtures.sellAll(showtime, mini.seatIds)
        assertTrue(billboardOf(mini.cinemaId).none { it.id == mini.movieId.toString() })
    }
}
