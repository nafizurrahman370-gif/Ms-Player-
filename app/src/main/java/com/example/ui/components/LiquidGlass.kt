package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalMSGlassColors

/**
 * Liquid Glass surface powered by ThemeManager's semantic LocalMSGlassColors so
 * Light Mode, Dark Mode, and System Default all maintain crisp contrast and depth.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tintAlpha: Float = 0.68f,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalMSGlassColors.current
    val fillTop = if (glass.isDark) {
        glass.fillTop.copy(alpha = (tintAlpha + 0.14f).coerceIn(0f, 0.96f))
    } else {
        glass.fillTop
    }
    val fillBottom = if (glass.isDark) {
        glass.fillBottom.copy(alpha = tintAlpha.coerceIn(0f, 0.92f))
    } else {
        glass.fillBottom
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(fillTop, fillBottom)
                )
            )
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.sheenHighlight, Color.Transparent),
                        center = Offset(size.width * 0.2f, 0f),
                        radius = size.width * 0.75f
                    )
                )
            }
            .border(
                width = borderWidth,
                brush = Brush.linearGradient(
                    colors = listOf(glass.topSpecular, glass.midAccentBorder, glass.bottomEdgeBorder),
                    start = Offset.Zero,
                    end = Offset(900f, 900f)
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * Interactive pill-shaped Liquid Glass button with spring scale press feedback.
 */
@Composable
fun LiquidGlassPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    LiquidGlassCard(
        shape = RoundedCornerShape(999.dp),
        tintAlpha = 0.78f,
        modifier = modifier
            .springPressEffect(interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        content = content
    )
}

/**
 * Animated ambient aurora background adapting cleanly to Light, Dark, and System themes.
 */
@Composable
fun LiquidAuroraBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = LocalMSGlassColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_aurora")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aurora_drift"
    )

    val canvasColor = MaterialTheme.colorScheme.background

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.auroraPrimary, Color.Transparent),
                        center = Offset(size.width * (0.18f + 0.16f * drift), size.height * 0.14f),
                        radius = size.width * 0.72f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.auroraSecondary, Color.Transparent),
                        center = Offset(size.width * (0.85f - 0.18f * drift), size.height * 0.42f),
                        radius = size.width * 0.78f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glass.auroraTertiary, Color.Transparent),
                        center = Offset(size.width * 0.45f, size.height * (0.88f - 0.10f * drift)),
                        radius = size.width * 0.65f
                    )
                )
            },
        content = content
    )
}

/**
 * Tactile spring scale press feedback for glass pills and cards.
 */
fun Modifier.springPressEffect(interactionSource: MutableInteractionSource): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.965f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "spring_press"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
