package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import es.ulpgc.pamn.carteleracine.R
import java.time.LocalDate

const val DETAIL_POSTER_FALLBACK_TAG = "detail-poster-fallback"

@Composable
fun MovieDetailBody(
    uiState: MovieDetailUiState,
    onDaySelected: (LocalDate) -> Unit,
    onShowtimeSelected: (String) -> Unit,
) {
    val movie = uiState.movie ?: return
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            MoviePoster(movie.posterUrl, movie.title)
            Column(
                Modifier.padding(start = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(movie.title, style = MaterialTheme.typography.headlineSmall)
                Text(
                    movie.genre,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(
                        R.string.detail_movie_meta,
                        movie.durationMinutes,
                        movie.ageRating,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        Text(stringResource(R.string.detail_synopsis), style = MaterialTheme.typography.titleMedium)
        Text(movie.synopsis, style = MaterialTheme.typography.bodyMedium)
        if (uiState.days.isEmpty()) {
            Text(
                stringResource(R.string.detail_empty_showtimes),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        } else {
            ShowtimeSection(
                days = uiState.days,
                selectedDay = uiState.selectedDay,
                zone = uiState.zone,
                onDaySelected = onDaySelected,
                onShowtimeSelected = onShowtimeSelected,
            )
        }
    }
}

@Composable
private fun MoviePoster(posterUrl: String, title: String) {
    SubcomposeAsyncImage(
        model = posterUrl,
        contentDescription = stringResource(R.string.detail_poster_description, title),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(width = 120.dp, height = 180.dp).clip(RoundedCornerShape(8.dp)),
        loading = { PosterFallback() },
        error = { PosterFallback() },
    )
}

@Composable
private fun PosterFallback() {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag(DETAIL_POSTER_FALLBACK_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Movie,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
