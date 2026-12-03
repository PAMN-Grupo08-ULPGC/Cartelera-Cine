package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.catalog.SeatsTable
import es.ulpgc.pamn.carteleracine.backend.catalog.ShowtimesTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

enum class BookingStatus { PENDING, PAID, CANCELLED, EXPIRED }

/** Tabla bookings de V1: una compra es una reserva PAID (ADR-021). */
object BookingsTable : Table("bookings") {
    private const val STATUS_MAX_LENGTH = 20

    val id = javaUUID("id")
    val customerId = javaUUID("customer_id").references(UsersTable.id)
    val showtimeId = javaUUID("showtime_id").references(ShowtimesTable.id)
    val status = enumerationByName<BookingStatus>("status", STATUS_MAX_LENGTH)
    val totalCents = integer("total_cents")
    val createdAt = timestampWithTimeZone("created_at")
    val expiresAt = timestampWithTimeZone("expires_at")
    val paidAt = timestampWithTimeZone("paid_at").nullable()
    override val primaryKey = PrimaryKey(id)
}

/** Asientos de reservas pagadas o sin pagar: la clave (sesión, asiento) impide que uno esté en dos (RNF-03). */
object BookingSeatsTable : Table("booking_seats") {
    val showtimeId = javaUUID("showtime_id").references(ShowtimesTable.id)
    val seatId = javaUUID("seat_id").references(SeatsTable.id)
    val bookingId = javaUUID("booking_id").references(BookingsTable.id)
    override val primaryKey = PrimaryKey(showtimeId, seatId)
}
