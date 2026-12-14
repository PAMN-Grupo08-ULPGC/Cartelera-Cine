package es.ulpgc.pamn.carteleracine.ui.worker.scan

import es.ulpgc.pamn.carteleracine.data.remote.ProblemTypes
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.validation.RejectionReason
import es.ulpgc.pamn.carteleracine.data.validation.TicketValidationRepository
import es.ulpgc.pamn.carteleracine.support.FakeApiService
import es.ulpgc.pamn.carteleracine.support.MainDispatcherRule
import es.ulpgc.pamn.carteleracine.support.problem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class WorkerScanViewModelTest {
    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val api = FakeApiService()
    private val ticket = TicketValidation(
        ticketId = "t1", showtimeId = "sh1", movieTitle = "Dune",
        cinemaName = "Cine Las Arenas", hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z", seat = SeatLabel("s1", "F", 12),
        validatedAt = "2026-12-10T20:05:00Z",
    )

    private fun viewModel() = WorkerScanViewModel(TicketValidationRepository(api))

    @Test fun `un QR valido muestra el resultado`() = runTest {
        api.onValidateTicket = { ticket }
        val viewModel = viewModel()
        viewModel.onQrDetected("v1.t1.firma")
        advanceUntilIdle()
        assertEquals(ScanPhase.VALID, viewModel.uiState.value.phase)
        assertEquals(ticket, viewModel.uiState.value.ticket)
        assertEquals(listOf("v1.t1.firma"), api.validatedQrCodes)
    }

    @Test fun `una entrada usada conserva el motivo y su hora`() = runTest {
        api.onValidateTicket = {
            throw problem(
                409, ProblemTypes.TICKET_ALREADY_USED,
                extraJson = """"firstUsedAt":"2026-12-10T20:05:00Z"""",
            )
        }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        assertEquals(ScanPhase.REJECTED, viewModel.uiState.value.phase)
        assertEquals(
            RejectionReason.AlreadyUsed("2026-12-10T20:05:00Z"),
            viewModel.uiState.value.rejection,
        )
    }

    @Test fun `las lecturas repetidas se ignoran mientras valida`() = runTest {
        api.onValidateTicket = { ticket }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        viewModel.onQrDetected("qr")
        viewModel.onQrDetected("otro")
        advanceUntilIdle()
        assertEquals(1, api.validatedQrCodes.size)
    }

    @Test fun `con un resultado no se valida otro QR`() = runTest {
        api.onValidateTicket = { ticket }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        viewModel.onQrDetected("otro")
        advanceUntilIdle()
        assertEquals(listOf("qr"), api.validatedQrCodes)
    }

    @Test fun `escanear otra vuelve al escaneo`() = runTest {
        api.onValidateTicket = { ticket }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        viewModel.scanAnother()
        assertEquals(ScanPhase.SCANNING, viewModel.uiState.value.phase)
        assertNull(viewModel.uiState.value.ticket)
    }

    @Test fun `un error de red se puede reintentar`() = runTest {
        api.onValidateTicket = { throw IOException("sin red") }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        assertEquals(ScanPhase.ERROR, viewModel.uiState.value.phase)
        api.onValidateTicket = { ticket }
        viewModel.retry()
        advanceUntilIdle()
        assertEquals(ScanPhase.VALID, viewModel.uiState.value.phase)
    }

    @Test fun `401 y 403 navegan y se consumen una vez`() = runTest {
        api.onValidateTicket = { throw problem(401, ProblemTypes.UNAUTHENTICATED) }
        val viewModel = viewModel()
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        assertEquals(ScanNavigation.LOGIN, viewModel.navigation.value)
        viewModel.consumeNavigation()
        assertNull(viewModel.navigation.value)

        api.onValidateTicket = { throw problem(403, "/problems/forbidden") }
        viewModel.onQrDetected("qr")
        advanceUntilIdle()
        assertEquals(ScanNavigation.ROLE_HOME, viewModel.navigation.value)
    }
}
