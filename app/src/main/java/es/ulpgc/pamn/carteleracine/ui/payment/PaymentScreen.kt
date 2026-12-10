package es.ulpgc.pamn.carteleracine.ui.payment

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.booking.Checkout
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatLabel
import es.ulpgc.pamn.carteleracine.ui.seats.formatPrice
import es.ulpgc.pamn.carteleracine.ui.seats.formatStart
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

private const val SECONDS_PER_MINUTE = 60

/** «Pago simulado» (spec app 003). No navega: avisa a quien la muestra con los callbacks. */
@Composable
fun PaymentScreen(
    bookingId: String,
    onBack: () -> Unit,
    onViewTickets: () -> Unit,
    onGoToCatalog: () -> Unit,
    viewModel: PaymentViewModel = viewModel(key = bookingId, factory = PaymentViewModel.factory(bookingId)),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.isClosed) {
        if (uiState.isClosed) {
            viewModel.onClosedHandled()
            onBack()
        }
    }
    // Tras pagar no se vuelve al formulario: atrás lleva a la cartelera
    BackHandler { if (uiState.phase == PaymentPhase.PAID) onGoToCatalog() else viewModel.cancel() }

    val purchase = uiState.purchase
    if (purchase != null) {
        PurchaseConfirmation(purchase, uiState.checkout?.booking?.seats.orEmpty(), onViewTickets, onGoToCatalog)
    } else {
        PaymentContent(uiState, viewModel::pay, viewModel::cancel, onGoToCatalog)
    }
}

@Composable
fun PaymentContent(uiState: PaymentUiState, onPay: () -> Unit, onBack: () -> Unit, onGoToCatalog: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(stringResource(R.string.payment_title), style = MaterialTheme.typography.headlineSmall)
        }
        val checkout = uiState.checkout
        when {
            checkout == null || uiState.phase == PaymentPhase.UNAVAILABLE -> {
                Alert(stringResource(R.string.payment_unavailable))
                WideButton(stringResource(R.string.detail_back_to_catalog), onClick = onGoToCatalog)
            }
            uiState.phase == PaymentPhase.EXPIRED -> {
                Alert(stringResource(R.string.payment_expired))
                WideButton(stringResource(R.string.payment_back_to_seats), onClick = onBack)
            }
            else -> PaymentForm(checkout, uiState, onPay)
        }
    }
}

@Composable
private fun ColumnScope.PaymentForm(checkout: Checkout, uiState: PaymentUiState, onPay: () -> Unit) {
    val total = formatPrice(checkout.booking.totalCents)
    // Todo salvo el botón se desplaza, para que quepa con la fuente grande
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.payment_test_mode), color = MaterialTheme.colorScheme.primary)
        PaymentSummary(checkout)
        Text(stringResource(R.string.payment_card_title), style = MaterialTheme.typography.titleMedium)
        TestCardField(R.string.payment_card_holder, R.string.payment_test_holder)
        TestCardField(R.string.payment_card_number, R.string.payment_test_number)
        TestCardField(R.string.payment_card_expiry, R.string.payment_test_expiry)
        TestCardField(R.string.payment_card_cvv, R.string.payment_test_cvv)
        Text(stringResource(R.string.payment_card_warning), style = MaterialTheme.typography.bodySmall)
    }
    Text(
        stringResource(
            R.string.payment_time_left,
            uiState.remainingSeconds / SECONDS_PER_MINUTE,
            uiState.remainingSeconds % SECONDS_PER_MINUTE,
        ),
        style = MaterialTheme.typography.titleMedium,
    )
    uiState.notice?.let {
        Alert(stringResource(if (it == PaymentNotice.NETWORK) R.string.error_network else R.string.error_unexpected))
    }
    Button(
        onClick = onPay,
        enabled = uiState.phase == PaymentPhase.READY,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) {
        when {
            uiState.phase != PaymentPhase.READY -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            uiState.notice != null -> Text(stringResource(R.string.retry))
            else -> Text(stringResource(R.string.payment_pay, total))
        }
    }
}

@Composable
private fun PaymentSummary(checkout: Checkout) = Card(Modifier.fillMaxWidth()) {
    val seats = checkout.booking.seats
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(checkout.movieTitle, style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.seats_showtime, formatStart(checkout.startsAt), checkout.hallName))
        Text(stringResource(R.string.payment_seats, seats.joinToString { it.row + it.number }))
        if (seats.isNotEmpty()) {
            val price = formatPrice(checkout.booking.totalCents / seats.size)
            Text(pluralStringResource(R.plurals.payment_tickets, seats.size, seats.size, price))
        }
        Text(
            stringResource(R.string.seats_total, formatPrice(checkout.booking.totalCents)),
            style = MaterialTheme.typography.titleLarge,
        )
    }
}

/** Datos ficticios de solo lectura: nada de esto se envía al servidor. */
@Composable
private fun TestCardField(label: Int, value: Int) = OutlinedTextField(
    value = stringResource(value),
    onValueChange = {},
    readOnly = true,
    label = { Text(stringResource(label)) },
    modifier = Modifier.fillMaxWidth(),
)

@Composable
private fun Alert(text: String) = Text(
    text,
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

@Composable
private fun WideButton(text: String, onClick: () -> Unit) =
    Button(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text(text) }

private val previewCheckout = Checkout(
    Booking("b1", "s1", listOf(SeatLabel("s6", "E", 6), SeatLabel("s7", "E", 7)), 1840, "2026-12-20T19:00:00Z"),
    "Dune: Parte Dos", "Sala 1", "2026-12-20T19:45:00Z",
)

@Composable
private fun PaymentPreview(uiState: PaymentUiState) = CarteleraCineTheme {
    Surface { PaymentContent(uiState, {}, {}, {}) }
}

@Preview(showBackground = true, name = "Pago")
@Composable
private fun ReadyPreview() = PaymentPreview(PaymentUiState(previewCheckout, remainingSeconds = 452))

@Preview(showBackground = true, name = "Pagando")
@Composable
private fun PayingPreview() = PaymentPreview(
    PaymentUiState(previewCheckout, remainingSeconds = 452, phase = PaymentPhase.PAYING)
)

@Preview(showBackground = true, name = "Error")
@Composable
private fun ErrorPreview() = PaymentPreview(
    PaymentUiState(previewCheckout, remainingSeconds = 452, notice = PaymentNotice.NETWORK)
)

@Preview(showBackground = true, name = "Caducada")
@Composable
private fun ExpiredPreview() = PaymentPreview(PaymentUiState(previewCheckout, phase = PaymentPhase.EXPIRED))
