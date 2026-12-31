package de.weightbook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import de.weightbook.app.data.prefs.ThemeMode

data class WeightBookColors(
    val accentPrimary: Color,
    val accentSoft: Color,
    val targetLine: Color,
    val targetSoft: Color,
    val trendDown: Color,
    val trendUp: Color,
    val bmiNormalBand: Color,
    val subtleSurface: Color
)

private val DarkWeightBookColors = WeightBookColors(
    accentPrimary = Color(0xFF2BB69E),
    accentSoft = Color(0x292BB69E),
    targetLine = Color(0xFFE2A24B),
    targetSoft = Color(0x26E2A24B),
    trendDown = Color(0xFF4CD1A0),
    trendUp = Color(0xFFE88373),
    bmiNormalBand = Color(0x242BB69E),
    subtleSurface = Color(0xFF202C30)
)

private val LightWeightBookColors = WeightBookColors(
    accentPrimary = Color(0xFF0F8B77),
    accentSoft = Color(0x1F0F8B77),
    targetLine = Color(0xFFC67D1B),
    targetSoft = Color(0x1FC67D1B),
    trendDown = Color(0xFF16875D),
    trendUp = Color(0xFFC95443),
    bmiNormalBand = Color(0x1E0F8B77),
    subtleSurface = Color(0xFFE7F0F0)
)

val LocalWeightBookColors = staticCompositionLocalOf { DarkWeightBookColors }

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2BB69E),
    onPrimary = Color(0xFF062520),
    primaryContainer = Color(0xFF123F38),
    onPrimaryContainer = Color(0xFF8BE8D6),
    secondary = Color(0xFF5EA6D8),
    onSecondary = Color(0xFF082233),
    secondaryContainer = Color(0xFF193549),
    onSecondaryContainer = Color(0xFFB5DCF7),
    tertiary = Color(0xFFE2A24B),
    onTertiary = Color(0xFF2A1803),
    background = Color(0xFF0F1517),
    onBackground = Color(0xFFEAF3F5),
    surface = Color(0xFF172023),
    onSurface = Color(0xFFEAF3F5),
    surfaceVariant = Color(0xFF202C30),
    onSurfaceVariant = Color(0xFF93ABB1),
    outline = Color(0xFF33464C),
    outlineVariant = Color(0xFF2B3A3F),
    error = Color(0xFFE88373),
    onError = Color(0xFF380F09)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0F8B77),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD2F1EB),
    onPrimaryContainer = Color(0xFF063D34),
    secondary = Color(0xFF2B74A8),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD8ECF9),
    onSecondaryContainer = Color(0xFF0D334F),
    tertiary = Color(0xFFC67D1B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF3F7F7),
    onBackground = Color(0xFF132124),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF132124),
    surfaceVariant = Color(0xFFE7F0F0),
    onSurfaceVariant = Color(0xFF546B70),
    outline = Color(0xFFC2D4D4),
    outlineVariant = Color(0xFFD2E0E0),
    error = Color(0xFFC95443),
    onError = Color(0xFFFFFFFF)
)

@Composable
fun WeightBookTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val customColors = if (isDark) DarkWeightBookColors else LightWeightBookColors

    CompositionLocalProvider(LocalWeightBookColors provides customColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
