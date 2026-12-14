package es.ulpgc.pamn.carteleracine

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import es.ulpgc.pamn.carteleracine.notifications.SessionReminderNotifications
import es.ulpgc.pamn.carteleracine.ui.navigation.AppNavigation
import es.ulpgc.pamn.carteleracine.ui.navigation.resetCodeFrom
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

class MainActivity : ComponentActivity() {
    /** Código del enlace de recuperación pendiente de usar; solo en memoria (RNF-05). */
    private var resetCode by mutableStateOf<String?>(null)

    /** Entrada que pide abrir una notificación; se consume al navegar. */
    private var openTicketId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Tema oscuro siempre: iconos claros en las barras del sistema
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // Solo la primera vez: al girar la pantalla el intent es el mismo y no hay que repetirlo
        if (savedInstanceState == null) {
            resetCode = resetCodeFrom(intent.dataString)
            openTicketId = intent.getStringExtra(SessionReminderNotifications.EXTRA_TICKET_ID)
        }
        val sessionStore = (application as CarteleraApplication).container.sessionStore
        setContent {
            CarteleraCineTheme {
                // Fondo del tema en la raíz: las pantallas sin Scaffold no deben dejar ver el de la ventana
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    AppNavigation(
                        sessionStore,
                        resetCode,
                        onResetCodeConsumed = { resetCode = null },
                        openTicketId = openTicketId,
                        onOpenTicketConsumed = { openTicketId = null },
                    )
                }
            }
        }
    }

    /** El enlace o la notificación llegan con la app ya abierta (`singleTask`). */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        resetCodeFrom(intent.dataString)?.let { resetCode = it }
        intent.getStringExtra(SessionReminderNotifications.EXTRA_TICKET_ID)?.let { openTicketId = it }
    }
}
