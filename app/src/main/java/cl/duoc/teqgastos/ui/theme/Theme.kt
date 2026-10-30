package cl.duoc.teqgastos.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val TeqLightColorScheme = lightColorScheme(
    primary = PetroleumBluePrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = PetroleumBlueLight,
    onPrimaryContainer = PetroleumBlueDark,
    secondary = PetroleumBlueSecondary,
    onSecondary = SurfaceWhite,
    background = AppBackground,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = PetroleumBlueLight,
    onSurfaceVariant = TextPrimary,
    outline = DividerColor,
    error = StatusRedDark,
    errorContainer = StatusRedContainer,
    onError = SurfaceWhite,
    onErrorContainer = StatusRedDark
)

@Composable
fun TeqGastosTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = TeqLightColorScheme,
        content = content
    )
}
