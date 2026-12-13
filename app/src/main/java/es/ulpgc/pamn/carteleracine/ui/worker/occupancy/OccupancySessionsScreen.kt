package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.CinemaShowtime
import es.ulpgc.pamn.carteleracine.ui.detail.dayLabel
import es.ulpgc.pamn.carteleracine.ui.detail.formatShowtimeTime
import java.time.LocalDate
import java.time.ZoneId

/** Consulta de sesiones por cine y día (spec app 006). */
@Composable
fun OccupancySessionsScreen(
    onBack: () -> Unit,
    onSessionSelected: (OccupancyContext, String) -> Unit,
    onLogin: () -> Unit,
    onRoleHome: () -> Unit,
    viewModel: OccupancySessionsViewModel = viewModel(factory = OccupancySessionsViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.navigation) {
        when (uiState.navigation) {
            SessionsNavigation.Login -> { onLogin(); viewModel.consumeNavigation() }
            SessionsNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            null -> Unit
        }
    }
    OccupancySessionsContent(
        uiState = uiState,
        onBack = onBack,
        onCinemaSelected = viewModel::onCinemaSelected,
        onPreviousDay = viewModel::onPreviousDay,
        onNextDay = viewModel::onNextDay,
        onRetry = viewModel::retry,
        onSessionSelected = { showtime ->
            uiState.selectedCinema?.let { cinema ->
                onSessionSelected(
                    OccupancyContext(
                        movieTitle = showtime.movieTitle,
                        cinemaName = cinema.name,
                        hallName = showtime.hallName,
                        startsAt = showtime.startsAt,
                    ),
                    showtime.id,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccupancySessionsContent(
    uiState: OccupancySessionsUiState,
    onBack: () -> Unit,
    onCinemaSelected: (String) -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onRetry: () -> Unit,
    onSessionSelected: (CinemaShowtime) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.occupancy_sessions_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            uiState.selectedCinema?.let { cinema ->
                CinemaSelector(uiState.cinemas, cinema, onCinemaSelected)
            }
            DaySelector(uiState.selectedDate, uiState.today, onPreviousDay, onNextDay)
            when (uiState.status) {
                OccupancySessionsStatus.LOADING -> LoadingSessions()
                OccupancySessionsStatus.EMPTY -> OccupancyMessage(
                    message = stringResource(R.string.occupancy_empty),
                )
                OccupancySessionsStatus.ERROR -> OccupancyMessage(
                    message = stringResource(uiState.error.messageRes()),
                    actionLabel = stringResource(R.string.retry),
                    onAction = onRetry,
                )
                OccupancySessionsStatus.CONTENT -> SessionList(
                    sessions = uiState.sessions,
                    isRefreshing = uiState.isRefreshing,
                    zone = uiState.zone,
                    onSessionSelected = onSessionSelected,
                )
            }
        }
    }
}

@Composable
private fun CinemaSelector(
    cinemas: List<Cinema>,
    selected: Cinema,
    onCinemaSelected: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null)
            Text(
                text = stringResource(R.string.occupancy_select_cinema, selected.name),
                modifier = Modifier.padding(horizontal = 8.dp).weight(1f, fill = false),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            cinemas.forEach { cinema ->
                DropdownMenuItem(
                    text = { Text(cinema.name) },
                    onClick = { expanded = false; onCinemaSelected(cinema.id) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun DaySelector(
    selectedDate: LocalDate,
    today: LocalDate,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onPreviousDay) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                stringResource(R.string.occupancy_previous_day),
            )
        }
        Text(
            text = dayLabel(selectedDate, today),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        IconButton(onClick = onNextDay) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowForward,
                stringResource(R.string.occupancy_next_day),
            )
        }
    }
}

@Composable
private fun LoadingSessions() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.occupancy_loading), modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun OccupancyMessage(
    message: String,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (actionLabel != null) {
            Button(
                onClick = onAction,
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun SessionList(
    sessions: List<CinemaShowtime>,
    isRefreshing: Boolean,
    zone: ZoneId,
    onSessionSelected: (CinemaShowtime) -> Unit,
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            items(sessions, key = { it.id }) { showtime ->
                SessionRow(showtime, zone) { onSessionSelected(showtime) }
            }
        }
    }
}

@Composable
private fun SessionRow(showtime: CinemaShowtime, zone: ZoneId, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = showtime.movieTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(
                    R.string.occupancy_session_meta,
                    showtime.hallName,
                    formatShowtimeTime(showtime.startsAt, zone) ?: showtime.startsAt,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun OccupancyError?.messageRes(): Int = when (this) {
    OccupancyError.NOT_FOUND -> R.string.occupancy_cinema_unavailable
    OccupancyError.NETWORK -> R.string.error_network
    else -> R.string.error_unexpected
}
