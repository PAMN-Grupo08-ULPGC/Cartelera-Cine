package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class OccupancySessionsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val c1 = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1, -15.4)
    private val c2 = Cinema("c2", "Cine 2", "Calle 2", 28.2, -15.5)
    private val showtime = CinemaShowtime("sh1", "Dune", "Sala 3", "2026-12-10T20:30:00Z")
    private val today = LocalDate.of(2026, 12, 10)

    private fun state(
        status: OccupancySessionsStatus = OccupancySessionsStatus.CONTENT,
        sessions: List<CinemaShowtime> = listOf(showtime),
        error: OccupancyError? = null,
        isRefreshing: Boolean = false,
    ) = OccupancySessionsUiState(
        status = status,
        cinemas = listOf(c1, c2),
        selectedCinema = c1,
        selectedDate = today,
        today = today,
        zone = ZoneId.of("UTC"),
        sessions = sessions,
        isRefreshing = isRefreshing,
        error = error,
    )

    private fun show(
        uiState: OccupancySessionsUiState,
        onCinemaSelected: (String) -> Unit = {},
        onPreviousDay: () -> Unit = {},
        onNextDay: () -> Unit = {},
        onRetry: () -> Unit = {},
        onSessionSelected: (CinemaShowtime) -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                OccupancySessionsContent(
                    uiState = uiState,
                    onBack = {},
                    onCinemaSelected = onCinemaSelected,
                    onPreviousDay = onPreviousDay,
                    onNextDay = onNextDay,
                    onRetry = onRetry,
                    onSessionSelected = onSessionSelected,
                )
            }
        }
    }

    @Test fun muestraLasSesionesDelDia() {
        show(state())
        composeRule.onNodeWithText("Hoy").assertIsDisplayed()
        composeRule.onNodeWithText("Dune").assertIsDisplayed()
        composeRule.onNodeWithText("Sala 3", substring = true).assertIsDisplayed()
    }

    @Test fun cambiarDeCineEntregaElNuevoId() {
        var selected: String? = null
        show(state(), onCinemaSelected = { selected = it })
        composeRule.onNodeWithText("Cine: Cine Las Arenas").performClick()
        composeRule.onNodeWithText("Cine 2").performClick()
        assertEquals("c2", selected)
    }

    @Test fun lasFlechasCambianDeDia() {
        var next = 0
        var previous = 0
        show(state(), onNextDay = { next++ }, onPreviousDay = { previous++ })
        composeRule.onNodeWithContentDescription("Día siguiente").performClick()
        composeRule.onNodeWithContentDescription("Día anterior").performClick()
        assertEquals(1, next)
        assertEquals(1, previous)
    }

    @Test fun sinSesionesMuestraElAvisoDeVacio() {
        show(state(status = OccupancySessionsStatus.EMPTY, sessions = emptyList()))
        composeRule.onNodeWithText("No hay sesiones este día").assertIsDisplayed()
    }

    @Test fun unErrorDeRedPermiteReintentar() {
        var retries = 0
        show(
            state(
                status = OccupancySessionsStatus.ERROR,
                sessions = emptyList(),
                error = OccupancyError.NETWORK,
            ),
            onRetry = { retries++ },
        )
        composeRule.onNodeWithText("No hay conexión", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }

    @Test fun un404AvisaDeQueHayQueElegirOtroCine() {
        show(
            state(
                status = OccupancySessionsStatus.ERROR,
                sessions = emptyList(),
                error = OccupancyError.NOT_FOUND,
            ),
        )
        composeRule.onNodeWithText("Cine no disponible", substring = true).assertIsDisplayed()
    }
}
