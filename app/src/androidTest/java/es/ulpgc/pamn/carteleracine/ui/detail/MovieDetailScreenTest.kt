package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.data.remote.dto.ShowtimeSummary
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class MovieDetailScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val cinema = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1, -15.4)
    private val summary = MovieSummary(
        "m1", "Dune", "Ciencia ficción", 155, "12", "",
    )
    private val movie = MovieDetail(
        summary.id, summary.title, summary.genre, summary.durationMinutes,
        summary.ageRating, summary.posterUrl, "Paul Atreides...",
        listOf(
            ShowtimeSummary("s1", "2026-12-10T19:30:00Z", "Sala 3", 750, false),
            ShowtimeSummary("s2", "2026-12-10T21:00:00Z", "Sala 1", 800, true),
            ShowtimeSummary("s3", "2026-12-11T18:00:00Z", "Sala 2", 700, false),
        ),
    )
    private val days = groupShowtimesByDay(
        movie.showtimes,
        LocalDate.of(2026, 12, 10),
        ZoneOffset.UTC,
    )

    private fun state(
        status: MovieDetailStatus = MovieDetailStatus.CONTENT,
        movie: MovieDetail? = this.movie,
        fallback: MovieSummary? = null,
        days: List<ShowtimeDay> = this.days,
        error: MovieDetailUiError? = null,
    ) = MovieDetailUiState(
        status = status,
        movie = movie,
        fallback = fallback,
        cinema = cinema,
        days = days,
        selectedDate = days.firstOrNull()?.date,
        zone = ZoneOffset.UTC,
        error = error,
    )

    private fun show(
        uiState: MovieDetailUiState,
        onShowtimeSelected: (String) -> Unit = {},
        onDaySelected: (LocalDate) -> Unit = {},
        onRetry: () -> Unit = {},
        onBackToCatalog: () -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                MovieDetailContent(
                    uiState = uiState,
                    onBack = {},
                    onRetry = onRetry,
                    onDaySelected = onDaySelected,
                    onShowtimeSelected = onShowtimeSelected,
                    onBackToCatalog = onBackToCatalog,
                )
            }
        }
    }

    @Test fun muestraLaFichaYLasSesiones() {
        show(state())
        composeRule.onNodeWithText("Cine Las Arenas").assertIsDisplayed()
        composeRule.onNodeWithText("Dune").assertIsDisplayed()
        composeRule.onNodeWithText("Sesiones").assertIsDisplayed()
        composeRule.onNodeWithText("19:30").assertIsDisplayed()
        composeRule.onNodeWithText("Sala 3 · 7,50 €").assertIsDisplayed()
    }

    @Test fun unaPeliculaSinSesionesTieneSuMensaje() {
        show(state(status = MovieDetailStatus.EMPTY, days = emptyList()))
        composeRule.onNodeWithText("No hay sesiones disponibles").assertIsDisplayed()
    }

    @Test fun sinConexionAvisaYOfreceReintentar() {
        show(
            state(
                status = MovieDetailStatus.OFFLINE,
                movie = null,
                fallback = summary,
                days = emptyList(),
            ),
        )
        composeRule.onNodeWithText(
            "Sin conexión: no se pueden cargar las sesiones. Se muestran los datos guardados.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").assertIsDisplayed()
    }

    @Test fun unErrorDeRedOfreceReintentar() {
        show(
            state(
                status = MovieDetailStatus.ERROR,
                movie = null,
                days = emptyList(),
                error = MovieDetailUiError.NETWORK,
            ),
        )
        composeRule.onNodeWithText(
            "No hay conexión. Comprueba tu red e inténtalo de nuevo.",
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").assertIsDisplayed()
    }

    @Test fun un404OfreceVolverALaCartelera() {
        show(
            state(
                status = MovieDetailStatus.ERROR,
                movie = null,
                days = emptyList(),
                error = MovieDetailUiError.NOT_FOUND,
            ),
        )
        composeRule.onNodeWithText("Esta película ya no está disponible en este cine.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Volver a la cartelera").assertIsDisplayed()
    }

    @Test fun unaSesionAgotadaNoSePuedePulsar() {
        show(state())
        composeRule.onNodeWithTag(showtimeTag("s2")).assertIsNotEnabled()
        composeRule.onNodeWithText("Agotada", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test fun unaSesionDisponibleAvisaDeLaSeleccion() {
        var selected: String? = null
        show(state(), onShowtimeSelected = { selected = it })
        composeRule.onNodeWithTag(showtimeTag("s1")).performClick()
        assertEquals("s1", selected)
    }

    @Test fun cambiarDeDiaAvisaDeLaFecha() {
        var selected: LocalDate? = null
        show(state(), onDaySelected = { selected = it })
        composeRule.onNodeWithText("Mañana").performClick()
        assertEquals(LocalDate.of(2026, 12, 11), selected)
    }

    @Test fun unPosterSinImagenMuestraElMarcador() {
        show(state())
        composeRule.onNodeWithTag(DETAIL_POSTER_FALLBACK_TAG, useUnmergedTree = true)
            .assertIsDisplayed()
    }
}
