package es.ulpgc.pamn.carteleracine

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.support.GrantLocationPermissionRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppNavigationTest {
    @get:Rule(order = 0)
    val grantLocation = GrantLocationPermissionRule()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun guestStartsAtCatalogWithoutWorkerDestinations() {
        composeRule.onNodeWithText("Cartelera").assertIsDisplayed()
        composeRule.onNodeWithText("Escaneo").assertDoesNotExist()
    }
}
