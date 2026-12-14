package es.ulpgc.pamn.carteleracine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import kotlin.math.absoluteValue

/** Pares de colores del arte de relleno; cada película recibe siempre el mismo. */
private val posterPalettes = listOf(
    Color(0xFF8A5A2B) to Color(0xFF2A1A10),  // ámbar, como el destacado de los prototipos
    Color(0xFFB4532A) to Color(0xFF2B130C),  // óxido
    Color(0xFF2D5D7C) to Color(0xFF0E1C28),  // océano
    Color(0xFF6B3F7A) to Color(0xFF1C1022),  // ciruela
    Color(0xFF2F6B55) to Color(0xFF0D1F19),  // pino
    Color(0xFF8C3B4A) to Color(0xFF250E13),  // granate
)

/** Degradado propio de una película, estable para el mismo título. */
fun posterBrush(title: String): Brush {
    val (top, bottom) = posterPalettes[title.hashCode().absoluteValue % posterPalettes.size]
    return Brush.verticalGradient(listOf(top, bottom))
}

/**
 * Cartel de una película. Mientras carga o si falla, muestra un arte de relleno con el
 * degradado de la película y su título, en lugar de un hueco vacío.
 */
@Composable
fun PosterImage(
    url: String?,
    title: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    fallbackTag: String? = null,
    showTitleOnFallback: Boolean = true,
) {
    SubcomposeAsyncImage(
        model = url?.takeIf { it.isNotBlank() },
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier,
        loading = { PosterArt(title, showTitleOnFallback, fallbackTag) },
        error = { PosterArt(title, showTitleOnFallback, fallbackTag) },
    )
}

@Composable
fun PosterArt(title: String, showTitle: Boolean = true, testTag: String? = null) {
    Box(
        modifier = Modifier.fillMaxSize().background(posterBrush(title))
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Outlined.Movie, contentDescription = null, tint = Color.White.copy(alpha = 0.18f))
        if (showTitle) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
            )
        }
    }
}
