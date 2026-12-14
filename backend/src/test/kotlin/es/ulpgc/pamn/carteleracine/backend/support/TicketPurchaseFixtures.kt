package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.catalog.MiniCinemaFixtures
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketsTable
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/**
 * Compras con entradas para los tests de mis entradas. Cada compra usa un cine y una sala
 * propios, así la clave única (sala, hora) de las sesiones nunca choca con el seed ni entre tests.
 */
object TicketPurchaseFixtures {
    /** Instante del reloj por defecto de los tests (TestClock). */
    private val TEST_NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")
    private val WORKER: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000002")   // trabajador del seed
    private val database by lazy {
        Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
    }

    /** Hora futura (o pasada con horas negativas) respecto al reloj de los tests. */
    fun hourOffset(hours: Long): Instant = TEST_NOW.plus(Duration.ofHours(hours))

    /**
     * Compra con dos entradas. Para una compra pagada, [paidAt] es también la fecha de pago
     * y el orden del historial. Devuelve el id de la reserva.
     */
    fun givenPurchase(
        customerId: UUID,
        startsAt: Instant,
        paidAt: Instant = startsAt.minusSeconds(3600),
        usedAt: Instant? = null,
        status: BookingStatus = BookingStatus.PAID,
    ): UUID {
        val mini = MiniCinemaFixtures.create()
        val showtimeId = MiniCinemaFixtures.addShowtime(mini, startsAt)
        val bookingId = BookingFixtures.insertBooking(customerId, showtimeId, mini.seatIds, status, paidAt)
        transaction(database) {
            mini.seatIds.forEach { seat ->
                TicketsTable.insert {
                    it[TicketsTable.id] = UUID.randomUUID()
                    it[TicketsTable.bookingId] = bookingId
                    it[TicketsTable.showtimeId] = showtimeId
                    it[TicketsTable.seatId] = seat
                    it[TicketsTable.usedAt] = usedAt?.atOffset(UTC)
                    // El CHECK de V1 exige validador cuando hay used_at
                    it[TicketsTable.validatedBy] = if (usedAt != null) WORKER else null
                }
            }
        }
        return bookingId
    }
}
