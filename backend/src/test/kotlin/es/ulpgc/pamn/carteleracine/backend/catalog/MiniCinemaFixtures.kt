package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingSeatsTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID

/** Cine propio de 2 asientos para probar agotados sin depender del seed. */
object MiniCinemaFixtures {
    /** Después del reloj por defecto de los tests (2026-12-01). */
    val STARTS_AT: Instant = Instant.parse("2026-12-05T20:00:00Z")
    private val customer = UUID.fromString("e0000000-0000-0000-0000-000000000001")
    private val database by lazy {
        Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
    }

    data class MiniCinema(val cinemaId: UUID, val hallId: UUID, val movieId: UUID, val seatIds: List<UUID>)

    /** Un cine con una sala de 2 asientos y una película propia. */
    fun create(): MiniCinema = transaction(database) {
        val cinemaId = UUID.randomUUID()
        val hallId = UUID.randomUUID()
        val movieId = UUID.randomUUID()
        CinemasTable.insert {
            it[id] = cinemaId
            it[CinemasTable.name] = "Cine de prueba ${cinemaId.toString().take(8)}"
            it[address] = "Calle de prueba"
            it[latitude] = 28.0
            it[longitude] = -15.0
        }
        HallsTable.insert {
            it[id] = hallId
            it[HallsTable.cinemaId] = cinemaId
            it[HallsTable.name] = "Sala única"
            it[gridRows] = 1
            it[gridColumns] = 2
        }
        val seatIds = (1..2).map { number ->
            UUID.randomUUID().also { seatId ->
                SeatsTable.insert {
                    it[id] = seatId
                    it[SeatsTable.hallId] = hallId
                    it[rowLabel] = "A"
                    it[SeatsTable.number] = number
                    it[gridRow] = 1
                    it[gridColumn] = number
                }
            }
        }
        MoviesTable.insert {
            it[id] = movieId
            it[title] = "Película de prueba"
            it[genre] = "Drama"
            it[durationMinutes] = 100
            it[ageRating] = "7"
            it[posterUrl] = "https://example.com/test.jpg"
            it[synopsis] = "Sinopsis de prueba."
        }
        MiniCinema(cinemaId, hallId, movieId, seatIds)
    }

    fun addShowtime(mini: MiniCinema, startsAt: Instant = STARTS_AT): UUID = transaction(database) {
        val id = UUID.randomUUID()
        ShowtimesTable.insert {
            it[ShowtimesTable.id] = id
            it[ShowtimesTable.movieId] = mini.movieId
            it[ShowtimesTable.hallId] = mini.hallId
            it[ShowtimesTable.startsAt] = startsAt.atOffset(UTC)
            it[priceCents] = 750
        }
        id
    }

    /** Vende toda la sala de una sesión con una reserva pagada. */
    fun sellAll(showtimeId: UUID, seatIds: List<UUID>) = transaction(database) {
        val bookingId = UUID.randomUUID()
        val paidAt = STARTS_AT.minus(Duration.ofHours(2)).atOffset(UTC)
        BookingsTable.insert {
            it[id] = bookingId
            it[customerId] = customer
            it[BookingsTable.showtimeId] = showtimeId
            it[status] = BookingStatus.PAID
            it[totalCents] = 750 * seatIds.size
            it[createdAt] = paidAt
            it[expiresAt] = paidAt
            it[BookingsTable.paidAt] = paidAt
        }
        seatIds.forEach { seat ->
            BookingSeatsTable.insert {
                it[BookingSeatsTable.showtimeId] = showtimeId
                it[BookingSeatsTable.seatId] = seat
                it[BookingSeatsTable.bookingId] = bookingId
            }
        }
    }
}
