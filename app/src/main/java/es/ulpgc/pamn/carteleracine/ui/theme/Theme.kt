package es.ulpgc.pamn.carteleracine.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Colores de los prototipos: tema oscuro como identidad y uno claro equivalente. */
private val DarkColorScheme = darkColorScheme(
    primary = Sky,
    onPrimary = Ink,
    primaryContainer = Color(0xFF20313E),
    onPrimaryContainer = Sky,
    secondary = Mist,
    onSecondary = Ink,
    tertiary = Success,
    onTertiary = Ink,
    background = Ink,
    onBackground = Color.White,
    surface = InkSurface,
    onSurface = Color.White,
    surfaceVariant = Field,
    onSurfaceVariant = Mist,
    surfaceContainer = InkSurfaceHigh,
    outline = Steel,
    outlineVariant = Color(0xFF414850),
    error = SoftError,
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF3B1D1D),
    onErrorContainer = SoftError,
    inverseSurface = Mist,
    inverseOnSurface = Ink,
)

private val LightColorScheme = lightColorScheme(
    primary = Ocean,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EDF7),
    onPrimaryContainer = Color(0xFF00212E),
    secondary = Slate,
    onSecondary = Color.White,
    tertiary = Color(0xFF2E6B4F),
    onTertiary = Color.White,
    background = Paper,
    onBackground = Ink,
    surface = PaperSurface,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE3E9F0),
    onSurfaceVariant = Slate,
    surfaceContainer = PaperSurfaceHigh,
    outline = Color(0xFF8A97A3),
    outlineVariant = Color(0xFFC9D2DC),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

/** Tema de la app; sigue el ajuste oscuro del sistema (decisión 1 del Gate 2). */
@Composable
fun CarteleraCineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content,
    )
}
