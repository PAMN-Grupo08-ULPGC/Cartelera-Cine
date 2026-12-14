package es.ulpgc.pamn.carteleracine.backend.occupancy

import es.ulpgc.pamn.carteleracine.backend.catalog.CinemasTable
import es.ulpgc.pamn.carteleracine.backend.catalog.HallsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.MoviesTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketsTable
import es.ulpgc.pamn.carteleracine.backend.tickets.VALIDATION_LEAD_TIME
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Sesión del día para la lista del aforo. */
data class ShowtimeRow(val id: UUID, val movieTitle: String, val hallName: String, val startsAt: Instant)

/** Cifras del aforo de una sesión. */
data class OccupancyInfo(
    val showtimeId: UUID, val capacity: Int, val soldCount: Int, val validatedCount: Int,
)

/** Consultas del aforo (RF-14), dentro de dbQuery (RNF-02). */
class OccupancyRepository(private val database: Database) {

    /** Zona horaria del cine, o null si no existe. */
    suspend fun cinemaZone(cinemaId: UUID): ZoneId? = database.dbQuery {
        CinemasTable.select(CinemasTable.timeZone)
            .where { CinemasTable.id eq cinemaId }
            .singleOrNull()
            ?.let { ZoneId.of(it[CinemasTable.timeZone]) }
    }

    /** Sesiones que empiezan en [from, until), ordenadas por hora. */
    suspend fun showtimesBetween(cinemaId: UUID, from: Instant, until: Instant): List<ShowtimeRow> =
        database.dbQuery {
            (ShowtimesTable innerJoin MoviesTable innerJoin HallsTable)
                .selectAll()
                .where {
                    (HallsTable.cinemaId eq cinemaId) and
                        (ShowtimesTable.startsAt greaterEq from.atOffset(UTC)) and
                        (ShowtimesTable.startsAt less until.atOffset(UTC))
                }
                .orderBy(ShowtimesTable.startsAt to SortOrder.ASC)
                .map {
                    ShowtimeRow(
                        it[ShowtimesTable.id], it[MoviesTable.title], it[HallsTable.name],
                        it[ShowtimesTable.startsAt].toInstant(),
                    )
                }
        }

    /** Capacidad, vendidas y validadas de una sesión; null si no existe. */
    suspend fun occupancyOf(showtimeId: UUID): OccupancyInfo? = database.dbQuery {
        val showtime = (ShowtimesTable innerJoin HallsTable innerJoin MoviesTable)
            .selectAll().where { ShowtimesTable.id eq showtimeId }
            .singleOrNull() ?: return@dbQuery null
        val capacity = SeatsTable.select(SeatsTable.id)
            .where { SeatsTable.hallId eq showtime[HallsTable.id] }
            .count().toInt()
        val usedAt = TicketsTable.select(TicketsTable.usedAt)
            .where { TicketsTable.showtimeId eq showtimeId }
            .map { it[TicketsTable.usedAt]?.toInstant() }
        val startsAt = showtime[ShowtimesTable.startsAt].toInstant()
        val windowStart = startsAt.minus(VALIDATION_LEAD_TIME)
        val windowEnd = startsAt.plus(Duration.ofMinutes(showtime[MoviesTable.durationMinutes].toLong()))
        OccupancyInfo(
            showtimeId = showtimeId,
            capacity = capacity,
            soldCount = usedAt.size,
            validatedCount = usedAt.count { it != null && !it.isBefore(windowStart) && !it.isAfter(windowEnd) },
        )
    }
}
