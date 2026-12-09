package es.ulpgc.pamn.carteleracine.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

data class PlaceholderLink(val label: String, val route: String)

/** Contenido temporal para destinos cuya pantalla aún no está integrada. */
@Composable
fun PlaceholderDestination(
    title: String,
    links: List<PlaceholderLink> = emptyList(),
    onNavigate: (String) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = title)
        links.forEach { link ->
            TextButton(
                onClick = { onNavigate(link.route) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            ) {
                Text(text = link.label)
            }
        }
    }
}
