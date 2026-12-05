package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalResolvedDarkTheme

/**
 * Crisp, zero-overdraw professional Material 3 card container.
 * Uses solid elevated tonal surfaces and a subtle 1dp hairline border
 * (no translucent glass, no radial gradient shaders, no runtime blur)
 * for instant 60/120fps scrolling on Android 10–16 devices.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    tintAlpha: Float = 1f,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalResolvedDarkTheme.current
    val containerColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isDark) {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(width = borderWidth, color = borderColor, shape = shape),
        content = content
    )
}

/**
 * Clean professional tonal pill button with standard Material ripple feedback.
 */
@Composable
fun LiquidGlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = shape
            )
            .clickable(onClick = onClick),
        content = content
    )
}

/**
 * Static, zero-overdraw solid studio backdrop.
 * Replaces animated aurora gradients to eliminate continuous GPU redraws on Android 10–13.
 */
@Composable
fun LiquidAuroraBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        content = content
    )
}

/**
 * Lightweight no-op press modifier; standard Material ripple handles touch feedback
 * cleanly without allocating per-item spring animations during list scrolling.
 */
fun Modifier.springPressEffect(interactionSource: MutableInteractionSource): Modifier = this
