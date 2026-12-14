package es.ulpgc.pamn.carteleracine.backend.tickets

import java.time.Clock
import java.util.UUID

/** Valida el QR firmado y delega la comprobación de la entrada (RF-10). */
class TicketValidationService(
    private val repository: TicketValidationRepository,
    private val signer: QrCodeSigner,
    private val clock: Clock,
) {
    suspend fun validate(qrCode: String, workerId: UUID): TicketValidationResponse {
        val ticketId = signer.verify(qrCode.trim()) ?: throw TicketInvalidException()
        val info = repository.validate(ticketId, workerId, clock.instant())
        return TicketValidationResponse(
            ticketId = info.ticketId.toString(),
            showtimeId = info.showtimeId.toString(),
            movieTitle = info.movieTitle,
            cinemaName = info.cinemaName,
            hallName = info.hallName,
            startsAt = info.startsAt.toString(),
            seat = info.seat,
            validatedAt = info.validatedAt.toString(),
        )
    }
}
