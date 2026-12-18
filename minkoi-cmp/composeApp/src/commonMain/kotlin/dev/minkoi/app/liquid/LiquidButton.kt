// Pure port of Kyant0/AndroidLiquidGlass (LiquidButton.kt) — Apache-2.0
// Smart GPU backdrop budget: 0 FBO blur passes at rest unless alwaysLiveBackdrop or hover/press > 0.01f.
package dev.minkoi.app.liquid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.minkoi.app.coui.couiTouchMotion
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.minkoi.app.effects.rememberMotionPhase
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.tanh

enum class LiquidButtonStyle {
    /** Crystal-clear glass directly over vibrant wallpaper (e.g. Zen Mode dock controls). */
    Transparent,

    /** Cohesive frosted liquid glass tuned to MINKOI 5.5 Warm Alabaster Light & Obsidian Dark. */
    Surface,

    /** Accent-tinted jewel glass button (e.g. Play Hero button & active states). */
    Tinted,
}

@Composable
fun LiquidButton(
    onClick: () -> Unit,
    backdrop: Backdrop,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    style: LiquidButtonStyle = LiquidButtonStyle.Surface,
    tint: Color = Color.Unspecified,
    cornerRadius: Dp = Dp.Unspecified,
    minWidth: Dp = 0.dp,
    minHeight: Dp = 40.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
    alwaysLiveBackdrop: Boolean = false,
    enabled: Boolean = true,
    pulseRim: Boolean = false,
    useCouiTouchMotion: Boolean = false,
    motionEnabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val animationScope = rememberCoroutineScope()
    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(animationScope = animationScope)
    }

    LaunchedEffect(enabled, motionEnabled) {
        if (!enabled || !motionEnabled) {
            interactiveHighlight.reset()
        }
    }

    val shape: Shape = remember(cornerRadius) {
        if (cornerRadius == Dp.Unspecified) Capsule() else RoundedCornerShape(cornerRadius)
    }
    val playbackRim = if (pulseRim && enabled) {
        val phase = rememberMotionPhase(active = true, periodSeconds = 2.8f)
        Modifier.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val stroke = Stroke(width = 2.dp.toPx())
            onDrawWithContent {
                drawContent()
                val breath = (1f - cos(phase.value * 2f * PI.toFloat())) * 0.5f
                drawOutline(outline, Color.White.copy(alpha = 0.22f * breath), style = stroke)
            }
        }
    } else Modifier

    val resolvedTint: Color = when (style) {
        LiquidButtonStyle.Tinted -> tint
        else -> Color.Unspecified
    }
    val resolvedSurface: Color = when (style) {
        LiquidButtonStyle.Transparent ->
            if (isDark) Color(0x36141822) else Color(0x52FAF7F0)
        LiquidButtonStyle.Surface ->
            if (isDark) Color(0x88181C26) else Color(0xC8F7F4EC)
        LiquidButtonStyle.Tinted -> Color.Unspecified
    }

    val isLiveBackdrop by remember(alwaysLiveBackdrop, enabled, interactiveHighlight) {
        derivedStateOf {
            alwaysLiveBackdrop ||
                (enabled && (interactiveHighlight.pressProgress > 0.01f || interactiveHighlight.hoverProgress > 0.01f))
        }
    }

    val motionModifier = if (!enabled || !motionEnabled) {
        Modifier
    } else if (useCouiTouchMotion) {
        Modifier.couiTouchMotion(interactionSource = null)
    } else Modifier.graphicsLayer {
        val width = size.width.coerceAtLeast(1f)
        val height = size.height.coerceAtLeast(1f)
        val progress = interactiveHighlight.pressProgress
        val hoverLift = interactiveHighlight.hoverProgress * (1f - progress)
        val dragScale = 3.5.dp.toPx() / height
        val scale = lerp(1f, 1f + dragScale, progress) + 0.012f * hoverLift
        val maxOffset = size.minDimension.coerceAtLeast(1f)
        val offset = interactiveHighlight.offset
        val response = if (interactiveHighlight.touchPull) .12f else .05f
        translationX = maxOffset * tanh(response * offset.x / maxOffset)
        translationY = maxOffset * tanh(response * offset.y / maxOffset)

        // Project the pull on each axis directly: cos(angle) = x / distance.
        val distance = offset.getDistance()
        val stretch = if (distance > 0f) dragScale / (distance * maxOf(width, height)) else 0f
        scaleX = scale + stretch * offset.x * offset.x * (width / height).fastCoerceAtMost(1f)
        scaleY = scale + stretch * offset.y * offset.y * (height / width).fastCoerceAtMost(1f)
    }

    val backdropOrRestingModifier = if (isLiveBackdrop) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(
                    when (style) {
                        LiquidButtonStyle.Transparent -> 3.5.dp.toPx()
                        LiquidButtonStyle.Surface -> 12.dp.toPx()
                        LiquidButtonStyle.Tinted -> 6.dp.toPx()
                    },
                )
                lens(
                    refractionHeight = 10.dp.toPx(),
                    refractionAmount = 18.dp.toPx(),
                )
            },
            highlight = {
                Highlight.Default.copy(
                    alpha = when (style) {
                        LiquidButtonStyle.Tinted -> 0.86f
                        LiquidButtonStyle.Transparent -> 0.78f
                        LiquidButtonStyle.Surface -> if (isDark) 0.48f else 0.82f
                    },
                )
            },
            shadow = {
                Shadow(
                    radius = if (style == LiquidButtonStyle.Tinted) 12.dp else 6.dp,
                    color = if (style == LiquidButtonStyle.Tinted && resolvedTint.isSpecified) {
                        resolvedTint.copy(alpha = if (isDark) 0.36f else 0.30f)
                    } else {
                        Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)
                    },
                )
            },
            onDrawSurface = {
                if (resolvedTint.isSpecified) {
                    drawRect(resolvedTint, blendMode = BlendMode.Hue)
                    drawRect(resolvedTint.copy(alpha = 0.82f))
                }
                if (resolvedSurface.isSpecified) {
                    drawRect(resolvedSurface)
                }
            },
        )
    } else {
        // Resting Smart Budget: crisp glass rim + gradient bevel highlight (0 FBO blur passes)
        Modifier.drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val rimStroke = Stroke(width = 1.dp.toPx())
            val bevelBrush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.White.copy(alpha = if (isDark) 0.16f else 0.56f),
                    0.45f to Color.White.copy(alpha = if (isDark) 0.03f else 0.10f),
                    1f to Color.Black.copy(alpha = if (isDark) 0.14f else 0.04f),
                ),
                startY = 0f,
                endY = size.height.coerceAtLeast(1f),
            )
            val rimBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (isDark) 0.34f else 0.78f),
                    Color.White.copy(alpha = if (isDark) 0.08f else 0.24f),
                    if (resolvedTint.isSpecified) {
                        resolvedTint.copy(alpha = if (isDark) 0.36f else 0.32f)
                    } else {
                        Color.White.copy(alpha = if (isDark) 0.16f else 0.42f)
                    },
                ),
                start = Offset.Zero,
                end = Offset(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f)),
            )
            onDrawBehind {
                if (resolvedTint.isSpecified) {
                    drawOutline(outline, color = resolvedTint.copy(alpha = 0.84f))
                }
                if (resolvedSurface.isSpecified) {
                    drawOutline(outline, color = resolvedSurface)
                }
                drawOutline(outline, brush = bevelBrush)
                drawOutline(outline, brush = rimBrush, style = rimStroke)
            }
        }
    }

    Row(
        modifier = modifier
            .then(if (enabled) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
            .then(if (enabled && motionEnabled) interactiveHighlight.gestureModifier else Modifier)
            .clickable(
                interactionSource = null,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .then(motionModifier)
            .then(backdropOrRestingModifier)
            .clip(shape)
            .then(playbackRim)
            .then(if (enabled && motionEnabled) interactiveHighlight.drawModifier else Modifier)
            .then(if (!enabled) Modifier.alpha(0.55f) else Modifier)
            .defaultMinSize(minWidth = minWidth, minHeight = minHeight)
            .padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}
