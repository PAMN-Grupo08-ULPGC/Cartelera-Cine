package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Ticket

const val TICKET_SHARE_CARD_TAG = "ticket-share-card"
const val TICKET_SHARE_QR_TAG = "ticket-share-qr"

/** Imagen que se comparte de una entrada (spec app 008): datos y QR, siempre clara y legible. */
@Composable
fun TicketShareCard(ticket: Ticket, modifier: Modifier = Modifier) {
    // La imagen no debe depender del tema ni de la fuente del sistema
    CompositionLocalProvider(
        LocalDensity provides Density(LocalDensity.current.density, fontScale = 1f),
    ) {
        Column(
            modifier = modifier
                .width(360.dp)
                .background(Color.White)
                .padding(24.dp)
                .testTag(TICKET_SHARE_CARD_TAG),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = ticket.movieTitle,
                color = Color.Black,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "${ticket.cinemaName} · ${ticket.hallName}",
                color = Color.DarkGray,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
            Text(text = formatSession(ticket.startsAt), color = Color.Black, fontSize = 16.sp)
            Text(
                text = stringResource(R.string.ticket_seat, ticket.seat.row, ticket.seat.number),
                color = Color.Black,
                fontSize = 16.sp,
            )
            QrCodeView(
                content = ticket.qrCode,
                contentDescription = stringResource(R.string.ticket_qr_description),
                modifier = Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .testTag(TICKET_SHARE_QR_TAG),
            )
            Text(
                text = stringResource(R.string.app_name),
                color = Color.Gray,
                fontSize = 12.sp,
            )
        }
    }
}
