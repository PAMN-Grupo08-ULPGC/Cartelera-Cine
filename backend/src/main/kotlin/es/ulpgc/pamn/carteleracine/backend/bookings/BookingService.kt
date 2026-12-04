package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import es.ulpgc.pamn.carteleracine.backend.tickets.PurchaseResponse
import es.ulpgc.pamn.carteleracine.backend.tickets.QrCodeSigner
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketResponse
import es.ulpgc.pamn.carteleracine.backend.tickets.TicketStatus
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock
import java.time.temporal.ChronoUnit
import java.util.UUID

class BookingService(
    private val database: Database,
    private val bookings: BookingRepository,
    private val clock: Clock,
    private val qrCodes: QrCodeSigner,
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
        return database.dbQuery {
            // Orden de bloqueo global: users → showtimes → bookings → booking_seats (backend/AGENTS.md)
            bookings.lockCustomer(customerId)
            // La sesión pedida y la de su reserva anterior, que también borra asientos si es de otra sesión
            bookings.lockShowtimes(setOfNotNull(showtimeId, bookings.pendingShowtimeOf(customerId)))
            // Después de esperar los bloqueos, para que los 8 minutos cuenten desde que se reserva de verdad.
            // En milisegundos, porque PostgreSQL guarda microsegundos: así expiresAt coincide con lo guardado
            val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)
            val showtime = bookings.findShowtime(showtimeId) ?: throw NotFoundException()
            if (!now.isBefore(showtime.startsAt)) throw ShowtimeClosedException()   // desde la hora de inicio, incluida
            if (bookings.countSeatsInHall(showtime.hallId, seatIds) != seatIds.size) throw SeatsNotInHallException()
            bookings.closeBlockingBookings(customerId, showtime.id, seatIds, now)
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

    /** El pago en una sola transacción (plan, pasos 1 a 6; RF-08, RNF-03). */
    suspend fun pay(customerId: UUID, bookingId: String): PaymentResult {
        val id = parseUuid(bookingId) ?: throw NotFoundException()
        return database.dbQuery {
            // El mismo bloqueo que la cancelación y la limpieza: quien llega primero gana y los demás ven el estado nuevo
            val booking = bookings.findOwnBookingForUpdate(id, customerId) ?: throw NotFoundException()
            val now = clock.instant().truncatedTo(ChronoUnit.MILLIS)   // después del bloqueo, como al reservar
            when (booking.status) {
                BookingStatus.PAID -> PaymentResult(purchaseOf(id), isNew = false)   // pago repetido: nada nuevo
                BookingStatus.CANCELLED, BookingStatus.EXPIRED -> throw BookingExpiredException()
                BookingStatus.PENDING -> {
                    // Desde expiresAt, incluido, ya ha caducado aunque la limpieza no haya pasado
                    if (!now.isBefore(booking.expiresAt)) throw BookingExpiredException()
                    bookings.markPaid(id, now)
                    bookings.insertTickets(id)
                    PaymentResult(purchaseOf(id), isNew = true)
                }
            }
        }
    }

    /** El QR no se guarda (ADR-021): se firma al leer, así un pago repetido da los mismos QR. */
    private fun purchaseOf(bookingId: UUID): PurchaseResponse {
        val purchase = bookings.findPurchase(bookingId)
        val tickets = bookings.findTickets(bookingId).map { ticket ->
            TicketResponse(
                ticket.id.toString(), purchase.movieTitle, purchase.posterUrl, purchase.cinemaName,
                purchase.hallName, purchase.startsAt.toString(), ticket.seat, qrCodes.sign(ticket.id),
                if (ticket.usedAt == null) TicketStatus.VALID else TicketStatus.USED, ticket.usedAt?.toString(),
            )
        }
        return PurchaseResponse(
            purchase.id.toString(), purchase.paidAt.toString(), purchase.movieTitle, purchase.cinemaName,
            purchase.startsAt.toString(), purchase.totalCents, tickets,
        )
    }
}

/** La compra y si se acaba de crear (201) o ya existía (200, pago repetido). */
data class PaymentResult(val purchase: PurchaseResponse, val isNew: Boolean)
