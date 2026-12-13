package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingSeatsTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Cine para la lista pública (RF-13). */
data class CinemaInfo(
    val id: UUID, val name: String, val address: String, val latitude: Double, val longitude: Double,
)

/** Película con los datos de su detalle (HU-05). */
data class MovieInfo(
    val id: UUID, val title: String, val genre: String, val durationMinutes: Int,
    val ageRating: String, val posterUrl: String, val synopsis: String,
)

/** Sesión futura con lo que necesita el detalle y la cartelera. */
data class FutureShowtime(
    val id: UUID, val movie: MovieInfo, val hallId: UUID, val hallName: String,
    val startsAt: Instant, val priceCents: Int, val capacity: Int,
)

/** Consultas de solo lectura del catálogo: cines, cartelera y sesiones futuras (HU-04, HU-05). */
class CatalogRepository(private val database: Database, private val clock: Clock) {

    suspend fun cinemas(): List<CinemaInfo> = database.dbQuery {
        CinemasTable.selectAll().orderBy(CinemasTable.name to SortOrder.ASC).map {
            CinemaInfo(
                it[CinemasTable.id], it[CinemasTable.name], it[CinemasTable.address],
                it[CinemasTable.latitude], it[CinemasTable.longitude],
            )
        }
    }

    suspend fun cinemaExists(cinemaId: UUID): Boolean = database.dbQuery {
        CinemasTable.select(CinemasTable.id).where { CinemasTable.id eq cinemaId }.any()
    }

    /** La película si tiene alguna sesión (pasada o futura) en ese cine. */
    suspend fun movieInCinema(cinemaId: UUID, movieId: UUID): MovieInfo? = database.dbQuery {
        val present = (ShowtimesTable innerJoin HallsTable)
            .select(ShowtimesTable.movieId)
            .where { (HallsTable.cinemaId eq cinemaId) and (ShowtimesTable.movieId eq movieId) }
            .limit(1)
            .any()
        if (present) findMovie(movieId) else null
    }

    /** Sesiones futuras del cine, de cualquier película, ordenadas por hora. */
    suspend fun futureShowtimes(cinemaId: UUID): List<FutureShowtime> = database.dbQuery {
        val capacities = seatsPerHall()
        (ShowtimesTable innerJoin HallsTable innerJoin MoviesTable)
            .selectAll()
            .where {
                (HallsTable.cinemaId eq cinemaId) and
                    (ShowtimesTable.startsAt greaterEq clock.instant().atOffset(UTC))
            }
            .orderBy(ShowtimesTable.startsAt to SortOrder.ASC)
            .map {
                FutureShowtime(
                    id = it[ShowtimesTable.id],
                    movie = MovieInfo(
                        it[MoviesTable.id], it[MoviesTable.title], it[MoviesTable.genre],
                        it[MoviesTable.durationMinutes], it[MoviesTable.ageRating],
                        it[MoviesTable.posterUrl], it[MoviesTable.synopsis],
                    ),
                    hallId = it[HallsTable.id], hallName = it[HallsTable.name],
                    startsAt = it[ShowtimesTable.startsAt].toInstant(),
                    priceCents = it[ShowtimesTable.priceCents],
                    capacity = capacities[it[HallsTable.id]] ?: 0,
                )
            }
    }

    /** Asientos ocupados por sesión: solo reservas vivas (pagadas o sin pagar aún no caducadas). */
    suspend fun takenSeatsByShowtime(now: Instant): Map<UUID, Int> = database.dbQuery {
        (BookingSeatsTable innerJoin BookingsTable)
            .select(BookingSeatsTable.showtimeId, BookingSeatsTable.seatId)
            .where {
                (BookingsTable.status eq BookingStatus.PAID) or
                    ((BookingsTable.status eq BookingStatus.PENDING) and
                        (BookingsTable.expiresAt greater now.atOffset(UTC)))
            }
            .groupingBy { it[BookingSeatsTable.showtimeId] }
            .eachCount()
    }

    private fun seatsPerHall(): Map<UUID, Int> =
        SeatsTable.select(SeatsTable.hallId).groupingBy { it[SeatsTable.hallId] }.eachCount()

    private fun findMovie(movieId: UUID): MovieInfo? =
        MoviesTable.selectAll().where { MoviesTable.id eq movieId }.singleOrNull()?.let {
            MovieInfo(
                it[MoviesTable.id], it[MoviesTable.title], it[MoviesTable.genre],
                it[MoviesTable.durationMinutes], it[MoviesTable.ageRating],
                it[MoviesTable.posterUrl], it[MoviesTable.synopsis],
            )
        }
}
