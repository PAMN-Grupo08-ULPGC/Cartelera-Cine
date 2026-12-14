package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import es.ulpgc.pamn.carteleracine.backend.support.TicketPurchaseFixtures
import es.ulpgc.pamn.carteleracine.backend.support.ValidationFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals

class ConcurrentValidationTest {

    @Test
    fun `two validations at once only win once`() = testApp {
        val worker = ValidationFixtures.worker(client)
        val customer = BookingFixtures.registerCustomer(client)
        val bookingId = TicketPurchaseFixtures.givenPurchase(
            customer.id, Instant.parse("2026-12-01T10:10:00Z"),
        )
        val qr = QrCodeSigner(TEST_QR_SECRET).sign(ValidationFixtures.ticketIdsOf(bookingId).first())
        val statuses = coroutineScope {
            List(2) {
                async {
                    client.post("/api/v1/ticket-validations") {
                        bearerAuth(worker.token)
                        contentType(ContentType.Application.Json)
                        setBody("""{"qrCode":"$qr"}""")
                    }.status
                }
            }.awaitAll()
        }
        assertEquals(1, statuses.count { it == HttpStatusCode.Created }, "$statuses")
        assertEquals(1, statuses.count { it == HttpStatusCode.Conflict }, "$statuses")
    }
}
