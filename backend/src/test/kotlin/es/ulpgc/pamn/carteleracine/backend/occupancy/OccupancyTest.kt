package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.catalog.MiniCinemaFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import es.ulpgc.pamn.carteleracine.backend.support.TicketPurchaseFixtures
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import es.ulpgc.pamn.carteleracine.backend.tickets.QrCodeSigner
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class OccupancyTest {

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")
    }

    private val database by lazy {
        Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
    }

    private fun showtimeOf(bookingId: UUID): UUID = transaction(database) {
        BookingsTable.select(BookingsTable.showtimeId)
            .where { BookingsTable.id eq bookingId }
            .single()[BookingsTable.showtimeId]
    }

    private suspend fun ApplicationTestBuilder.occupancy(showtimeId: UUID): Occupancy {
        val worker = ValidationFixtures.worker(client)
        val response = client.get("/api/v1/showtimes/$showtimeId/occupancy") { bearerAuth(worker.token) }
        assertEquals(HttpStatusCode.OK, response.status)
        return AppJson.decodeFromString(response.bodyAsText())
    }

    @Test
    fun `counts sold tickets and validates those inside the window`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val customer = BookingFixtures.registerCustomer(client)
        val bookingId = TicketPurchaseFixtures.givenPurchase(customer.id, NOW.plus(Duration.ofMinutes(10)))
        val showtimeId = showtimeOf(bookingId)

        val before = occupancy(showtimeId)
        assertEquals(2, before.capacity)
        assertEquals(2, before.soldCount)
        assertEquals(0, before.validatedCount)

        val ticketId = ValidationFixtures.ticketIdsOf(bookingId).first()
        client.post("/api/v1/ticket-validations") {
            bearerAuth(worker.token)
            contentType(ContentType.Application.Json)
            setBody("""{"qrCode":"${QrCodeSigner(TEST_QR_SECRET).sign(ticketId)}"}""")
        }

        assertEquals(1, occupancy(showtimeId).validatedCount)
    }

    @Test
    fun `a validation after the window is not counted`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        val startsAt = NOW.plus(Duration.ofMinutes(10))
        val bookingId = TicketPurchaseFixtures.givenPurchase(
            customer.id, startsAt, usedAt = startsAt.plus(Duration.ofMinutes(101)),
        )
        val info = occupancy(showtimeOf(bookingId))
        assertEquals(2, info.soldCount)
        assertEquals(0, info.validatedCount)
    }

    @Test
    fun `unpaid bookings are not sold`() = testApp {
        val mini = MiniCinemaFixtures.create()
        val showtimeId = MiniCinemaFixtures.addShowtime(mini, NOW.plus(Duration.ofMinutes(10)))
        val customer = BookingFixtures.registerCustomer(client)
        BookingFixtures.insertBooking(
            customer.id, showtimeId, listOf(mini.seatIds.first()), BookingStatus.PENDING,
            expiresAt = NOW.plus(Duration.ofMinutes(18)),
        )

        val info = occupancy(showtimeId)
        assertEquals(0, info.soldCount)
        assertEquals(2, info.capacity)
    }

    @Test
    fun `an unknown showtime is not found`() = testApp {
        val worker = ValidationFixtures.worker(client)
        assertEquals(
            HttpStatusCode.NotFound,
            client.get("/api/v1/showtimes/${UUID.randomUUID()}/occupancy") { bearerAuth(worker.token) }.status,
        )
    }
}
