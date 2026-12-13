package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MovieDetailTest {
    private val cinema = "c0000000-0000-0000-0000-000000000001"
    private val movie = "f0000000-0000-0000-0000-000000000001"

    private suspend fun ApplicationTestBuilder.login(email: String, password: String): String =
        Json.parseToJsonElement(
            client.post("/api/v1/auth/login") {
                contentType(ContentType.Application.Json)
                setBody("""{"email":"$email","password":"$password"}""")
            }.bodyAsText(),
        ).jsonObject.getValue("token").jsonPrimitive.content

    private suspend fun ApplicationTestBuilder.loginCustomer(): String =
        login("cliente@cartelera.test", "cliente-de-prueba")

    @Test
    fun `detail has the movie and future showtimes in order`() = testApp {
        val token = loginCustomer()
        val response = client.get("/api/v1/cinemas/$cinema/movies/$movie") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, response.status)
        val detail = AppJson.decodeFromString<MovieDetail>(response.bodyAsText())
        assertEquals("Vengadores: Doomsday", detail.title)
        assertTrue(detail.synopsis.isNotBlank())
        assertTrue(detail.showtimes.isNotEmpty())
        assertEquals(detail.showtimes.sortedBy { it.startsAt }, detail.showtimes)
    }

    @Test
    fun `detail requires a session`() = testApp {
        assertEquals(HttpStatusCode.Unauthorized, client.get("/api/v1/cinemas/$cinema/movies/$movie").status)
    }

    @Test
    fun `a worker cannot open the detail`() = testApp {
        val token = login("trabajador@cartelera.test", "trabajador-de-prueba")
        assertEquals(
            HttpStatusCode.Forbidden,
            client.get("/api/v1/cinemas/$cinema/movies/$movie") { bearerAuth(token) }.status,
        )
    }

    @Test
    fun `an unknown movie is not found`() = testApp {
        val token = loginCustomer()
        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/api/v1/cinemas/$cinema/movies/${UUID.randomUUID()}") { bearerAuth(token) }.status,
        )
    }

    @Test
    fun `a sold out session is marked and a free one is not`() = testApp {
        val mini = MiniCinemaFixtures.create()
        val soldOut = MiniCinemaFixtures.addShowtime(mini)
        MiniCinemaFixtures.sellAll(soldOut, mini.seatIds)
        val free = MiniCinemaFixtures.addShowtime(mini, MiniCinemaFixtures.STARTS_AT.plusSeconds(3 * 3600))
        val token = loginCustomer()
        val detail = AppJson.decodeFromString<MovieDetail>(
            client.get("/api/v1/cinemas/${mini.cinemaId}/movies/${mini.movieId}") { bearerAuth(token) }
                .bodyAsText(),
        )
        assertEquals(listOf(soldOut, free), detail.showtimes.map { UUID.fromString(it.id) })
        assertTrue(detail.showtimes.single { it.id == soldOut.toString() }.isSoldOut)
        assertTrue(!detail.showtimes.single { it.id == free.toString() }.isSoldOut)
    }
}
