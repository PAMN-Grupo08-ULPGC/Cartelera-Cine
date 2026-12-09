package es.ulpgc.pamn.carteleracine

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.data.remote.dto.AuthSession
import es.ulpgc.pamn.carteleracine.data.remote.dto.Role
import es.ulpgc.pamn.carteleracine.data.remote.dto.User
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationSessionIntegrationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val sessionStore
        get() = (composeRule.activity.application as CarteleraApplication)
            .container.sessionStore

    @Test
    fun customerSessionResumesPendingMovieDetail() {
        composeRule.onNodeWithText("Detalle de película").performClick()
        composeRule.onNodeWithText("Inicio de sesión").assertIsDisplayed()

        sessionStore.save(
            AuthSession(
                token = "test-token",
                user = User("customer-id", "Cliente", "cliente@test.invalid", Role.CUSTOMER),
            ),
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Detalle de película").assertIsDisplayed()
    }

    @Test
    fun workerSessionNavigatesToScanAndLogoutToLogin() {
        sessionStore.save(
            AuthSession(
                token = "test-token",
                user = User("worker-id", "Trabajador", "trabajador@test.invalid", Role.WORKER),
            ),
        )

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Escaneo de entradas").assertIsDisplayed()

        sessionStore.clear()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Inicio de sesión").assertIsDisplayed()

        val activity = composeRule.activity
        activity.runOnUiThread {
            activity.onBackPressedDispatcher.onBackPressed()
        }
        composeRule.onAllNodesWithText("Escaneo de entradas").assertCountEquals(0)
    }

    @After
    fun clearSession() {
        sessionStore.clear()
    }
}
