package es.ulpgc.pamn.carteleracine.backend.bookings

import es.ulpgc.pamn.carteleracine.backend.database.dbQuery
import es.ulpgc.pamn.carteleracine.backend.errors.NotFoundException
import es.ulpgc.pamn.carteleracine.backend.errors.parseUuid
import org.jetbrains.exposed.v1.jdbc.Database
import java.time.Clock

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
}
