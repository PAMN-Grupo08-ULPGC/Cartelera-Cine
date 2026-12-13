package es.ulpgc.pamn.carteleracine.ui.worker.occupancy

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.occupancy.OccupancyError
import es.ulpgc.pamn.carteleracine.ui.detail.formatShowtimeTime
import java.time.ZoneId

/** Aforo de una sesión (spec app 006). */
@Composable
fun OccupancyScreen(
    context: OccupancyContext?,
    onBack: () -> Unit,
    onLogin: () -> Unit,
    onRoleHome: () -> Unit,
    viewModel: OccupancyViewModel = viewModel(factory = OccupancyViewModel.factory(context)),
) {
    val uiState by viewModel.uiState.collectAsState()
    LifecycleStartEffect(viewModel) {
        viewModel.start()
        onStopOrDispose { viewModel.stop() }
    }
    LaunchedEffect(uiState.navigation) {
        when (uiState.navigation) {
            OccupancyNavigation.Login -> { onLogin(); viewModel.consumeNavigation() }
            OccupancyNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            null -> Unit
        }
    }
    OccupancyContent(
        uiState = uiState,
        onBack = onBack,
        onRefresh = viewModel::refresh,
        onRetry = viewModel::retry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OccupancyContent(
    uiState: OccupancyUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.occupancy_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(
                        onClick = onRefresh,
                        enabled = uiState.status == OccupancyStatus.CONTENT,
                    ) {
                        Icon(Icons.Outlined.Refresh, stringResource(R.string.occupancy_refresh))
                    }
                },
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding),
        ) {
            when (uiState.status) {
                OccupancyStatus.LOADING -> LoadingOccupancy()
                OccupancyStatus.NOT_FOUND -> AforoMessage(
                    message = stringResource(R.string.occupancy_not_found),
                    actionLabel = stringResource(R.string.back),
                    onAction = onBack,
                )
                OccupancyStatus.ERROR -> AforoMessage(
                    message = stringResource(uiState.error.aforoMessageRes()),
                    actionLabel = stringResource(R.string.retry),
                    onAction = onRetry,
                )
                OccupancyStatus.CONTENT -> FiguresBody(uiState)
            }
        }
    }
}

@Composable
private fun FiguresBody(uiState: OccupancyUiState) {
    val figures = uiState.figures ?: return
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        uiState.context?.let { ContextHeader(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(stringResource(R.string.occupancy_capacity), figures.capacity, Modifier.weight(1f))
            StatCard(stringResource(R.string.occupancy_sold), figures.soldCount, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(stringResource(R.string.occupancy_validated), figures.validatedCount, Modifier.weight(1f))
            StatCard(stringResource(R.string.occupancy_remaining), figures.remaining, Modifier.weight(1f))
        }
        uiState.lastUpdatedAt?.let { updated ->
            Text(
                text = stringResource(
                    R.string.occupancy_updated_at,
                    formatUpdatedAt(updated, ZoneId.systemDefault()),
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (uiState.refreshWarning) {
            Text(
                text = stringResource(R.string.occupancy_refresh_warning),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun ContextHeader(context: OccupancyContext) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(context.movieTitle, style = MaterialTheme.typography.headlineSmall)
        Text(
            text = context.cinemaName,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(
                R.string.occupancy_session_meta,
                context.hallName,
                formatShowtimeTime(context.startsAt, ZoneId.systemDefault()) ?: context.startsAt,
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun StatCard(label: String, value: Int, modifier: Modifier = Modifier) {
    Card(modifier = modifier.heightIn(min = 96.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp)
                .semantics(mergeDescendants = true) {},
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(value.toString(), style = MaterialTheme.typography.headlineLarge)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LoadingOccupancy() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.occupancy_loading_detail),
            modifier = Modifier.padding(top = 12.dp),
        )
    }
}

@Composable
private fun AforoMessage(message: String, actionLabel: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Button(
            onClick = onAction,
            modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
        ) {
            Text(actionLabel)
        }
    }
}

private fun OccupancyError?.aforoMessageRes(): Int = when (this) {
    OccupancyError.NETWORK -> R.string.occupancy_offline
    else -> R.string.error_unexpected
}
