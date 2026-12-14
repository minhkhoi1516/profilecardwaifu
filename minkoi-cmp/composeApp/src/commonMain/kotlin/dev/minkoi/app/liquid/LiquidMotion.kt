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
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.TimeSource

internal suspend fun PointerInputScope.inspectDragGestures(
    consumeAxis: Boolean = false,
    isVertical: Boolean = false,
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: (change: PointerInputChange) -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val initialDown = awaitFirstDown(false, PointerEventPass.Initial)
        val down = awaitFirstDown(false)
        val drag = initialDown
        var lockedAxis = false
        var accumX = 0f
        var accumY = 0f
        var finishedNormally = false

        onDragStart(down)
        try {
            val upEvent = dragPointer(
                pointerId = drag.id,
                consumeAxis = consumeAxis,
                onDrag = { change ->
                    val delta = change.positionChange()
                    if (consumeAxis) {
                        accumX += abs(delta.x)
                        accumY += abs(delta.y)
                        if (!lockedAxis) {
                            lockedAxis = if (isVertical) {
                                accumY > 3f && accumY >= accumX * 0.7f
                            } else {
                                accumX > 3f && accumX >= accumY * 0.7f
                            }
                        }
                        if (lockedAxis) {
                            change.consume()
                        }
                    }
                    onDrag(change, delta)
                },
            )
            if (upEvent == null) {
                onDragCancel()
            } else {
                onDragEnd(upEvent)
            }
            finishedNormally = true
        } finally {
            if (!finishedNormally) {
                onDragCancel()
            }
        }
    }
}

private suspend inline fun AwaitPointerEventScope.dragPointer(
    pointerId: PointerId,
    consumeAxis: Boolean,
    onDrag: (PointerInputChange) -> Unit,
): PointerInputChange? {
    val isPointerUp = currentEvent.changes.fastFirstOrNull { it.id == pointerId }?.pressed != true
    if (isPointerUp) return null
    var pointer = pointerId
    while (true) {
        val change = awaitDragOrUp(pointer) ?: return null
        if (!consumeAxis && change.isConsumed) return null
        if (change.changedToUpIgnoreConsumed()) return change
        onDrag(change)
        pointer = change.id
    }
}

private suspend inline fun AwaitPointerEventScope.awaitDragOrUp(pointerId: PointerId): PointerInputChange? {
    var pointer = pointerId
    while (true) {
        val event = awaitPointerEvent()
        val dragEvent = event.changes.fastFirstOrNull { it.id == pointer } ?: return null
        if (dragEvent.changedToUpIgnoreConsumed()) {
            val otherDown = event.changes.fastFirstOrNull { it.pressed }
            if (otherDown == null) return dragEvent else pointer = otherDown.id
        } else if (dragEvent.previousPosition != dragEvent.position) {
            return dragEvent
        }
    }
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
    val targetValue: Float get() = valueAnimation.targetValue
    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value
    val velocity: Float get() = velocityAnimation.value

    val modifier: Modifier = Modifier.pointerInput(this) {
        inspectDragGestures(
            consumeAxis = consumeAxis,
            isVertical = isVertical,
            onDragStart = { down ->
                isDragging = true
                onDragStarted(down.position)
                press()
            },
            onDragEnd = {
                isDragging = false
                onDragStopped()
                release()
            },
            onDragCancel = {
                isDragging = false
                onDragStopped()
                release()
            },
        ) { _, dragAmount ->
            onDrag(size, dragAmount)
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
        animationScope.launch {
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
        animationScope.launch { hoverProgressAnimation.animateTo(if (value) 1f else 0f, hoverProgressAnimationSpec) }
    }

    private fun releasePress() {
        trackingPress = false
        animationScope.launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
        val released = dragOffset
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
     * Passive press tracker. It observes at the initial pass and never consumes, so a
     * clickable child keeps its press semantics. It also sees a release even when that
     * child consumed it, which stops the glow from staying pressed and holding on to the
     * gesture stream after the pointer has gone.
     */
    private val pressDragModifier: Modifier = Modifier.pointerInput(animationScope) {
        awaitPointerEventScope {
            var activePointer: PointerId? = null
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val active = activePointer?.let { id ->
                    event.changes.fastFirstOrNull { it.id == id }
                }
                if (active == null) {
                    val down = event.changes.fastFirstOrNull { it.changedToDownIgnoreConsumed() }
                        ?: continue
                    activePointer = down.id
                    rebound?.cancel()
                    trackingPress = true
                    startPosition = down.position
                    pointer = down.position
                    dragOffset = Offset.Zero
                    animationScope.launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                } else if (!active.pressed) {
                    activePointer = null
                    releasePress()
                } else {
                    pointer = active.position
                    dragOffset = pointer - startPosition
                }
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
