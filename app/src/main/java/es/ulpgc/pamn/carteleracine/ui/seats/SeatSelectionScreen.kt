package es.ulpgc.pamn.carteleracine.ui.seats

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Card
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Booking
import es.ulpgc.pamn.carteleracine.data.remote.dto.Seat
import es.ulpgc.pamn.carteleracine.data.remote.dto.SeatMap
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import es.ulpgc.pamn.carteleracine.ui.state.UiState
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val SPANISH = Locale.forLanguageTag("es-ES")
private const val CENTS_PER_EURO = 100.0

/** «Escoger asiento» (spec app 002). No navega: avisa a quien la muestra con los callbacks. */
@Composable
fun SeatSelectionScreen(
    showtimeId: String,
    movieTitle: String,
    onBooked: (Booking, SeatMap) -> Unit,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
    viewModel: SeatSelectionViewModel =
        viewModel(key = showtimeId, factory = SeatSelectionViewModel.factory(showtimeId)),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(Unit) { viewModel.onShown() }
    LaunchedEffect(uiState.booking) {
        val booking = uiState.booking
        val seatMap = (uiState.map as? UiState.Success)?.data
        if (booking != null && seatMap != null) {
            onBooked(booking, seatMap)
            viewModel.onBookedHandled()
        }
    }
    LaunchedEffect(uiState.isSessionExpired) {
        if (uiState.isSessionExpired) {
            onSessionExpired()
            viewModel.onSessionExpiredHandled()
        }
    }
    SeatSelectionContent(movieTitle, uiState, viewModel::toggleSeat, viewModel::book, viewModel::load, onBack)
}

@Composable
fun SeatSelectionContent(
    movieTitle: String,
    uiState: SeatSelectionUiState,
    onSeatClick: (Seat) -> Unit, onBook: () -> Unit, onRetry: () -> Unit, onBack: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTopBar(title = stringResource(R.string.seats_title), onBack = onBack)
        when (val map = uiState.map) {
            UiState.Loading -> LoadingState(stringResource(R.string.loading))
            UiState.Empty -> Text(stringResource(R.string.seats_empty))
            is UiState.Error -> {
                Notice(SeatNotice.valueOf(map.message))
                PrimaryButton(text = stringResource(R.string.retry), onClick = onRetry)
            }
            is UiState.Success -> {
                // Toda la zona se desplaza en vertical para que quepa con la fuente grande
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(movieTitle, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        stringResource(R.string.seats_showtime, formatStart(map.data.startsAt), map.data.hallName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    SeatMapView(map.data, uiState.selectedIds, onSeatClick, Modifier.fillMaxWidth().padding(top = 8.dp))
                    Text(stringResource(R.string.seats_legend), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                }
                uiState.notice?.let { Notice(it) }
                // Resumen fijo abajo, como en el prototipo 06
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(stringResource(R.string.seats_count, uiState.selectedIds.size, MAX_SEATS),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(uiState.selectedSeats.joinToString { it.row + it.number },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                stringResource(R.string.seats_total, formatPrice(uiState.totalCents)),
                                style = MaterialTheme.typography.titleLarge,
                            )
                        }
                        PrimaryButton(
                            text = stringResource(R.string.seats_continue),
                            onClick = onBook,
                            enabled = uiState.selectedIds.isNotEmpty() &&
                                uiState.notice != SeatNotice.SHOWTIME_CLOSED,
                            loading = uiState.isBooking,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Notice(notice: SeatNotice) = Text(
    stringResource(
        when (notice) {
            SeatNotice.MAX_REACHED -> R.string.seats_error_max
            SeatNotice.SEATS_UNAVAILABLE -> R.string.seats_error_unavailable
            SeatNotice.SHOWTIME_CLOSED -> R.string.seats_error_closed
            SeatNotice.NOT_FOUND -> R.string.seats_error_not_found
            SeatNotice.NETWORK -> R.string.error_network
            SeatNotice.UNEXPECTED -> R.string.error_unexpected
        }
    ),
    color = MaterialTheme.colorScheme.error,
    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
)

/** Hora de la sesión en la zona horaria del dispositivo. */
internal fun formatStart(startsAt: String): String = DateTimeFormatter.ofPattern("EEEE d MMMM · HH:mm", SPANISH)
    .format(Instant.parse(startsAt).atZone(ZoneId.systemDefault()))

internal fun formatPrice(cents: Int): String =
    NumberFormat.getCurrencyInstance(SPANISH).format(cents / CENTS_PER_EURO)

@Composable
private fun SeatSelectionPreview(uiState: SeatSelectionUiState) = CarteleraCineTheme {
    Surface { SeatSelectionContent("Dune: Parte Dos", uiState, {}, {}, {}, {}) }
}

@Preview(showBackground = true, name = "Cargando")
@Composable
private fun LoadingPreview() = SeatSelectionPreview(SeatSelectionUiState())

@Preview(showBackground = true, name = "Mapa")
@Composable
private fun MapPreview() = SeatSelectionPreview(SeatSelectionUiState(map = UiState.Success(previewSeatMap)))

@Preview(showBackground = true, name = "Con selección")
@Composable
private fun SelectionPreview() = SeatSelectionPreview(
    SeatSelectionUiState(map = UiState.Success(previewSeatMap), selectedIds = setOf("B3", "B5"))
)

@Preview(showBackground = true, name = "Error")
@Composable
private fun ErrorPreview() = SeatSelectionPreview(
    SeatSelectionUiState(map = UiState.Error(SeatNotice.NETWORK.name))
)
