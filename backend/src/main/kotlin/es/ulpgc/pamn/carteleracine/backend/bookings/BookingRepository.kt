package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Instant
import java.util.UUID

/** Sesión con los datos de su sala que necesitan el mapa y la reserva. */
data class ShowtimeInfo(
    val id: UUID, val hallId: UUID, val hallName: String, val startsAt: Instant,
    val priceCents: Int, val gridRows: Int, val gridColumns: Int,
)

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
}

/** El estado no se guarda: una reserva sin pagar caducada ya cuenta como libre, haya pasado o no la limpieza. */
private fun seatStatus(status: BookingStatus, expiresAt: Instant, now: Instant) = when {
    status == BookingStatus.PAID -> SeatStatus.SOLD
    status == BookingStatus.PENDING && expiresAt > now -> SeatStatus.HELD
    else -> SeatStatus.AVAILABLE
}
