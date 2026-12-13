package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.ui.components.AppTopBar
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.MessageState
import java.time.LocalDate

const val MOVIE_DETAIL_LOADING_TAG = "detail-loading"
const val MOVIE_DETAIL_MESSAGE_TAG = "detail-message"

@Composable
fun MovieDetailScreen(
    onBack: () -> Unit,
    onShowtimeSelected: (String) -> Unit,
    onLoginRequired: () -> Unit,
    onRoleHome: () -> Unit,
    onBackToCatalog: () -> Unit,
    viewModel: MovieDetailViewModel = viewModel(factory = MovieDetailViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    LaunchedEffect(uiState.navigation) {
        when (val navigation = uiState.navigation) {
            is MovieDetailNavigation.SeatMap -> {
                onShowtimeSelected(navigation.showtimeId)
                viewModel.consumeNavigation()
            }
            MovieDetailNavigation.Login -> { onLoginRequired(); viewModel.consumeNavigation() }
            MovieDetailNavigation.RoleHome -> { onRoleHome(); viewModel.consumeNavigation() }
            null -> Unit
        }
    }
    MovieDetailContent(
        uiState = uiState,
        onBack = onBack,
        onRetry = viewModel::retry,
        onDaySelected = viewModel::onDaySelected,
        onShowtimeSelected = viewModel::onShowtimeSelected,
        onBackToCatalog = onBackToCatalog,
    )
}

@Composable
fun MovieDetailContent(
    uiState: MovieDetailUiState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onDaySelected: (LocalDate) -> Unit,
    onShowtimeSelected: (String) -> Unit,
    onBackToCatalog: () -> Unit,
) {
    Scaffold(
        topBar = {
            AppTopBar(
                title = uiState.cinema?.name ?: stringResource(R.string.detail_title),
                onBack = onBack,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (uiState.status) {
                MovieDetailStatus.LOADING -> LoadingState(
                    label = stringResource(R.string.detail_loading),
                    modifier = Modifier.testTag(MOVIE_DETAIL_LOADING_TAG),
                )
                MovieDetailStatus.CONTENT, MovieDetailStatus.EMPTY ->
                    MovieDetailBody(uiState, onDaySelected, onShowtimeSelected)
                MovieDetailStatus.OFFLINE -> OfflineState(uiState, onRetry)
                MovieDetailStatus.ERROR -> MessageState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(uiState.error.messageRes()),
                    actionLabel = stringResource(
                        if (uiState.error == MovieDetailUiError.NOT_FOUND) {
                            R.string.detail_back_to_catalog
                        } else {
                            R.string.detail_retry
                        },
                    ),
                    onAction = if (uiState.error == MovieDetailUiError.NOT_FOUND) {
                        onBackToCatalog
                    } else {
                        onRetry
                    },
                    modifier = Modifier.testTag(MOVIE_DETAIL_MESSAGE_TAG),
                )
            }
        }
    }
}

@Composable
private fun OfflineState(uiState: MovieDetailUiState, onRetry: () -> Unit) {
    val movie = uiState.fallback ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(movie.title, style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.detail_movie_meta, movie.durationMinutes, movie.ageRating),
            style = MaterialTheme.typography.bodySmall,
        )
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            shape = MaterialTheme.shapes.medium,
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Outlined.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.detail_offline_notice),
                        modifier = Modifier.padding(start = 8.dp),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.detail_retry))
                }
            }
        }
    }
}

private fun MovieDetailUiError?.messageRes(): Int = when (this) {
    MovieDetailUiError.NETWORK -> R.string.error_network
    MovieDetailUiError.NOT_FOUND -> R.string.detail_not_found
    MovieDetailUiError.UNEXPECTED, null -> R.string.error_unexpected
}
