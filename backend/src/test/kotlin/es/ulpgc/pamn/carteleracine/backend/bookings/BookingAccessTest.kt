package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.errors.ProblemTypes
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.quickCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.sessionFor
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.ticketsOf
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
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** Escenario 12 de la spec 003 y 9 de la 004: solo los clientes usan el mapa, la reserva, la cancelación y el pago. */
class BookingAccessTest {

    @Test
    fun `booking routes reject guests with 401 and other roles with 403`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)))
            val routes: List<suspend ApplicationTestBuilder.(String?) -> HttpResponse> = listOf(
                { token -> client.get("/api/v1/showtimes/$showtime/seats") { token?.let { bearerAuth(it) } } },
                { token ->
                    client.post("/api/v1/bookings") {
                        token?.let { bearerAuth(it) }
                        contentType(ContentType.Application.Json)
                        setBody("""{"showtimeId":"$showtime","seatIds":["${seatId("A", 1)}"]}""")
                    }
                },
                { token -> client.delete("/api/v1/bookings/${UUID.randomUUID()}") { token?.let { bearerAuth(it) } } },
                { token -> client.post("/api/v1/bookings/${UUID.randomUUID()}/payment") { token?.let { bearerAuth(it) } } },
            )
            val expected = listOf(
                null to (HttpStatusCode.Unauthorized to ProblemTypes.UNAUTHENTICATED),
                sessionFor(Role.WORKER, clock) to (HttpStatusCode.Forbidden to ProblemTypes.FORBIDDEN),
                sessionFor(Role.ADMIN, clock) to (HttpStatusCode.Forbidden to ProblemTypes.FORBIDDEN),
            )

            routes.forEachIndexed { index, call ->
                expected.forEach { (token, outcome) ->
                    val response = call(token)
                    assertEquals(outcome.first, response.status, "ruta $index, ${if (token == null) "sin token" else "otro rol"}")
                    assertContains(response.bodyAsText(), outcome.second)
                }
            }
        }
    }

    @Test
    fun `a real booking stays unpaid when guests or other roles try to pay it`() {
        val clock = BookingFixtures.newClock()
        testApp(clock) {
            startApplication()
            val showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)))
            val owner = quickCustomer(clock)
            val booking = insertBooking(owner.id, showtime, listOf(seatId("A", 1)), BookingStatus.PENDING, clock.instant().plus(BOOKING_HOLD))
            val attempts = listOf(
                null to HttpStatusCode.Unauthorized,
                sessionFor(Role.WORKER, clock) to HttpStatusCode.Forbidden,
                sessionFor(Role.ADMIN, clock) to HttpStatusCode.Forbidden,
            )

            attempts.forEach { (token, expected) ->
                val response = client.post("/api/v1/bookings/$booking/payment") { token?.let { bearerAuth(it) } }
                assertEquals(expected, response.status)
            }

            assertEquals(BookingStatus.PENDING, bookingStatus(booking))
            assertEquals(0, ticketsOf(booking))
        }
    }
}
