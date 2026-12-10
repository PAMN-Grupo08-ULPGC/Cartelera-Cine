package es.ulpgc.pamn.carteleracine.ui.payment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Purchase
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.ui.seats.formatPrice
import es.ulpgc.pamn.carteleracine.ui.seats.formatStart
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Confirmación de la compra (spec app 003). [seats] son los asientos pagados. */
@Composable
fun PurchaseConfirmation(
    purchase: Purchase,
    seats: List<SeatLabel>,
    onViewTickets: () -> Unit,
    onGoToCatalog: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.payment_done_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(purchase.movieTitle, style = MaterialTheme.typography.titleLarge)
                Text(purchase.cinemaName)
                Text(formatStart(purchase.startsAt))
                Text(stringResource(R.string.payment_seats, seats.joinToString { it.row + it.number }))
                Text(
                    stringResource(R.string.seats_total, formatPrice(purchase.totalCents)),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
        Button(onClick = onViewTickets, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.payment_view_tickets))
        }
        OutlinedButton(onClick = onGoToCatalog, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.detail_back_to_catalog))
        }
    }
}

@Preview(showBackground = true, name = "Confirmación")
@Composable
private fun PurchaseConfirmationPreview() = CarteleraCineTheme {
    Surface {
        PurchaseConfirmation(
            Purchase("p1", "2026-12-20T19:00:00Z", "Dune: Parte Dos", "Cine Las Arenas",
                "2026-12-20T19:45:00Z", 2760, emptyList()),
            listOf(SeatLabel("s6", "E", 6), SeatLabel("s7", "E", 7)),
            {}, {},
        )
    }
}
