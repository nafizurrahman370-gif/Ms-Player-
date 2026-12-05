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

/**
 * iPhone-inspired Liquid Glass surface with translucent frosted fill,
 * specular top-left rim refraction, and subtle cyan-to-violet luminous depth.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    tintAlpha: Float = 0.62f,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.2f
    val topSpecular = if (isDark) Color.White.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.85f)
    val midAccent = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.18f)
    val bottomEdge = if (isDark) Color(0xFF8B5CF6).copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.08f)

    val baseFillTop = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = tintAlpha + 0.12f)
    } else {
        Color.White.copy(alpha = 0.80f)
    }
    val baseFillBottom = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = tintAlpha)
    } else {
        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.68f)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(baseFillTop, baseFillBottom)
                )
            )
            .drawBehind {
                // Soft specular liquid sheen across top edge
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isDark) 0.10f else 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.2f, 0f),
                        radius = size.width * 0.75f
                    )
                )
            }
            .border(
                width = borderWidth,
                brush = Brush.linearGradient(
                    colors = listOf(topSpecular, midAccent, bottomEdge),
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
        tintAlpha = 0.72f,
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
 * Animated ambient aurora background behind all tabs so translucent Liquid Glass cards
 * exhibit authentic iPhone-style light refraction and motion.
 */
@Composable
fun LiquidAuroraBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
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
    val cyanGlow = if (darkTheme) Color(0xFF00E5FF).copy(alpha = 0.13f) else Color(0xFF00B8D4).copy(alpha = 0.12f)
    val violetGlow = if (darkTheme) Color(0xFFA855F7).copy(alpha = 0.14f) else Color(0xFF9333EA).copy(alpha = 0.08f)
    val coralGlow = if (darkTheme) Color(0xFFFF5C77).copy(alpha = 0.09f) else Color(0xFFEC4899).copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(canvasColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(cyanGlow, Color.Transparent),
                        center = Offset(size.width * (0.18f + 0.16f * drift), size.height * 0.14f),
                        radius = size.width * 0.72f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(violetGlow, Color.Transparent),
                        center = Offset(size.width * (0.85f - 0.18f * drift), size.height * 0.42f),
                        radius = size.width * 0.78f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(coralGlow, Color.Transparent),
                        center = Offset(size.width * 0.45f, size.height * (0.88f - 0.10f * drift)),
                        radius = size.width * 0.65f
                    )
                )
            },
        content = content
    )
}

/**
 * Tactile iOS-like spring scale press feedback for glass pills and cards.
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
