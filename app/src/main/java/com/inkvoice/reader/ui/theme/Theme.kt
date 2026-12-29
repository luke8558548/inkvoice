package com.inkvoice.reader.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.inkvoice.reader.model.ReaderTheme

val InkAmber = Color(0xFFF97316)        // Vibrant warm tangerine-orange
val InkGold = Color(0xFFFBBF24)         // Sunny comic gold
val InkCoral = Color(0xFFF43F5E)        // Lively comic coral-pink
val InkTeal = Color(0xFF0EA5E9)         // Bright sky teal
val ComicYellow = Color(0xFFFFF3B0)     // Classic comic caption yellow
val ComicInk = Color(0xFF1A1625)        // Crisp comic ink

private val DaylightPalette = lightColorScheme(
    primary = Color(0xFFF97316),         // Warm sunny tangerine
    onPrimary = Color.White,
    secondary = Color(0xFF0EA5E9),       // Cheerful sky blue
    onSecondary = Color.White,
    tertiary = Color(0xFFF43F5E),        // Lively coral
    background = Color(0xFFFDFBF7),      // Warm sunlit paper
    onBackground = Color(0xFF1E1B26),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1E1B26),
    surfaceVariant = Color(0xFFFFF3E6),  // Soft apricot-cream
    onSurfaceVariant = Color(0xFF5C5366),
    outline = Color(0xFFE7DACB),
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

private val SepiaPalette = lightColorScheme(
    primary = Color(0xFFD97706),         // Warm honey amber
    onPrimary = Color.White,
    secondary = Color(0xFF0D9488),       // Warm teal
    onSecondary = Color.White,
    tertiary = Color(0xFFE11D48),
    background = Color(0xFFFAF2E1),      // Cozy parchment cream
    onBackground = Color(0xFF2B2016),
    surface = Color(0xFFFFF9EC),
    onSurface = Color(0xFF2B2016),
    surfaceVariant = Color(0xFFF1E3C8),
    onSurfaceVariant = Color(0xFF614D3A),
    outline = Color(0xFFD9C39F),
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337)
)

private val StarlightDarkPalette = darkColorScheme(
    primary = Color(0xFFFBBF24),         // Bright glowing gold
    onPrimary = Color(0xFF1C1400),
    secondary = Color(0xFF38BDF8),       // Luminous sky cyan
    onSecondary = Color(0xFF082032),
    tertiary = Color(0xFFFB7185),
    background = Color(0xFF161929),      // Rich twilight navy (brighter than pitch black)
    onBackground = Color(0xFFF4F6FC),
    surface = Color(0xFF20253B),
    onSurface = Color(0xFFF4F6FC),
    surfaceVariant = Color(0xFF2B314E),
    onSurfaceVariant = Color(0xFFC2CAE0),
    outline = Color(0xFF424B70)
)

@Composable
fun InkVoiceTheme(
    readerTheme: ReaderTheme = ReaderTheme.LIGHT,
    content: @Composable () -> Unit
) {
    val colors = when (readerTheme) {
        ReaderTheme.LIGHT -> DaylightPalette
        ReaderTheme.SEPIA -> SepiaPalette
        ReaderTheme.DARK -> StarlightDarkPalette
    }
    MaterialTheme(
        colorScheme = colors,
        content = content
    )
}
