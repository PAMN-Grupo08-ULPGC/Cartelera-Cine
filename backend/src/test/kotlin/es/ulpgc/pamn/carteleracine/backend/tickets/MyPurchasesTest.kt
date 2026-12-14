package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.errors.AppJson
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.TicketPurchaseFixtures
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MyPurchasesTest {

    private suspend fun ApplicationTestBuilder.purchases(token: String): List<PurchaseResponse> {
        val response = client.get("/api/v1/me/purchases") { bearerAuth(token) }
        assertEquals(HttpStatusCode.OK, response.status)
        return AppJson.decodeFromString(response.bodyAsText())
    }

    @Test
    fun `purchases are ordered from the most recent and carry their tickets`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(
            customer.id, TicketPurchaseFixtures.hourOffset(5), paidAt = Instant.parse("2026-12-01T09:00:00Z"),
        )
        TicketPurchaseFixtures.givenPurchase(
            customer.id, TicketPurchaseFixtures.hourOffset(6), paidAt = Instant.parse("2026-12-01T08:00:00Z"),
        )

        val purchases = purchases(customer.token)

        assertEquals(2, purchases.size)
        assertEquals(purchases.sortedByDescending { it.purchasedAt }, purchases)
        assertTrue(purchases.all { it.tickets.size == 2 && it.totalCents > 0 })
    }

    @Test
    fun `unpaid and cancelled bookings are not in the history`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        TicketPurchaseFixtures.givenPurchase(customer.id, TicketPurchaseFixtures.hourOffset(5))
        TicketPurchaseFixtures.givenPurchase(
            customer.id, TicketPurchaseFixtures.hourOffset(6), status = BookingStatus.PENDING,
        )
        TicketPurchaseFixtures.givenPurchase(
            customer.id, TicketPurchaseFixtures.hourOffset(7), status = BookingStatus.CANCELLED,
        )

        assertEquals(1, purchases(customer.token).size)
    }

    @Test
    fun `a customer without purchases gets an empty list`() = testApp {
        val customer = BookingFixtures.registerCustomer(client)
        assertEquals(emptyList(), purchases(customer.token))
    }
}
