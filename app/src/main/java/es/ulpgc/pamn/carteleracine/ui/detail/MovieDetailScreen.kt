package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

@OptIn(ExperimentalMaterial3Api::class)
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
            TopAppBar(
                title = { Text(uiState.cinema?.name ?: stringResource(R.string.detail_title)) },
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
                MovieDetailStatus.LOADING -> LoadingState()
                MovieDetailStatus.CONTENT, MovieDetailStatus.EMPTY ->
                    MovieDetailBody(uiState, onDaySelected, onShowtimeSelected)
                MovieDetailStatus.OFFLINE -> OfflineState(uiState, onRetry)
                MovieDetailStatus.ERROR -> ErrorState(uiState.error, onRetry, onBackToCatalog)
            }
        }
    }
}

@Composable
private fun LoadingState() {
    Column(
        Modifier.fillMaxSize().testTag(MOVIE_DETAIL_LOADING_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.detail_loading), modifier = Modifier.padding(top = 12.dp))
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
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CloudOff, contentDescription = null)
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

@Composable
private fun ErrorState(
    error: MovieDetailUiError?,
    onRetry: () -> Unit,
    onBackToCatalog: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().padding(24.dp).testTag(MOVIE_DETAIL_MESSAGE_TAG),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            Icons.Outlined.CloudOff,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(error.messageRes()),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (error == MovieDetailUiError.NOT_FOUND) {
            Button(
                onClick = onBackToCatalog,
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.detail_back_to_catalog)) }
        } else {
            Button(
                onClick = onRetry,
                modifier = Modifier.padding(top = 16.dp).heightIn(min = 48.dp),
            ) { Text(stringResource(R.string.detail_retry)) }
        }
    }
}

private fun MovieDetailUiError?.messageRes(): Int = when (this) {
    MovieDetailUiError.NETWORK -> R.string.error_network
    MovieDetailUiError.NOT_FOUND -> R.string.detail_not_found
    MovieDetailUiError.UNEXPECTED, null -> R.string.error_unexpected
}
