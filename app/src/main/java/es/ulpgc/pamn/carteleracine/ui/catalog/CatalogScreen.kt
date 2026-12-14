package es.ulpgc.pamn.carteleracine.ui.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import es.ulpgc.pamn.carteleracine.R
import es.ulpgc.pamn.carteleracine.data.remote.dto.Cinema
import es.ulpgc.pamn.carteleracine.data.remote.dto.MovieSummary
import es.ulpgc.pamn.carteleracine.ui.components.AgeRatingBadge
import es.ulpgc.pamn.carteleracine.ui.components.AppTextField
import es.ulpgc.pamn.carteleracine.ui.components.LoadingState
import es.ulpgc.pamn.carteleracine.ui.components.MessageState
import es.ulpgc.pamn.carteleracine.ui.components.Pill
import es.ulpgc.pamn.carteleracine.ui.components.PosterImage
import es.ulpgc.pamn.carteleracine.ui.components.PrimaryButton
import es.ulpgc.pamn.carteleracine.ui.components.SectionHeader
import es.ulpgc.pamn.carteleracine.ui.theme.Amber
import es.ulpgc.pamn.carteleracine.ui.theme.AmberDeep
import es.ulpgc.pamn.carteleracine.ui.theme.CarteleraCineTheme

/** Etiqueta de prueba del marcador que sustituye al póster mientras carga o falla. */
const val POSTER_FALLBACK_TAG = "catalog-poster-fallback"

/** Mínimo de películas para mostrar una destacada sin repetir media cartelera. */
private const val MIN_MOVIES_FOR_FEATURED = 3

/** Cartelera y selección de cine (spec app 002), con el aspecto de los prototipos 01 y 02. */
@Composable
fun CatalogScreen(
    onMovieSelected: (String) -> Unit,
    isLoggedIn: Boolean = false,
    onAccount: () -> Unit = {},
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
        isLoggedIn = isLoggedIn,
        onAccount = onAccount,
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
    isLoggedIn: Boolean = false,
    onAccount: () -> Unit = {},
) {
    Column(Modifier.fillMaxSize()) {
        CatalogHeader(uiState.cinemas, uiState.selectedCinema, onCinemaSelected, isLoggedIn, onAccount)
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val selected = uiState.selectedCinema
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

/** Cabecera: cine activo (abre el selector) y acceso a la cuenta. */
@Composable
private fun CatalogHeader(
    cinemas: List<Cinema>,
    selected: Cinema?,
    onCinemaSelected: (String) -> Unit,
    isLoggedIn: Boolean,
    onAccount: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (selected != null) CinemaSelector(cinemas, selected, onCinemaSelected)
        }
        if (isLoggedIn) {
            FilledIconButton(
                onClick = onAccount,
                modifier = Modifier.size(48.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = colors.primary),
            ) {
                Icon(Icons.Outlined.Person, contentDescription = stringResource(R.string.account_open))
            }
        } else {
            OutlinedButton(
                onClick = onAccount,
                modifier = Modifier.heightIn(min = 48.dp),
                border = BorderStroke(1.dp, colors.primary),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(stringResource(R.string.account_sign_in), color = colors.primary,
                    style = MaterialTheme.typography.labelLarge)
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
    val colors = MaterialTheme.colorScheme
    val chooseCinema = stringResource(R.string.catalog_choose_cinema)
    Box {
        Row(
            modifier = Modifier.clip(MaterialTheme.shapes.medium)
                .clickable(onClickLabel = chooseCinema) { expanded = true }
                .heightIn(min = 48.dp).padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(colors.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null, tint = colors.primary)
            }
            Column(Modifier.padding(start = 12.dp).weight(1f, fill = false)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(selected.name, style = MaterialTheme.typography.titleMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = colors.primary)
                }
                Text(selected.address, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            cinemas.forEach { cinema ->
                DropdownMenuItem(
                    text = {
                        Text(cinema.name, color = if (cinema.id == selected.id) colors.primary else colors.onSurface)
                    },
                    leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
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
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (uiState.isCached) CachedNotice(uiState.selectedCinema?.name.orEmpty(), onRetry)
            SearchField(uiState.query, onQueryChange)
        }
        GenreChips(uiState.movies, uiState.genres, uiState.genre, onGenreChange)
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
                // La destacada solo sin filtros: con ellos, la lista ya es lo que se busca
                featured = uiState.visibleMovies.firstOrNull()?.takeIf {
                    uiState.query.isBlank() && uiState.genre == null &&
                        uiState.visibleMovies.size >= MIN_MOVIES_FOR_FEATURED
                },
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
private fun GenreChips(
    movies: List<MovieSummary>,
    genres: List<String>,
    selected: String?,
    onGenreChange: (String?) -> Unit,
) {
    if (genres.isEmpty()) return
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
        item {
            GenreChip(stringResource(R.string.catalog_all_genres), movies.size, selected == null) {
                onGenreChange(null)
            }
        }
        items(genres) { genre ->
            GenreChip(genre, movies.count { it.genre == genre }, selected == genre) {
                onGenreChange(if (selected == genre) null else genre)
            }
        }
    }
}

/** Chip de género con su número de películas, relleno de acento cuando está activo. */
@Composable
private fun GenreChip(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(start = 8.dp).clip(CircleShape)
                    .background(if (selected) colors.onPrimary.copy(alpha = 0.15f) else colors.surfaceContainerHighest)
                    .padding(horizontal = 7.dp, vertical = 1.dp),
            )
        },
        modifier = Modifier.heightIn(min = 48.dp),
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colors.surfaceContainerHigh,
            labelColor = colors.onSurface,
            selectedContainerColor = colors.primary,
            selectedLabelColor = colors.onPrimary,
        ),
        border = null,
    )
}

@Composable
private fun CachedNotice(cinemaName: String, onRetry: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary)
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
    featured: MovieSummary?,
    onMovieSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        if (featured != null) {
            item(key = "featured") { FeaturedMovie(featured) { onMovieSelected(featured.id) } }
        }
        item(key = "section") {
            SectionHeader(
                title = stringResource(R.string.catalog_now_showing),
                modifier = Modifier.padding(top = 4.dp),
                trailing = { Pill(movies.size.toString()) },
            )
        }
        items(movies, key = { it.id }) { movie ->
            MovieCard(movie) { onMovieSelected(movie.id) }
        }
    }
}

/** Tarjeta grande de la película destacada, con su cartel de fondo (prototipos 01 y 02). */
@Composable
private fun FeaturedMovie(movie: MovieSummary, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth().height(260.dp),
    ) {
        Box(Modifier.fillMaxSize()) {
            PosterImage(
                url = movie.posterUrl,
                title = movie.title,
                contentDescription = null,
                showTitleOnFallback = false,
                modifier = Modifier.fillMaxSize().blur(12.dp),
            )
            // Oscurece la parte de abajo para que el texto se lea sobre cualquier cartel
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to Color.Black.copy(alpha = 0.25f),
                        1f to MaterialTheme.colorScheme.background.copy(alpha = 0.96f),
                    ),
                ),
            )
            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill(stringResource(R.string.catalog_featured), contentColor = Amber, containerColor = AmberDeep)
                    AgeRatingBadge(movie.ageRating)
                    Pill(stringResource(R.string.catalog_duration, movie.durationMinutes),
                        contentColor = Color.White, containerColor = Color.Black.copy(alpha = 0.45f))
                }
                Text(movie.title, style = MaterialTheme.typography.headlineMedium, color = Color.White,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(movie.genre, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                PrimaryButton(
                    text = stringResource(R.string.catalog_see_showtimes),
                    onClick = onClick,
                    icon = Icons.Outlined.Schedule,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun MovieCard(movie: MovieSummary, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainer),
        shape = MaterialTheme.shapes.large,
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            PosterImage(
                url = movie.posterUrl,
                title = movie.title,
                contentDescription = stringResource(R.string.catalog_poster_description, movie.title),
                fallbackTag = POSTER_FALLBACK_TAG,
                modifier = Modifier.size(width = 92.dp, height = 138.dp).clip(MaterialTheme.shapes.medium),
            )
            Column(
                modifier = Modifier.padding(start = 14.dp).weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AgeRatingBadge(movie.ageRating)
                    Text(stringResource(R.string.catalog_duration, movie.durationMinutes),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Text(movie.title, style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                Pill(movie.genre, contentColor = colors.primary, containerColor = colors.primaryContainer)
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null,
                tint = colors.onSurfaceVariant)
        }
    }
}

private fun CatalogError?.messageRes(): Int = when (this) {
    CatalogError.NETWORK -> R.string.error_network
    CatalogError.UNEXPECTED, null -> R.string.error_unexpected
}

private val previewCinema = Cinema("c1", "Cine Las Arenas", "Calle 1", 28.1, -15.4)

@Preview(showBackground = true, name = "Cartelera con aviso de caché")
@Composable
private fun CatalogCachedPreview() = CarteleraCineTheme {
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
