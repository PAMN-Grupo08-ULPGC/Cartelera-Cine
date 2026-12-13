package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class OccupancyScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val context = OccupancyContext(
        movieTitle = "Dune",
        cinemaName = "Cine 1",
        hallName = "Sala 3",
        startsAt = "2026-12-10T20:30:00Z",
    )
    private val figures = OccupancyFigures(capacity = 180, soldCount = 124, validatedCount = 87)

    private fun show(
        uiState: OccupancyUiState,
        onBack: () -> Unit = {},
        onRefresh: () -> Unit = {},
        onRetry: () -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                OccupancyContent(
                    uiState = uiState,
                    onBack = onBack,
                    onRefresh = onRefresh,
                    onRetry = onRetry,
                )
            }
        }
    }

    private fun content(
        warning: Boolean = false,
        isRefreshing: Boolean = false,
    ) = OccupancyUiState(
        context = context,
        status = OccupancyStatus.CONTENT,
        figures = figures,
        lastUpdatedAt = Instant.parse("2026-12-10T20:00:00Z"),
        isRefreshing = isRefreshing,
        refreshWarning = warning,
    )

    @Test fun muestraLaSesionYLasCifras() {
        show(content())
        composeRule.onNodeWithText("Dune").assertIsDisplayed()
        composeRule.onNodeWithText("Cine 1").assertIsDisplayed()
        composeRule.onNodeWithText("180").assertIsDisplayed()
        composeRule.onNodeWithText("124").assertIsDisplayed()
        composeRule.onNodeWithText("87").assertIsDisplayed()
        composeRule.onNodeWithText("37").assertIsDisplayed()
        composeRule.onNodeWithText("Por llegar").assertIsDisplayed()
    }

    @Test fun elBotonDeActualizarLlamaAlViewModel() {
        var refreshes = 0
        show(content(), onRefresh = { refreshes++ })
        composeRule.onNodeWithContentDescription("Actualizar aforo").performClick()
        assertEquals(1, refreshes)
    }

    @Test fun elAvisoDeFalloConservaLasCifras() {
        show(content(warning = true))
        composeRule.onNodeWithText("No se pudo actualizar", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("37").assertIsDisplayed()
    }

    @Test fun unaSesionInexistenteOfreceVolver() {
        var backs = 0
        show(
            OccupancyUiState(status = OccupancyStatus.NOT_FOUND),
            onBack = { backs++ },
        )
        composeRule.onNodeWithText("Sesión no encontrada", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Volver").performClick()
        assertEquals(1, backs)
    }

    @Test fun unErrorDeRedPermiteReintentar() {
        var retries = 0
        show(
            OccupancyUiState(status = OccupancyStatus.ERROR, error = OccupancyError.NETWORK),
            onRetry = { retries++ },
        )
        composeRule.onNodeWithText("Se necesita conexión", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").performClick()
        assertEquals(1, retries)
    }
}
