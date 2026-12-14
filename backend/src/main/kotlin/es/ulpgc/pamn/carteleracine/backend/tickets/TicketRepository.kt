package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import es.ulpgc.pamn.carteleracine.backend.catalog.CinemasTable
import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.MoviesTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import java.time.Instant
import java.util.UUID

/** Entrada con lo que necesita su DTO (RF-09). */
data class TicketRow(
    val ticketId: UUID, val movieTitle: String, val posterUrl: String, val cinemaName: String,
    val hallName: String, val startsAt: Instant, val durationMinutes: Int,
    val seat: SeatLabel, val usedAt: Instant?,
)

/** Compra pagada del cliente (ADR-021: una compra es una reserva PAID). */
data class PurchaseRow(
    val bookingId: UUID, val paidAt: Instant, val movieTitle: String, val cinemaName: String,
    val startsAt: Instant, val totalCents: Int,
)

/** Entradas e historial del cliente: solo lectura, dentro de dbQuery (RNF-02). */
class TicketRepository(private val database: Database) {

    private val ticketJoin = TicketsTable
        .innerJoin(BookingsTable)
        .innerJoin(ShowtimesTable)
        .innerJoin(MoviesTable)
        .innerJoin(HallsTable)
        .innerJoin(CinemasTable)
        .join(SeatsTable, JoinType.INNER, TicketsTable.seatId, SeatsTable.id)

    suspend fun ticketRows(customerId: UUID): List<TicketRow> = database.dbQuery {
        ticketJoin
            .select(TICKET_COLUMNS + BookingsTable.id)
            .where { (BookingsTable.customerId eq customerId) and (BookingsTable.status eq BookingStatus.PAID) }
            .orderBy(ShowtimesTable.startsAt to SortOrder.ASC)
            .map { it.toTicketRow() }
    }

    suspend fun purchaseRows(customerId: UUID): List<PurchaseRow> = database.dbQuery {
        (BookingsTable innerJoin ShowtimesTable innerJoin MoviesTable innerJoin HallsTable innerJoin CinemasTable)
            .select(
                BookingsTable.id, BookingsTable.paidAt, MoviesTable.title, CinemasTable.name,
                ShowtimesTable.startsAt, BookingsTable.totalCents,
            )
            .where { (BookingsTable.customerId eq customerId) and (BookingsTable.status eq BookingStatus.PAID) }
            .orderBy(BookingsTable.paidAt to SortOrder.DESC)
            .map {
                PurchaseRow(
                    it[BookingsTable.id], it[BookingsTable.paidAt]!!.toInstant(), it[MoviesTable.title],
                    it[CinemasTable.name], it[ShowtimesTable.startsAt].toInstant(), it[BookingsTable.totalCents],
                )
            }
    }

    /** Entradas de esas compras, agrupadas por reserva, en una sola consulta. */
    suspend fun ticketsOf(bookingIds: List<UUID>): Map<UUID, List<TicketRow>> = database.dbQuery {
        if (bookingIds.isEmpty()) return@dbQuery emptyMap()
        ticketJoin
            .select(TICKET_COLUMNS + BookingsTable.id)
            .where { TicketsTable.bookingId inList bookingIds }
            .orderBy(SeatsTable.gridRow to SortOrder.ASC, SeatsTable.gridColumn to SortOrder.ASC)
            .groupBy({ it[BookingsTable.id] }, { it.toTicketRow() })
    }

    private fun ResultRow.toTicketRow() = TicketRow(
        ticketId = this[TicketsTable.id],
        movieTitle = this[MoviesTable.title],
        posterUrl = this[MoviesTable.posterUrl],
        cinemaName = this[CinemasTable.name],
        hallName = this[HallsTable.name],
        startsAt = this[ShowtimesTable.startsAt].toInstant(),
        durationMinutes = this[MoviesTable.durationMinutes],
        seat = SeatLabel(this[SeatsTable.id].toString(), this[SeatsTable.rowLabel], this[SeatsTable.number]),
        usedAt = this[TicketsTable.usedAt]?.toInstant(),
    )

    private companion object {
        val TICKET_COLUMNS: List<Expression<*>> = listOf(
            TicketsTable.id, MoviesTable.title, MoviesTable.posterUrl, CinemasTable.name,
            HallsTable.name, ShowtimesTable.startsAt, MoviesTable.durationMinutes,
            SeatsTable.id, SeatsTable.rowLabel, SeatsTable.number, TicketsTable.usedAt,
        )
    }
}
