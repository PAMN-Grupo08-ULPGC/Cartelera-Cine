package es.ulpgc.pamn.carteleracine.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppComponentsTest {
    @get:Rule val composeRule = createComposeRule()

    private fun setContent(content: @Composable () -> Unit) {
        composeRule.setContent {
            CarteleraCineTheme(darkTheme = true) { content() }
        }
    }

    @Test fun laBarraSuperiorMuestraElTituloYVuelveAtras() {
        var backs = 0
        setContent { AppTopBar(title = "Aforo", onBack = { backs++ }) }
        composeRule.onNodeWithText("Aforo").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Volver").performClick()
        assertEquals(1, backs)
    }

    @Test fun elBotonPrincipalLlamaASuAccion() {
        var clicks = 0
        setContent { PrimaryButton(text = "Continuar", onClick = { clicks++ }) }
        composeRule.onNodeWithText("Continuar").performClick()
        assertEquals(1, clicks)
    }

    @Test fun unBotonDeshabilitadoNoLlama() {
        var clicks = 0
        setContent { PrimaryButton(text = "Continuar", onClick = { clicks++ }, enabled = false) }
        composeRule.onNodeWithText("Continuar").performClick()
        assertEquals(0, clicks)
    }

    @Test fun elCampoDeTextoEscribe() {
        var value by mutableStateOf("")
        setContent { AppTextField(value = value, onValueChange = { value = it }, label = "Correo") }
        composeRule.onNodeWithText("Correo").assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).performTextInput("a@b.es")
        assertEquals("a@b.es", value)
    }

    @Test fun elMensajeMuestraTituloCuerpoYAccion() {
        var actions = 0
        setContent {
            MessageState(
                icon = Icons.Outlined.CloudOff,
                title = "Sin conexión",
                body = "Se necesita red.",
                actionLabel = "Reintentar",
                onAction = { actions++ },
            )
        }
        composeRule.onNodeWithText("Sin conexión").assertIsDisplayed()
        composeRule.onNodeWithText("Se necesita red.").assertIsDisplayed()
        composeRule.onNodeWithText("Reintentar").performClick()
        assertEquals(1, actions)
    }

    @Test fun laCargaMuestraSuEtiqueta() {
        setContent { LoadingState("Cargando…") }
        composeRule.onNodeWithText("Cargando…").assertIsDisplayed()
    }

    @Test fun elDialogoMuestraTituloYContenido() {
        setContent {
            AppDialog(title = "Tu cuenta", onDismiss = {}) { Text("Cerrar sesión") }
        }
        composeRule.onNodeWithText("Tu cuenta").assertIsDisplayed()
        composeRule.onNodeWithText("Cerrar sesión").assertIsDisplayed()
    }
}
