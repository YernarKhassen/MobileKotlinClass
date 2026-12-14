package kz.khasen.skyspotter.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B5FFF),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001B4D),
    secondary = Color(0xFF4F6076),
    secondaryContainer = Color(0xFFE1E8F3),
    onSecondaryContainer = Color(0xFF1B2533),
    tertiary = Color(0xFF00897B),
    tertiaryContainer = Color(0xFFB9F3EA),
    onTertiaryContainer = Color(0xFF00332D),
    error = Color(0xFFD32F2F),
    errorContainer = Color(0xFFFFE0E0),
    onErrorContainer = Color(0xFF5A0A0A),
    background = Color(0xFFF4F7FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFEAEFF6),
    onSurfaceVariant = Color(0xFF46515F)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DB9FF),
    onPrimary = Color(0xFF001B4D),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFB7C4D6),
    secondaryContainer = Color(0xFF36465A),
    onSecondaryContainer = Color(0xFFE1E8F3),
    tertiary = Color(0xFF6FE0CE),
    tertiaryContainer = Color(0xFF00504A),
    onTertiaryContainer = Color(0xFFB9F3EA),
    error = Color(0xFFFF8A80),
    errorContainer = Color(0xFF7A1F1F),
    onErrorContainer = Color(0xFFFFE0E0),
    background = Color(0xFF0B1220),
    surface = Color(0xFF121B2B),
    surfaceVariant = Color(0xFF1F2A3C),
    onSurfaceVariant = Color(0xFFB7C4D6)
)

@Composable
fun SkySpotterTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
