package es.ulpgc.pamn.carteleracine.support

import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus

fun ticket(id: String = "t1", status: TicketStatus = TicketStatus.VALID) = Ticket(
    id = id,
    movieTitle = "Dune",
    posterUrl = "https://example.com/dune.jpg",
    cinemaName = "Cine Las Arenas",
    hallName = "Sala 3",
    startsAt = "2026-12-10T20:30:00Z",
    seat = SeatLabel("seat-$id", "F", 12),
    qrCode = "v1.$id.firma",
    status = status,
    usedAt = if (status == TicketStatus.USED) "2026-12-10T20:45:00Z" else null,
)

fun purchase(vararg tickets: Ticket) = Purchase(
    id = "p1",
    purchasedAt = "2026-12-01T10:00:00Z",
    movieTitle = "Dune",
    cinemaName = "Cine Las Arenas",
    startsAt = "2026-12-10T20:30:00Z",
    totalCents = 1500,
    tickets = tickets.toList(),
)
