package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import es.ulpgc.pamn.carteleracine.backend.support.TicketPurchaseFixtures
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import java.time.Duration
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class ValidateTicketTest {

    private companion object {
        /** El reloj por defecto de los tests (TestClock). */
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")

        /** Duración de la película del cine de prueba (MiniCinemaFixtures). */
        val MOVIE_DURATION: Duration = Duration.ofMinutes(100)
    }

    private val signer = QrCodeSigner(TEST_QR_SECRET)

    /** Compra con sesión que empieza en NOW + [startOffset]; devuelve el QR y el id de la entrada. */
    private suspend fun ApplicationTestBuilder.ticketAt(
        startOffset: Duration,
        usedAt: Instant? = null,
    ): Pair<String, UUID> {
        val customer = BookingFixtures.registerCustomer(client)
        val bookingId = TicketPurchaseFixtures.givenPurchase(
            customer.id, NOW.plus(startOffset), usedAt = usedAt,
        )
        val ticketId = ValidationFixtures.ticketIdsOf(bookingId).first()
        return signer.sign(ticketId) to ticketId
    }

    private suspend fun ApplicationTestBuilder.validate(qrCode: String, token: String): HttpResponse =
        client.post("/api/v1/ticket-validations") {
            bearerAuth(token)
            contentType(ContentType.Application.Json)
            setBody("""{"qrCode":"$qrCode"}""")
        }

    @Test
    fun `a valid ticket is accepted and marked as used`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (qr, ticketId) = ticketAt(Duration.ofMinutes(10))
        val response = validate(qr, worker.token)
        assertEquals(HttpStatusCode.Created, response.status)
        val validation = AppJson.decodeFromString<TicketValidationResponse>(response.bodyAsText())
        assertEquals(ticketId.toString(), validation.ticketId)
        assertEquals("Película de prueba", validation.movieTitle)
        assertEquals("A", validation.seat.row)
        assertEquals(NOW, ValidationFixtures.usedAtOf(ticketId))
        assertEquals(worker.userId, ValidationFixtures.validatedByOf(ticketId))
    }

    @Test
    fun `the window starts exactly 30 minutes before`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (onTime, _) = ticketAt(Duration.ofMinutes(30))
        assertEquals(HttpStatusCode.Created, validate(onTime, worker.token).status)
        val (tooEarly, _) = ticketAt(Duration.ofMinutes(31))
        assertEquals(HttpStatusCode.Conflict, validate(tooEarly, worker.token).status)
    }

    @Test
    fun `the window ends exactly at the end of the movie`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (atTheEnd, _) = ticketAt(MOVIE_DURATION.negated())
        assertEquals(HttpStatusCode.Created, validate(atTheEnd, worker.token).status)
        val (afterTheEnd, _) = ticketAt(MOVIE_DURATION.negated().minusMinutes(1))
        assertEquals(HttpStatusCode.Conflict, validate(afterTheEnd, worker.token).status)
    }
}
