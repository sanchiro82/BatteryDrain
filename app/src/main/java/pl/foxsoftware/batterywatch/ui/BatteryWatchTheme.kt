package pl.foxsoftware.batterywatch.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import pl.foxsoftware.batterywatch.data.AppTheme
import pl.foxsoftware.batterywatch.data.ThemeMode

/**
 * Paletas propias. La opción "colores del sistema" mantiene el Material You del teléfono;
 * las demás son esquemas Material 3 completos, con su versión clara y oscura, para que no
 * haya que tocar nada más en las pantallas.
 */
private val GreenLight = lightColorScheme(
    primary = Color(0xFF1B6B3A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA6F2BE),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF506352),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E8D3),
    onSecondaryContainer = Color(0xFF0E1F13),
    tertiary = Color(0xFF3A6472),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFBEEAFB),
    onTertiaryContainer = Color(0xFF001F28),
    background = Color(0xFFF6FBF4),
    onBackground = Color(0xFF181D18),
    surface = Color(0xFFF6FBF4),
    onSurface = Color(0xFF181D18),
    surfaceVariant = Color(0xFFDDE5DB),
    onSurfaceVariant = Color(0xFF414941),
    outline = Color(0xFF717970),
    outlineVariant = Color(0xFFC1C9BF),
)

private val GreenDark = darkColorScheme(
    primary = Color(0xFF8BD6A2),
    onPrimary = Color(0xFF00391D),
    primaryContainer = Color(0xFF00522C),
    onPrimaryContainer = Color(0xFFA6F2BE),
    secondary = Color(0xFFB7CCB8),
    onSecondary = Color(0xFF233427),
    secondaryContainer = Color(0xFF394B3C),
    onSecondaryContainer = Color(0xFFD3E8D3),
    tertiary = Color(0xFFA2CDDD),
    onTertiary = Color(0xFF023541),
    tertiaryContainer = Color(0xFF204C59),
    onTertiaryContainer = Color(0xFFBEEAFB),
    background = Color(0xFF101410),
    onBackground = Color(0xFFE1E4DD),
    surface = Color(0xFF101410),
    onSurface = Color(0xFFE1E4DD),
    surfaceVariant = Color(0xFF414941),
    onSurfaceVariant = Color(0xFFC1C9BF),
    outline = Color(0xFF8B938A),
    outlineVariant = Color(0xFF414941),
)

private val AmberLight = lightColorScheme(
    primary = Color(0xFF8A5300),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB3),
    onPrimaryContainer = Color(0xFF2C1600),
    secondary = Color(0xFF725A42),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB9),
    onSecondaryContainer = Color(0xFF291806),
    tertiary = Color(0xFF57633B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBE8B6),
    onTertiaryContainer = Color(0xFF151E01),
    background = Color(0xFFFFF8F3),
    onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFFF8F3),
    onSurface = Color(0xFF1F1B16),
    surfaceVariant = Color(0xFFF0E0D0),
    onSurfaceVariant = Color(0xFF4F4539),
    outline = Color(0xFF817567),
    outlineVariant = Color(0xFFD3C4B4),
)

private val AmberDark = darkColorScheme(
    primary = Color(0xFFFFB960),
    onPrimary = Color(0xFF4A2800),
    primaryContainer = Color(0xFF693C00),
    onPrimaryContainer = Color(0xFFFFDDB3),
    secondary = Color(0xFFE1C1A4),
    onSecondary = Color(0xFF402C1A),
    secondaryContainer = Color(0xFF58422E),
    onSecondaryContainer = Color(0xFFFFDDB9),
    tertiary = Color(0xFFBFCE9B),
    onTertiary = Color(0xFF2A3510),
    tertiaryContainer = Color(0xFF404C25),
    onTertiaryContainer = Color(0xFFDBE8B6),
    background = Color(0xFF1A120A),
    onBackground = Color(0xFFEDE0D4),
    surface = Color(0xFF1A120A),
    onSurface = Color(0xFFEDE0D4),
    surfaceVariant = Color(0xFF4F4539),
    onSurfaceVariant = Color(0xFFD3C4B4),
    outline = Color(0xFF9C8F80),
    outlineVariant = Color(0xFF4F4539),
)

private val VioletLight = lightColorScheme(
    primary = Color(0xFF6A4BB5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF22005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1E192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFE7E0EB),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4CF),
)

private val VioletDark = darkColorScheme(
    primary = Color(0xFFCFBCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378A),
    onPrimaryContainer = Color(0xFFE9DDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFEFB8C8),
    onTertiary = Color(0xFF492532),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4CF),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
)

@Composable
fun BatteryWatchTheme(theme: AppTheme, mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val ctx = LocalContext.current
    val scheme = when (theme) {
        AppTheme.DYNAMIC -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        AppTheme.GREEN -> if (dark) GreenDark else GreenLight
        AppTheme.AMBER -> if (dark) AmberDark else AmberLight
        AppTheme.VIOLET -> if (dark) VioletDark else VioletLight
    }
    // Iconos de las barras del sistema: oscuros sobre tema claro, claros sobre oscuro.
    // Se aplica en cada recomposición, así que al cambiar de tema se actualiza sin reiniciar.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
