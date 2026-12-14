package es.ulpgc.pamn.carteleracine.backend.tickets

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
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TicketValidationRejectionsTest {

    private companion object {
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")
    }

    private val signer = QrCodeSigner(TEST_QR_SECRET)

    private suspend fun ApplicationTestBuilder.ticketAt(startOffset: Duration): Pair<String, UUID> {
        val customer = BookingFixtures.registerCustomer(client)
        val bookingId = TicketPurchaseFixtures.givenPurchase(customer.id, NOW.plus(startOffset))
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
    fun `an already used ticket is rejected with its first use`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (qr, ticketId) = ticketAt(Duration.ofMinutes(10))
        assertEquals(HttpStatusCode.Created, validate(qr, worker.token).status)
        val response = validate(qr, worker.token)
        assertEquals(HttpStatusCode.Conflict, response.status)
        assertTrue("\"firstUsedAt\":\"$NOW\"" in response.bodyAsText())
        assertEquals(NOW, ValidationFixtures.usedAtOf(ticketId))   // no se reescribe
    }

    @Test
    fun `a session outside the window is rejected with its start`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (qr, ticketId) = ticketAt(Duration.ofHours(2))
        val response = validate(qr, worker.token)
        assertEquals(HttpStatusCode.Conflict, response.status)
        assertTrue("\"showtimeStartsAt\":\"${NOW.plus(Duration.ofHours(2))}\"" in response.bodyAsText())
        assertNull(ValidationFixtures.usedAtOf(ticketId))   // sigue sin usar
    }

    @Test
    fun `a finished session is rejected`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (qr, _) = ticketAt(Duration.ofHours(-3))
        assertEquals(HttpStatusCode.Conflict, validate(qr, worker.token).status)
    }

    @Test
    fun `a tampered or unknown qr is invalid`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val (qr, _) = ticketAt(Duration.ofMinutes(10))
        val tampered = qr.dropLast(1) + if (qr.last() == 'A') 'B' else 'A'
        assertEquals(HttpStatusCode.UnprocessableEntity, validate(tampered, worker.token).status)
        assertEquals(HttpStatusCode.UnprocessableEntity, validate("esto-no-es-un-qr", worker.token).status)
        val unknown = signer.sign(UUID.randomUUID())
        assertEquals(HttpStatusCode.UnprocessableEntity, validate(unknown, worker.token).status)
    }

    @Test
    fun `a blank qr is a bad request`() = testApp {
        val worker = ValidationFixtures.worker(client)
        assertEquals(HttpStatusCode.BadRequest, validate(" ", worker.token).status)
    }
}
