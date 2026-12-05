package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.Customer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.MOVIE_POSTER_URL
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.MOVIE_TITLE
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.markTicketUsed
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.ticketsOf
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import es.ulpgc.pamn.carteleracine.backend.tickets.QrCodeSigner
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.Logger
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Escenarios 1 a 5 de la spec 004 y sus casos límite; la concurrencia está en ConcurrentPaymentTest. */
class PayBookingTest {

    private val qrCodes = QrCodeSigner(TEST_QR_SECRET)

    private suspend fun ApplicationTestBuilder.book(customer: Customer, showtime: UUID, seats: List<UUID>): UUID {
        val response = client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody("""{"showtimeId":"$showtime","seatIds":[${seats.joinToString { "\"$it\"" }}]}""")
        }
        assertEquals(HttpStatusCode.Created, response.status)
        return UUID.fromString(response.json().getValue("id").jsonPrimitive.content)
    }

    private suspend fun ApplicationTestBuilder.pay(customer: Customer, bookingId: Any): HttpResponse =
        client.post("/api/v1/bookings/$bookingId/payment") { bearerAuth(customer.token) }

    private suspend fun HttpResponse.json(): JsonObject = Json.parseToJsonElement(bodyAsText()).jsonObject

    private fun JsonObject.text(field: String) = getValue(field).jsonPrimitive.content

    private suspend fun ApplicationTestBuilder.statusOf(customer: Customer, showtime: UUID, seats: List<UUID>): List<String> {
        val map = client.get("/api/v1/showtimes/$showtime/seats") { bearerAuth(customer.token) }.json()
        val bySeat = map.getValue("seats").jsonArray.associate { it.jsonObject.text("id") to it.jsonObject.text("status") }
        return seats.map { bySeat.getValue(it.toString()) }
    }

    private fun withShowtime(
        startsIn: Duration = Duration.ofHours(2),
        block: suspend ApplicationTestBuilder.(clock: TestClock, showtime: UUID) -> Unit,
    ) {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            block(clock, createShowtime(clock.instant().plus(startsIn)))
        }
    }

    private suspend fun assertExpired(response: HttpResponse) {
        assertEquals(HttpStatusCode.Gone, response.status)
        assertContains(response.bodyAsText(), BOOKING_EXPIRED)
    }

    @Test
    fun `paying a valid booking creates one ticket per seat`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val seats = listOf(seatId("A", 1), seatId("A", 2))
        val booking = book(customer, showtime, seats)

        val response = pay(customer, booking)

        assertEquals(HttpStatusCode.Created, response.status)
        val purchase = response.json()
        assertEquals(booking.toString(), purchase.text("id"))
        assertEquals(clock.instant(), Instant.parse(purchase.text("purchasedAt")))
        assertEquals("1500", purchase.text("totalCents"))
        assertEquals("OCINE Premium 7 Palmas", purchase.text("cinemaName"))
        val startsAt = clock.instant().plus(Duration.ofHours(2)).toString()   // la hora con la que withShowtime crea la sesión
        assertEquals(MOVIE_TITLE, purchase.text("movieTitle"))
        assertEquals(startsAt, purchase.text("startsAt"))
        val tickets = purchase.getValue("tickets").jsonArray.map { it.jsonObject }
        assertEquals(listOf("A1", "A2"), tickets.map { it.getValue("seat").jsonObject.let { s -> s.text("row") + s.text("number") } })
        tickets.forEach { ticket ->
            assertEquals("VALID", ticket.text("status"))
            assertEquals("Sala 1", ticket.text("hallName"))
            assertEquals(MOVIE_TITLE, ticket.text("movieTitle"))
            assertEquals(MOVIE_POSTER_URL, ticket.text("posterUrl"))
            assertEquals("OCINE Premium 7 Palmas", ticket.text("cinemaName"))
            assertEquals(startsAt, ticket.text("startsAt"))
            assertFalse("usedAt" in ticket)
            assertEquals(UUID.fromString(ticket.text("id")), qrCodes.verify(ticket.text("qrCode")))
        }
        assertEquals(BookingStatus.PAID, bookingStatus(booking))
        assertEquals(2, ticketsOf(booking))
        assertEquals(listOf("SOLD", "SOLD"), statusOf(customer, showtime, seats))
    }

    @Test
    fun `paying again returns the same purchase with the current ticket status`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val booking = book(customer, showtime, listOf(seatId("A", 1), seatId("A", 2)))
        val first = pay(customer, booking).bodyAsText()

        val second = pay(customer, booking)

        assertEquals(HttpStatusCode.OK, second.status)
        assertEquals(first, second.bodyAsText())
        assertEquals(2, ticketsOf(booking))

        val firstTicket = Json.parseToJsonElement(first).jsonObject.getValue("tickets").jsonArray.first().jsonObject
        markTicketUsed(UUID.fromString(firstTicket.text("id")), customer.id, clock.instant())
        val tickets = pay(customer, booking).json().getValue("tickets").jsonArray.map { it.jsonObject }
        assertEquals(listOf("USED", "VALID"), tickets.map { it.text("status") })
        assertEquals(clock.instant(), Instant.parse(tickets.first().text("usedAt")))
        assertEquals(firstTicket.text("qrCode"), tickets.first().text("qrCode"))
    }

    @Test
    fun `an expired booking cannot be paid, before and after the cleanup`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val seat = seatId("A", 1)
        val booking = book(customer, showtime, listOf(seat))
        clock.advance(BOOKING_HOLD)   // justo en expiresAt: ya ha caducado

        assertExpired(pay(customer, booking))
        assertEquals(0, ticketsOf(booking))
        assertEquals(listOf("AVAILABLE"), statusOf(customer, showtime, listOf(seat)))

        BookingFixtures.bookingService(clock).releaseExpired()
        assertExpired(pay(customer, booking))
        assertEquals(BookingStatus.EXPIRED, bookingStatus(booking))
    }

    @Test
    fun `a cancelled booking cannot be paid`() = withShowtime { _, showtime ->
        val customer = registerCustomer(client)
        val cancelled = book(customer, showtime, listOf(seatId("A", 1)))
        client.delete("/api/v1/bookings/$cancelled") { bearerAuth(customer.token) }
        val replaced = book(customer, showtime, listOf(seatId("B", 1)))
        book(customer, showtime, listOf(seatId("C", 1)))   // cancela la anterior

        assertExpired(pay(customer, cancelled))
        assertExpired(pay(customer, replaced))
        assertEquals(0, ticketsOf(cancelled) + ticketsOf(replaced))
    }

    @Test
    fun `another customer's booking or an unknown id is not found`() = withShowtime { _, showtime ->
        val owner = registerCustomer(client)
        val booking = book(owner, showtime, listOf(seatId("A", 1)))
        val stranger = registerCustomer(client)

        listOf(booking, UUID.randomUUID(), "1-1-1-1-1", "abc").forEach { id ->
            val response = pay(stranger, id)
            assertEquals(HttpStatusCode.NotFound, response.status, "id «$id»")
            assertContains(response.bodyAsText(), ProblemTypes.NOT_FOUND)
        }
        assertEquals(BookingStatus.PENDING, bookingStatus(booking))
        assertEquals(0, ticketsOf(booking))
    }

    @Test
    fun `a valid booking can be paid after its showtime has started`() =
        withShowtime(startsIn = Duration.ofMinutes(2)) { clock, showtime ->
            val customer = registerCustomer(client)
            val booking = book(customer, showtime, listOf(seatId("A", 1)))
            clock.advance(Duration.ofMinutes(3))

            assertEquals(HttpStatusCode.Created, pay(customer, booking).status)
        }

    @Test
    fun `a paid booking is returned again after the 8 minutes`() = withShowtime { clock, showtime ->
        val customer = registerCustomer(client)
        val booking = book(customer, showtime, listOf(seatId("A", 1)))
        val first = pay(customer, booking).bodyAsText()
        clock.advance(BOOKING_HOLD.plusMinutes(1))

        val again = pay(customer, booking)

        assertEquals(HttpStatusCode.OK, again.status)
        assertEquals(first, again.bodyAsText())
    }

    /** Escenario 8 y RNF-05: ni la clave, ni los QR, ni el token aparecen en el registro durante un pago. */
    @Test
    fun `paying writes neither the QR key, nor the QR codes, nor the token to the log`() {
        lateinit var customer: Customer
        lateinit var qrCodesInResponse: List<String>
        val logs = captureLogs(Logger.ROOT_LOGGER_NAME) {
            withShowtime { _, showtime ->
                customer = registerCustomer(client)
                val booking = book(customer, showtime, listOf(seatId("A", 1), seatId("A", 2)))
                val purchase = pay(customer, booking).json()
                pay(customer, booking)
                qrCodesInResponse = purchase.getValue("tickets").jsonArray.map { it.jsonObject.text("qrCode") }
            }
        }.flatMap { listOfNotNull(it.formattedMessage, it.throwableProxy?.message) }

        assertTrue(logs.isNotEmpty(), "el registro de peticiones tiene que haber escrito algo")
        for (secret in listOf(TEST_QR_SECRET, customer.token) + qrCodesInResponse) {
            assertTrue(logs.none { secret in it }, "aparece en el registro: $secret")
        }
    }
}
