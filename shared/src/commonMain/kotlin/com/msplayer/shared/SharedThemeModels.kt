package com.msplayer.shared

/**
 * Shared cross-platform ThemeMode for MS Player (Android & iOS).
 * Zero platform-specific dependencies.
 */
enum class ThemeMode(val label: String, val subtitle: String) {
    LIGHT("Light Mode", "Crisp Alabaster studio surfaces for bright environments"),
    DARK("Dark Mode", "Obsidian cinema glass optimized for OLED & night viewing"),
    SYSTEM("System Default", "Automatically matches your device's Light or Dark theme")
}

/**
 * Shared accent palette definitions (ARGB hex) mirrored across Android Compose and iOS SwiftUI.
 */
enum class SharedAccentPalette(val label: String, val primaryArgb: Long, val secondaryArgb: Long) {
    CYAN("Electric Cyan", 0xFF00E5FF, 0xFFFF5C77),
    VIOLET("Neon Violet", 0xFFA855F7, 0xFF38BDF8),
    CORAL("Sunset Coral", 0xFFFF5C77, 0xFFFFB300),
    EMERALD("Emerald Pulse", 0xFF10B981, 0xFF00E5FF),
    AMBER("Cinema Gold", 0xFFF59E0B, 0xFFFB7185)
}

/**
 * Platform-agnostic semantic color token specification (ARGB hex) shared between Android & iOS.
 */
data class SharedColorTokens(
    val isDark: Boolean,
    val canvasArgb: Long,
    val surfaceArgb: Long,
    val surfaceContainerArgb: Long,
    val surfaceHighArgb: Long,
    val outlineArgb: Long,
    val textPrimaryArgb: Long,
    val textSecondaryArgb: Long,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val onPrimaryArgb: Long
)

object SharedThemeResolver {
    fun resolveDarkTheme(mode: ThemeMode, isSystemInDark: Boolean): Boolean = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDark
    }

    fun parseThemeMode(raw: String?, legacyDarkTheme: Boolean? = null): ThemeMode {
        if (!raw.isNullOrBlank()) {
            runCatching { return ThemeMode.valueOf(raw) }
        }
        return when (legacyDarkTheme) {
            false -> ThemeMode.LIGHT
            true -> ThemeMode.DARK
            null -> ThemeMode.SYSTEM
        }
    }

    fun tokensFor(isDark: Boolean, accent: SharedAccentPalette): SharedColorTokens {
        return if (isDark) {
            SharedColorTokens(
                isDark = true,
                canvasArgb = 0xFF090B10,
                surfaceArgb = 0xFF10141E,
                surfaceContainerArgb = 0xFF161C2A,
                surfaceHighArgb = 0xFF1E2638,
                outlineArgb = 0xFF2D374D,
                textPrimaryArgb = 0xFFF1F5F9,
                textSecondaryArgb = 0xFF94A3B8,
                primaryArgb = accent.primaryArgb,
                secondaryArgb = accent.secondaryArgb,
                onPrimaryArgb = 0xFF002026
            )
        } else {
            SharedColorTokens(
                isDark = false,
                canvasArgb = 0xFFF4F6FA,
                surfaceArgb = 0xFFFFFFFF,
                surfaceContainerArgb = 0xFFEAEFF7,
                surfaceHighArgb = 0xFFDFE6F2,
                outlineArgb = 0xFFC5D0E2,
                textPrimaryArgb = 0xFF0F172A,
                textSecondaryArgb = 0xFF475569,
                primaryArgb = darkenForLightContrast(accent.primaryArgb),
                secondaryArgb = darkenForLightContrast(accent.secondaryArgb),
                onPrimaryArgb = 0xFFFFFFFF
            )
        }
    }

    private fun darkenForLightContrast(argb: Long): Long {
        val r = (((argb shr 16) and 0xFF) * 0.62).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * 0.62).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * 0.62).toInt().coerceIn(0, 255)
        return (0xFFL shl 24) or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
    }
}
