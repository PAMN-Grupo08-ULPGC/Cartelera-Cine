package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.Customer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class CancelBookingTest {

    private suspend fun ApplicationTestBuilder.book(customer: Customer, showtime: UUID, seats: List<UUID>): UUID {
        val response = client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody("""{"showtimeId":"$showtime","seatIds":[${seats.joinToString { "\"$it\"" }}]}""")
        }
        assertEquals(HttpStatusCode.Created, response.status)
        return UUID.fromString(Json.parseToJsonElement(response.bodyAsText()).jsonObject.getValue("id").jsonPrimitive.content)
    }

    private suspend fun ApplicationTestBuilder.cancel(customer: Customer, bookingId: Any): HttpResponse =
        client.delete("/api/v1/bookings/$bookingId") { bearerAuth(customer.token) }

    private suspend fun ApplicationTestBuilder.statusOf(customer: Customer, showtime: UUID, seats: List<UUID>): List<String> {
        val map = Json.parseToJsonElement(
            client.get("/api/v1/showtimes/$showtime/seats") { bearerAuth(customer.token) }.bodyAsText(),
        ).jsonObject
        val bySeat = map.getValue("seats").jsonArray.associate {
            it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("status").jsonPrimitive.content
        }
        return seats.map { bySeat.getValue(it.toString()) }
    }

    private fun withShowtime(block: suspend ApplicationTestBuilder.(clock: TestClock, showtime: UUID) -> Unit) {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            block(clock, createShowtime(clock.instant().plus(Duration.ofHours(2))))
        }
    }

    @Test
    fun `cancelling frees the seats and cancelling again is not an error`() = withShowtime { _, showtime ->
        val customer = registerCustomer(client)
        val seats = listOf(seatId("A", 1), seatId("A", 2))
        val booking = book(customer, showtime, seats)

        assertEquals(HttpStatusCode.NoContent, cancel(customer, booking).status)

        assertEquals(BookingStatus.CANCELLED, bookingStatus(booking))
        assertEquals(listOf("AVAILABLE", "AVAILABLE"), statusOf(customer, showtime, seats))
        assertEquals(HttpStatusCode.NoContent, cancel(customer, booking).status)
    }

    @Test
    fun `cancelling an expired booking marks it as expired`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val booking = book(customer, showtime, listOf(seatId("A", 1)))
        clock.advance(BOOKING_HOLD)

        assertEquals(HttpStatusCode.NoContent, cancel(customer, booking).status)

        assertEquals(BookingStatus.EXPIRED, bookingStatus(booking))
    }

    @Test
    fun `another customer's booking or an unknown id is not found`() = withShowtime { _, showtime ->
        val owner = registerCustomer(client)
        val seat = seatId("A", 1)
        val booking = book(owner, showtime, listOf(seat))
        val stranger = registerCustomer(client)

        listOf(booking, UUID.randomUUID(), "1-1-1-1-1", "abc").forEach { id ->
            val response = cancel(stranger, id)
            assertEquals(HttpStatusCode.NotFound, response.status, "id «$id»")
            assertContains(response.bodyAsText(), ProblemTypes.NOT_FOUND)
        }
        assertEquals(BookingStatus.PENDING, bookingStatus(booking))
        assertEquals(listOf("HELD"), statusOf(owner, showtime, listOf(seat)))
    }

    @Test
    fun `a paid booking cannot be cancelled`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val seat = seatId("A", 1)
        val booking = insertBooking(customer.id, showtime, listOf(seat), BookingStatus.PAID, clock.instant())

        val response = cancel(customer, booking)

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertContains(response.bodyAsText(), BOOKING_ALREADY_PAID)
        assertEquals(BookingStatus.PAID, bookingStatus(booking))
        assertEquals(listOf("SOLD"), statusOf(customer, showtime, listOf(seat)))
    }
}
