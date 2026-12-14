package es.ulpgc.pamn.carteleracine.backend.tickets

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID

/** Monta las respuestas de mis entradas y el historial (RF-09). */
class TicketService(
    private val repository: TicketRepository,
    private val signer: QrCodeSigner,
    private val clock: Clock,
) {
    /** Entradas de sesiones que aún no han terminado, de la más próxima a la más lejana. */
    suspend fun upcoming(customerId: UUID): List<TicketResponse> =
        repository.ticketRows(customerId)
            .filter { it.endsAfter(clock.instant()) }
            .sortedBy { it.startsAt }
            .map { it.toResponse() }

    /** Todas las compras pagadas, de la más reciente a la más antigua, con sus entradas. */
    suspend fun purchases(customerId: UUID): List<PurchaseResponse> {
        val purchases = repository.purchaseRows(customerId)
        val tickets = repository.ticketsOf(purchases.map { it.bookingId })
        return purchases.map {
            PurchaseResponse(
                id = it.bookingId.toString(),
                purchasedAt = it.paidAt.toString(),
                movieTitle = it.movieTitle,
                cinemaName = it.cinemaName,
                startsAt = it.startsAt.toString(),
                totalCents = it.totalCents,
                tickets = tickets[it.bookingId].orEmpty().map { ticket -> ticket.toResponse() },
            )
        }
    }

    private fun TicketRow.endsAfter(now: Instant) =
        startsAt.plus(Duration.ofMinutes(durationMinutes.toLong())).isAfter(now)

    private fun TicketRow.toResponse() = TicketResponse(
        id = ticketId.toString(),
        movieTitle = movieTitle,
        posterUrl = posterUrl,
        cinemaName = cinemaName,
        hallName = hallName,
        startsAt = startsAt.toString(),
        seat = seat,
        qrCode = signer.sign(ticketId),
        status = if (usedAt == null) TicketStatus.VALID else TicketStatus.USED,
        usedAt = usedAt?.toString(),
    )
}
