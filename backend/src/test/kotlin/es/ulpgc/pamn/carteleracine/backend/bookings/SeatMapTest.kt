package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SeatMapTest {

    private suspend fun ApplicationTestBuilder.getMap(showtimeId: Any, token: String): HttpResponse =
        client.get("/api/v1/showtimes/$showtimeId/seats") { bearerAuth(token) }

    private suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

    private fun JsonObject.text(key: String) = getValue(key).jsonPrimitive.content

    private fun JsonObject.seats() = getValue("seats").jsonArray.map { it.jsonObject }

    private fun List<JsonObject>.statusOf(seat: UUID) = single { it.text("id") == seat.toString() }.text("status")

    @Test
    fun `map of a showtime without bookings has every seat available`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val startsAt = clock.instant().plus(Duration.ofHours(2))
            val showtime = createShowtime(startsAt)

            val response = getMap(showtime, registerCustomer(client).token)

            assertEquals(HttpStatusCode.OK, response.status)
            val map = response.json()
            assertEquals(showtime.toString(), map.text("showtimeId"))
            assertEquals(startsAt.toString(), map.text("startsAt"))
            assertEquals("Sala 1", map.text("hallName"))
            assertEquals(listOf(BookingFixtures.PRICE_CENTS, 8, 13),
                listOf("priceCents", "gridRows", "gridColumns").map { map.getValue(it).jsonPrimitive.int })
            val seats = map.seats()
            assertEquals(BookingFixtures.SEATS_IN_HALL, seats.size)
            assertTrue(seats.all { it.text("status") == "AVAILABLE" })
            assertEquals(listOf("A", "1", "1", "1"), listOf("row", "number", "gridRow", "gridColumn").map { seats.first().text(it) })
        }
    }

    @Test
    fun `seats show held, sold and expired bookings`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)))
            val now = clock.instant()
            val (a1, a2, a3, a4) = (1..4).map { seatId("A", it) }
            // Cada reserva sin pagar es de un cliente distinto: V1 solo admite una por cliente
            insertBooking(registerCustomer(client).id, showtime, listOf(a1), BookingStatus.PENDING, now.plus(BOOKING_HOLD))
            val buyer = registerCustomer(client)
            val paid = insertBooking(buyer.id, showtime, listOf(a2), BookingStatus.PENDING, now.plus(BOOKING_HOLD))
            assertEquals(HttpStatusCode.Created, client.post("/api/v1/bookings/$paid/payment") { bearerAuth(buyer.token) }.status)
            insertBooking(registerCustomer(client).id, showtime, listOf(a3), BookingStatus.PENDING, now)   // caduca justo ahora

            val seats = getMap(showtime, registerCustomer(client).token).json().seats()

            assertEquals(listOf("HELD", "SOLD", "AVAILABLE", "AVAILABLE"), listOf(a1, a2, a3, a4).map { seats.statusOf(it) })
        }
    }

    @Test
    fun `map of a showtime that already started is still returned`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val showtime = createShowtime(clock.instant().minus(Duration.ofHours(1)))

            assertEquals(HttpStatusCode.OK, getMap(showtime, registerCustomer(client).token).status)
        }
    }

    @Test
    fun `unknown or malformed showtime id is not found`() = testApp {
        val token = registerCustomer(client).token
        listOf(UUID.randomUUID().toString(), "1-1-1-1-1", "sesion-1").forEach { id ->
            val response = getMap(id, token)
            assertEquals(HttpStatusCode.NotFound, response.status, "id «$id»")
            assertContains(response.bodyAsText(), ProblemTypes.NOT_FOUND)
        }
    }
}
