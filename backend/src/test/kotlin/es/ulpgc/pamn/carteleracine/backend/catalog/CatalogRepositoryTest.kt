package es.ulpgc.pamn.carteleracine.backend.catalog

import es.ulpgc.pamn.carteleracine.backend.bookings.BookingSeatsTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.support.TestClock
import es.ulpgc.pamn.carteleracine.backend.support.TestDatabase
import es.ulpgc.pamn.carteleracine.backend.support.testApp
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset.UTC
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CatalogRepositoryTest {

    private companion object {
        val CINEMA: UUID = UUID.fromString("c0000000-0000-0000-0000-000000000001")
        val MOVIE: UUID = UUID.fromString("f0000000-0000-0000-0000-000000000001")
        val CUSTOMER: UUID = UUID.fromString("e0000000-0000-0000-0000-000000000001")

        val database: Database by lazy {
            val url = TestDatabase.createEmptyDatabase("catalog_repo_${System.nanoTime()}")
                .also { testApp(databaseUrl = it) { startApplication() } }   // migraciones + seed
            Database.connect(url, user = TestDatabase.user, password = TestDatabase.password)
        }
    }

    private val clock = TestClock(Instant.parse("2026-06-01T12:00:00Z"))
    private val repository = CatalogRepository(database, clock)

    @Test
    fun `lists every seed cinema sorted by name`() = runBlocking {
        val cinemas = repository.cinemas()
        assertEquals(3, cinemas.size)
        assertEquals(cinemas.sortedBy { it.name }, cinemas)
        assertTrue(cinemas.all { it.address.isNotBlank() && it.latitude != 0.0 })
    }

    @Test
    fun `knows which cinemas exist`() = runBlocking {
        assertTrue(repository.cinemaExists(CINEMA))
        assertFalse(repository.cinemaExists(UUID.randomUUID()))
    }

    @Test
    fun `finds a movie that screens in the cinema`() = runBlocking {
        val movie = repository.movieInCinema(CINEMA, MOVIE)
        assertNotNull(movie)
        assertEquals("Vengadores: Doomsday", movie.title)
        assertEquals(null, repository.movieInCinema(UUID.randomUUID(), MOVIE))
    }

    @Test
    fun `future showtimes carry the hall capacity`() = runBlocking {
        val showtimes = repository.futureShowtimes(CINEMA)
        assertTrue(showtimes.isNotEmpty())
        assertEquals(showtimes.sortedBy { it.startsAt }, showtimes)
        assertTrue(showtimes.all { it.startsAt.isAfter(clock.instant()) })
        assertEquals(96, showtimes.first { it.hallName == "Sala 1" }.capacity)
    }

    @Test
    fun `counts seats of live bookings only`() = runBlocking {
        val showtime = repository.futureShowtimes(CINEMA).first()
        val seat = transaction(database) {
            SeatsTable.selectAll().where { SeatsTable.hallId eq showtime.hallId }.limit(2).map { it[SeatsTable.id] }
        }
        transaction(database) {
            val newBookingId = UUID.randomUUID()
            BookingsTable.insert {
                it[id] = newBookingId
                it[customerId] = CUSTOMER
                it[showtimeId] = showtime.id
                it[status] = BookingStatus.PAID
                it[totalCents] = 1500
                it[createdAt] = clock.instant().atOffset(UTC)
                it[expiresAt] = clock.instant().plus(Duration.ofMinutes(8)).atOffset(UTC)
                it[paidAt] = clock.instant().atOffset(UTC)   // el CHECK de V1 lo exige
            }
            BookingSeatsTable.insert {
                it[BookingSeatsTable.showtimeId] = showtime.id
                it[seatId] = seat[0]
                it[bookingId] = newBookingId
            }
        }
        assertEquals(1, repository.takenSeatsByShowtime(clock.instant())[showtime.id])
    }
}
