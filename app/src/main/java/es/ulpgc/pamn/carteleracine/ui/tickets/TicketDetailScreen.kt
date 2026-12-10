package es.ulpgc.pamn.carteleracine.ui.tickets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.TicketStatus

const val TICKET_DETAIL_QR_TAG = "ticket-detail-qr"

@Composable
fun TicketDetailScreen(
    onBack: () -> Unit,
    onLoginRequired: () -> Unit,
    onRoleHome: () -> Unit,
    viewModel: TicketDetailViewModel = viewModel(factory = TicketDetailViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.navigation) {
        when (uiState.navigation) {
            TicketsNavigation.Login -> { onLoginRequired(); viewModel.consumeNavigation() }
            TicketsNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            else -> Unit
        }
    }
    TicketDetailContent(uiState = uiState, onBack = onBack, onRetry = viewModel::retry)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TicketDetailContent(
    uiState: TicketDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.ticket_detail_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (uiState.status) {
                TicketDetailStatus.LOADING -> LoadingState()
                TicketDetailStatus.ERROR -> MessageState(
                    message = stringResource(uiState.error.messageRes()),
                    action = stringResource(R.string.tickets_retry),
                    onAction = onRetry,
                )
                TicketDetailStatus.CONTENT -> TicketBody(uiState)
            }
        }
    }
}

@Composable
private fun TicketBody(uiState: TicketDetailUiState) {
    val ticket = uiState.ticket ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            ticket.movieTitle,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            "${ticket.cinemaName} · ${ticket.hallName}",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Text(formatSession(ticket.startsAt), style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(R.string.ticket_seat, ticket.seat.row, ticket.seat.number),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = statusLabel(ticket.status),
            style = MaterialTheme.typography.labelLarge,
            color = if (ticket.status == TicketStatus.USED) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.primary
            },
        )
        ticket.usedAt?.let {
            Text(
                stringResource(R.string.ticket_used_on, formatSession(it)),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (uiState.fromCache) {
            Text(
                stringResource(R.string.tickets_offline_notice),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
        QrCodeView(
            content = ticket.qrCode,
            contentDescription = stringResource(R.string.ticket_qr_description),
            modifier = Modifier
                .padding(top = 16.dp)
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .testTag(TICKET_DETAIL_QR_TAG),
        )
    }
}
