package vicent.bellver.worms.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import vicent.bellver.worms.ui.GamePalette

private val WormsColorScheme = darkColorScheme(
    primary = GamePalette.Gold,
    onPrimary = Color(0xFF2A1B00),
    secondary = GamePalette.Player,
    onSecondary = Color(0xFF04121F),
    tertiary = GamePalette.Orange,
    background = GamePalette.Navy950,
    onBackground = GamePalette.Text,
    surface = GamePalette.Navy800,
    onSurface = GamePalette.Text,
)

@Composable
fun WormsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WormsColorScheme,
        typography = Typography,
        content = content,
    )
}
