package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WorkerScanScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private fun show(
        state: WorkerScanUiState,
        hasCamera: Boolean = true,
        onRequestPermission: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
        scanner: @Composable (Boolean, (String) -> Unit) -> Unit = { enabled, onQrCode ->
            Text(if (enabled) "Escaner activo" else "Escaner pausado")
            Button(onClick = { onQrCode("v1.t1.firma") }) { Text("Simular QR") }
        },
        onQrCode: (String) -> Unit = {},
        onAforo: () -> Unit = {},
    ) {
        composeRule.setContent {
            CarteleraCineTheme(dynamicColor = false) {
                WorkerScanContent(
                    state, hasCamera, onRequestPermission, onOpenSettings, scanner, onQrCode, onAforo,
                )
            }
        }
    }

    @Test fun sinPermisoExplicaYLoPide() {
        var requests = 0
        show(
            WorkerScanUiState(permission = CameraPermission.DENIED_CAN_ASK),
            onRequestPermission = { requests++ },
        )
        composeRule.onNodeWithText("Permiso de cámara").assertIsDisplayed()
        composeRule.onNodeWithText("Permitir cámara").performClick()
        assertEquals(1, requests)
    }

    @Test fun permisoDenegadoParaSiempreAbreAjustes() {
        var settings = 0
        show(
            WorkerScanUiState(permission = CameraPermission.DENIED_PERMANENT),
            onOpenSettings = { settings++ },
        )
        composeRule.onNodeWithText("Abrir ajustes").performClick()
        assertEquals(1, settings)
    }

    @Test fun sinCamaraLoIndica() {
        show(WorkerScanUiState(), hasCamera = false)
        composeRule.onNodeWithText("Este dispositivo no tiene cámara para leer el QR.")
            .assertIsDisplayed()
    }

    @Test fun conPermisoEntregaElQrLeido() {
        var scanned: String? = null
        show(WorkerScanUiState(permission = CameraPermission.GRANTED), onQrCode = { scanned = it })
        composeRule.onNodeWithText("Simular QR").performClick()
        assertEquals("v1.t1.firma", scanned)
    }

    @Test fun mientrasValidaPausaElEscaner() {
        show(
            WorkerScanUiState(
                permission = CameraPermission.GRANTED,
                phase = ScanPhase.VALIDATING,
            ),
        )
        composeRule.onNodeWithText("Validando la entrada…").assertIsDisplayed()
        composeRule.onNodeWithText("Escaner pausado").assertIsDisplayed()
    }

    @Test fun elBotonDeAforoAbreLaConsulta() {
        var opened = 0
        show(WorkerScanUiState(permission = CameraPermission.GRANTED), onAforo = { opened++ })
        composeRule.onNodeWithText("Aforo").performClick()
        assertEquals(1, opened)
    }
}
