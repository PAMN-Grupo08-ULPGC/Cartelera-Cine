package es.ulpgc.pamn.carteleracine

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import es.ulpgc.pamn.carteleracine.ui.navigation.AppNavigation
import es.ulpgc.pamn.carteleracine.ui.navigation.resetCodeFrom
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

class MainActivity : ComponentActivity() {
    /** Código del enlace de recuperación pendiente de usar; solo en memoria (RNF-05). */
    private var resetCode by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Solo la primera vez: al girar la pantalla el intent es el mismo y no hay que repetirlo
        if (savedInstanceState == null) resetCode = resetCodeFrom(intent.dataString)
        val sessionStore = (application as CarteleraApplication).container.sessionStore
        setContent {
            CarteleraCineTheme {
                AppNavigation(sessionStore, resetCode, onResetCodeConsumed = { resetCode = null })
            }
        }
    }

    /** El enlace se pulsa con la app ya abierta (`singleTask`). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        resetCodeFrom(intent.dataString)?.let { resetCode = it }
    }
}
