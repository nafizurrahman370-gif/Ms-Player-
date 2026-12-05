package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val MSPlayerDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = ElectricCyan,
    secondary = SunsetCoral,
    onSecondary = OnSunsetCoral,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = SunsetCoral,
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

private val MSPlayerLightColorScheme = lightColorScheme(
    primary = DeepTealCyan,
    onPrimary = AlabasterSurface,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = DeepTealCyan,
    secondary = CrimsonCoral,
    onSecondary = AlabasterSurface,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = CrimsonCoral,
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
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MSPlayerDarkColorScheme else MSPlayerLightColorScheme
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
