package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.Seat
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatStatus

/** Una fila A con [size] asientos libres, con ids "s1", "s2"…; los de [sold] están vendidos. */
fun seatMapOf(size: Int = 10, sold: Set<String> = emptySet()) = SeatMap(
    showtimeId = "showtime-1", startsAt = "2026-12-20T19:45:00Z", hallName = "Sala 1",
    priceCents = 750, gridRows = 1, gridColumns = size,
    seats = (1..size).map {
        Seat("s$it", "A", it, 1, it, if ("s$it" in sold) SeatStatus.SOLD else SeatStatus.AVAILABLE)
    },
)

val booking = Booking("booking-1", "showtime-1", emptyList(), 750, "2026-12-20T19:00:00Z")

val purchase = Purchase(
    "purchase-1", "2026-12-20T19:00:00Z", "Dune", "Cine Las Arenas", "2026-12-20T19:45:00Z", 750, emptyList(),
)
