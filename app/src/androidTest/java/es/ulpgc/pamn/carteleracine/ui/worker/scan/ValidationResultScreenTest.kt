package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.validation.RejectionReason
import es.ulpgc.pamn.carteleracine.data.validation.ValidationError
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ValidationResultScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val ticket = TicketValidation(
        ticketId = "t1", showtimeId = "sh1", movieTitle = "Dune",
        cinemaName = "Cine Las Arenas", hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z", seat = SeatLabel("s1", "F", 12),
        validatedAt = "2026-12-10T20:05:00Z",
    )

    private fun show(
        state: WorkerScanUiState,
        onScanAnother: () -> Unit = {},
        onRetry: () -> Unit = {},
        onAforo: (TicketValidation) -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                ValidationResultContent(state, onScanAnother, onRetry, onAforo)
            }
        }
    }

    @Test fun muestraLaEntradaValida() {
        show(WorkerScanUiState(phase = ScanPhase.VALID, ticket = ticket))
        composeRule.onNodeWithText("Entrada válida").assertIsDisplayed()
        composeRule.onNodeWithText("Fila F · Asiento 12").assertIsDisplayed()
    }

    @Test fun abreElAforoDeLaSesion() {
        var selected: TicketValidation? = null
        show(WorkerScanUiState(phase = ScanPhase.VALID, ticket = ticket), onAforo = { selected = it })
        composeRule.onNodeWithText("Ver aforo").performClick()
        assertEquals("sh1", selected?.showtimeId)
    }

    @Test fun muestraLaEntradaYaUsadaConSuHora() {
        show(
            WorkerScanUiState(
                phase = ScanPhase.REJECTED,
                rejection = RejectionReason.AlreadyUsed("2026-12-10T20:05:00Z"),
            ),
        )
        composeRule.onNodeWithText("Entrada ya usada").assertIsDisplayed()
        composeRule.onNodeWithText("Usada el", substring = true).assertIsDisplayed()
    }

    @Test fun muestraElQrInvalido() {
        show(WorkerScanUiState(phase = ScanPhase.REJECTED, rejection = RejectionReason.InvalidQr))
        composeRule.onNodeWithText("QR no válido").assertIsDisplayed()
    }

    @Test fun reintentaUnErrorDeRed() {
        var retries = 0
        show(
            WorkerScanUiState(phase = ScanPhase.ERROR, error = ValidationError.NETWORK),
            onRetry = { retries++ },
        )
        composeRule.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }

    @Test fun escanearOtraVuelveAlEscaneo() {
        var another = 0
        show(
            WorkerScanUiState(phase = ScanPhase.VALID, ticket = ticket),
            onScanAnother = { another++ },
        )
        composeRule.onNodeWithText("Escanear otra").performClick()
        assertEquals(1, another)
    }
}
