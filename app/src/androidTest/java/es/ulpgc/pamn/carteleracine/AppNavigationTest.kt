package es.ulpgc.pamn.carteleracine

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestStartsAtCatalogAndOnlySeesPublicRoutes() {
        composeRule.onNodeWithText("Cartelera").assertIsDisplayed()
        composeRule.onNodeWithText("Iniciar sesión").assertHasClickAction()
        composeRule.onNodeWithText("Registrarse").assertHasClickAction()
        composeRule.onNodeWithText("Escaneo").assertDoesNotExist()
    }

    @Test
    fun guestSelectingMovieDetailIsRedirectedToLogin() {
        composeRule.onNodeWithText("Detalle de película").performClick()
        composeRule.onNodeWithText("Inicio de sesión").assertIsDisplayed()
    }

    @Test
    fun guestCanOpenRegistrationAndReturnToLogin() {
        composeRule.onNodeWithText("Registrarse").performClick()
        composeRule.onNodeWithText("Registro").assertIsDisplayed()

        composeRule.onNodeWithText("Inicio de sesión").performClick()
        composeRule.onNodeWithText("Inicio de sesión").assertIsDisplayed()
    }
}
