package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

class BookingService(
    private val database: Database,
    private val bookings: BookingRepository,
    private val clock: Clock,
) {

    /** El mapa de una sesión ya empezada también se devuelve: solo se rechaza reservar (decisión 2). */
    suspend fun seatMap(showtimeId: String): SeatMapResponse {
        val id = parseUuid(showtimeId) ?: throw NotFoundException()
        return database.dbQuery {
            val showtime = bookings.findShowtime(id) ?: throw NotFoundException()
            SeatMapResponse(
                showtime.id.toString(), showtime.startsAt.toString(), showtime.hallName, showtime.priceCents,
                showtime.gridRows, showtime.gridColumns, bookings.seatMap(showtime, clock.instant()),
            )
        }
    }

    /** Reserva todo o nada en una sola transacción (plan, pasos 1 a 7; RF-07, RNF-03). */
    suspend fun create(customerId: UUID, request: CreateBookingRequest): BookingResponse {
        val showtimeId = UUID.fromString(request.showtimeId)             // ya validado como UUID
        val seatIds = request.seatIds.map(UUID::fromString).sorted()     // mismo orden siempre: sin bloqueos mutuos
        // PostgreSQL guarda microsegundos: en milisegundos, expiresAt de la respuesta coincide con lo guardado
        val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)
        return database.dbQuery {
            bookings.lockCustomer(customerId)
            val showtime = bookings.findShowtime(showtimeId) ?: throw NotFoundException()
            if (!now.isBefore(showtime.startsAt)) throw ShowtimeClosedException()   // desde la hora de inicio, incluida
            if (bookings.countSeatsInHall(showtime.hallId, seatIds) != seatIds.size) throw SeatsNotInHallException()
            bookings.releasePendingBookingOf(customerId, now)
            bookings.releaseExpiredSeats(showtime.id, seatIds, now)
            val expiresAt = now.plus(BOOKING_HOLD)
            val bookingId = bookings.insertBooking(customerId, showtime, seatIds.size, now, expiresAt)
            // Cualquier excepción deshace la transacción entera, también los pasos 4 a 6: todo o nada
            if (!bookings.insertSeats(bookingId, showtime.id, seatIds)) throw SeatsUnavailableException()
            BookingResponse(
                bookingId.toString(), showtime.id.toString(), bookings.seatLabels(seatIds),
                showtime.priceCents * seatIds.size, expiresAt.toString(),
            )
        }
    }

    /** Cancelar dos veces, o una reserva caducada, no es un error (escenario 9). */
    suspend fun cancel(customerId: UUID, bookingId: String) {
        val id = parseUuid(bookingId) ?: throw NotFoundException()
        val now = clock.instant()
        database.dbQuery {
            val booking = bookings.findOwnBookingForUpdate(id, customerId) ?: throw NotFoundException()
            when (booking.status) {
                BookingStatus.PAID -> throw BookingAlreadyPaidException()
                BookingStatus.PENDING -> bookings.closePending(id, booking.expiresAt, now)
                BookingStatus.CANCELLED, BookingStatus.EXPIRED -> Unit
            }
        }
    }

    suspend fun releaseExpired(): Int = database.dbQuery { bookings.releaseExpired(clock.instant()) }
}
