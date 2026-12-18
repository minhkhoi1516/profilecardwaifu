package dev.minkoi.app.coui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.minkoi.app.liquid.pointerGlowBrush
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.anim.folmeSpring
import kotlin.math.abs
import kotlin.math.tanh

private const val HorizontalStretch = 0.044f
private const val ControlPullRatio = 0.16f

internal val LocalGlassPageScroll = staticCompositionLocalOf<ScrollState?> { null }

internal fun yieldGlassToScroll(delta: Offset, canScroll: Boolean, heldMs: Long, fromControl: Boolean): Boolean =
    canScroll && abs(delta.y) > abs(delta.x) && !(fromControl && heldMs >= 160L)

/** A glass surface pulls with the pointer and springs back without shifting the page layout. */
@Composable
internal fun Modifier.couiElasticGlass(
    stretch: Dp,
    shape: Shape,
    material: Modifier,
    pullFromControls: Boolean = true,
    scroll: ScrollState? = LocalGlassPageScroll.current,
): Modifier {
    if (stretch <= 0.dp) return this.then(material)

    val scope = rememberCoroutineScope()
    var pull by remember { mutableStateOf(Offset.Zero) }
    var lightPosition by remember { mutableStateOf(Offset.Zero) }
    var pullingSurface by remember { mutableStateOf(false) }
    return this
        .pointerInput(stretch, pullFromControls, scroll) {
            var reboundJob: Job? = null
            val limit = stretch.toPx()
            awaitEachGesture {
                // Main pass runs after children: a clickable control has consumed the
                // down, but sliders and tab strips can still claim their drag on move.
                val down = awaitFirstDown(requireUnconsumed = false)
                val touch = down.type == PointerType.Touch
                val slop = if (touch) minOf(viewConfiguration.touchSlop, 6.dp.toPx()) else viewConfiguration.touchSlop
                val fromControl = down.isConsumed
                if (fromControl && !pullFromControls) return@awaitEachGesture
                val pullLimit = if (fromControl) limit * ControlPullRatio else limit
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var dragging = false
                var pullAtGrab = Offset.Zero
                var displacementAtGrab = Offset.Zero
                var releaseVelocity = Offset.Zero
                try {
                    while (true) {
                        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (dragging) {
                                tracker.addPosition(change.uptimeMillis, change.position)
                                val velocity = tracker.calculateVelocity()
                                releaseVelocity = Offset(
                                    (velocity.x * 0.22f * (pullLimit / limit)).coerceIn(-pullLimit * 12f, pullLimit * 12f),
                                    (velocity.y * 0.22f * (pullLimit / limit)).coerceIn(-pullLimit * 12f, pullLimit * 12f),
                                )
                            }
                            break
                        }
                        if (change.isConsumed) break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val delta = change.position - down.position
                        if (!dragging) {
                            if (delta.getDistance() <= slop) continue
                            if (touch && scroll != null) {
                                val canScroll = if (delta.y > 0f) scroll.canScrollBackward else scroll.canScrollForward
                                if (yieldGlassToScroll(delta, canScroll, change.uptimeMillis - down.uptimeMillis, fromControl)) break
                            }
                            reboundJob?.cancel()
                            pullAtGrab = Offset(
                                pull.x.coerceIn(-pullLimit, pullLimit),
                                pull.y.coerceIn(-pullLimit, pullLimit),
                            )
                            displacementAtGrab = delta * (slop / delta.getDistance().coerceAtLeast(slop))
                            pullingSurface = !fromControl
                            dragging = true
                        }
                        change.consume()
                        if (!fromControl) lightPosition = change.position
                        val displacement = delta - displacementAtGrab
                        pull = Offset(
                            x = (pullAtGrab.x + pullLimit * tanh(displacement.x / (limit * 2.2f))).coerceIn(-pullLimit, pullLimit),
                            y = (pullAtGrab.y + pullLimit * tanh(displacement.y / (limit * 2.2f))).coerceIn(-pullLimit, pullLimit),
                        )
                    }
                } finally {
                    if (dragging) {
                        reboundJob = scope.launch {
                            Animatable(pull, Offset.VectorConverter).animateTo(
                                targetValue = Offset.Zero,
                                animationSpec = folmeSpring(
                                    damping = 0.82f,
                                    response = 0.36f,
                                    visibilityThreshold = Offset(0.5f, 0.5f),
                                ),
                                initialVelocity = releaseVelocity,
                            ) { pull = value }
                            pull = Offset.Zero
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val offset = pull
            val stretchFraction = (offset.getDistance() / stretch.toPx()).coerceIn(0f, 1f)
            translationX = offset.x
            translationY = offset.y
            scaleX = 1f + stretchFraction * HorizontalStretch
            // A tall card should never grow vertically enough to overtake the header.
            scaleY = 1f + stretchFraction * minOf(0.018f, 8.dp.toPx() / size.height.coerceAtLeast(1f))
        }
        .then(material)
        .drawWithCache {
            val outline = shape.createOutline(size, layoutDirection, this)
            val radius = maxOf(size.minDimension * 0.72f, size.maxDimension * 0.31f)
                .coerceIn(48.dp.toPx(), 280.dp.toPx())
            val limit = stretch.toPx()
            val verticalStretch = minOf(0.018f, 8.dp.toPx() / size.height.coerceAtLeast(1f))
            val pivot = Offset(size.width / 2f, size.height / 2f)
            val rimStroke = Stroke(2.dp.toPx())
            onDrawBehind {
                if (!pullingSurface) return@onDrawBehind
                val offset = pull
                val fraction = (offset.getDistance() / limit).coerceIn(0f, 1f)
                val strength = (fraction * 2.4f).coerceIn(0f, 1f)
                if (strength > 0.005f) {
                    // Convert from the gesture's untransformed space into the stretched layer.
                    val spot = lightPosition - offset - pivot
                    val center = Offset(
                        (pivot.x + spot.x / (1f + fraction * HorizontalStretch)).coerceIn(0f, size.width),
                        (pivot.y + spot.y / (1f + fraction * verticalStretch)).coerceIn(0f, size.height),
                    )
                    drawOutline(outline, pointerGlowBrush(center, radius, 0.27f * strength), blendMode = BlendMode.Plus)
                    drawOutline(
                        outline = outline,
                        brush = pointerGlowBrush(center, radius * 1.4f, 0.45f * strength),
                        style = rimStroke,
                        blendMode = BlendMode.Plus,
                    )
                }
            }
        }
}
