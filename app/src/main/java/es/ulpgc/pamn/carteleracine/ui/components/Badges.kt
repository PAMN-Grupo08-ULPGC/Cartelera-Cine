package es.ulpgc.pamn.carteleracine.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import es.ulpgc.pamn.carteleracine.ui.theme.Amber
import es.ulpgc.pamn.carteleracine.ui.theme.Ember
import es.ulpgc.pamn.carteleracine.ui.theme.Mint
import es.ulpgc.pamn.carteleracine.ui.theme.Rose

/** Color de la calificación por edades: verde para todos los públicos, rojo para adultos. */
fun ageRatingColor(rating: String): Color = when (rating.filter(Char::isDigit).toIntOrNull()) {
    null -> Mint                    // TP
    in 0..7 -> Color(0xFF8ED5FF)
    in 8..12 -> Amber
    in 13..16 -> Ember
    else -> Rose
}

/** Insignia de la calificación por edades, como en los prototipos («12+», «TP»). */
@Composable
fun AgeRatingBadge(rating: String, modifier: Modifier = Modifier) {
    val color = ageRatingColor(rating)
    val label = if (rating.any(Char::isDigit)) "$rating+" else rating
    Pill(text = label, contentColor = color, containerColor = color.copy(alpha = 0.16f), modifier = modifier)
}

/** Etiqueta pequeña sobre una superficie: formato, duración, estado… */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(6.dp)).background(containerColor)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Encabezado de sección con la barra de acento de los prototipos («En cartelera»). */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.width(4.dp).height(22.dp).clip(RoundedCornerShape(2.dp))
            .background(MaterialTheme.colorScheme.primary))
        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        trailing()
    }
}
