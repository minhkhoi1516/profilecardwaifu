// Ported from Kyant0/AndroidLiquidGlass (LiquidSlider.kt) — Apache-2.0
package dev.minkoi.app.liquid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule

/**
 * Authentic Kyant0 AndroidLiquidGlass Liquid Slider:
 * - Used for ALL sliders/scrubbers across MINKOI (Seek Bar, Volume Slider, Visualizer sliders).
 * - Full-height unified tap & drag hit area across the entire bar width:
 *   tap anywhere to seek immediately OR drag from anywhere with 1.48x optical lens magnification + RGB dispersion.
 * - Live external value sync (playback progress & mute toggle NEVER freeze or lag!).
 */
@Composable
fun LiquidSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    backdrop: Backdrop,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    visibilityThreshold: Float = 0.002f,
    trackHeight: Dp = 6.dp,
    thumbWidth: Dp = 38.dp,
    thumbHeight: Dp = 22.dp,
    onValueChangeFinished: ((Float) -> Unit)? = null,
) {
    val trackColor =
        if (!isDark) Color(0xFF787880).copy(alpha = 0.22f)
        else Color(0xFF787880).copy(alpha = 0.38f)

    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(thumbHeight + 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()

        val latestRange by rememberUpdatedState(valueRange)
        val latestTrackWidth by rememberUpdatedState(trackWidth)
        val latestOnValueChange by rememberUpdatedState(onValueChange)
        val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

        fun fractionToValue(xPx: Float): Float {
            val frac = (xPx / latestTrackWidth.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val norm = if (isLtr) frac else 1f - frac
            return (latestRange.start + (latestRange.endInclusive - latestRange.start) * norm)
                .coerceIn(latestRange)
        }

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value().coerceIn(valueRange),
                initialValueRange = valueRange,
                visibilityThreshold = visibilityThreshold,
                initialScale = 1f,
                pressedScale = 1.48f,
                consumeHorizontal = true,
                onDragStarted = { downPos ->
                    val tapped = fractionToValue(downPos.x)
                    updateValue(tapped)
                    latestOnValueChange(tapped)
                },
                onDragStopped = {
                    val finalVal = targetValue.coerceIn(latestRange)
                    latestOnValueChange(finalVal)
                    latestOnFinished?.invoke(finalVal)
                },
                onDrag = { _, dragAmount ->
                    val span = latestRange.endInclusive - latestRange.start
                    val delta = span * (dragAmount.x / latestTrackWidth.toFloat().coerceAtLeast(1f))
                    val next = (if (isLtr) targetValue + delta else targetValue - delta)
                        .coerceIn(latestRange)
                    updateValue(next)
                    latestOnValueChange(next)
                },
            )
        }

        SideEffect {
            dampedDragAnimation.dynamicValueRange = valueRange
        }

        // Live sync external value (playback time / mute / preset reset) without stale closures!
        val externalValue = value().coerceIn(valueRange)
        LaunchedEffect(externalValue, valueRange) {
            if (!dampedDragAnimation.isDragging) {
                dampedDragAnimation.syncExternalValue(externalValue)
            }
        }

        // Unified full-height interactive stage (tap OR drag ANYWHERE across the entire bar!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbHeight + 14.dp)
                .then(dampedDragAnimation.modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Slider Track Layer (captured into trackBackdrop for live lens magnification!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .layerBackdrop(trackBackdrop),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    Modifier
                        .clip(Capsule())
                        .background(trackColor)
                        .height(trackHeight)
                        .fillMaxWidth(),
                )

                Box(
                    Modifier
                        .clip(Capsule())
                        .background(accentColor)
                        .height(trackHeight)
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            val width = (constraints.maxWidth * dampedDragAnimation.progress)
                                .fastRoundToInt()
                                .coerceAtLeast(0)
                            layout(width, placeable.height) {
                                placeable.place(0, 0)
                            }
                        },
                )
            }

            // Gliding Liquid Glass Capsule Thumb
            Box(
                Modifier
                    .graphicsLayer {
                        val travel = (trackWidth - size.width).coerceAtLeast(0f)
                        val px = travel * dampedDragAnimation.progress
                        translationX = if (isLtr) px else travel - px
                    }
                    .drawBackdrop(
                        backdrop = rememberCombinedBackdrop(
                            backdrop,
                            rememberBackdrop(trackBackdrop) { drawBackdrop ->
                                val progress = dampedDragAnimation.pressProgress
                                val scaleX = lerp(2f / 3f, 1f, progress)
                                val scaleY = lerp(0f, 1f, progress)
                                scale(scaleX, scaleY) {
                                    drawBackdrop()
                                }
                            },
                        ),
                        shape = { Capsule() },
                        effects = {
                            val progress = dampedDragAnimation.pressProgress
                            val blurPx = 8.dp.toPx() * (1f - progress)
                            if (blurPx > 0.25f) blur(blurPx)
                            if (progress > 0.01f) {
                                lens(
                                    refractionHeight = 10.dp.toPx() * progress,
                                    refractionAmount = 14.dp.toPx() * progress,
                                    chromaticAberration = true,
                                )
                            }
                        },
                        highlight = {
                            val progress = dampedDragAnimation.pressProgress
                            Highlight.Ambient.copy(
                                width = Highlight.Ambient.width / 1.5f,
                                blurRadius = Highlight.Ambient.blurRadius / 1.5f,
                                alpha = progress,
                            )
                        },
                        shadow = {
                            Shadow(radius = 5.dp, color = Color.Black.copy(alpha = 0.18f))
                        },
                        innerShadow = {
                            val progress = dampedDragAnimation.pressProgress
                            InnerShadow(radius = 4.dp * progress, alpha = progress)
                        },
                        layerBlock = {
                            scaleX = dampedDragAnimation.scaleX
                            scaleY = dampedDragAnimation.scaleY
                            val velocity = dampedDragAnimation.velocity / 10f
                            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
                            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
                        },
                        onDrawSurface = {
                            val progress = dampedDragAnimation.pressProgress
                            drawRect(Color.White.copy(alpha = 1f - progress))
                        },
                    )
                    .size(thumbWidth, thumbHeight),
            )
        }
    }
}
