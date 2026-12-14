package es.ulpgc.pamn.carteleracine.backend.support

import es.ulpgc.pamn.carteleracine.backend.auth.Role
import es.ulpgc.pamn.carteleracine.backend.auth.SessionRepository
import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BOOKING_HOLD
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingRepository
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingService
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingSeatsTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingStatus
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import es.ulpgc.pamn.carteleracine.backend.tickets.QrCodeSigner
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketsTable
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/** Datos de prueba de las reservas, sobre la base de datos compartida de los tests (spec 003, plan sección 4). */
object BookingFixtures {
    val HALL_ID: UUID = UUID.fromString("a0000000-0000-0000-0000-000000000011")   // Sala 1 del seed: 8 × 13
    val OTHER_HALL_ID: UUID = UUID.fromString("a0000000-0000-0000-0000-000000000012")
    const val SEATS_IN_HALL = 96
    const val PRICE_CENTS = 750
    private val MOVIE_ID: UUID = UUID.fromString("f0000000-0000-0000-0000-000000000001")
    const val MOVIE_TITLE = "Vengadores: Doomsday"                          // la película del seed de MOVIE_ID
    const val MOVIE_POSTER_URL = "https://placehold.co/300x450/6B3F7A/F3E5FF.png?font=montserrat&text=Vengadores"
    private val FIRST_CLOCK: Instant = Instant.parse("2030-01-01T00:00:00Z")   // lejos de las sesiones del seed

    private val clocksCreated = AtomicLong()
    private val database: Database by lazy {
        Database.connect(TestDatabase.url, user = TestDatabase.user, password = TestDatabase.password)
    }

    /** Un reloj por test, un día después del anterior: sus sesiones no chocan con UNIQUE(hall_id, starts_at). */
    fun newClock() = TestClock(FIRST_CLOCK.plus(Duration.ofDays(clocksCreated.getAndIncrement())))

    /** Necesita las tablas: llamar después de startApplication(). */
    fun createShowtime(startsAt: Instant): UUID = transaction(database) {
        val id = UUID.randomUUID()
        ShowtimesTable.insert {
            it[ShowtimesTable.id] = id
            it[movieId] = MOVIE_ID
            it[hallId] = HALL_ID
            it[ShowtimesTable.startsAt] = startsAt.atOffset(ZoneOffset.UTC)
            it[priceCents] = PRICE_CENTS
        }
        id
    }

    fun seatId(row: String, number: Int, hallId: UUID = HALL_ID): UUID = transaction(database) {
        SeatsTable.select(SeatsTable.id)
            .where { (SeatsTable.hallId eq hallId) and (SeatsTable.rowLabel eq row) and (SeatsTable.number eq number) }
            .single()[SeatsTable.id]
    }

    data class Customer(val id: UUID, val token: String)

    suspend fun registerCustomer(client: HttpClient): Customer {
        val body = Json.parseToJsonElement(client.post("/api/v1/auth/register") {
            contentType(ContentType.Application.Json)
            setBody("""{"name":"Cliente","email":"cliente-${UUID.randomUUID()}@example.com","password":"contrasena-de-prueba"}""")
        }.bodyAsText()).jsonObject
        val userId = body.getValue("user").jsonObject.getValue("id").jsonPrimitive.content
        return Customer(UUID.fromString(userId), body.getValue("token").jsonPrimitive.content)
    }

    /** Reserva creada directamente en la base de datos, para preparar un estado sin pasar por la API. */
    fun insertBooking(
        customerId: UUID, showtimeId: UUID, seats: List<UUID>, status: BookingStatus, expiresAt: Instant,
        id: UUID = UUID.randomUUID(),   // fijo cuando el test necesita un orden concreto entre reservas
    ): UUID =
        transaction(database) {
            val expires = expiresAt.atOffset(ZoneOffset.UTC)
            BookingsTable.insert {
                it[BookingsTable.id] = id
                it[BookingsTable.customerId] = customerId
                it[BookingsTable.showtimeId] = showtimeId
                it[BookingsTable.status] = status
                it[totalCents] = PRICE_CENTS * seats.size
                it[createdAt] = expires.minus(BOOKING_HOLD)
                it[BookingsTable.expiresAt] = expires
                it[paidAt] = if (status == BookingStatus.PAID) expires else null   // el CHECK de V1 lo exige
            }
            seats.forEach { seat ->
                BookingSeatsTable.insert {
                    it[BookingSeatsTable.showtimeId] = showtimeId
                    it[seatId] = seat
                    it[bookingId] = id
                }
            }
            id
        }

    fun bookingStatus(bookingId: UUID): BookingStatus = transaction(database) {
        BookingsTable.select(BookingsTable.status).where { BookingsTable.id eq bookingId }.single()[BookingsTable.status]
    }

    fun pendingBookingsOf(customerId: UUID): Long = transaction(database) {
        BookingsTable.selectAll()
            .where { (BookingsTable.customerId eq customerId) and (BookingsTable.status eq BookingStatus.PENDING) }
            .count()
    }

    /** Reservas que tienen el asiento en booking_seats: nunca debe haber más de una (RNF-03). */
    fun bookingsHoldingSeat(showtimeId: UUID, seatId: UUID): List<UUID> = transaction(database) {
        BookingSeatsTable.select(BookingSeatsTable.bookingId)
            .where { (BookingSeatsTable.showtimeId eq showtimeId) and (BookingSeatsTable.seatId eq seatId) }
            .map { it[BookingSeatsTable.bookingId] }
    }

    /** Entradas de una reserva: un pago correcto crea una por asiento y ninguna más (RNF-03). */
    fun ticketsOf(bookingId: UUID): Long = transaction(database) {
        TicketsTable.selectAll().where { TicketsTable.bookingId eq bookingId }.count()
    }

    /**
     * Marca una entrada como validada, como hará la validación por QR (HU-09), para probar el estado USED.
     * [validatedBy] puede ser cualquier usuario: la clave foránea solo exige que exista.
     */
    fun markTicketUsed(ticketId: UUID, validatedBy: UUID, at: Instant) = transaction(database) {
        TicketsTable.update({ TicketsTable.id eq ticketId }) {
            it[usedAt] = at.atOffset(ZoneOffset.UTC)
            it[TicketsTable.validatedBy] = validatedBy   // el CHECK de V1 exige los dos campos juntos
        }
    }

    /** Token de una cuenta nueva con [role], con el mismo reloj que la app (el seed no tiene administrador). */
    suspend fun sessionFor(role: Role, clock: Clock): String = accountWithSession(role, clock).token

    /** Cliente con sesión sin pasar por el registro: sin calcular el hash, para crear muchos deprisa. */
    suspend fun quickCustomer(clock: Clock): Customer = accountWithSession(Role.CUSTOMER, clock)

    private suspend fun accountWithSession(role: Role, clock: Clock): Customer {
        val userId = UUID.randomUUID()
        transaction(database) {
            UsersTable.insert {
                it[id] = userId
                it[name] = role.name
                it[email] = "${role.name.lowercase()}-$userId@example.com"
                it[passwordHash] = "hash-de-prueba"   // la sesión se crea directamente: no se usa
                it[UsersTable.role] = role
                it[isActive] = true
            }
        }
        return Customer(userId, SessionRepository(database, clock).create(userId))
    }

    /** Para llamar a releaseExpired() directamente, sin esperar a la tarea periódica. */
    fun bookingService(clock: Clock) = BookingService(database, BookingRepository(), clock, QrCodeSigner(TEST_QR_SECRET))
}
