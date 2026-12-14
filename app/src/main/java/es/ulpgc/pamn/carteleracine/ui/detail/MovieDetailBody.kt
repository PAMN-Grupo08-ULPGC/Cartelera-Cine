package es.ulpgc.pamn.carteleracine.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieDetail
import es.ulpgc.pamn.carteleracine.ui.components.AgeRatingBadge
import es.ulpgc.pamn.carteleracine.ui.components.Pill
import es.ulpgc.pamn.carteleracine.ui.components.PosterImage
import es.ulpgc.pamn.carteleracine.ui.components.SectionHeader
import java.time.LocalDate

const val DETAIL_POSTER_FALLBACK_TAG = "detail-poster-fallback"

@Composable
fun MovieDetailBody(
    uiState: MovieDetailUiState,
    onDaySelected: (LocalDate) -> Unit,
    onShowtimeSelected: (String) -> Unit,
) {
    val movie = uiState.movie ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        MovieHero(movie)
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionHeader(stringResource(R.string.detail_synopsis))
            Text(movie.synopsis, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

/** Cabecera del prototipo 08: el cartel de fondo, difuminado, y encima el cartel y los datos. */
@Composable
private fun MovieHero(movie: MovieDetail) {
    val background = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxWidth().height(280.dp)) {
        PosterImage(
            url = movie.posterUrl,
            title = movie.title,
            contentDescription = null,
            showTitleOnFallback = false,
            modifier = Modifier.fillMaxSize().blur(24.dp).alpha(0.7f),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, background.copy(alpha = 0.6f), background)),
            ),
        )
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            PosterImage(
                url = movie.posterUrl,
                title = movie.title,
                contentDescription = stringResource(R.string.detail_poster_description, movie.title),
                fallbackTag = DETAIL_POSTER_FALLBACK_TAG,
                modifier = Modifier.size(width = 120.dp, height = 180.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .border(1.dp, Color.White.copy(alpha = 0.15f), MaterialTheme.shapes.medium),
            )
            Column(
                Modifier.padding(start = 16.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AgeRatingBadge(movie.ageRating)
                    Pill(stringResource(R.string.catalog_duration, movie.durationMinutes))
                }
                Text(movie.title, style = MaterialTheme.typography.headlineMedium)
                Pill(movie.genre, contentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer)
            }
        }
    }
}
