package es.ulpgc.pamn.carteleracine.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.SubcomposeAsyncImage
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.ui.components.AppTextField
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.MessageState
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Etiqueta de prueba del marcador que sustituye al póster mientras carga o falla. */
const val POSTER_FALLBACK_TAG = "catalog-poster-fallback"

/** Cartelera y selección de cine (spec app 002). */
@Composable
fun CatalogScreen(
    onMovieSelected: (String) -> Unit,
    viewModel: CatalogViewModel = viewModel(factory = CatalogViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsState()
    RequestLocationPermission { granted -> if (granted) viewModel.retry() }
    CatalogContent(
        uiState = uiState,
        onCinemaSelected = viewModel::onCinemaSelected,
        onQueryChange = viewModel::onQueryChange,
        onGenreChange = viewModel::onGenreChange,
        onRetry = viewModel::retry,
        onMovieSelected = onMovieSelected,
    )
}

@Composable
fun CatalogContent(
    uiState: CatalogUiState,
    onCinemaSelected: (String) -> Unit,
    onQueryChange: (String) -> Unit,
    onGenreChange: (String?) -> Unit,
    onRetry: () -> Unit,
    onMovieSelected: (String) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.catalog_title), style = MaterialTheme.typography.headlineMedium)
        val selected = uiState.selectedCinema
        if (selected != null) CinemaSelector(uiState.cinemas, selected, onCinemaSelected)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when {
                uiState.status == CatalogStatus.LOADING ->
                    LoadingState(stringResource(R.string.catalog_loading))
                uiState.status == CatalogStatus.ERROR -> MessageState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(uiState.error.messageRes()),
                    actionLabel = stringResource(R.string.catalog_retry),
                    onAction = onRetry,
                )
                uiState.status == CatalogStatus.NO_CACHE_FOR_CINEMA -> MessageState(
                    icon = Icons.Outlined.CloudOff,
                    title = stringResource(R.string.catalog_no_cache_title),
                    body = stringResource(R.string.catalog_no_cache_body, selected?.name.orEmpty()),
                    actionLabel = stringResource(R.string.catalog_retry),
                    onAction = onRetry,
                )
                else -> CatalogBody(uiState, onQueryChange, onGenreChange, onRetry, onMovieSelected)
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
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Icon(Icons.Outlined.LocationOn, contentDescription = null)
            Text(
                text = selected.name,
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
private fun CatalogBody(
    uiState: CatalogUiState,
    onQueryChange: (String) -> Unit,
    onGenreChange: (String?) -> Unit,
    onRetry: () -> Unit,
    onMovieSelected: (String) -> Unit,
) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (uiState.isCached) CachedNotice(uiState.selectedCinema?.name.orEmpty(), onRetry)
        SearchField(uiState.query, onQueryChange)
        GenreChips(uiState.genres, uiState.genre, onGenreChange)
        when {
            uiState.movies.isEmpty() -> MessageState(
                icon = Icons.Outlined.Movie,
                title = stringResource(R.string.catalog_empty),
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            uiState.visibleMovies.isEmpty() -> MessageState(
                icon = Icons.Outlined.SearchOff,
                title = stringResource(R.string.catalog_no_matches),
                actionLabel = stringResource(R.string.catalog_clear_filters),
                onAction = { onQueryChange(""); onGenreChange(null) },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
            else -> MovieList(
                movies = uiState.visibleMovies,
                onMovieSelected = onMovieSelected,
                modifier = Modifier.fillMaxWidth().weight(1f),
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit) {
    AppTextField(
        value = query,
        onValueChange = onQueryChange,
        label = stringResource(R.string.catalog_search),
        leadingIcon = Icons.Outlined.Search,
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Outlined.Close, stringResource(R.string.catalog_clear_search))
                }
            }
        },
    )
}

@Composable
private fun GenreChips(genres: List<String>, selected: String?, onGenreChange: (String?) -> Unit) {
    if (genres.isEmpty()) return
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onGenreChange(null) },
                label = { Text(stringResource(R.string.catalog_all_genres)) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
        items(genres) { genre ->
            FilterChip(
                selected = selected == genre,
                onClick = { onGenreChange(if (selected == genre) null else genre) },
                label = { Text(genre) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}

@Composable
private fun CachedNotice(cinemaName: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null,
                tint = MaterialTheme.colorScheme.primary)
            Text(
                text = stringResource(R.string.catalog_cached_notice, cinemaName),
                modifier = Modifier.padding(horizontal = 8.dp).weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onRetry, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.catalog_retry))
            }
        }
    }
}

@Composable
private fun MovieList(
    movies: List<MovieSummary>,
    onMovieSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(movies, key = { it.id }) { movie ->
            MovieCard(movie) { onMovieSelected(movie.id) }
        }
    }
}

@Composable
private fun MovieCard(movie: MovieSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Poster(movie)
            Column(
                modifier = Modifier.padding(start = 12.dp).weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(movie.title, style = MaterialTheme.typography.titleMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(movie.genre, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.catalog_movie_meta, movie.durationMinutes, movie.ageRating),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Poster(movie: MovieSummary) {
    SubcomposeAsyncImage(
        model = movie.posterUrl,
        contentDescription = stringResource(R.string.catalog_poster_description, movie.title),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(width = 84.dp, height = 126.dp).clip(RoundedCornerShape(8.dp)),
        loading = { PosterFallback() },
        error = { PosterFallback() },
    )
}

@Composable
private fun PosterFallback() {
    Box(
        modifier = Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .testTag(POSTER_FALLBACK_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Movie, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun CatalogError?.messageRes(): Int = when (this) {
    CatalogError.NETWORK -> R.string.error_network
    CatalogError.UNEXPECTED, null -> R.string.error_unexpected
}

private val previewCinema = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1, -15.4)

@Preview(showBackground = true, name = "Cartelera con aviso de caché")
@Composable
private fun CatalogCachedPreview() = CarteleraCineTheme(darkTheme = false) {
    CatalogContent(
        uiState = CatalogUiState(
            status = CatalogStatus.CONTENT,
            cinemas = listOf(previewCinema),
            selectedCinema = previewCinema,
            movies = listOf(MovieSummary("m1", "Dune", "Ciencia ficción", 155, "12", "")),
            isCached = true,
        ),
        onCinemaSelected = {}, onQueryChange = {}, onGenreChange = {},
        onRetry = {}, onMovieSelected = {},
    )
}
