// Ported from suqi8/coui (COUIOverScroller.kt + Overscroll.kt) — Apache-2.0
// Hardened for 60Hz-240Hz+ VSync and background-tab resume spikes (`dt` clamped to 0.002f..0.05f, single-step RK4 per frame).
package dev.minkoi.app.coui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScrollModifierNode
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidatePlacement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.cosh
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt

/** COUI 17 RK4 elastic vertical overscroll — enabled across Web, Desktop, and Mobile. */
@Stable
fun Modifier.couiOverScrollVertical(
    nestedScrollToParent: Boolean = true,
): Modifier = this
    .clipToBounds()
    .then(CouiOverscrollElement(isVertical = true, nestedScrollToParent = nestedScrollToParent))

/** COUI 17 RK4 elastic horizontal overscroll — enabled across Web, Desktop, and Mobile. */
@Stable
fun Modifier.couiOverScrollHorizontal(
    nestedScrollToParent: Boolean = true,
): Modifier = this
    .clipToBounds()
    .then(CouiOverscrollElement(isVertical = false, nestedScrollToParent = nestedScrollToParent))

/**
 * Allows the entire COUI sheet (`#main-card`) to be gently stretched like soft natural rubber
 * when dragged vertically on viewports where the page does not scroll (`enabled = { pageScroll.maxValue == 0 }`).
 * On scrollable viewports (Mobile), `couiOverScrollVertical()` already provides authentic RK4 rubber overscroll,
 * so disabling this prevents double-stretching or gesture conflicts with scrolling, buttons, or sliders.
 */
@Composable
fun Modifier.couiRubberSheetStretch(
    maxPullPx: Float = 52f,
    enabled: () -> Boolean = { true },
): Modifier {
    val scope = rememberCoroutineScope()
    val pullY = remember { Animatable(0f) }
    val currentEnabled by rememberUpdatedState(enabled)

    return this
        .pointerInput(maxPullPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled()) return@awaitEachGesture
                var totalX = 0f
                var totalY = 0f
                var lockedVertical = false
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (change.isConsumed) break
                        val delta = change.positionChange()
                        totalX += delta.x
                        totalY += delta.y
                        if (!lockedVertical) {
                            if (abs(totalX) > 10f && abs(totalX) > abs(totalY) * 0.85f) break
                            if (abs(totalY) > 18f && abs(totalY) > abs(totalX) * 1.4f) {
                                lockedVertical = true
                            }
                        }
                        if (lockedVertical) {
                            val damped = (1f - 1f / (0.35f * abs(totalY) / maxPullPx + 1f)) * maxPullPx * sign(totalY)
                            scope.launch { pullY.snapTo(damped) }
                        }
                    }
                } finally {
                    if (lockedVertical || abs(pullY.value) > 0.5f) {
                        scope.launch {
                            pullY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.52f, stiffness = 220f),
                            )
                        }
                    }
                }
            }
        }
        .graphicsLayer {
            val dy = pullY.value
            if (abs(dy) > 0.1f) {
                val frac = (abs(dy) / maxPullPx).coerceIn(0f, 1f)
                translationY = dy * 0.65f
                transformOrigin = TransformOrigin(0.5f, if (dy >= 0f) 0f else 1f)
                scaleY = 1f + frac * 0.036f
                scaleX = 1f - frac * 0.012f
            }
        }
}

private data class CouiOverscrollElement(
    val isVertical: Boolean,
    val nestedScrollToParent: Boolean,
) : ModifierNodeElement<CouiOverscrollNode>() {
    override fun create(): CouiOverscrollNode = CouiOverscrollNode(isVertical, nestedScrollToParent)
    override fun update(node: CouiOverscrollNode) {
        node.update(isVertical, nestedScrollToParent)
        node.invalidatePlacement()
    }
    override fun InspectorInfo.inspectableProperties() {
        name = "couiOverScroll"
        properties["isVertical"] = isVertical
    }
}

private class CouiOverscrollNode(
    var isVertical: Boolean,
    var nestedScrollToParent: Boolean,
) : DelegatingNode(),
    CompositionLocalConsumerModifierNode,
    LayoutModifierNode,
    NestedScrollConnection {

    private val dispatcher = NestedScrollDispatcher()
    private var animationJob: Job? = null
    private val offsetThreshold = 1f
    private var lastPlacedOffset = 0f

    private fun onOffsetChanged(value: Float) {
        val rounded = round(value)
        if (rounded != lastPlacedOffset) {
            lastPlacedOffset = rounded
            if (isAttached) invalidatePlacement()
        }
    }

    private val verticalAxis = CouiOverScrollAxis(2.15f, ::onOffsetChanged)
    private val horizontalAxis = CouiOverScrollAxis(3.2f, ::onOffsetChanged)
    private val axis: CouiOverScrollAxis get() = if (isVertical) verticalAxis else horizontalAxis
    private val offset: Float get() = axis.offset
    private var scrollRange: Float = 900f

    override fun onAttach() {
        super.onAttach()
        updateScrollRange()
        delegate(nestedScrollModifierNode(this, dispatcher))
    }

    override fun onDetach() {
        super.onDetach()
        animationJob?.cancel()
        animationJob = null
        verticalAxis.reset()
        horizontalAxis.reset()
    }

    fun update(isVertical: Boolean, nestedScrollToParent: Boolean) {
        if (this.isVertical != isVertical) {
            animationJob?.cancel()
            verticalAxis.reset()
            horizontalAxis.reset()
        }
        this.isVertical = isVertical
        this.nestedScrollToParent = nestedScrollToParent
        if (isAttached) updateScrollRange()
    }

    private fun updateScrollRange() {
        val size = currentValueOf(LocalWindowInfo).containerSize
        scrollRange = (if (isVertical) size.height else size.width).coerceAtLeast(320).toFloat()
    }

    private fun startSpringBack(velocity: Float, overFling: Boolean) {
        animationJob?.cancel()
        if (!overFling && abs(offset) <= offsetThreshold) {
            axis.reset()
            return
        }
        val springAxis = axis
        animationJob = coroutineScope.launch {
            springAxis.springBack(velocity = velocity, overFling = overFling, screenSize = scrollRange)
        }
    }

    private fun unwindStaleOffset(consumedDelta: Float) {
        if (abs(offset) <= offsetThreshold || consumedDelta == 0f) return
        if (sign(consumedDelta) != sign(offset)) return
        axis.dragBack(-consumedDelta, scrollRange)
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        updateScrollRange()
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val ratio = (abs(offset) / scrollRange.coerceAtLeast(320f)).coerceIn(0f, 0.4f)
                if (isVertical) {
                    translationY = round(offset)
                    transformOrigin = TransformOrigin(0.5f, if (offset >= 0f) 0f else 1f)
                    scaleY = 1f + ratio * 0.14f
                    scaleX = 1f - ratio * 0.025f
                } else {
                    translationX = round(offset)
                    transformOrigin = TransformOrigin(if (offset >= 0f) 0f else 1f, 0.5f)
                    scaleX = 1f + ratio * 0.12f
                    scaleY = 1f - ratio * 0.02f
                }
                clip = false
            }
        }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!isAttached) return Offset.Zero
        if (source != NestedScrollSource.UserInput) return dispatcher.dispatchPreScroll(available, source)
        animationJob?.cancel()
        val parentConsumed = if (nestedScrollToParent) dispatcher.dispatchPreScroll(available, source) else Offset.Zero
        val realAvailable = available - parentConsumed
        val delta = if (isVertical) realAvailable.y else realAvailable.x
        if (abs(offset) <= offsetThreshold || delta == 0f || sign(delta) == sign(offset)) return parentConsumed
        val consumed = axis.dragBack(delta, scrollRange)
        return if (isVertical) Offset(parentConsumed.x, consumed + parentConsumed.y)
        else Offset(consumed + parentConsumed.x, parentConsumed.y)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (!isAttached) return Offset.Zero
        if (source != NestedScrollSource.UserInput) {
            if (animationJob?.isActive != true) unwindStaleOffset(if (isVertical) consumed.y else consumed.x)
            return dispatcher.dispatchPostScroll(consumed, available, source)
        }
        animationJob?.cancel()
        unwindStaleOffset(if (isVertical) consumed.y else consumed.x)
        val parentConsumed = if (nestedScrollToParent) dispatcher.dispatchPostScroll(consumed, available, source) else Offset.Zero
        val realAvailable = available - parentConsumed
        val delta = if (isVertical) realAvailable.y else realAvailable.x
        axis.drag(delta, scrollRange)
        return if (isVertical) Offset(parentConsumed.x, available.y) else Offset(available.x, parentConsumed.y)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isAttached) return Velocity.Zero
        animationJob?.cancel()
        val parentConsumed = if (nestedScrollToParent) dispatcher.dispatchPreFling(available) else Velocity.Zero
        val realAvailable = available - parentConsumed
        val velocity = if (isVertical) realAvailable.y else realAvailable.x
        if (abs(offset) > offsetThreshold) {
            val isReverse = offset != 0f && abs(velocity) > 6000f && sign(velocity) != sign(offset)
            if (isReverse) {
                var leftover = 0f
                val job = coroutineScope.launch { leftover = axis.flingBack(velocity) }
                animationJob = job
                job.join()
                val consumed = if (job.isCancelled) velocity else velocity - leftover
                return parentConsumed + if (isVertical) Velocity(0f, consumed) else Velocity(consumed, 0f)
            }
            val springVel = if (abs(velocity) > 6000f && sign(velocity) == sign(offset)) velocity else 0f
            startSpringBack(velocity = springVel, overFling = false)
            return parentConsumed + if (isVertical) Velocity(0f, realAvailable.y) else Velocity(realAvailable.x, 0f)
        }
        return parentConsumed
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isAttached) return Velocity.Zero
        val parentConsumed = if (nestedScrollToParent) dispatcher.dispatchPostFling(consumed, available) else Velocity.Zero
        val realAvailable = available - parentConsumed
        val velocity = if (isVertical) realAvailable.y else realAvailable.x
        if (animationJob?.isActive == true) return parentConsumed
        if (abs(offset) > offsetThreshold) {
            startSpringBack(velocity = 0f, overFling = false)
        } else if (abs(velocity) > 1f) {
            startSpringBack(velocity = velocity, overFling = true)
        } else {
            axis.reset()
            return parentConsumed
        }
        return parentConsumed + if (isVertical) Velocity(0f, velocity) else Velocity(velocity, 0f)
    }
}

private object CouiPhysicalMath {
    private const val OVERSCROLL_DRAG_RATIO = 0.4f
    private const val OVERFLING_MAX_FACTOR = 0.3731f

    fun dragFactor(overScroll: Float, maxOverScroll: Float): Float =
        if (maxOverScroll <= 0f) 0f else (1f - min(abs(overScroll) / maxOverScroll, 1f)) * OVERSCROLL_DRAG_RATIO

    fun overFlingDisplayDistance(over: Float, screenSize: Float): Float {
        if (over == 0f || screenSize <= 0f) return 0f
        val limit = screenSize * OVERFLING_MAX_FACTOR
        return over * limit / sqrt(over * over + limit * limit)
    }
}

private class CouiOverScrollAxis(
    springBackTensionMultiple: Float,
    private val onOffsetChanged: (Float) -> Unit,
) {
    private val scroller = CouiReboundOverScroller(springBackTensionMultiple)

    var offset = 0f
        private set(value) {
            if (field != value) {
                field = value
                onOffsetChanged(value)
            }
        }

    fun reset() { offset = 0f }

    fun drag(delta: Float, range: Float) {
        if (delta == 0f || range <= 0f) return
        offset += delta * CouiPhysicalMath.dragFactor(offset, range)
    }

    fun dragBack(delta: Float, range: Float): Float {
        if (delta == 0f || range <= 0f) return 0f
        val factor = CouiPhysicalMath.dragFactor(offset, range).coerceAtLeast(0.004f)
        val damped = delta * factor
        if (abs(damped) >= abs(offset)) {
            val used = -offset / factor
            offset = 0f
            return used
        }
        offset += damped
        return delta
    }

    suspend fun springBack(velocity: Float, overFling: Boolean, screenSize: Float) {
        val start = if (overFling) 0f else offset
        var startPx = start.roundToInt()
        if (startPx == 0) {
            startPx = when {
                velocity > 0f -> 1
                velocity < 0f -> -1
                else -> 0
            }
        }
        if (startPx == 0) {
            offset = 0f
            return
        }
        scroller.notifyEdgeReached(start = startPx, edge = 0, min = 0, max = 0)
        scroller.velocity = velocity.toDouble()
        var lastFrameNanos = -1L
        var running = true
        while (running && currentCoroutineContext().isActive) {
            running = withFrameNanos { frameTimeNanos ->
                val deltaSec = if (lastFrameNanos < 0L) {
                    1f / 60f
                } else {
                    (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
                }
                lastFrameNanos = frameTimeNanos
                val stillRunning = scroller.update(frameTimeNanos / 1_000_000L, deltaSec)
                val pos = scroller.position.toFloat()
                offset = if (overFling) CouiPhysicalMath.overFlingDisplayDistance(pos, screenSize) else pos
                stillRunning
            }
        }
        if (!running) offset = 0f
    }

    suspend fun flingBack(velocity: Float): Float {
        val start = offset
        if (start == 0f) return velocity
        if (velocity == 0f || sign(velocity) == sign(start)) {
            springBack(velocity = 0f, overFling = false, screenSize = 0f)
            return 0f
        }
        var leftover = 0f
        var crossed = false
        val firstFrameNanos = withFrameNanos { it }
        var lastFrameNanos = firstFrameNanos
        var started = false
        var running = true
        while (running && currentCoroutineContext().isActive) {
            running = withFrameNanos { frameTimeNanos ->
                val deltaSec = (frameTimeNanos - lastFrameNanos) / 1_000_000_000f
                lastFrameNanos = frameTimeNanos
                if (!started) {
                    started = true
                    val safeInterval = if (deltaSec.isFinite()) deltaSec.coerceIn(0.002f, 0.05f) else (1f / 60f)
                    scroller.fling(start.roundToInt(), velocity.roundToInt(), firstFrameNanos / 1_000_000L, safeInterval)
                }
                val moving = scroller.update(frameTimeNanos / 1_000_000L, deltaSec)
                val pos = scroller.position
                if (pos == 0.0 || sign(pos) != sign(start.toDouble())) {
                    offset = 0f
                    leftover = scroller.velocity.toFloat()
                    crossed = true
                    false
                } else {
                    offset = pos.toFloat()
                    moving
                }
            }
        }
        if (!crossed) {
            springBack(velocity = 0f, overFling = false, screenSize = 0f)
            return 0f
        }
        return leftover
    }
}

private class CouiSpringInterpolator(
    stiffness: Double,
    dampingRatio: Double,
    initialVelocity: Double,
    private val isFling: Boolean,
) {
    private val unDampedAngularFreq = sqrt(if (stiffness <= 0.0) 40.0 else stiffness)
    private val damping = if (dampingRatio <= 0.0) 1.15 else dampingRatio
    private val initialVel = min(abs(initialVelocity), 20000.0) / 15000f
    private val angularFreq: Double
    private val impulse: Double
    private var finalValue = -1f

    init {
        val d = damping
        val w = unDampedAngularFreq
        if (d < 1.0) {
            angularFreq = sqrt(1.0 - d * d) * w
            impulse = (d * w - initialVel) / angularFreq
        } else if (d == 1.0) {
            angularFreq = 0.0
            impulse = -initialVel + w
        } else {
            angularFreq = 0.0
            impulse = -initialVel + d * w
        }
    }

    private fun originInterpolation(fraction: Float): Float {
        val f = max(fraction, 0f)
        val t = f.toDouble()
        var envelope = exp(-damping * unDampedAngularFreq * t)
        val a: Double
        val b: Double
        val c: Double
        if (damping < 1.0) {
            a = cos(angularFreq * t); b = impulse; c = sin(angularFreq * t)
        } else if (damping == 1.0) {
            return (1.0 - (impulse * t + 1.0) * exp(-f * unDampedAngularFreq)).toFloat()
        } else {
            b = unDampedAngularFreq * sqrt(damping * damping - 1.0)
            if (!isFling) {
                val x = t * b
                return (1.0 - (envelope / b) * ((-initialVel + damping * unDampedAngularFreq) * sinh(x) + b * cosh(x))).toFloat()
            }
            envelope /= b
            a = (-initialVel + unDampedAngularFreq * damping) * sinh(damping * t)
            c = cosh(damping * t)
        }
        return (1.0 - envelope * (a + b * c)).toFloat()
    }

    fun getInterpolation(fraction: Float): Float {
        if (finalValue == -1f) {
            val atEnd = originInterpolation(1f)
            finalValue = if (atEnd != 0f && !atEnd.isNaN()) atEnd else 1f
        }
        return originInterpolation(fraction) / finalValue
    }

    fun getSpeed(fraction: Float): Float {
        val t = max(fraction, 0f).toDouble()
        val envelope = exp(-damping * unDampedAngularFreq * t)
        val d = damping
        val w = unDampedAngularFreq
        val speed = if (d < 1.0) {
            abs(envelope * (-(impulse * d * w + angularFreq) * sin(angularFreq * t) + (impulse * angularFreq - d * w) * cos(angularFreq * t)))
        } else if (d == 1.0) {
            abs(((impulse - w) - impulse * w * t) * exp(-w * t))
        } else {
            val b = w * sqrt(d * d - 1.0)
            val k = (b * b + initialVel * d * w) - d * d * w * w
            if (isFling) abs((envelope / b) * (k * sinh(d * t) + d * ((d * w - initialVel) - w * b) * cosh(d * t)))
            else abs((envelope / b) * (k * sinh(b * t) + (-initialVel * b) * cosh(b * t)))
        }
        return speed.toFloat()
    }
}

internal class CouiReboundOverScroller(private val springBackTensionMultiple: Float) {
    private class Config(friction: Double, tension: Double) {
        var friction: Double = fromOrigamiF(friction)
        var tension: Double = fromOrigamiT(tension)
        fun applyFriction(v: Double) { friction = fromOrigamiF(v) }
        fun applyTension(v: Double) { tension = fromOrigamiT(v) }
        private fun fromOrigamiF(v: Double): Double = if (v.toFloat() == 0f) 0.0 else ((v.toFloat() - 8f) * 3f + 25f).toDouble()
        private fun fromOrigamiT(v: Double): Double = if (v.toFloat() == 0f) 0.0 else ((v.toFloat() - 30f) * 3.62f + 194f).toDouble()
    }

    private val flingConfig = Config(0.2, 0.0)
    private val springBackConfig = Config(12.19, 16.0)
    private var config = flingConfig
    var position = 0.0; private set
    var velocity = 0.0
    private var startValue = 0.0
    var endValue = 0.0; private set
    private var count = 1
    private var finished = true
    private var isSpringBack = false
    private var tensionAdjusted = false
    private var withSpring = false
    private var startTime = 0L
    private var splineMinDelta = 0.0
    private var simulateSplineDistance = 0
    private var simulateSplineDuration = 0
    private var interpolator: CouiSpringInterpolator? = null
    private var refreshTime = 1f / 60f

    private val isAtRest: Boolean
        get() = abs(velocity) <= 20.0 && (abs(endValue - position) <= 0.05 || config.tension == 0.0)

    fun notifyEdgeReached(start: Int, edge: Int, min: Int, max: Int) {
        position = start.toDouble()
        startValue = position
        velocity = 0.0
        tensionAdjusted = false
        withSpring = false
        count = 1
        if (start in min..max) {
            endValue = start.toDouble()
            finished = true
            isSpringBack = false
            config = Config(0.2, 0.0)
            return
        }
        endValue = if (start > max) max.toDouble() else min.toDouble()
        finished = false
        isSpringBack = true
        springBackConfig.applyFriction(12.19)
        springBackConfig.applyTension((springBackTensionMultiple * 16f).toDouble())
        config = springBackConfig
    }

    fun fling(start: Int, velocity: Int, nowMs: Long, frameIntervalSec: Float) {
        val av = abs(velocity).toFloat()
        splineMinDelta = when { av <= 5000f -> 0.2; av <= 8000f -> 0.3; else -> 0.35 }
        finished = false
        startTime = nowMs
        count = 1
        flingConfig.applyFriction(0.2)
        flingConfig.applyTension(0.0)
        config = flingConfig
        startValue = start.toDouble()
        position = startValue
        endValue = startValue
        isSpringBack = false
        tensionAdjusted = false
        withSpring = false
        this.velocity = velocity.toDouble()
        interpolator = CouiSpringInterpolator(40.0, 1.15, velocity.toDouble(), true)
        refreshTime = if (frameIntervalSec.isFinite()) frameIntervalSec.coerceIn(0.002f, 0.05f) else (1f / 60f)
        val durationScale = when {
            av <= 2000f -> 1.3f; av <= 6000f -> 1.3f - (av - 2000f) / 4000f * 0.5f
            av <= 10000f -> 0.8f; av > 20000f -> 0.5f; else -> 0.8f - (av - 10000f) / 10000f * 0.3f
        }
        val distanceScale = when {
            av <= 2000f -> 1f; av <= 6000f -> 1f - (av - 2000f) / 4000f * 0.2f
            av <= 10000f -> 0.8f; av > 20000f -> 0.4f; else -> 0.8f - (av - 10000f) / 10000f * 0.4f
        }
        val edge = if (velocity >= 0) Int.MAX_VALUE.toDouble() else Int.MIN_VALUE.toDouble()
        val sim = simulateFinal(edge, false)
        simulateSplineDistance = ((sim[0] - start) * distanceScale).toInt()
        simulateSplineDuration = (sim[1] * durationScale).toInt()
        val curve = simulateFinal(edge, true)
        withSpring = true
        endValue = curve[0].toDouble()
    }

    private fun simulateFinal(edge: Double, useCurve: Boolean): IntArray {
        val sp = position; val sv = velocity; val sc = count; val sf = finished
        val stepMinDelta = splineMinDelta * (refreshTime * 60f)
        count = 1; var hit = false
        while (!finished && count * refreshTime < 5f) {
            val before = position
            if (useCurve) curveStep(count * refreshTime * 1000f / max(simulateSplineDuration, 1))
            else {
                if (!isSpringBack && count == 1 && abs(velocity) < 10000.0) config.friction = 2.5
                rk4(refreshTime); count++
            }
            if (abs(velocity) < 5.0 || abs(position - before) < stepMinDelta) finished = true
            if (!hit && (before - edge) * (position - edge) <= 0.0) { position = edge; hit = true }
        }
        val fp = position.toInt(); val dur = (count * refreshTime * 1000f).toInt()
        position = sp; velocity = sv; count = sc; finished = sf
        return intArrayOf(fp, dur)
    }

    private fun curveStep(fraction: Float) {
        val curve = interpolator ?: return
        position = simulateSplineDistance * curve.getInterpolation(fraction) + startValue
        velocity = (curve.getSpeed(fraction) * simulateSplineDistance / max(simulateSplineDuration, 1) * 1000f).toDouble()
        count++
    }

    private fun rk4(dt: Float) {
        val x = position
        val v = velocity
        val t = config.tension
        val f = config.friction
        val end = endValue
        val h = dt.toDouble()

        val a1 = (end - x) * t - f * v
        val x2 = x + v * h * 0.5
        val v2 = v + a1 * h * 0.5
        val a2 = (end - x2) * t - f * v2
        val x3 = x + v2 * h * 0.5
        val v3 = v + a2 * h * 0.5
        val a3 = (end - x3) * t - f * v3
        val x4 = x + v3 * h
        val v4 = v + a3 * h
        val a4 = (end - x4) * t - f * v4

        val dxdt = (v + 2.0 * (v2 + v3) + v4) / 6.0
        val dvdt = (a1 + 2.0 * (a2 + a3) + a4) / 6.0
        position = x + dxdt * h
        velocity = v + dvdt * h
    }

    fun update(nowMs: Long, frameDeltaSec: Float): Boolean {
        refreshTime = if (frameDeltaSec.isFinite()) frameDeltaSec.coerceIn(0.002f, 0.05f) else 0.002f
        if (isSpringBack) {
            if (isAtRest) return false
            val disp = abs(endValue - position)
            if (!tensionAdjusted && disp < 180.0) tensionAdjusted = true
            else if (disp < 0.25) {
                position = endValue
                tensionAdjusted = false
                isSpringBack = false
                return false
            }
            rk4(refreshTime)
            count++
            if (velocity.isNaN() || position.isNaN()) {
                position = endValue
                velocity = 0.0
                isSpringBack = false
                return false
            }
            return true
        }
        if (isAtRest) return false
        val before = position
        if (!withSpring) {
            if (count == 1 && abs(velocity) < 10000.0) config.friction = 2.5
            rk4(refreshTime); count++
        } else {
            if (simulateSplineDuration <= 0) return false
            curveStep(max(nowMs - startTime, 0L).toFloat() / simulateSplineDuration)
        }
        val stepMinDelta = splineMinDelta * (refreshTime * 60f)
        if ((!withSpring && abs(position - before) < stepMinDelta) || (withSpring && abs(velocity) < 5.0)) return false
        if ((before - endValue) * (position - endValue) <= 0.0) { position = endValue; return false }
        return !(velocity.isNaN() || position.isNaN())
    }
}
