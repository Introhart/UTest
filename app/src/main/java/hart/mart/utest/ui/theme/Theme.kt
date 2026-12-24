package hart.mart.utest.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val colors = lightColorScheme(
    primary = Purple,
    onPrimary = Color.White,
    surface = Color.White,
    background = Color.White,
    onSurface = Ink,
    onBackground = Ink,
    error = ErrorRed,
)

@Composable
internal fun UTestTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = CityTypography, content = content)
}
