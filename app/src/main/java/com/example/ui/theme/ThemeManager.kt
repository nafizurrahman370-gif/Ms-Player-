package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.AccentPalette
import com.msplayer.shared.SharedAccentPalette
import com.msplayer.shared.SharedThemeResolver
import com.msplayer.shared.ThemeMode

@Immutable
data class MSGlassColors(
    val isDark: Boolean,
    val fillTop: Color,
    val fillBottom: Color,
    val topSpecular: Color,
    val midAccentBorder: Color,
    val bottomEdgeBorder: Color,
    val sheenHighlight: Color,
    val auroraPrimary: Color,
    val auroraSecondary: Color,
    val auroraTertiary: Color,
    val scrimDark: Color,
    val scrimText: Color
)

@Immutable
data class ResolvedThemeState(
    val mode: ThemeMode,
    val isDark: Boolean,
    val accentPalette: AccentPalette,
    val colorScheme: ColorScheme,
    val glassColors: MSGlassColors
)

val LocalMSGlassColors = staticCompositionLocalOf {
    ThemeManager.glassColors(isDark = true, accent = AccentPalette.CYAN)
}

val LocalResolvedDarkTheme = staticCompositionLocalOf { true }

/**
 * Central ThemeManager for MS Player.
 * Resolves Light / Dark / System Default modes using the shared cross-platform SharedThemeResolver,
 * builds WCAG-legible Material 3 ColorSchemes, and supplies matching Liquid Glass surface tokens
 * across every screen, dialog, bottom sheet, player control, and navigation bar.
 */
object ThemeManager {

    fun resolveDarkTheme(mode: ThemeMode, systemInDarkTheme: Boolean): Boolean =
        SharedThemeResolver.resolveDarkTheme(mode, systemInDarkTheme)

    @Composable
    fun rememberResolvedTheme(
        mode: ThemeMode,
        accentPalette: AccentPalette
    ): ResolvedThemeState {
        val systemDark = isSystemInDarkTheme()
        val isDark = resolveDarkTheme(mode, systemDark)
        return ResolvedThemeState(
            mode = mode,
            isDark = isDark,
            accentPalette = accentPalette,
            colorScheme = colorScheme(isDark, accentPalette),
            glassColors = glassColors(isDark, accentPalette)
        )
    }

    fun colorScheme(isDark: Boolean, accent: AccentPalette): ColorScheme {
        val sharedAccent = toSharedAccent(accent)
        val tokens = SharedThemeResolver.tokensFor(isDark, sharedAccent)
        val primary = Color(tokens.primaryArgb)
        val secondary = Color(tokens.secondaryArgb)

        return if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = Color(tokens.onPrimaryArgb),
                primaryContainer = primary.copy(alpha = 0.22f),
                onPrimaryContainer = primary,
                secondary = secondary,
                onSecondary = OnSunsetCoral,
                secondaryContainer = secondary.copy(alpha = 0.22f),
                onSecondaryContainer = secondary,
                tertiary = AmberBadge,
                onTertiary = OnAmberBadge,
                tertiaryContainer = AmberContainerDark,
                onTertiaryContainer = AmberBadge,
                background = Color(tokens.canvasArgb),
                onBackground = Color(tokens.textPrimaryArgb),
                surface = Color(tokens.surfaceArgb),
                onSurface = Color(tokens.textPrimaryArgb),
                surfaceVariant = Color(tokens.surfaceContainerArgb),
                onSurfaceVariant = Color(tokens.textSecondaryArgb),
                surfaceContainerLowest = Color(tokens.canvasArgb),
                surfaceContainerLow = Color(tokens.surfaceArgb),
                surfaceContainer = Color(tokens.surfaceContainerArgb),
                surfaceContainerHigh = Color(tokens.surfaceHighArgb),
                surfaceContainerHighest = Color(tokens.outlineArgb),
                outline = Color(tokens.outlineArgb),
                outlineVariant = Color(tokens.surfaceHighArgb)
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = Color(tokens.onPrimaryArgb),
                primaryContainer = primary.copy(alpha = 0.14f),
                onPrimaryContainer = Color(tokens.textPrimaryArgb),
                secondary = secondary,
                onSecondary = Color.White,
                secondaryContainer = secondary.copy(alpha = 0.14f),
                onSecondaryContainer = Color(tokens.textPrimaryArgb),
                tertiary = DeepAmber,
                onTertiary = Color.White,
                tertiaryContainer = AmberContainerLight,
                onTertiaryContainer = DeepAmber,
                background = Color(tokens.canvasArgb),
                onBackground = Color(tokens.textPrimaryArgb),
                surface = Color(tokens.surfaceArgb),
                onSurface = Color(tokens.textPrimaryArgb),
                surfaceVariant = Color(tokens.surfaceContainerArgb),
                onSurfaceVariant = Color(tokens.textSecondaryArgb),
                surfaceContainerLowest = Color(tokens.surfaceArgb),
                surfaceContainerLow = Color(tokens.canvasArgb),
                surfaceContainer = Color(tokens.surfaceContainerArgb),
                surfaceContainerHigh = Color(tokens.surfaceHighArgb),
                surfaceContainerHighest = Color(tokens.outlineArgb),
                outline = Color(tokens.outlineArgb),
                outlineVariant = Color(tokens.surfaceHighArgb)
            )
        }
    }

    fun glassColors(isDark: Boolean, accent: AccentPalette): MSGlassColors {
        val primary = Color(accent.primaryHex)
        val secondary = Color(accent.secondaryHex)
        return if (isDark) {
            MSGlassColors(
                isDark = true,
                fillTop = ObsidianSurfaceHigh.copy(alpha = 0.78f),
                fillBottom = ObsidianSurfaceContainer.copy(alpha = 0.66f),
                topSpecular = Color.White.copy(alpha = 0.24f),
                midAccentBorder = primary.copy(alpha = 0.26f),
                bottomEdgeBorder = Color(0xFF8B5CF6).copy(alpha = 0.20f),
                sheenHighlight = Color.White.copy(alpha = 0.09f),
                auroraPrimary = primary.copy(alpha = 0.13f),
                auroraSecondary = Color(0xFFA855F7).copy(alpha = 0.13f),
                auroraTertiary = secondary.copy(alpha = 0.09f),
                scrimDark = Color(0xFF090B10).copy(alpha = 0.84f),
                scrimText = Color.White
            )
        } else {
            MSGlassColors(
                isDark = false,
                fillTop = Color.White.copy(alpha = 0.92f),
                fillBottom = AlabasterSurfaceContainer.copy(alpha = 0.86f),
                topSpecular = Color.White.copy(alpha = 0.95f),
                midAccentBorder = primary.copy(alpha = 0.24f),
                bottomEdgeBorder = AlabasterOutline.copy(alpha = 0.65f),
                sheenHighlight = Color.White.copy(alpha = 0.45f),
                auroraPrimary = primary.copy(alpha = 0.10f),
                auroraSecondary = Color(0xFF9333EA).copy(alpha = 0.06f),
                auroraTertiary = secondary.copy(alpha = 0.06f),
                scrimDark = Color(0xFF0F172A).copy(alpha = 0.82f),
                scrimText = Color.White
            )
        }
    }

    private fun toSharedAccent(accent: AccentPalette): SharedAccentPalette = when (accent) {
        AccentPalette.CYAN -> SharedAccentPalette.CYAN
        AccentPalette.VIOLET -> SharedAccentPalette.VIOLET
        AccentPalette.CORAL -> SharedAccentPalette.CORAL
        AccentPalette.EMERALD -> SharedAccentPalette.EMERALD
        AccentPalette.AMBER -> SharedAccentPalette.AMBER
    }
}
