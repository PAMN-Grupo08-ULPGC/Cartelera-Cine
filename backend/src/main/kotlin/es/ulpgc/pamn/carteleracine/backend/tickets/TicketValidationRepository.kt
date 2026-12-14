package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.bookings.SeatLabel
import es.ulpgc.pamn.carteleracine.backend.catalog.CinemasTable
import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.MoviesTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Se acepta desde 30 minutos antes del inicio (contrato). */
val VALIDATION_LEAD_TIME: Duration = Duration.ofMinutes(30)

/** Datos de la entrada ya validada para el DTO (RF-10). */
data class ValidationInfo(
    val ticketId: UUID, val showtimeId: UUID, val movieTitle: String, val cinemaName: String,
    val hallName: String, val startsAt: Instant, val seat: SeatLabel, val validatedAt: Instant,
)

/** Valida una entrada bloqueándola: dos validaciones de la misma entrada nunca ganan las dos (RNF-05). */
class TicketValidationRepository(private val database: Database) {

    suspend fun validate(ticketId: UUID, workerId: UUID, now: Instant): ValidationInfo = database.dbQuery {
        // Solo se bloquea la entrada: es la fila que se modifica
        val ticket = TicketsTable.select(TicketsTable.showtimeId, TicketsTable.seatId, TicketsTable.usedAt)
            .where { TicketsTable.id eq ticketId }
            .forUpdate()
            .singleOrNull() ?: throw TicketInvalidException()
        ticket[TicketsTable.usedAt]?.toInstant()?.let { throw TicketAlreadyUsedException(it) }

        val showtime = (ShowtimesTable innerJoin MoviesTable innerJoin HallsTable innerJoin CinemasTable)
            .selectAll().where { ShowtimesTable.id eq ticket[TicketsTable.showtimeId] }.single()
        val startsAt = showtime[ShowtimesTable.startsAt].toInstant()
        val endsAt = startsAt.plus(Duration.ofMinutes(showtime[MoviesTable.durationMinutes].toLong()))
        if (now.isBefore(startsAt.minus(VALIDATION_LEAD_TIME)) || now.isAfter(endsAt)) {
            throw TicketOutsideTimeWindowException(startsAt)
        }

        TicketsTable.update({ TicketsTable.id eq ticketId }) {
            it[usedAt] = now.atOffset(UTC)
            it[validatedBy] = workerId
        }
        val seat = SeatsTable.select(SeatsTable.rowLabel, SeatsTable.number)
            .where { SeatsTable.id eq ticket[TicketsTable.seatId] }.single()
        ValidationInfo(
            ticketId = ticketId,
            showtimeId = ticket[TicketsTable.showtimeId],
            movieTitle = showtime[MoviesTable.title],
            cinemaName = showtime[CinemasTable.name],
            hallName = showtime[HallsTable.name],
            startsAt = startsAt,
            seat = SeatLabel(ticket[TicketsTable.seatId].toString(), seat[SeatsTable.rowLabel], seat[SeatsTable.number]),
            validatedAt = now,
        )
    }
}
