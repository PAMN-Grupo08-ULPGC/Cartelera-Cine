package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.TEST_QR_SECRET
import es.ulpgc.pamn.carteleracine.backend.support.TicketPurchaseFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import java.time.Instant
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MyTicketsTest {

    private suspend fun ApplicationTestBuilder.upcoming(token: String): List<TicketResponse> {
        val response = client.get("/api/v1/me/tickets") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, response.status)
        return AppJson.decodeFromString(response.bodyAsText())
    }

    @Test
    fun `upcoming lists tickets ordered and signed`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(customer.id, TicketPurchaseFixtures.hourOffset(10))
        TicketPurchaseFixtures.givenPurchase(customer.id, TicketPurchaseFixtures.hourOffset(5))

        val tickets = upcoming(customer.token)

        assertEquals(4, tickets.size)
        assertEquals(tickets.sortedBy { it.startsAt }, tickets)
        val signer = QrCodeSigner(TEST_QR_SECRET)
        tickets.forEach { assertEquals(UUID.fromString(it.id), signer.verify(it.qrCode)) }
    }

    @Test
    fun `a finished session is not listed`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(customer.id, TicketPurchaseFixtures.hourOffset(-720))
        TicketPurchaseFixtures.givenPurchase(customer.id, TicketPurchaseFixtures.hourOffset(5))

        assertEquals(2, upcoming(customer.token).size)
    }

    @Test
    fun `a used ticket is still listed as used`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(
            customer.id,
            TicketPurchaseFixtures.hourOffset(5),
            usedAt = Instant.parse("2026-12-01T09:00:00Z"),
        )

        val tickets = upcoming(customer.token)

        assertEquals(2, tickets.size)
        assertTrue(tickets.all { it.status == TicketStatus.USED && it.usedAt != null })
    }

    @Test
    fun `a customer without tickets gets an empty list`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        assertEquals(emptyList(), upcoming(customer.token))
    }

    @Test
    fun `a customer does not see other customers tickets`() = testApp {
        val first = BookingFixtures.registerCustomer(client)
        val second = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(first.id, TicketPurchaseFixtures.hourOffset(5))
        TicketPurchaseFixtures.givenPurchase(second.id, TicketPurchaseFixtures.hourOffset(6))

        assertEquals(2, upcoming(first.token).size)
        assertEquals(2, upcoming(second.token).size)
        assertTrue(upcoming(first.token).map { it.id } != upcoming(second.token).map { it.id })
    }
}
