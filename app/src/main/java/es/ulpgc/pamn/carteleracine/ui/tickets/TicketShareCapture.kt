package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket

/**
 * Captura [TicketShareCard] como imagen cuando [request] pasa a true.
 * La tarjeta se compone invisible: se dibuja en una capa gráfica, no en la pantalla.
 */
@Composable
fun TicketShareCapture(
    ticket: Ticket,
    request: Boolean,
    onImage: (ImageBitmap) -> Unit,
) {
    val graphicsLayer = rememberGraphicsLayer()
    if (request) {
        Box(
            Modifier
                .alpha(0f)
                .drawWithContent {
                    graphicsLayer.record { this@drawWithContent.drawContent() }
                    drawLayer(graphicsLayer)
                },
        ) {
            TicketShareCard(ticket)
        }
    }
    LaunchedEffect(request) {
        if (request) {
            withFrameNanos { }   // composición y medida
            withFrameNanos { }   // dibujo de la capa
            onImage(graphicsLayer.toImageBitmap())
        }
    }
}
