package es.ulpgc.pamn.carteleracine.backend.tickets

import es.ulpgc.pamn.carteleracine.backend.auth.UsersTable
import es.ulpgc.pamn.carteleracine.backend.bookings.BookingsTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.java.javaUUID
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/** Tabla tickets de V1: una entrada por asiento de una reserva pagada (RF-08). */
object TicketsTable : Table("tickets") {
    val id = javaUUID("id")
    val bookingId = javaUUID("booking_id").references(BookingsTable.id)
    val showtimeId = javaUUID("showtime_id")    // con seat_id, clave foránea a booking_seats (V1)
    val seatId = javaUUID("seat_id")
    val usedAt = timestampWithTimeZone("used_at").nullable()   // nulo hasta que se valida (RF-10)
    val validatedBy = javaUUID("validated_by").references(UsersTable.id).nullable()
    override val primaryKey = PrimaryKey(id)
}
