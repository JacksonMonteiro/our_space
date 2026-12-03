package space.jacksonmonteiro.ourspace.common.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val OurSpaceColors = darkColorScheme(
    primary = Color(0xFF70EE9C),
    onPrimary = Color(0xFF111118),
    primaryContainer = Color(0xFF1D3C2B),
    onPrimaryContainer = Color(0xFFA4F5BD),
    secondary = Color(0xFF111118),
    onSecondary = Color(0xFFF5F4F9),
    secondaryContainer = Color(0xFF252532),
    onSecondaryContainer = Color(0xFFF5F4F9),
    tertiary = Color(0xFFEE4266),
    onTertiary = Color(0xFF111118),
    background = Color(0xFF111118),
    onBackground = Color(0xFFF5F4F9),
    surface = Color(0xFF111118),
    onSurface = Color(0xFFF5F4F9),
    surfaceContainer = Color(0xFF1C1C27),
    surfaceContainerHigh = Color(0xFF242431),
    onSurfaceVariant = Color(0xFFC4C3D0),
    outlineVariant = Color(0xFF555563),
    outline = Color(0xFF878697),
)

/** Aplica a mesma paleta Material 3 às interfaces Android e iOS. */
@Composable
internal fun OurSpaceTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = OurSpaceColors, content = content)
}
