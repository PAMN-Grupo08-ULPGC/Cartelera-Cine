package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.catalog.CinemasTable
import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.MoviesTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketsTable
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.vendors.ForUpdateOption
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Sesión con los datos de su sala que necesitan el mapa y la reserva. */
data class ShowtimeInfo(
    val id: UUID, val hallId: UUID, val hallName: String, val startsAt: Instant,
    val priceCents: Int, val gridRows: Int, val gridColumns: Int,
)

data class BookingState(val status: BookingStatus, val expiresAt: Instant)

private data class PendingBooking(val id: UUID, val expiresAt: Instant)

/** Datos de una compra (una reserva PAID) con su sesión, película, sala y cine. */
data class PurchaseInfo(
    val id: UUID, val paidAt: Instant, val movieTitle: String, val posterUrl: String,
    val cinemaName: String, val hallName: String, val startsAt: Instant, val totalCents: Int,
)

data class TicketInfo(val id: UUID, val seat: SeatLabel, val usedAt: Instant?)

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

    /**
     * Bloquea la fila del cliente hasta el final de la transacción: sus reservas simultáneas van en fila.
     * FOR NO KEY UPDATE basta para eso y no frena lo que solo referencia al usuario (abrir una sesión).
     */
    fun lockCustomer(customerId: UUID) {
        UsersTable.select(UsersTable.id).where { UsersTable.id eq customerId }
            .forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate)
            .single()
    }

    /**
     * Pone en fila las reservas que tocan asientos de estas sesiones: borrar e insertar en booking_seats sin ese
     * orden podía dejar a dos reservas esperándose. FOR NO KEY UPDATE no frena las claves foráneas a showtimes.
     */
    fun lockShowtimes(showtimeIds: Set<UUID>) {
        ShowtimesTable.select(ShowtimesTable.id)
            .where { ShowtimesTable.id inList showtimeIds }
            .orderBy(ShowtimesTable.id to SortOrder.ASC)
            .forUpdate(ForUpdateOption.PostgreSQL.ForNoKeyUpdate)
            .toList()
    }

    /** Sesión de la reserva sin pagar del cliente, si la tiene; estable mientras su fila está bloqueada. */
    fun pendingShowtimeOf(customerId: UUID): UUID? =
        BookingsTable.select(BookingsTable.showtimeId)
            .where { (BookingsTable.customerId eq customerId) and (BookingsTable.status eq BookingStatus.PENDING) }
            .singleOrNull()
            ?.get(BookingsTable.showtimeId)

    fun countSeatsInHall(hallId: UUID, seatIds: List<UUID>): Int =
        SeatsTable.select(SeatsTable.id)
            .where { (SeatsTable.hallId eq hallId) and (SeatsTable.id inList seatIds) }
            .count().toInt()

    /**
     * Pasos 4 y 5: cierra la reserva sin pagar anterior del cliente y las caducadas que tienen alguno de los
     * asientos pedidos. Todas se bloquean juntas y por id, como en releaseExpired: sin bloqueos mutuos.
     */
    fun closeBlockingBookings(customerId: UUID, showtimeId: UUID, seatIds: List<UUID>, now: Instant) {
        val expiredHoldingSeats = (BookingSeatsTable innerJoin BookingsTable).select(BookingsTable.id)
            .where {
                (BookingSeatsTable.showtimeId eq showtimeId) and (BookingSeatsTable.seatId inList seatIds) and
                    (BookingsTable.status eq BookingStatus.PENDING) and
                    (BookingsTable.expiresAt lessEq now.atOffset(UTC))
            }
            .map { it[BookingsTable.id] }
        val blocking = if (expiredHoldingSeats.isEmpty()) {
            BookingsTable.customerId eq customerId
        } else {
            (BookingsTable.customerId eq customerId) or (BookingsTable.id inList expiredHoldingSeats)
        }
        lockPendingInOrder(blocking).forEach { release(it.id, closedStatus(it.expiresAt, now)) }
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

    /**
     * Paso 7: ON CONFLICT DO NOTHING; devuelve false en cuanto un asiento ya es de otra reserva (RNF-03),
     * sin intentar los siguientes: la transacción se va a deshacer igualmente.
     */
    fun insertSeats(bookingId: UUID, showtimeId: UUID, sortedSeatIds: List<UUID>): Boolean =
        sortedSeatIds.all { seat ->
            BookingSeatsTable.insertIgnore {
                it[BookingSeatsTable.showtimeId] = showtimeId
                it[seatId] = seat
                it[BookingSeatsTable.bookingId] = bookingId
            }.insertedCount == 1
        }

    fun seatLabels(seatIds: List<UUID>): List<SeatLabel> =
        SeatsTable.select(SeatsTable.id, SeatsTable.rowLabel, SeatsTable.number)
            .where { SeatsTable.id inList seatIds }
            .orderBy(SeatsTable.gridRow to SortOrder.ASC, SeatsTable.gridColumn to SortOrder.ASC)
            .map { SeatLabel(it[SeatsTable.id].toString(), it[SeatsTable.rowLabel], it[SeatsTable.number]) }

    /** Paso 4: UPDATE condicional (ADR-016). Con la reserva ya bloqueada, siempre cambia una fila. */
    fun markPaid(bookingId: UUID, now: Instant) {
        BookingsTable.update({ (BookingsTable.id eq bookingId) and (BookingsTable.status eq BookingStatus.PENDING) }) {
            it[status] = BookingStatus.PAID
            it[paidAt] = now.atOffset(UTC)
        }
    }

    /** Paso 5: una entrada por asiento de la reserva con un solo INSERT … SELECT; el id lo pone PostgreSQL. */
    fun insertTickets(bookingId: UUID) {
        val seatsOfBooking = BookingSeatsTable
            .select(BookingSeatsTable.bookingId, BookingSeatsTable.showtimeId, BookingSeatsTable.seatId)
            .where { BookingSeatsTable.bookingId eq bookingId }
        TicketsTable.insert(seatsOfBooking, columns = listOf(TicketsTable.bookingId, TicketsTable.showtimeId, TicketsTable.seatId))
    }

    fun findPurchase(bookingId: UUID): PurchaseInfo =
        (BookingsTable innerJoin ShowtimesTable innerJoin MoviesTable innerJoin HallsTable innerJoin CinemasTable)
            .selectAll().where { BookingsTable.id eq bookingId }
            .single()
            .let {
                PurchaseInfo(
                    it[BookingsTable.id], it[BookingsTable.paidAt]!!.toInstant(), it[MoviesTable.title],
                    it[MoviesTable.posterUrl], it[CinemasTable.name], it[HallsTable.name],
                    it[ShowtimesTable.startsAt].toInstant(), it[BookingsTable.totalCents],
                )
            }

    /** Entradas de la compra, en el orden de la cuadrícula, como los asientos de la reserva. */
    fun findTickets(bookingId: UUID): List<TicketInfo> =
        TicketsTable.join(SeatsTable, JoinType.INNER, TicketsTable.seatId, SeatsTable.id)
            .selectAll().where { TicketsTable.bookingId eq bookingId }
            .orderBy(SeatsTable.gridRow to SortOrder.ASC, SeatsTable.gridColumn to SortOrder.ASC)
            .map {
                TicketInfo(
                    it[TicketsTable.id],
                    SeatLabel(it[SeatsTable.id].toString(), it[SeatsTable.rowLabel], it[SeatsTable.number]),
                    it[TicketsTable.usedAt]?.toInstant(),
                )
            }

    /** RF-11: caduca las reservas sin pagar vencidas y suelta sus asientos; devuelve cuántas. */
    fun releaseExpired(now: Instant): Int {
        val expired = lockPendingInOrder(BookingsTable.expiresAt lessEq now.atOffset(UTC))
        if (expired.isEmpty()) return 0
        val expiredIds = expired.map { it.id }
        BookingsTable.update({ BookingsTable.id inList expiredIds }) { it[status] = BookingStatus.EXPIRED }
        BookingSeatsTable.deleteWhere { BookingSeatsTable.bookingId inList expiredIds }
        return expired.size
    }

    /**
     * Bloquea las reservas sin pagar que cumplen [condition] en orden de id (ORDER BY id FOR UPDATE). Todas las
     * transacciones que cierran reservas pasan por aquí, así nunca se esperan en círculo. Si otra ya cerró una
     * mientras se esperaba, PostgreSQL vuelve a comprobar status = PENDING y la descarta.
     */
    private fun lockPendingInOrder(condition: Op<Boolean>): List<PendingBooking> =
        BookingsTable.select(BookingsTable.id, BookingsTable.expiresAt)
            .where { (BookingsTable.status eq BookingStatus.PENDING) and condition }
            .orderBy(BookingsTable.id to SortOrder.ASC)
            .forUpdate()
            .map { PendingBooking(it[BookingsTable.id], it[BookingsTable.expiresAt].toInstant()) }

    /**
     * Solo cierra reservas aún PENDING: si otra transacción ya la cerró, no cambia nada ni da error.
     * Primero la reserva y después sus asientos; quien llama ya tiene la reserva bloqueada.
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
