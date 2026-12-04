package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.Customer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingsHoldingSeat
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.quickCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.ticketsOf
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.delete
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenarios 6 y 7 de la spec 004 (RNF-03): el pago, la cancelación y la limpieza nunca se pisan. */
class ConcurrentPaymentTest {

    private suspend fun ApplicationTestBuilder.pay(customer: Customer, bookingId: UUID): HttpResponse =
        client.post("/api/v1/bookings/$bookingId/payment") { bearerAuth(customer.token) }

    private data class Pending(val customer: Customer, val booking: UUID, val showtime: UUID, val seats: List<UUID>) {
        /** Ningún asiento de la reserva sigue en booking_seats: quedaron libres. */
        fun seatsAreFree() = seats.all { bookingsHoldingSeat(showtime, it).isEmpty() }
    }

    /** Una sesión nueva por ronda y una reserva sin pagar de dos asientos de la fila A. */
    private suspend fun pendingBooking(clock: TestClock, round: Int): Pending {
        val showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)).plusSeconds(round.toLong()))
        val customer = quickCustomer(clock)
        val seats = listOf(seatId("A", 1), seatId("A", 2))
        val booking = insertBooking(customer.id, showtime, seats, BookingStatus.PENDING, clock.instant().plus(BOOKING_HOLD))
        return Pending(customer, booking, showtime, seats)
    }

    @Test
    fun `simultaneous payments of one booking create its tickets once`() {
        val clock = BookingFixtures.newClock()
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE) {
                startApplication()
                repeat(ROUNDS) { round ->
                    val (customer, booking) = pendingBooking(clock, round)

                    val responses = coroutineScope {
                        List(PAYERS) { async { pay(customer, booking).let { it.status to it.bodyAsText() } } }.awaitAll()
                    }

                    val statuses = responses.groupingBy { it.first }.eachCount()
                    assertEquals(mapOf(HttpStatusCode.Created to 1, HttpStatusCode.OK to PAYERS - 1), statuses)
                    assertEquals(1, responses.map { it.second }.distinct().size, "todas las respuestas son la misma compra")
                    assertEquals(2, ticketsOf(booking))
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)   // ni excepciones SQL ni reintentos de Exposed
    }

    @Test
    fun `paying and cancelling at once leave a coherent booking`() {
        val clock = BookingFixtures.newClock()
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE) {
                startApplication()
                repeat(ROUNDS * 2) { round ->
                    val pending = pendingBooking(clock, round)
                    val (customer, booking) = pending

                    val (payStatus, cancelStatus) = coroutineScope {
                        val payment = async { pay(customer, booking).status }
                        val cancellation = async { client.delete("/api/v1/bookings/$booking") { bearerAuth(customer.token) }.status }
                        payment.await() to cancellation.await()
                    }

                    when (bookingStatus(booking)) {
                        BookingStatus.PAID -> {
                            assertEquals(HttpStatusCode.Created to HttpStatusCode.Conflict, payStatus to cancelStatus)
                            assertEquals(2, ticketsOf(booking))
                        }
                        BookingStatus.CANCELLED -> {
                            assertEquals(HttpStatusCode.Gone to HttpStatusCode.NoContent, payStatus to cancelStatus)
                            assertEquals(0, ticketsOf(booking))
                            assertTrue(pending.seatsAreFree())
                        }
                        else -> error("estado inesperado: pago $payStatus, cancelación $cancelStatus")
                    }
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)
    }

    /**
     * Con un único reloj no hay carrera: si el pago ve la reserva vigente, la limpieza también. La limpieza usa un
     * reloj ya en expiresAt, como si la tarea pasara justo un instante después de que el cliente pulse «Pagar».
     */
    @Test
    fun `paying and the cleanup at once leave a coherent booking`() {
        val clock = BookingFixtures.newClock()
        val cleanupClock = TestClock(clock.instant().plus(BOOKING_HOLD))
        val cleanup = BookingFixtures.bookingService(cleanupClock)
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE) {
                startApplication()
                repeat(ROUNDS * 2) { round ->
                    val pending = pendingBooking(clock, round)
                    val (customer, booking) = pending

                    val payStatus = coroutineScope {
                        val payment = async { pay(customer, booking).status }
                        async { cleanup.releaseExpired() }.await()
                        payment.await()
                    }

                    when (bookingStatus(booking)) {
                        BookingStatus.PAID -> {
                            assertEquals(HttpStatusCode.Created, payStatus)
                            assertEquals(2, ticketsOf(booking))
                        }
                        BookingStatus.EXPIRED -> {
                            assertEquals(HttpStatusCode.Gone, payStatus)
                            assertEquals(0, ticketsOf(booking))
                            assertTrue(pending.seatsAreFree())
                        }
                        else -> error("estado inesperado: pago $payStatus")
                    }
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)
    }

    private companion object {
        const val ROUNDS = 5
        const val PAYERS = 10
        const val POOL_SIZE = 10
    }
}
