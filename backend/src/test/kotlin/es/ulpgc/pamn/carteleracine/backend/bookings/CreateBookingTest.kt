package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.Customer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.pendingBookingsOf
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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

class CreateBookingTest {

    private suspend fun ApplicationTestBuilder.book(customer: Customer, showtime: UUID, seats: List<UUID>): HttpResponse =
        client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody("""{"showtimeId":"$showtime","seatIds":[${seats.joinToString { "\"$it\"" }}]}""")
        }

    private suspend fun ApplicationTestBuilder.bookRaw(customer: Customer, body: String): HttpResponse =
        client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody(body)
        }

    private suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

    private suspend fun ApplicationTestBuilder.statusOf(customer: Customer, showtime: UUID, seats: List<UUID>): List<String> {
        val map = client.get("/api/v1/showtimes/$showtime/seats") { bearerAuth(customer.token) }.json()
        val bySeat = map.getValue("seats").jsonArray.associate {
            it.jsonObject.getValue("id").jsonPrimitive.content to it.jsonObject.getValue("status").jsonPrimitive.content
        }
        return seats.map { bySeat.getValue(it.toString()) }
    }

    /** Arranca la app con un reloj propio y una sesión que empieza dentro de 2 horas. */
    private fun withShowtime(block: suspend ApplicationTestBuilder.(clock: TestClock, showtime: UUID) -> Unit) {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            block(clock, createShowtime(clock.instant().plus(Duration.ofHours(2))))
        }
    }

    @Test
    fun `booking two free seats holds them for 8 minutes`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val (a1, a2) = listOf(seatId("A", 1), seatId("A", 2))

        val response = book(customer, showtime, listOf(a2, a1))

        assertEquals(HttpStatusCode.Created, response.status)
        val booking = response.json()
        assertEquals(showtime.toString(), booking.getValue("showtimeId").jsonPrimitive.content)
        assertEquals(listOf("$a1 A1", "$a2 A2"), booking.getValue("seats").jsonArray.map {
            val seat = it.jsonObject
            "${seat.getValue("id").jsonPrimitive.content} ${seat.getValue("row").jsonPrimitive.content}${seat.getValue("number").jsonPrimitive.int}"
        })
        assertEquals(2 * BookingFixtures.PRICE_CENTS, booking.getValue("totalCents").jsonPrimitive.int)
        assertEquals(clock.instant().plus(BOOKING_HOLD).toString(), booking.getValue("expiresAt").jsonPrimitive.content)
        assertEquals(listOf("HELD", "HELD"), statusOf(customer, showtime, listOf(a1, a2)))
    }

    @Test
    fun `expiresAt is rounded to milliseconds`() = withShowtime { clock, showtime ->
        clock.advance(Duration.ofNanos(SUB_MILLISECOND_NANOS))   // el reloj real da más precisión que PostgreSQL

        val booking = book(registerCustomer(client), showtime, listOf(seatId("A", 1))).json()

        assertEquals(".123Z", booking.getValue("expiresAt").jsonPrimitive.content.takeLast(5))
    }

    @Test
    fun `a seat held by another customer rejects the whole booking`() = withShowtime { _, showtime ->
        val (a1, a2) = listOf(seatId("A", 1), seatId("A", 2))
        book(registerCustomer(client), showtime, listOf(a1))
        val customer = registerCustomer(client)

        val response = book(customer, showtime, listOf(a1, a2))

        assertEquals(HttpStatusCode.Conflict, response.status)
        assertContains(response.bodyAsText(), SEATS_UNAVAILABLE)
        assertEquals(listOf("AVAILABLE"), statusOf(customer, showtime, listOf(a2)))
        assertEquals(0, pendingBookingsOf(customer.id))
    }

    @Test
    fun `invalid seats are rejected without booking anything`() = withShowtime { _, showtime ->
        val customer = registerCustomer(client)
        val otherHallSeat = seatId("A", 1, BookingFixtures.OTHER_HALL_ID)

        val a1 = seatId("A", 1).toString()
        val nineSeats = (1..MAX_SEATS_PER_BOOKING + 1).map { seatId("B", it).toString() }
        val invalidSeatLists = mapOf(
            listOf(a1, otherHallSeat.toString()) to "\"seatIds\"",
            emptyList<String>() to "\"seatIds\"",
            nineSeats to "\"seatIds\"",
            listOf(a1, a1.uppercase()) to "\"seatIds\"",   // el mismo asiento, aunque cambien las mayúsculas
            listOf("A7") to "\"seatIds[0]\"",
        )
        invalidSeatLists.forEach { (seats, field) ->
            val response = bookRaw(customer, """{"showtimeId":"$showtime","seatIds":[${seats.joinToString { "\"$it\"" }}]}""")
            assertEquals(HttpStatusCode.BadRequest, response.status, "asientos $seats")
            assertContains(response.bodyAsText(), ProblemTypes.VALIDATION_FAILED)
            assertContains(response.bodyAsText(), field)
        }
        val badShowtime = bookRaw(customer, """{"showtimeId":"sesion-1","seatIds":["$a1"]}""")
        assertEquals(HttpStatusCode.BadRequest, badShowtime.status)
        assertContains(badShowtime.bodyAsText(), "\"showtimeId\"")
        val duplicated = bookRaw(customer, """{"showtimeId":"$showtime","seatIds":["$a1","${a1.uppercase()}"]}""")
        assertContains(duplicated.bodyAsText(), "Must not contain duplicates")
        assertEquals(0, pendingBookingsOf(customer.id))
    }

    @Test
    fun `unknown showtime is not found and a started one is closed`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val customer = registerCustomer(client)
            val seat = listOf(seatId("A", 1))

            val unknown = book(customer, UUID.randomUUID(), seat)
            assertEquals(HttpStatusCode.NotFound, unknown.status)
            assertContains(unknown.bodyAsText(), ProblemTypes.NOT_FOUND)
            val startsNow = book(customer, createShowtime(clock.instant()), seat)
            assertEquals(HttpStatusCode.Conflict, startsNow.status)
            assertContains(startsNow.bodyAsText(), SHOWTIME_CLOSED)
            assertEquals(0, pendingBookingsOf(customer.id))   // nada reservado
            assertEquals(HttpStatusCode.Created, book(customer, createShowtime(clock.instant().plusSeconds(1)), seat).status)
        }
    }

    @Test
    fun `a new booking cancels the previous unpaid one`() = withShowtime { _, showtime ->
        val customer = registerCustomer(client)
        val (a1, a2, a3) = listOf(seatId("A", 1), seatId("A", 2), seatId("A", 3))
        val first = UUID.fromString(book(customer, showtime, listOf(a1, a2)).json().getValue("id").jsonPrimitive.content)

        assertEquals(HttpStatusCode.Created, book(customer, showtime, listOf(a3)).status)

        assertEquals(BookingStatus.CANCELLED, bookingStatus(first))
        assertEquals(listOf("AVAILABLE", "AVAILABLE", "HELD"), statusOf(customer, showtime, listOf(a1, a2, a3)))
        assertEquals(HttpStatusCode.Created, book(customer, showtime, listOf(a3)).status)   // su propio asiento: sin 409
        assertEquals(1, pendingBookingsOf(customer.id))
    }

    @Test
    fun `a booking in another showtime also cancels the previous one`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val a1 = seatId("A", 1)
        val first = book(customer, showtime, listOf(a1)).json().getValue("id").jsonPrimitive.content
        val laterShowtime = createShowtime(clock.instant().plus(Duration.ofHours(4)))

        assertEquals(HttpStatusCode.Created, book(customer, laterShowtime, listOf(a1)).status)

        assertEquals(BookingStatus.CANCELLED, bookingStatus(UUID.fromString(first)))
        assertEquals(listOf("AVAILABLE"), statusOf(customer, showtime, listOf(a1)))
        assertEquals(1, pendingBookingsOf(customer.id))
    }

    @Test
    fun `a seat is free again exactly at expiresAt`() = withShowtime { clock, showtime ->
        val a1 = seatId("A", 1)
        val first = UUID.fromString(book(registerCustomer(client), showtime, listOf(a1)).json().getValue("id").jsonPrimitive.content)

        clock.advance(BOOKING_HOLD)

        assertEquals(HttpStatusCode.Created, book(registerCustomer(client), showtime, listOf(a1)).status)
        assertEquals(BookingStatus.EXPIRED, bookingStatus(first))
    }

    @Test
    fun `simultaneous bookings of the same customer wait for each other`() {
        val failedAttempts = failedTransactionAttempts {
            withShowtime { _, showtime ->
                repeat(SIMULTANEOUS_ROUNDS) { round ->
                    val customer = registerCustomer(client)
                    val seats = listOf(seatId("B", round + 1), seatId("C", round + 1))

                    val statuses = coroutineScope { seats.map { async { book(customer, showtime, listOf(it)).status } }.awaitAll() }

                    assertEquals(listOf(HttpStatusCode.Created, HttpStatusCode.Created), statuses)
                    assertEquals(1, pendingBookingsOf(customer.id))
                }
            }
        }
        // Sin el bloqueo del cliente también acaban en 201, pero porque Exposed reintenta tras chocar con el índice
        assertEquals(emptyList(), failedAttempts)
    }

    private companion object {
        const val SIMULTANEOUS_ROUNDS = 5
        const val SUB_MILLISECOND_NANOS = 123_456_789L
    }
}
