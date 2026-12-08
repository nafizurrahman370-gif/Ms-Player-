package com.example.ui.theme

import android.app.Activity
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.AccentPalette
import com.example.data.model.AppFontStyle
import com.msplayer.shared.ThemeMode

val MSPlayerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun MSPlayerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.CYAN,
    appFontStyle: AppFontStyle = AppFontStyle.POPPINS,
    content: @Composable () -> Unit
) {
    val resolved = ThemeManager.rememberResolvedTheme(mode = themeMode, accentPalette = accentPalette)
    val appTypography = remember(appFontStyle) { typographyFor(appFontStyle) }
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(resolved.isDark) {
            val activity = view.context as? Activity
            if (activity is ComponentActivity) {
                val barStyle = if (resolved.isDark) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            val window = activity?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !resolved.isDark
                controller.isAppearanceLightNavigationBars = !resolved.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalMSGlassColors provides resolved.glassColors,
        LocalResolvedDarkTheme provides resolved.isDark
    ) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            typography = appTypography,
            shapes = MSPlayerShapes,
            content = content
        )
    }
}
