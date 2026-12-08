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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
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
) {
    var dynamicValueRange: ClosedRange<Float> by mutableStateOf(initialValueRange)
    var isDragging: Boolean by mutableStateOf(false)
        private set

    private val valueAnimationSpec = spring(1f, 1000f, visibilityThreshold)
    private val velocityAnimationSpec = spring(0.5f, 300f, visibilityThreshold * 10f)
    private val pressProgressAnimationSpec = spring(1f, 1000f, 0.001f)
    private val scaleXAnimationSpec = spring(0.6f, 250f, 0.001f)
    private val scaleYAnimationSpec = spring(0.7f, 250f, 0.001f)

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

class InteractiveHighlight(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {
    private val pressProgressAnimationSpec = spring(0.5f, 300f, 0.001f)
    private val hoverProgressAnimationSpec = spring(0.75f, 380f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)
    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val hoverProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation = Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)
    private var startPosition = Offset.Zero

    val pressProgress: Float get() = pressProgressAnimation.value
    val hoverProgress: Float get() = hoverProgressAnimation.value
    val pointerPosition: Offset get() = positionAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

    private val shader = if (isRuntimeShaderSupported()) {
        RuntimeShader(
            """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}""",
        )
    } else {
        null
    }

    val drawHighlight: DrawScope.() -> Unit = {
        val press = pressProgressAnimation.value
        val hover = hoverProgressAnimation.value
        if (press > 0.001f || hover > 0.001f) {
            val safeWidth = size.width.coerceAtLeast(1f)
            val safeHeight = size.height.coerceAtLeast(1f)
            val washAlpha = (0.08f * press + 0.03f * hover).coerceAtMost(0.11f)
            if (shader != null) {
                drawRect(Color.White.copy(alpha = washAlpha), blendMode = BlendMode.Plus)
                shader.apply {
                    val pos = position(size, positionAnimation.value)
                    setFloatUniform("size", safeWidth, safeHeight)
                    setColorUniform(
                        "color",
                        Color.White.copy(alpha = (0.15f * press + 0.07f * hover).coerceAtMost(0.22f)),
                    )
                    setFloatUniform("radius", size.minDimension.coerceAtLeast(1f) * 1.5f)
                    setFloatUniform(
                        "position",
                        pos.x.fastCoerceIn(0f, safeWidth),
                        pos.y.fastCoerceIn(0f, safeHeight),
                    )
                }
                drawRect(ShaderBrush(shader.asComposeShader()), blendMode = BlendMode.Plus)
            } else {
                drawRect(
                    Color.White.copy(alpha = (0.22f * press + 0.08f * hover).coerceAtMost(0.26f)),
                    blendMode = BlendMode.Plus,
                )
            }
        }
    }

    val drawModifier: Modifier = Modifier.drawWithContent {
        drawHighlight()
        drawContent()
    }

    private val hoverModifier: Modifier = Modifier.pointerInput(animationScope) {
        awaitPointerEventScope {
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    when (event.type) {
                        PointerEventType.Enter -> {
                            val firstChange = event.changes.firstOrNull()
                            if (firstChange != null && firstChange.type != PointerType.Touch) {
                                val pos = firstChange.position
                                animationScope.launch {
                                    launch { hoverProgressAnimation.animateTo(1f, hoverProgressAnimationSpec) }
                                    if (pressProgressAnimation.value <= 0.01f) {
                                        startPosition = pos
                                        positionAnimation.snapTo(pos)
                                    }
                                }
                            }
                        }
                        PointerEventType.Move -> {
                            val firstChange = event.changes.firstOrNull()
                            if (firstChange != null && firstChange.type != PointerType.Touch) {
                                val pos = firstChange.position
                                animationScope.launch {
                                    if (hoverProgressAnimation.targetValue < 1f) {
                                        launch { hoverProgressAnimation.animateTo(1f, hoverProgressAnimationSpec) }
                                    }
                                    if (pressProgressAnimation.value <= 0.01f) {
                                        startPosition = pos
                                        positionAnimation.snapTo(pos)
                                    }
                                }
                            }
                        }
                        PointerEventType.Exit -> {
                            animationScope.launch {
                                hoverProgressAnimation.animateTo(0f, hoverProgressAnimationSpec)
                            }
                        }
                    }
                }
            } finally {
                animationScope.launch {
                    hoverProgressAnimation.animateTo(0f, hoverProgressAnimationSpec)
                }
            }
        }
    }

    private val pressDragModifier: Modifier = Modifier.pointerInput(animationScope) {
        inspectDragGestures(
            consumeAxis = false,
            onDragStart = { down ->
                startPosition = down.position
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                    launch { positionAnimation.snapTo(startPosition) }
                }
            },
            onDragEnd = {
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                }
            },
            onDragCancel = {
                animationScope.launch {
                    launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                    launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                }
            },
        ) { change, _ ->
            animationScope.launch { positionAnimation.snapTo(change.position) }
        }
    }

    val gestureModifier: Modifier = Modifier
        .then(hoverModifier)
        .then(pressDragModifier)

    val modifier: Modifier = Modifier
        .then(drawModifier)
        .then(gestureModifier)

    fun reset() {
        animationScope.launch {
            launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
            launch { hoverProgressAnimation.animateTo(0f, hoverProgressAnimationSpec) }
        }
    }
}
