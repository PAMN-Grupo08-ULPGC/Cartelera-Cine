package es.ulpgc.pamn.carteleracine.ui.worker.scan

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketValidation
import es.ulpgc.pamn.carteleracine.data.validation.RejectionReason
import es.ulpgc.pamn.carteleracine.data.validation.ValidationError
import es.ulpgc.pamn.carteleracine.ui.components.OutlinedActionButton
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton

@Composable
fun ValidationResultScreen(
    viewModel: WorkerScanViewModel,
    onScanAnother: () -> Unit,
    onAforo: (TicketValidation) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    ValidationResultContent(
        state = state,
        onScanAnother = {
            viewModel.scanAnother()
            onScanAnother()
        },
        onRetry = viewModel::retry,
        onAforo = onAforo,
    )
}

@Composable
internal fun ValidationResultContent(
    state: WorkerScanUiState,
    onScanAnother: () -> Unit,
    onRetry: () -> Unit,
    onAforo: (TicketValidation) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.validation_title), style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(16.dp))
        when (state.phase) {
            ScanPhase.VALID -> ValidResult(state.ticket, onAforo, onScanAnother)
            ScanPhase.REJECTED -> RejectedResult(state.rejection, onScanAnother)
            ScanPhase.ERROR -> ErrorResult(state.error, onRetry, onScanAnother)
            else -> ValidatingResult()
        }
    }
}

@Composable
private fun ValidResult(
    ticket: TicketValidation?,
    onAforo: (TicketValidation) -> Unit,
    onScanAnother: () -> Unit,
) {
    if (ticket == null) return
    val green = if (isSystemInDarkTheme()) Color(0xFF81C784) else Color(0xFF2E7D32)
    ResultHeader(Icons.Default.CheckCircle, green, stringResource(R.string.validation_valid_title))
    Text(
        text = stringResource(R.string.validation_movie_meta, ticket.movieTitle, ticket.cinemaName),
        style = MaterialTheme.typography.headlineSmall,
        textAlign = TextAlign.Center,
    )
    Text(stringResource(R.string.validation_hall, ticket.hallName))
    Spacer(Modifier.height(16.dp))
    Text(
        text = stringResource(R.string.ticket_seat, ticket.seat.row, ticket.seat.number),
        style = MaterialTheme.typography.titleLarge,
    )
    Text(stringResource(R.string.validation_session, formatDateTime(ticket.startsAt)))
    Text(stringResource(R.string.validation_validated_at, formatDateTime(ticket.validatedAt)))
    Spacer(Modifier.height(24.dp))
    PrimaryButton(
        text = stringResource(R.string.validation_view_occupancy),
        onClick = { onAforo(ticket) },
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedActionButton(
        text = stringResource(R.string.validation_scan_another),
        onClick = onScanAnother,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun RejectedResult(reason: RejectionReason?, onScanAnother: () -> Unit) {
    val red = MaterialTheme.colorScheme.error
    val (title, detail) = when (reason) {
        is RejectionReason.AlreadyUsed ->
            stringResource(R.string.validation_rejected_used_title) to
                reason.firstUsedAt?.let { stringResource(R.string.ticket_used_on, formatDateTime(it)) }
        is RejectionReason.OutsideTimeWindow ->
            stringResource(R.string.validation_rejected_time_title) to
                reason.showtimeStartsAt?.let {
                    stringResource(R.string.validation_showtime_starts, formatDateTime(it))
                }
        RejectionReason.InvalidQr ->
            stringResource(R.string.validation_rejected_invalid_title) to
                stringResource(R.string.validation_rejected_invalid_detail)
        RejectionReason.InvalidRequest, null ->
            stringResource(R.string.validation_rejected_request_title) to null
    }
    ResultHeader(Icons.Default.Cancel, red, title)
    detail?.let { Text(it, textAlign = TextAlign.Center) }
    Spacer(Modifier.height(24.dp))
    PrimaryButton(
        text = stringResource(R.string.validation_scan_another),
        onClick = onScanAnother,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ErrorResult(
    error: ValidationError?,
    onRetry: () -> Unit,
    onScanAnother: () -> Unit,
) {
    val message = stringResource(
        if (error == ValidationError.NETWORK) R.string.error_network else R.string.error_unexpected,
    )
    ResultHeader(Icons.Default.Cancel, MaterialTheme.colorScheme.error, message)
    Spacer(Modifier.height(24.dp))
    PrimaryButton(
        text = stringResource(R.string.retry),
        onClick = onRetry,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedActionButton(
        text = stringResource(R.string.validation_scan_another),
        onClick = onScanAnother,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ValidatingResult() {
    CircularProgressIndicator()
    Spacer(Modifier.height(16.dp))
    Text(stringResource(R.string.scan_validating))
}

@Composable
private fun ResultHeader(icon: ImageVector, tint: Color, title: String) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(72.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = tint,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
    )
    Spacer(Modifier.height(16.dp))
}
