package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import org.jetbrains.exposed.v1.jdbc.updateReturning
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Sesión con los datos de su sala que necesitan el mapa y la reserva. */
data class ShowtimeInfo(
    val id: UUID, val hallId: UUID, val hallName: String, val startsAt: Instant,
    val priceCents: Int, val gridRows: Int, val gridColumns: Int,
)

data class BookingState(val status: BookingStatus, val expiresAt: Instant)

/** Consultas de las reservas: se llaman dentro de la transacción que abre BookingService (ADR-016). */
class BookingRepository {

    fun findShowtime(showtimeId: UUID): ShowtimeInfo? =
        (ShowtimesTable innerJoin HallsTable).selectAll().where { ShowtimesTable.id eq showtimeId }
            .singleOrNull()
            ?.let {
                ShowtimeInfo(
                    it[ShowtimesTable.id], it[HallsTable.id], it[HallsTable.name],
                    it[ShowtimesTable.startsAt].toInstant(), it[ShowtimesTable.priceCents],
                    it[HallsTable.gridRows], it[HallsTable.gridColumns],
                )
            }

    /** Asientos de la sala ordenados por la cuadrícula, con su estado en la sesión a la hora [now] (RF-07). */
    fun seatMap(showtime: ShowtimeInfo, now: Instant): List<SeatResponse> {
        val takenSeats = (BookingSeatsTable innerJoin BookingsTable)
            .select(BookingSeatsTable.seatId, BookingsTable.status, BookingsTable.expiresAt)
            .where { BookingSeatsTable.showtimeId eq showtime.id }
            .associate {
                it[BookingSeatsTable.seatId] to
                    seatStatus(it[BookingsTable.status], it[BookingsTable.expiresAt].toInstant(), now)
            }
        return SeatsTable.selectAll().where { SeatsTable.hallId eq showtime.hallId }
            .orderBy(SeatsTable.gridRow to SortOrder.ASC, SeatsTable.gridColumn to SortOrder.ASC)
            .map {
                SeatResponse(
                    it[SeatsTable.id].toString(), it[SeatsTable.rowLabel], it[SeatsTable.number],
                    it[SeatsTable.gridRow], it[SeatsTable.gridColumn],
                    takenSeats[it[SeatsTable.id]] ?: SeatStatus.AVAILABLE,
                )
            }
    }

    /** Bloquea la fila del cliente hasta el final de la transacción: sus reservas simultáneas van en fila. */
    fun lockCustomer(customerId: UUID) {
        UsersTable.select(UsersTable.id).where { UsersTable.id eq customerId }.forUpdate().single()
    }

    fun countSeatsInHall(hallId: UUID, seatIds: List<UUID>): Int =
        SeatsTable.select(SeatsTable.id)
            .where { (SeatsTable.hallId eq hallId) and (SeatsTable.id inList seatIds) }
            .count().toInt()

    /** Paso 4: la reserva sin pagar anterior del cliente, si la hay, se cierra y suelta sus asientos. */
    fun releasePendingBookingOf(customerId: UUID, now: Instant) {
        BookingsTable.select(BookingsTable.id, BookingsTable.expiresAt)
            .where { (BookingsTable.customerId eq customerId) and (BookingsTable.status eq BookingStatus.PENDING) }
            .singleOrNull()
            ?.let { closePending(it[BookingsTable.id], it[BookingsTable.expiresAt].toInstant(), now) }
    }

    /** La reserva del cliente, bloqueada hasta el final de la transacción; null si no existe o es de otro. */
    fun findOwnBookingForUpdate(bookingId: UUID, customerId: UUID): BookingState? =
        BookingsTable.select(BookingsTable.status, BookingsTable.expiresAt)
            .where { (BookingsTable.id eq bookingId) and (BookingsTable.customerId eq customerId) }
            .forUpdate()
            .singleOrNull()
            ?.let { BookingState(it[BookingsTable.status], it[BookingsTable.expiresAt].toInstant()) }

    /** Cierra una reserva sin pagar: CANCELLED, o EXPIRED si ya había caducado, y suelta sus asientos. */
    fun closePending(bookingId: UUID, expiresAt: Instant, now: Instant) =
        release(bookingId, closedStatus(expiresAt, now))

    /** Paso 5: las reservas caducadas que tienen alguno de estos asientos se dan por caducadas ya. */
    fun releaseExpiredSeats(showtimeId: UUID, seatIds: List<UUID>, now: Instant) {
        (BookingSeatsTable innerJoin BookingsTable).select(BookingsTable.id)
            .where {
                (BookingSeatsTable.showtimeId eq showtimeId) and (BookingSeatsTable.seatId inList seatIds) and
                    (BookingsTable.status eq BookingStatus.PENDING) and
                    (BookingsTable.expiresAt lessEq now.atOffset(UTC))
            }
            .withDistinct()
            .map { it[BookingsTable.id] }
            .forEach { release(it, BookingStatus.EXPIRED) }
    }

    fun insertBooking(customerId: UUID, showtime: ShowtimeInfo, seatCount: Int, now: Instant, expiresAt: Instant): UUID {
        val id = UUID.randomUUID()
        BookingsTable.insert {
            it[BookingsTable.id] = id
            it[BookingsTable.customerId] = customerId
            it[showtimeId] = showtime.id
            it[status] = BookingStatus.PENDING
            it[totalCents] = showtime.priceCents * seatCount
            it[createdAt] = now.atOffset(UTC)
            it[BookingsTable.expiresAt] = expiresAt.atOffset(UTC)
        }
        return id
    }

    /** Paso 7: ON CONFLICT DO NOTHING; devuelve false si algún asiento ya era de otra reserva (RNF-03). */
    fun insertSeats(bookingId: UUID, showtimeId: UUID, sortedSeatIds: List<UUID>): Boolean =
        sortedSeatIds.sumOf { seat ->
            BookingSeatsTable.insertIgnore {
                it[BookingSeatsTable.showtimeId] = showtimeId
                it[seatId] = seat
                it[BookingSeatsTable.bookingId] = bookingId
            }.insertedCount
        } == sortedSeatIds.size

    fun seatLabels(seatIds: List<UUID>): List<SeatLabel> =
        SeatsTable.select(SeatsTable.id, SeatsTable.rowLabel, SeatsTable.number)
            .where { SeatsTable.id inList seatIds }
            .orderBy(SeatsTable.gridRow to SortOrder.ASC, SeatsTable.gridColumn to SortOrder.ASC)
            .map { SeatLabel(it[SeatsTable.id].toString(), it[SeatsTable.rowLabel], it[SeatsTable.number]) }

    /** RF-11: caduca de una vez las reservas sin pagar vencidas y suelta sus asientos; devuelve cuántas. */
    fun releaseExpired(now: Instant): Int {
        val expiredIds = BookingsTable.updateReturning(
            returning = listOf(BookingsTable.id),
            where = {
                (BookingsTable.status eq BookingStatus.PENDING) and (BookingsTable.expiresAt lessEq now.atOffset(UTC))
            },
        ) { it[status] = BookingStatus.EXPIRED }.map { it[BookingsTable.id] }
        if (expiredIds.isNotEmpty()) BookingSeatsTable.deleteWhere { BookingSeatsTable.bookingId inList expiredIds }
        return expiredIds.size
    }

    /**
     * Solo cierra reservas aún PENDING: si otra transacción ya la cerró, no cambia nada ni da error.
     * Primero la reserva y después sus asientos, el mismo orden que releaseExpired: sin bloqueos mutuos.
     */
    private fun release(bookingId: UUID, newStatus: BookingStatus) {
        val updated = BookingsTable.update({
            (BookingsTable.id eq bookingId) and (BookingsTable.status eq BookingStatus.PENDING)
        }) { it[status] = newStatus }
        if (updated > 0) BookingSeatsTable.deleteWhere { BookingSeatsTable.bookingId eq bookingId }
    }
}

private fun closedStatus(expiresAt: Instant, now: Instant) =
    if (expiresAt > now) BookingStatus.CANCELLED else BookingStatus.EXPIRED

/** El estado no se guarda: una reserva sin pagar caducada ya cuenta como libre, haya pasado o no la limpieza. */
private fun seatStatus(status: BookingStatus, expiresAt: Instant, now: Instant) = when {
    status == BookingStatus.PAID -> SeatStatus.SOLD
    status == BookingStatus.PENDING && expiresAt > now -> SeatStatus.HELD
    else -> SeatStatus.AVAILABLE
}
