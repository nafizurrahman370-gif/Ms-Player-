package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AccentPalette

private fun buildDarkColorScheme(accent: AccentPalette) = darkColorScheme(
    primary = Color(accent.primaryHex),
    onPrimary = OnElectricCyan,
    primaryContainer = Color(accent.primaryHex).copy(alpha = 0.22f),
    onPrimaryContainer = Color(accent.primaryHex),
    secondary = Color(accent.secondaryHex),
    onSecondary = OnSunsetCoral,
    secondaryContainer = Color(accent.secondaryHex).copy(alpha = 0.22f),
    onSecondaryContainer = Color(accent.secondaryHex),
    tertiary = AmberBadge,
    onTertiary = OnAmberBadge,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberBadge,
    background = ObsidianCanvas,
    onBackground = SlateWhite,
    surface = ObsidianSurface,
    onSurface = SlateWhite,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ObsidianCanvas,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceHigh,
    surfaceContainerHighest = ObsidianOutline,
    outline = ObsidianOutline,
    outlineVariant = ObsidianSurfaceHigh
)

private fun buildLightColorScheme(accent: AccentPalette) = lightColorScheme(
    primary = Color(accent.primaryHex).copy(alpha = 0.85f).let { c ->
        Color(
            red = (c.red * 0.62f).coerceIn(0f, 1f),
            green = (c.green * 0.62f).coerceIn(0f, 1f),
            blue = (c.blue * 0.62f).coerceIn(0f, 1f)
        )
    },
    onPrimary = AlabasterSurface,
    primaryContainer = Color(accent.primaryHex).copy(alpha = 0.16f),
    onPrimaryContainer = InkPrimary,
    secondary = Color(accent.secondaryHex),
    onSecondary = AlabasterSurface,
    secondaryContainer = Color(accent.secondaryHex).copy(alpha = 0.16f),
    onSecondaryContainer = InkPrimary,
    tertiary = DeepAmber,
    onTertiary = AlabasterSurface,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = DeepAmber,
    background = AlabasterCanvas,
    onBackground = InkPrimary,
    surface = AlabasterSurface,
    onSurface = InkPrimary,
    surfaceVariant = AlabasterSurfaceContainer,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = AlabasterSurface,
    surfaceContainerLow = AlabasterCanvas,
    surfaceContainer = AlabasterSurfaceContainer,
    surfaceContainerHigh = AlabasterSurfaceHigh,
    surfaceContainerHighest = AlabasterOutline,
    outline = AlabasterOutline,
    outlineVariant = AlabasterSurfaceHigh
)

val MSPlayerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MSPlayerTheme(
    darkTheme: Boolean = true,
    accentPalette: AccentPalette = AccentPalette.CYAN,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) buildDarkColorScheme(accentPalette) else buildLightColorScheme(accentPalette)
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = MSPlayerShapes,
        content = content
    )
}
