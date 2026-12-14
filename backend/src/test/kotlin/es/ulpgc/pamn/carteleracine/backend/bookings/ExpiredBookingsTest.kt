package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.Customer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingService
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingStatus
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.bookingsHoldingSeat
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.createShowtime
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.insertBooking
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.quickCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.registerCustomer
import es.ulpgc.pamn.carteleracine.backend.support.BookingFixtures.seatId
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.captureLogs
import es.ulpgc.pamn.carteleracine.backend.support.failedTransactionAttempts
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.sql.Connection
import java.sql.DriverManager
import java.time.Duration
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Escenario 8 y RF-11: las reservas sin pagar caducan a los 8 minutos y la limpieza suelta sus asientos. */
class ExpiredBookingsTest {

    private suspend fun ApplicationTestBuilder.book(customer: Customer, showtime: UUID, seat: UUID): HttpResponse =
        client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody("""{"showtimeId":"$showtime","seatIds":["$seat"]}""")
        }

    private suspend fun ApplicationTestBuilder.bookSeats(customer: Customer, showtime: UUID, seats: List<UUID>): HttpResponse =
        client.post("/api/v1/bookings") {
            bearerAuth(customer.token)
            contentType(ContentType.Application.Json)
            setBody("""{"showtimeId":"$showtime","seatIds":[${seats.joinToString { "\"$it\"" }}]}""")
        }

    private suspend fun HttpResponse.id(): UUID =
        UUID.fromString(Json.parseToJsonElement(bodyAsText()).jsonObject.getValue("id").jsonPrimitive.content)

    private suspend fun ApplicationTestBuilder.statusOf(customer: Customer, showtime: UUID, seat: UUID): String =
        Json.parseToJsonElement(client.get("/api/v1/showtimes/$showtime/seats") { bearerAuth(customer.token) }.bodyAsText())
            .jsonObject.getValue("seats").jsonArray.map { it.jsonObject }
            .single { it.getValue("id").jsonPrimitive.content == seat.toString() }
            .getValue("status").jsonPrimitive.content

    private fun withShowtime(poolSize: Int = 2, block: suspend ApplicationTestBuilder.(TestClock, UUID) -> Unit) {
        val clock = BookingFixtures.newClock()
        testApp(clock, databasePoolSize = poolSize) {
            startApplication()
            block(clock, createShowtime(clock.instant().plus(Duration.ofHours(2))))
        }
    }

    @Test
    fun `after 8 minutes the seat is free and the cleanup expires the booking`() = withShowtime { clock, showtime ->
        val (a1, a2) = listOf(seatId("A", 1), seatId("A", 2))
        val first = book(registerCustomer(client), showtime, a1).id()
        val second = book(registerCustomer(client), showtime, a2).id()

        clock.advance(BOOKING_HOLD)
        val other = registerCustomer(client)

        assertEquals("AVAILABLE", statusOf(other, showtime, a1))   // sin esperar a la limpieza
        assertEquals(HttpStatusCode.Created, book(other, showtime, a1).status)
        assertEquals(BookingStatus.EXPIRED, bookingStatus(first))

        bookingService(clock).releaseExpired()
        assertEquals(BookingStatus.EXPIRED, bookingStatus(second))
        assertEquals(emptyList(), bookingsHoldingSeat(showtime, a2))
    }

    @Test
    fun `the cleanup only touches unpaid bookings that have expired`() = withShowtime { clock, showtime ->
        val now = clock.instant()
        val seats = (1..4).map { seatId("B", it) }
        val customers = List(4) { registerCustomer(client).id }
        val valid = insertBooking(customers[0], showtime, listOf(seats[0]), BookingStatus.PENDING, now.plusSeconds(1))
        val expired = insertBooking(customers[1], showtime, listOf(seats[1]), BookingStatus.PENDING, now)
        val paid = insertBooking(customers[2], showtime, listOf(seats[2]), BookingStatus.PAID, now.minusSeconds(60))
        val cancelled = insertBooking(customers[3], showtime, emptyList(), BookingStatus.CANCELLED, now.minusSeconds(60))

        bookingService(clock).releaseExpired()

        assertEquals(
            listOf(BookingStatus.PENDING, BookingStatus.EXPIRED, BookingStatus.PAID, BookingStatus.CANCELLED),
            listOf(valid, expired, paid, cancelled).map { bookingStatus(it) },
        )
        assertEquals(listOf(listOf(valid), emptyList(), listOf(paid)), seats.take(3).map { bookingsHoldingSeat(showtime, it) })
    }

    @Test
    fun `cleanup and new bookings of the same seats at once never fail`() {
        val failedAttempts = failedTransactionAttempts {
            withShowtime(poolSize = POOL_SIZE) { clock, showtime ->
                val seats = (1..SIMULTANEOUS_SEATS).map { seatId("C", it) }
                seats.forEach { seat ->
                    insertBooking(registerCustomer(client).id, showtime, listOf(seat), BookingStatus.PENDING, clock.instant())
                }
                val newCustomers = List(SIMULTANEOUS_SEATS) { registerCustomer(client) }
                val cleanup = bookingService(clock)

                val statuses = coroutineScope {
                    val cleanupPass = async { cleanup.releaseExpired(); HttpStatusCode.OK }
                    val bookings = newCustomers.zip(seats).map { (customer, seat) -> async { book(customer, showtime, seat).status } }
                    (bookings + cleanupPass).awaitAll()
                }

                assertEquals(List(SIMULTANEOUS_SEATS) { HttpStatusCode.Created } + HttpStatusCode.OK, statuses)
                seats.forEach { assertEquals(1, bookingsHoldingSeat(showtime, it).size) }
            }
        }
        assertEquals(emptyList(), failedAttempts)   // ni bloqueos mutuos ni reintentos de Exposed
    }

    /** Transacción aparte que bloquea la reserva hasta que se confirma, para fijar quién espera a quién. */
    private fun lockBooking(bookingId: UUID): Connection =
        DriverManager.getConnection(TestDatabase.url, TestDatabase.user, TestDatabase.password).apply {
            autoCommit = false
            prepareStatement("SELECT id FROM bookings WHERE id = ? FOR UPDATE").use {
                it.setObject(1, bookingId)
                it.executeQuery().close()
            }
        }

    /** Espera a que haya [count] transacciones esperando un bloqueo en PostgreSQL. */
    private suspend fun waitForLockWaiters(count: Int) = withTimeout(10.seconds) {
        while (TestDatabase.queryOne(TestDatabase.url, LOCK_WAITERS_SQL).toInt() < count) delay(10.milliseconds)
    }

    /**
     * El cruce que señaló el Revisor, forzado paso a paso. La reserva caducada ajena tiene un id menor que la
     * anterior del cliente. Una transacción auxiliar bloquea la anterior; la reserva nueva se pone en cola por ella
     * y después la limpieza, que ya tiene bloqueada la ajena (la recorre antes). Al soltar la auxiliar, la reserva
     * nueva necesita la ajena y la limpieza la anterior: sin bloquear las dos por id, se esperan en círculo.
     */
    @Test
    fun `a booking that closes several bookings never deadlocks with the cleanup`() {
        val failedAttempts = failedTransactionAttempts {
            withShowtime(poolSize = POOL_SIZE) { clock, showtime ->
                val now = clock.instant()
                val requested = seatId("E", 1)
                // PostgreSQL ordena los UUID como su texto: la ajena va siempre antes que la anterior del cliente
                val (foreignId, previousId) = List(2) { UUID.randomUUID() }.sortedBy { it.toString() }
                insertBooking(quickCustomer(clock).id, showtime, listOf(requested), BookingStatus.PENDING, now, foreignId)
                val customer = quickCustomer(clock)
                val previous = insertBooking(customer.id, showtime, listOf(seatId("D", 1)), BookingStatus.PENDING, now, previousId)

                val lockHolder = lockBooking(previous)
                coroutineScope {
                    val booking = async { bookSeats(customer, showtime, listOf(requested)).status }
                    waitForLockWaiters(1)
                    val cleanupPass = async { bookingService(clock).releaseExpired() }
                    waitForLockWaiters(2)
                    lockHolder.use { it.commit() }

                    assertEquals(HttpStatusCode.Created, booking.await())
                    cleanupPass.await()
                }
                assertEquals(1, bookingsHoldingSeat(showtime, requested).size)
            }
        }
        assertEquals(emptyList(), failedAttempts)   // ni bloqueos mutuos ni reintentos de Exposed
    }

    @Test
    fun `the periodic job keeps running after a failed pass`() {
        val passes = AtomicInteger()
        val logs = captureLogs("ExpiredBookingsJob") {
            runBlocking {
                val job = launchExpiredBookingsJob(10.milliseconds) {
                    if (passes.incrementAndGet() == 1) error("fallo simulado") else 0
                }
                withTimeout(5.seconds) { while (passes.get() < 3) delay(5.milliseconds) }
                job.cancelAndJoin()
            }
        }
        assertTrue(passes.get() >= 3)
        assertTrue(logs.any { it.level.toString() == "ERROR" && it.throwableProxy?.message == "fallo simulado" })
    }

    private companion object {
        const val POOL_SIZE = 10
        const val SIMULTANEOUS_SEATS = 10
        const val LOCK_WAITERS_SQL =
            "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()"
    }
}
