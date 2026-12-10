package es.ulpgc.pamn.carteleracine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import es.ulpgc.pamn.carteleracine.ui.navigation.AppNavigation
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val sessionStore = (application as CarteleraApplication).container.sessionStore
        setContent {
            CarteleraCineTheme {
                AppNavigation(sessionStore)
            }
        }
    }
}
