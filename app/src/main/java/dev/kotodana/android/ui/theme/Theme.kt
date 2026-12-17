package dev.kotodana.android.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FolderPalette {
    val colors: List<Color> = listOf(
        Color(0xFF4F7A65), // 抹茶
        Color(0xFF5B7C99), // 藍鼠
        Color(0xFFC77D4E), // 柿
        Color(0xFF8C6BB1), // 藤
        Color(0xFFB85D66), // 茜
        Color(0xFF7B886F), // 苔
    )

    fun color(index: Int): Color {
        if (colors.isEmpty()) return Color(0xFF4F7A65)
        return colors[((index % colors.size) + colors.size) % colors.size]
    }
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF2F5D50),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E8E1),
    onPrimaryContainer = Color(0xFF122C25),
    secondary = Color(0xFF6B5E52),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECE4DC),
    onSecondaryContainer = Color(0xFF29221C),
    background = Color(0xFFF6F3EE),
    onBackground = Color(0xFF1F1D1A),
    surface = Color(0xFFFCFBF8),
    onSurface = Color(0xFF1F1D1A),
    surfaceVariant = Color(0xFFEBE6DF),
    onSurfaceVariant = Color(0xFF5A544D),
    outline = Color(0xFFD4CEC6),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CC5B2),
    onPrimary = Color(0xFF103128),
    primaryContainer = Color(0xFF214A3E),
    onPrimaryContainer = Color(0xFFD6E8E1),
    secondary = Color(0xFFC9BEB3),
    onSecondary = Color(0xFF332B24),
    secondaryContainer = Color(0xFF463E36),
    onSecondaryContainer = Color(0xFFECE4DC),
    background = Color(0xFF171614),
    onBackground = Color(0xFFEDEAE5),
    surface = Color(0xFF211F1C),
    onSurface = Color(0xFFEDEAE5),
    surfaceVariant = Color(0xFF2E2B27),
    onSurfaceVariant = Color(0xFFB5AEA5),
    outline = Color(0xFF45403A),
    error = Color(0xFFF2B8B5)
)

@Composable
fun KotodanaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
