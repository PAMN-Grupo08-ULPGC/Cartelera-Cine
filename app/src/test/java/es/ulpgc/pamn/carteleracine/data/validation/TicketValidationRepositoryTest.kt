package es.ulpgc.pamn.carteleracine.data.validation

import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

class TicketValidationRepositoryTest {
    private val api = FakeApiService()
    private val repository = TicketValidationRepository(api)
    private val ticket = TicketValidation(
        ticketId = "t1", showtimeId = "sh1", movieTitle = "Dune",
        cinemaName = "Cine Las Arenas", hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z", seat = SeatLabel("s1", "F", 12),
        validatedAt = "2026-12-10T20:05:00Z",
    )

    @Test fun `una entrada valida devuelve sus datos y envia el QR tal cual`() = runTest {
        api.onValidateTicket = { ticket }
        assertEquals(ValidationOutcome.Valid(ticket), repository.validate("v1.t1.firma"))
        assertEquals(listOf("v1.t1.firma"), api.validatedQrCodes)
    }

    @Test fun `una entrada ya usada trae la hora del primer uso`() = runTest {
        api.onValidateTicket = {
            throw problem(
                409, ProblemTypes.TICKET_ALREADY_USED,
                extraJson = """"firstUsedAt":"2026-12-10T20:05:00Z"""",
            )
        }
        assertEquals(
            ValidationOutcome.Rejected(RejectionReason.AlreadyUsed("2026-12-10T20:05:00Z")),
            repository.validate("qr"),
        )
    }

    @Test fun `una entrada fuera de horario trae el inicio de la sesion`() = runTest {
        api.onValidateTicket = {
            throw problem(
                409, ProblemTypes.TICKET_OUTSIDE_TIME_WINDOW,
                extraJson = """"showtimeStartsAt":"2026-12-10T20:30:00Z"""",
            )
        }
        assertEquals(
            ValidationOutcome.Rejected(RejectionReason.OutsideTimeWindow("2026-12-10T20:30:00Z")),
            repository.validate("qr"),
        )
    }

    @Test fun `mapea cada respuesta del contrato`() = runTest {
        val cases: List<Pair<Exception, ValidationOutcome>> = listOf(
            problem(422, ProblemTypes.TICKET_INVALID) to
                ValidationOutcome.Rejected(RejectionReason.InvalidQr),
            problem(400, ProblemTypes.VALIDATION_FAILED) to
                ValidationOutcome.Rejected(RejectionReason.InvalidRequest),
            problem(401, ProblemTypes.UNAUTHENTICATED) to
                ValidationOutcome.Failed(ValidationError.UNAUTHORIZED),
            problem(403, "/problems/forbidden") to
                ValidationOutcome.Failed(ValidationError.FORBIDDEN),
            problem(409, "/problems/otro") to
                ValidationOutcome.Failed(ValidationError.UNEXPECTED),
            problem(500, "/problems/internal-error") to
                ValidationOutcome.Failed(ValidationError.UNEXPECTED),
            IOException("sin red") to ValidationOutcome.Failed(ValidationError.NETWORK),
        )
        for ((error, expected) in cases) {
            api.onValidateTicket = { throw error }
            assertEquals(expected, repository.validate("qr"))
        }
    }

    @Test fun `la cancelacion se propaga`() = runTest {
        api.onValidateTicket = { throw CancellationException("cancelado") }
        val result = runCatching { repository.validate("qr") }
        assertTrue(result.exceptionOrNull() is CancellationException)
    }
}
