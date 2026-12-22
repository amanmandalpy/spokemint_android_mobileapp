package chat.spokemint.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val NavyDeep = Color(0xFF090D1A)
val NavyCard = Color(0xFF11182E)
val NavySurface = Color(0xFF18223F)
val ElectricBlue = Color(0xFF3B82F6)
val SpokemintViolet = Color(0xFF8B5CF6)
val SpokemintEmerald = Color(0xFF10B981)
val CoralAlert = Color(0xFFEF4444)
val AmberWarn = Color(0xFFF59E0B)

val LightBg = Color(0xFFF5F8FC)
val LightCard = Color(0xFFFFFFFF)
val LightSurface = Color(0xFFEAF0FA)

private val DarkPalette = darkColorScheme(
    primary = ElectricBlue,
    secondary = SpokemintViolet,
    tertiary = SpokemintEmerald,
    background = NavyDeep,
    surface = NavyCard,
    surfaceVariant = NavySurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = CoralAlert
)

private val LightPalette = lightColorScheme(
    primary = ElectricBlue,
    secondary = SpokemintViolet,
    tertiary = SpokemintEmerald,
    background = LightBg,
    surface = LightCard,
    surfaceVariant = LightSurface,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    onSurfaceVariant = Color(0xFF475569),
    error = CoralAlert
)

@Composable
fun SpokemintTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkPalette else LightPalette,
        content = content
    )
}
