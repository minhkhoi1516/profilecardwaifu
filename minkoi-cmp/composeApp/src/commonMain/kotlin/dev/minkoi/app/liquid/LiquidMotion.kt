// Ported from Kyant0/AndroidLiquidGlass (DampedDragAnimation, DragGestureInspector, InteractiveHighlight) — Apache-2.0
package dev.minkoi.app.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.MutatorMutex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.TimeSource

internal enum class SliderIntent { Pending, Adjust, Yield }

internal fun sliderIntent(delta: Offset, vertical: Boolean, slop: Float): SliderIntent {
    if (delta.getDistanceSquared() < slop * slop) return SliderIntent.Pending
    val along = abs(if (vertical) delta.y else delta.x)
    val across = abs(if (vertical) delta.x else delta.y)
    return if (along >= across * .7f) SliderIntent.Adjust else SliderIntent.Yield
}

class DampedDragAnimation(
    private val animationScope: CoroutineScope,
    val initialValue: Float,
    initialValueRange: ClosedRange<Float>,
    val visibilityThreshold: Float,
    val initialScale: Float,
    val pressedScale: Float,
    private val consumeAxis: Boolean = true,
    val isVertical: Boolean = false,
    val onDragStarted: DampedDragAnimation.(position: Offset) -> Unit,
    val onDragStopped: DampedDragAnimation.() -> Unit,
    val onDrag: DampedDragAnimation.(size: IntSize, dragAmount: Offset) -> Unit,
    scaleDampingRatio: Float? = null,
    scaleStiffness: Float = 250f,
) {
    var dynamicValueRange: ClosedRange<Float> by mutableStateOf(initialValueRange)
    var isDragging: Boolean by mutableStateOf(false)
        private set

    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(scaleDampingRatio ?: 0.6f, scaleStiffness, 0.001f)
    private val scaleYAnimationSpec = spring(scaleDampingRatio ?: 0.7f, scaleStiffness, 0.001f)

    private val valueAnimation = Animatable(initialValue.coerceIn(initialValueRange), visibilityThreshold)
    private val velocityAnimation = Animatable(0f, 5f)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(initialScale, 0.001f)
    private val scaleYAnimation = Animatable(initialScale, 0.001f)
    private val mutatorMutex = MutatorMutex()
    private val velocityTracker = VelocityTracker()
    private val timeOrigin = TimeSource.Monotonic.markNow()
    private var lastVelocityTimeMs: Long = -1L
    private var releaseJob: Job? = null

    val value: Float get() = valueAnimation.value
    val progress: Float
        get() {
            val range = dynamicValueRange
            val span = range.endInclusive - range.start
            return if (span <= 0f) 0f else ((value - range.start) / span).coerceIn(0f, 1f)
        }
    // Several pointer samples can arrive before the next animation frame.
    private var dragTarget = initialValue
    val targetValue: Float get() = if (isDragging) dragTarget else valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(this) {
        awaitEachGesture {
            // Do not consume the down yet: a touch that yields to the parent scroll
            // must stay unconsumed so the scrollable can still take over, and a
            // control tap is claimed once the gesture settles (up) or slops into Adjust.
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.isConsumed) return@awaitEachGesture
            val touch = down.type == PointerType.Touch
            val slop = minOf(viewConfiguration.touchSlop, 4.dp.toPx())
            press()
            fun begin() {
                dragTarget = valueAnimation.targetValue
                isDragging = true
                onDragStarted(down.position)
            }
            try {
                // Press immediately, but don't seek, change volume or select a
                // tab until touch settles into a tap or an intentional drag.
                if (!touch) begin()
                var total = Offset.Zero
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.fastFirstOrNull { it.id == down.id } ?: break
                    if (change.isConsumed) break
                    if (change.changedToUpIgnoreConsumed()) {
                        if (!isDragging) begin()
                        if (consumeAxis) change.consume()
                        break
                    }
                    val delta = change.position - change.previousPosition
                    if (delta == Offset.Zero) continue
                    val movement = if (isDragging) delta else {
                        total += delta
                        when (sliderIntent(total, isVertical, slop)) {
                            SliderIntent.Pending -> continue
                            SliderIntent.Yield -> break
                            SliderIntent.Adjust -> begin()
                        }
                        total
                    }
                    if (consumeAxis) change.consume()
                    onDrag(size, movement)
                }
            } finally {
                if (isDragging) onDragStopped()
                isDragging = false
                release()
            }
        }
    }

    fun press() {
        releaseJob?.cancel()
        releaseJob = null
        lastVelocityTimeMs = -1L
        velocityTracker.resetTracking()
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
            launch { scaleXAnimation.animateTo(pressedScale, scaleXAnimationSpec) }
            launch { scaleYAnimation.animateTo(pressedScale, scaleYAnimationSpec) }
        }
    }

    fun release() {
        releaseJob?.cancel()
        releaseJob = animationScope.launch {
            delay(16L)
            if (value != targetValue) {
                val range = dynamicValueRange
                val threshold = ((range.endInclusive - range.start) * 0.025f).coerceAtLeast(visibilityThreshold)
                snapshotFlow { valueAnimation.value }
                    .filter { abs(it - valueAnimation.targetValue) <= threshold }
                    .first()
            }
            if (!isDragging) {
                launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                launch { scaleXAnimation.animateTo(initialScale, scaleXAnimationSpec) }
                launch { scaleYAnimation.animateTo(initialScale, scaleYAnimationSpec) }
                launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
            }
        }
    }

    fun updateValue(value: Float) {
        val target = value.coerceIn(dynamicValueRange)
        if (isDragging) dragTarget = target
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            valueAnimation.animateTo(target, valueAnimationSpec) { updateVelocity() }
        }
    }

    /** External playback / state sync: glides value without triggering drag-velocity wobble or press swell. */
    fun syncExternalValue(value: Float) {
        val target = value.coerceIn(dynamicValueRange)
        if (valueAnimation.isRunning && abs(valueAnimation.targetValue - target) <= visibilityThreshold) {
            return
        }
        animationScope.launch {
            if (valueAnimation.isRunning && abs(valueAnimation.targetValue - target) <= visibilityThreshold) {
                return@launch
            }
            val span = dynamicValueRange.endInclusive - dynamicValueRange.start
            if (span > 0f && abs(valueAnimation.value - target) > span * 0.15f) {
                valueAnimation.animateTo(target, valueAnimationSpec)
            } else {
                valueAnimation.snapTo(target)
            }
        }
    }

    fun animateToValue(value: Float) {
        animationScope.launch {
            mutatorMutex.mutate {
                press()
                val target = value.coerceIn(dynamicValueRange)
                launch { valueAnimation.animateTo(target, valueAnimationSpec) }
                if (velocity != 0f) {
                    launch { velocityAnimation.animateTo(0f, velocityAnimationSpec) }
                }
                release()
            }
        }
    }

    private fun updateVelocity() {
        val elapsedMs = timeOrigin.elapsedNow().inWholeMilliseconds
        if (elapsedMs > lastVelocityTimeMs) {
            lastVelocityTimeMs = elapsedMs
            velocityTracker.addPosition(elapsedMs, Offset(value, 0f))
        }
        val range = dynamicValueRange
        val span = (range.endInclusive - range.start).coerceAtLeast(1e-4f)
        val targetVelocity = velocityTracker.calculateVelocity().x / span
        animationScope.launch { velocityAnimation.animateTo(targetVelocity, velocityAnimationSpec) }
    }
}

internal fun pointerGlowBrush(position: Offset, radius: Float, alpha: Float): Brush =
    Brush.radialGradient(
        0f to Color.White.copy(alpha = alpha),
        0.28f to Color(0xFFE4F1FF).copy(alpha = alpha * 0.70f),
        0.68f to Color(0xFF9CCBFF).copy(alpha = alpha * 0.26f),
        1f to Color(0x009CCBFF),
        center = position,
        radius = radius.coerceAtLeast(1f),
    )

class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val hoverProgressAnimationSpec = spring(0.75f, 380f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val hoverProgressAnimation = Animatable(0f, 0.001f)
    private var pointer by mutableStateOf(Offset.Zero)
    private var dragOffset by mutableStateOf(Offset.Zero)
    private var startPosition = Offset.Zero
    private var trackingPress = false
    var touchPull by mutableStateOf(false)
        private set
    private var hovered = false
    private var rebound: Job? = null

    val pressProgress: Float get() = pressProgressAnimation.value
    val hoverProgress: Float get() = hoverProgressAnimation.value
    val offset: Offset get() = dragOffset

    val drawHighlight: DrawScope.() -> Unit = {
        val press = pressProgressAnimation.value
        val hover = hoverProgressAnimation.value
        if (press > 0.001f || hover > 0.001f) {
            val safeWidth = size.width.coerceAtLeast(1f)
            val safeHeight = size.height.coerceAtLeast(1f)
            val washAlpha = (0.08f * press + 0.03f * hover).coerceAtMost(0.11f)
            val point = position(size, pointer)
            val center = Offset(point.x.fastCoerceIn(0f, safeWidth), point.y.fastCoerceIn(0f, safeHeight))
            val radius = maxOf(size.minDimension * 1.8f, size.maxDimension * 0.52f)
            val alpha = (0.25f * press + 0.15f * hover).coerceAtMost(0.34f)
            drawRect(Color.White.copy(alpha = washAlpha), blendMode = BlendMode.Plus)
            drawRect(brush = pointerGlowBrush(center, radius, alpha), blendMode = BlendMode.Plus)
        }
    }

    val drawModifier: Modifier = Modifier.drawWithContent {
        drawHighlight()
        drawContent()
    }

    private fun setHovered(value: Boolean) {
        if (hovered == value) return
        hovered = value
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            hoverProgressAnimation.animateTo(if (value) 1f else 0f, hoverProgressAnimationSpec)
        }
    }

    private fun releasePress() {
        trackingPress = false
        animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
            pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec)
        }
        val released = dragOffset
        if (released == Offset.Zero) return
        rebound = animationScope.launch {
            Animatable(released, Offset.VectorConverter).animateTo(Offset.Zero, positionAnimationSpec) {
                dragOffset = value
            }
            dragOffset = Offset.Zero
        }
    }

    private val hoverModifier: Modifier = Modifier.pointerInput(animationScope) {
        awaitPointerEventScope {
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Enter, PointerEventType.Move -> {
                            val firstChange = event.changes.firstOrNull()
                            if (firstChange != null && firstChange.type != PointerType.Touch) {
                                if (!trackingPress) pointer = firstChange.position
                                setHovered(true)
                            }
                        }
                        PointerEventType.Exit -> setHovered(false)
                    }
                }
            } finally {
                setHovered(false)
            }
        }
    }

    /**
     * Observe even consumed releases, including buttons inside a draggable surface.
     * A cancelled input coroutine must also release the glow and the rubber band.
     */
    private val pressDragModifier: Modifier = Modifier.pointerInput(animationScope) {
        awaitEachGesture {
            val down = awaitFirstDown(false, PointerEventPass.Initial)
            rebound?.cancel()
            trackingPress = true
            touchPull = down.type == PointerType.Touch
            startPosition = down.position
            pointer = down.position
            dragOffset = Offset.Zero
            animationScope.launch(start = CoroutineStart.UNDISPATCHED) {
                pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec)
            }
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val active = event.changes.fastFirstOrNull { it.id == down.id } ?: break
                    if (!active.pressed) break
                    pointer = active.position
                    dragOffset = pointer - startPosition
                }
            } finally {
                if (trackingPress) releasePress()
            }
        }
    }

    val gestureModifier: Modifier = Modifier
        .then(hoverModifier)
        .then(pressDragModifier)

    val modifier: Modifier = Modifier
        .then(drawModifier)
        .then(gestureModifier)

    fun reset() {
        if (trackingPress) releasePress()
        setHovered(false)
    }
}
