package com.inkvoice.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.inkvoice.reader.model.ReaderTheme

val InkAmber = Color(0xFFF59E0B)
val InkAmberSoft = Color(0xFFFDE68A)
val InkCoral = Color(0xFFFB7185)
val InkIndigo = Color(0xFF818CF8)
val ComicYellow = Color(0xFFFFF3B0)
val ComicInk = Color(0xFF14111A)

private val DarkPalette = darkColorScheme(
    primary = InkAmber,
    onPrimary = Color(0xFF1A1200),
    secondary = InkIndigo,
    onSecondary = Color(0xFF0E1029),
    tertiary = InkCoral,
    background = Color(0xFF100E17),
    onBackground = Color(0xFFEDEAF5),
    surface = Color(0xFF191624),
    onSurface = Color(0xFFEDEAF5),
    surfaceVariant = Color(0xFF252136),
    onSurfaceVariant = Color(0xFFB5AEC9),
    outline = Color(0xFF3E3854)
)

private val SepiaPalette = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    secondary = Color(0xFF7C2D12),
    onSecondary = Color.White,
    tertiary = Color(0xFF9F1239),
    background = Color(0xFFF6EFE0),
    onBackground = Color(0xFF2B2118),
    surface = Color(0xFFEDE2CC),
    onSurface = Color(0xFF2B2118),
    surfaceVariant = Color(0xFFE3D4B7),
    onSurfaceVariant = Color(0xFF5D4B3A),
    outline = Color(0xFFC5B18F)
)

private val LightPalette = lightColorScheme(
    primary = Color(0xFFD97706),
    onPrimary = Color.White,
    secondary = Color(0xFF4F46E5),
    onSecondary = Color.White,
    tertiary = Color(0xFFE11D48),
    background = Color(0xFFFAFAFC),
    onBackground = Color(0xFF181622),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181622),
    surfaceVariant = Color(0xFFF1EFF7),
    onSurfaceVariant = Color(0xFF56516B),
    outline = Color(0xFFD6D1E6)
)

@Composable
fun InkVoiceTheme(
    readerTheme: ReaderTheme = ReaderTheme.DARK,
    content: @Composable () -> Unit
) {
    val colors = when (readerTheme) {
        ReaderTheme.DARK -> DarkPalette
        ReaderTheme.SEPIA -> SepiaPalette
        ReaderTheme.LIGHT -> LightPalette
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
