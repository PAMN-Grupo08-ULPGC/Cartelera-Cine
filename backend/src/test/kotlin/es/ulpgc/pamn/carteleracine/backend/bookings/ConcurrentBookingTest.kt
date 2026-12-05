package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingsHoldingSeat
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.quickCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.time.Duration
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Escenario 4 (RNF-03, CP-05 en el servidor): muchos clientes piden el mismo asiento en el mismo instante. */
class ConcurrentBookingTest {

    private data class Attempt(val status: HttpStatusCode, val body: String)

    @Test
    fun `fifty simultaneous bookings of one seat give exactly one booking`() {
        val clock = BookingFixtures.newClock()
        lateinit var showtime: UUID
        lateinit var seat: UUID
        lateinit var attempts: List<Attempt>

        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE) {
                startApplication()
                showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)))
                seat = seatId("A", 1)
                // Clientes registrados antes: así el hash de las contraseñas no escalona las reservas
                val customers = List(CUSTOMERS) { registerCustomer(client) }

                attempts = coroutineScope {
                    customers.map { customer ->
                        async {
                            val response = client.post("/api/v1/bookings") {
                                bearerAuth(customer.token)
                                contentType(ContentType.Application.Json)
                                setBody("""{"showtimeId":"$showtime","seatIds":["$seat"]}""")
                            }
                            Attempt(response.status, response.bodyAsText())
                        }
                    }.awaitAll()
                }
            }
        }

        val created = attempts.filter { it.status == HttpStatusCode.Created }
        val rejected = attempts.filter { it.status == HttpStatusCode.Conflict }
        assertEquals(1, created.size, "estados: ${attempts.groupingBy { it.status }.eachCount()}")
        assertEquals(CUSTOMERS - 1, rejected.size)
        assertTrue(rejected.all { SEATS_UNAVAILABLE in it.body })
        val winner = Json.parseToJsonElement(created.single().body).jsonObject.getValue("id").jsonPrimitive.content
        assertEquals(listOf(UUID.fromString(winner)), bookingsHoldingSeat(showtime, seat))
        // El conflicto lo resuelve ON CONFLICT DO NOTHING: ninguna excepción SQL ni reintento de Exposed
        assertEquals(emptyList(), failedAttempts)
    }

    /**
     * Clientes que se intercambian los asientos a la vez: cada uno borra el asiento de su reserva anterior e
     * inserta el del otro. Sin poner en fila las reservas de la sesión, cada uno podía esperar al otro.
     */
    @Test
    fun `customers swapping their seats at once never deadlock`() {
        val clock = BookingFixtures.newClock()
        val failedAttempts = failedTransactionAttempts {
            testApp(clock, databasePoolSize = POOL_SIZE) {
                startApplication()
                repeat(SWAP_ROUNDS) { round ->
                    val showtime = createShowtime(clock.instant().plus(Duration.ofHours(2)).plusSeconds(round.toLong()))
                    val holdUntil = clock.instant().plus(BOOKING_HOLD)
                    val swaps = (1..SWAP_PAIRS).flatMap { number ->
                        val (first, second) = seatId("F", number) to seatId("G", number)
                        val (ana, luis) = quickCustomer(clock) to quickCustomer(clock)
                        insertBooking(ana.id, showtime, listOf(first), BookingStatus.PENDING, holdUntil)
                        insertBooking(luis.id, showtime, listOf(second), BookingStatus.PENDING, holdUntil)
                        listOf(ana to second, luis to first)
                    }

                    val statuses = coroutineScope {
                        swaps.map { (customer, seat) ->
                            async {
                                client.post("/api/v1/bookings") {
                                    bearerAuth(customer.token)
                                    contentType(ContentType.Application.Json)
                                    setBody("""{"showtimeId":"$showtime","seatIds":["$seat"]}""")
                                }.status
                            }
                        }.awaitAll()
                    }

                    assertTrue(statuses.all { it == HttpStatusCode.Created || it == HttpStatusCode.Conflict }, "$statuses")
                }
            }
        }
        assertEquals(emptyList(), failedAttempts)   // ni bloqueos mutuos ni reintentos de Exposed
    }

    private companion object {
        const val CUSTOMERS = 50
        const val POOL_SIZE = 10
        const val SWAP_ROUNDS = 5
        const val SWAP_PAIRS = 10
    }
}
