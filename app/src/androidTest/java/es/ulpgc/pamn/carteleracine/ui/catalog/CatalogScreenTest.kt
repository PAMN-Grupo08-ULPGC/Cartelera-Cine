package es.ulpgc.pamn.carteleracine.ui.catalog

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val cinema = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1, -15.4)
    private val dune = MovieSummary("m1", "Dune", "Ciencia ficción", 155, "12", "")

    private fun contentState(
        movies: List<MovieSummary> = listOf(dune),
        query: String = "",
        isCached: Boolean = false,
    ) = CatalogUiState(
        status = CatalogStatus.CONTENT, cinemas = listOf(cinema), selectedCinema = cinema,
        movies = movies, query = query, isCached = isCached,
    )

    private fun show(state: CatalogUiState) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                CatalogContent(state, {}, {}, {}, {}, {})
            }
        }
    }

    @Test fun muestraElSelectorConElCineActivo() {
        show(contentState())
        composeRule.onNodeWithText("Cine Las Arenas").assertIsDisplayed()
    }

    @Test fun avisaCuandoLaCarteleraEsGuardada() {
        show(contentState(isCached = true))
        composeRule.onNodeWithText("Sin conexión: última cartelera guardada de Cine Las Arenas.")
            .assertIsDisplayed()
    }

    @Test fun unaCarteleraVaciaTieneSuPropioMensaje() {
        show(contentState(movies = emptyList()))
        composeRule.onNodeWithText("Este cine no tiene películas disponibles.").assertIsDisplayed()
    }

    @Test fun sinCoincidenciasOfreceLimpiarFiltros() {
        show(contentState(query = "zzz"))
        composeRule.onNodeWithText("No hay películas que coincidan").assertIsDisplayed()
        composeRule.onNodeWithText("Limpiar filtros").assertIsDisplayed()
    }

    @Test fun unPosterSinImagenMuestraElMarcador() {
        show(contentState())
        composeRule.onNodeWithTag(POSTER_FALLBACK_TAG, useUnmergedTree = true).assertIsDisplayed()
    }
}
