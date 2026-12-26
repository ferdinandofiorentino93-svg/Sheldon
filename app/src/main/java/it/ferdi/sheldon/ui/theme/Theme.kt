package it.ferdi.sheldon.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SheldonColors = darkColorScheme(
    primary = Color(0xFFB6A8FF),
    onPrimary = Color(0xFF24185E),
    secondary = Color(0xFF9ED8D0),
    background = Color(0xFF101118),
    surface = Color(0xFF191B25),
    surfaceVariant = Color(0xFF282A36),
    onSurface = Color(0xFFF1F0F7),
    onSurfaceVariant = Color(0xFFC5C2D0)
)

@Composable
fun SheldonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SheldonColors,
        content = content
    )
}
