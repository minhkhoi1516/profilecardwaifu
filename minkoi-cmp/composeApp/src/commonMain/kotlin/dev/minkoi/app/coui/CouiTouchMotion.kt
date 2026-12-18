// Ported from suqi8/coui (COUITouchMotion.kt + COUIPressScale.kt + COUIMaterialEffect.pressTargetScale) — Apache-2.0
package dev.minkoi.app.coui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangedIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign

internal object CouiTouchMotionMath {
    const val DeadZonePx = 5f
    const val DeformMaxScale = 1.2f
    private const val K1 = 350_000
    private const val K2 = 15
    private const val KMinArea = 38_416f
    private const val KMinScale = 1.03f

    val MaxStretchDistance = 28.dp
    const val RubberCurveRatio = 0.05f
    val MaxDeformRubberDistance = 150.dp
    const val DeformRubberCurveRatio = 0.55f

    const val DragSpringResponse = 0.15f
    const val DragSpringBounce = 0.15f
    const val HandUpSpringResponse = 0.42f
    const val HandUpSpringBounce = 0.65f
    const val HandUpLargeAreaSpringResponse = 0.45f
    const val HandUpLargeAreaSpringBounce = 0.65f
    const val HandUpMaxInitialVelocity = 1000f
    const val HandUpSmallAreaRefWidthDp = 56f
    const val HandUpLargeAreaRefWidthDp = 100f
    const val VelocityScale = 0.3f
    const val DeformRestEpsilon = 0.002f
    const val RubberMinimumVisibleChange = 0.5f
    const val DeformMinimumVisibleChange = 5.0e-4f
    const val PressMinimumVisibleChange = 0.001f
    const val PressHandUpMinimumVisibleChange = 1.0e-4f
    private const val PressAspectRatioThreshold = 2f

    private val HandUpAreaEasing = CubicBezierEasing(0.55026454f, 0f, 0.8915344f, 0.18783069f)
    private val JellyPressScaleSpring = spring(dampingRatio = 1f, stiffness = 631.65f, visibilityThreshold = PressMinimumVisibleChange)
    private val JellyReleaseScaleSpring = spring(dampingRatio = 0.4f, stiffness = 157.91f, visibilityThreshold = PressHandUpMinimumVisibleChange)
    private val CandyPressScaleSpring = spring(dampingRatio = 1f, stiffness = 438.65f, visibilityThreshold = PressMinimumVisibleChange)
    private val CandyReleaseScaleSpring = spring(dampingRatio = 0.5f, stiffness = 157.91f, visibilityThreshold = PressHandUpMinimumVisibleChange)

    private fun pressAspectRatio(width: Float, height: Float): Float =
        if (width <= 0f || height <= 0f) 1f else max(width / height, height / width)

    fun pressScaleSpring(width: Float, height: Float, pressed: Boolean): SpringSpec<Float> {
        val candy = pressAspectRatio(width, height) > PressAspectRatioThreshold
        return when {
            candy && pressed -> CandyPressScaleSpring
            candy -> CandyReleaseScaleSpring
            pressed -> JellyPressScaleSpring
            else -> JellyReleaseScaleSpring
        }
    }

    /** Exact COUI 17 `PressCalc.calculateUniformScaleBreakdown`. */
    fun pressTargetScale(widthDp: Float, heightDp: Float): Float {
        val minArea = 20f * 20f
        val maxArea = 150f * 150f
        val t = ((widthDp * heightDp).coerceIn(minArea, maxArea) - minArea) / (maxArea - minArea)
        val areaScale = 0.85f + bezier0001(t) * (0.97f - 0.85f)
        val aspectRatio = pressAspectRatio(widthDp, heightDp)
        val scale = if (aspectRatio <= PressAspectRatioThreshold) {
            areaScale
        } else {
            val arT = ((aspectRatio - PressAspectRatioThreshold) / (15f - PressAspectRatioThreshold)).coerceIn(0f, 1f)
            val arScale = 0.85f + bezier0001(arT) * (1f - 0.85f)
            (areaScale + arScale) / 2f
        }
        return scale.coerceIn(0.4f, 1f)
    }

    private fun bezier0001(t: Float): Float {
        var lo = 0f
        var hi = 1f
        repeat(24) {
            val mid = (lo + hi) / 2f
            if (mid * mid * mid < t) lo = mid else hi = mid
        }
        val u = (lo + hi) / 2f
        return 3f * u * u - 2f * u * u * u
    }

    fun rubberBand(offset: Float, curveRatio: Float, maxDistance: Float): Float {
        if (maxDistance <= 0f) return 0f
        return (1f - 1f / (curveRatio * abs(offset) / maxDistance + 1f)) * maxDistance * sign(offset)
    }

    fun inverseRubberBand(result: Float, curveRatio: Float, maxDistance: Float): Float {
        if (maxDistance <= 0f) return result
        val magnitude = abs(result)
        if (magnitude >= maxDistance) return maxDistance * sign(result)
        val remaining = maxDistance - magnitude
        if (curveRatio <= 0f || remaining <= 0f) return result
        return maxDistance * magnitude / (curveRatio * remaining) * sign(result)
    }

    fun deformMaxScale(width: Float, height: Float): Float {
        val area = (width * height).toInt()
        val longSide = max(width, height)
        val shortSide = min(width, height)
        if (area <= KMinArea || shortSide == 0f) return DeformMaxScale
        val decay = min(
            K1 / 1_000_000.0 * ln(area / KMinArea.toDouble()) + K2 / 1000.0 * (longSide / shortSide - 1f),
            1.0,
        )
        return max((DeformMaxScale - KMinScale) * (1.0 - decay).toFloat() + KMinScale, KMinScale)
    }

    fun deformScale(dx: Float, dy: Float, maxDeformDistance: Float, maxScale: Float): Pair<Float, Float> {
        val ax = abs(dx)
        val ay = abs(dy)
        val horizontal = directionScale(ax, maxDeformDistance, maxScale, alongX = true)
        val vertical = directionScale(ay, maxDeformDistance, maxScale, alongX = false)
        val total = ax + ay
        return when {
            total <= 0f -> 1f to 1f
            ay <= 0f -> horizontal
            ax <= 0f -> vertical
            else -> {
                val wx = ax / total
                val wy = ay / total
                exp(ln(horizontal.first) * wx + ln(vertical.first) * wy) to
                    exp(ln(horizontal.second) * wx + ln(vertical.second) * wy)
            }
        }
    }

    private fun directionScale(distance: Float, maxDistance: Float, maxScale: Float, alongX: Boolean): Pair<Float, Float> {
        if (distance <= 0f || maxDistance <= 0f) return 1f to 1f
        val stretch = rubberBand(distance, DeformRubberCurveRatio, maxDistance) / maxDistance * (maxScale - 1f) + 1f
        val squeeze = if (stretch > 0f) 1f / stretch else 1f
        return if (alongX) stretch to squeeze else squeeze to stretch
    }

    fun deformEffectiveDistance(scale: Float, maxDeformDistance: Float, maxScale: Float): Float {
        if (scale == 1f) return 0f
        val range = maxScale - 1f
        if (range <= 0f || maxDeformDistance <= 0f) return 0f
        return inverseRubberBand(min((scale - 1f) / range, 1f) * maxDeformDistance, DeformRubberCurveRatio, maxDeformDistance)
    }

    fun handUpSpring(width: Float, height: Float, density: Float): Pair<Float, Float> {
        val area = width * height
        if (area <= 0f) return HandUpSpringResponse to HandUpSpringBounce
        val small = HandUpSmallAreaRefWidthDp * density
        val large = HandUpLargeAreaRefWidthDp * density
        val t = HandUpAreaEasing.transform(((area - small * small) / (large * large - small * small)).coerceIn(0f, 1f))
        return HandUpSpringResponse + (HandUpLargeAreaSpringResponse - HandUpSpringResponse) * t to
            HandUpSpringBounce + (HandUpLargeAreaSpringBounce - HandUpSpringBounce) * t
    }

    fun handUpInitialVelocity(velocity: Float, totalDistance: Float, rest: Float): Float =
        if (totalDistance <= 0f) 0f else (velocity / totalDistance * rest).coerceIn(-HandUpMaxInitialVelocity, HandUpMaxInitialVelocity)

    fun handUpBounce(initialVelocity: Float, springBounce: Float): Float {
        val fromVelocity = min(abs(initialVelocity) / HandUpMaxInitialVelocity, 1f)
        return min(max(fromVelocity, abs(springBounce.coerceIn(-1f, 1f))), 1f)
    }

    fun spring(response: Float, bounce: Float, visibilityThreshold: Float): SpringSpec<Float> {
        val omega = 2f * PI.toFloat() / response
        return spring(
            dampingRatio = (1f - bounce).coerceAtLeast(0f),
            stiffness = omega * omega,
            visibilityThreshold = visibilityThreshold,
        )
    }
}

@Stable
class CouiTouchMotionState {
    val press = Animatable(1f, visibilityThreshold = CouiTouchMotionMath.PressMinimumVisibleChange)
    val scaleX = Animatable(1f, visibilityThreshold = CouiTouchMotionMath.DeformMinimumVisibleChange)
    val scaleY = Animatable(1f, visibilityThreshold = CouiTouchMotionMath.DeformMinimumVisibleChange)
    val translationX = Animatable(0f, visibilityThreshold = CouiTouchMotionMath.RubberMinimumVisibleChange)
    val translationY = Animatable(0f, visibilityThreshold = CouiTouchMotionMath.RubberMinimumVisibleChange)

    var pressVelocity = 0f
    var touching by mutableStateOf(false)
    var width = 0f
    var height = 0f
    var widthDp = 0f
    var heightDp = 0f
    var densityOrNull: Density? = null

    private var rubberStart = Offset.Zero
    private var deformStart = Offset.Zero
    private var lastPosition = Offset.Zero
    private val caughtVelocity = floatArrayOf(Float.NaN, Float.NaN, Float.NaN, Float.NaN)
    private var needsRebound = false

    private fun Density.maxStretch() = CouiTouchMotionMath.MaxStretchDistance.toPx()
    private fun Density.maxDeform() = CouiTouchMotionMath.MaxDeformRubberDistance.toPx()

    private fun CoroutineScope.dragTo(axis: Animatable<Float, *>, index: Int, target: Float, spec: SpringSpec<Float>) {
        needsRebound = true
        val caught = caughtVelocity[index]
        caughtVelocity[index] = Float.NaN
        launch {
            if (caught.isNaN()) axis.animateTo(target, spec) else axis.animateTo(target, spec, initialVelocity = caught)
        }
    }

    fun Density.down(position: Offset, scope: CoroutineScope) {
        val maxStretch = maxStretch()
        val rubberMoving = translationX.isRunning || translationY.isRunning
        rubberStart = if (rubberMoving) {
            position - Offset(
                CouiTouchMotionMath.inverseRubberBand(translationX.value, CouiTouchMotionMath.RubberCurveRatio, maxStretch),
                CouiTouchMotionMath.inverseRubberBand(translationY.value, CouiTouchMotionMath.RubberCurveRatio, maxStretch),
            )
        } else position
        val deformMoving = scaleX.isRunning || scaleY.isRunning
        needsRebound = rubberMoving || deformMoving || translationX.value != 0f ||
            translationY.value != 0f || scaleX.value != 1f || scaleY.value != 1f
        deformStart = if (deformMoving) {
            val maxScale = CouiTouchMotionMath.deformMaxScale(width, height)
            val sx = scaleX.value; val sy = scaleY.value
            val eff = CouiTouchMotionMath.deformEffectiveDistance(max(sx, sy), maxDeform(), maxScale)
            position - if (sx >= sy) Offset(eff, 0f) else Offset(0f, eff)
        } else position
        lastPosition = position
        caughtVelocity.fill(Float.NaN)
        if (rubberMoving) {
            caughtVelocity[0] = translationX.velocity
            caughtVelocity[1] = translationY.velocity
            scope.launch { translationX.stop() }
            scope.launch { translationY.stop() }
        }
        if (deformMoving) {
            caughtVelocity[2] = scaleX.velocity
            caughtVelocity[3] = scaleY.velocity
            scope.launch { scaleX.stop() }
            scope.launch { scaleY.stop() }
        }
    }

    fun switchPointer(newPosition: Offset) {
        rubberStart = newPosition - (lastPosition - rubberStart)
        deformStart = newPosition - (lastPosition - deformStart)
        lastPosition = newPosition
    }

    fun Density.move(position: Offset, scope: CoroutineScope) {
        lastPosition = position
        val rubber = position - rubberStart
        val deform = position - deformStart
        if (abs(rubber.x) >= CouiTouchMotionMath.DeadZonePx || abs(rubber.y) >= CouiTouchMotionMath.DeadZonePx) {
            val spec = CouiTouchMotionMath.spring(CouiTouchMotionMath.DragSpringResponse, CouiTouchMotionMath.DragSpringBounce, CouiTouchMotionMath.RubberMinimumVisibleChange)
            val maxStretch = maxStretch()
            scope.dragTo(translationX, 0, CouiTouchMotionMath.rubberBand(rubber.x, CouiTouchMotionMath.RubberCurveRatio, maxStretch), spec)
            scope.dragTo(translationY, 1, CouiTouchMotionMath.rubberBand(rubber.y, CouiTouchMotionMath.RubberCurveRatio, maxStretch), spec)
        }
        if (abs(deform.x) >= CouiTouchMotionMath.DeadZonePx || abs(deform.y) >= CouiTouchMotionMath.DeadZonePx) {
            val deformSpec = CouiTouchMotionMath.spring(CouiTouchMotionMath.DragSpringResponse, CouiTouchMotionMath.DragSpringBounce, CouiTouchMotionMath.DeformMinimumVisibleChange)
            val (sx, sy) = CouiTouchMotionMath.deformScale(deform.x, deform.y, maxDeform(), CouiTouchMotionMath.deformMaxScale(width, height))
            scope.dragTo(scaleX, 2, sx, deformSpec)
            scope.dragTo(scaleY, 3, sy, deformSpec)
        }
    }

    fun Density.release(velocityX: Float, velocityY: Float, scope: CoroutineScope) {
        caughtVelocity.fill(Float.NaN)
        // A stationary tap only changed the press spring. No translation or
        // deformation was started, so there are no other axes to settle.
        if (!needsRebound) return
        val vx = velocityX / 1000f * CouiTouchMotionMath.VelocityScale
        val vy = velocityY / 1000f * CouiTouchMotionMath.VelocityScale
        val total = max(maxStretch(), 1f)
        val (response, springBounce) = CouiTouchMotionMath.handUpSpring(width, height, density)
        fun handUp(anim: Animatable<Float, *>, target: Float, vel: Float, threshold: Float) {
            val init = CouiTouchMotionMath.handUpInitialVelocity(vel, total, abs(anim.value - target))
            val spec = CouiTouchMotionMath.spring(response, CouiTouchMotionMath.handUpBounce(init, springBounce), threshold)
            scope.launch { anim.animateTo(target, spec, initialVelocity = init) }
        }
        handUp(translationX, 0f, vx, CouiTouchMotionMath.RubberMinimumVisibleChange)
        handUp(translationY, 0f, vy, CouiTouchMotionMath.RubberMinimumVisibleChange)
        listOf(scaleX to vx, scaleY to vy).forEach { (axis, vel) ->
            if (abs(axis.value - 1f) < CouiTouchMotionMath.DeformRestEpsilon) scope.launch { axis.snapTo(1f) }
            else handUp(axis, 1f, vel, CouiTouchMotionMath.DeformMinimumVisibleChange)
        }
    }
}

@Composable
fun Modifier.couiTouchMotion(
    pressedScale: Float = 0.965f,
    onHaptic: (() -> Unit)? = null,
): Modifier = couiTouchMotion(
    interactionSource = null,
    enabled = true,
    pressScaleEnabled = true,
    pressedScaleOverride = pressedScale,
    onHaptic = onHaptic,
)

@Composable
fun Modifier.couiTouchMotion(
    interactionSource: InteractionSource?,
    enabled: Boolean = true,
    pressScaleEnabled: Boolean = true,
    state: CouiTouchMotionState = remember { CouiTouchMotionState() },
    pressedScaleOverride: Float? = null,
    onHaptic: (() -> Unit)? = null,
    sharedPressed: State<Boolean>? = null,
): Modifier {
    val scope = rememberCoroutineScope()
    val currentOnHaptic by rememberUpdatedState(onHaptic)
    val sourcePressed = sharedPressed ?: interactionSource?.collectIsPressedAsState()
    // Observe input directly instead of recomposing the button to start each spring.
    LaunchedEffect(state, sourcePressed, enabled, pressScaleEnabled, pressedScaleOverride) {
        snapshotFlow { enabled && pressScaleEnabled && (state.touching || sourcePressed?.value == true) }
            .collectLatest { pressed ->
                val target = if (pressed) {
                    pressedScaleOverride?.coerceIn(0.4f, 1f)
                        ?: CouiTouchMotionMath.pressTargetScale(state.widthDp, state.heightDp)
                } else {
                    1f
                }
                val start = if (pressed) 0f else state.pressVelocity
                state.pressVelocity = start
                if (state.press.value != target || start != 0f) {
                    state.press.animateTo(target, CouiTouchMotionMath.pressScaleSpring(state.widthDp, state.heightDp, pressed), start) {
                        state.pressVelocity = velocity
                    }
                }
                state.pressVelocity = 0f
            }
    }

    return this
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            state.densityOrNull = this
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                val tracker = VelocityTracker()
                tracker.addPosition(down.uptimeMillis, down.position)
                var activeId: PointerId = down.id
                var cancelled = false
                var completedNormally = false
                try {
                    state.touching = true
                    currentOnHaptic?.invoke()
                    with(state) { down(down.position, scope) }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                        val newcomer = event.changes.firstOrNull { it.pressed && !it.previousPressed && it.id != activeId }
                        if (newcomer != null) {
                            activeId = newcomer.id
                            state.switchPointer(newcomer.position)
                            tracker.resetTracking()
                            tracker.addPosition(newcomer.uptimeMillis, newcomer.position)
                            continue
                        }
                        val active = event.changes.firstOrNull { it.id == activeId }
                        if (active == null || !active.pressed) {
                            val next = event.changes.firstOrNull { it.pressed && it.id != activeId }
                            if (next != null) {
                                activeId = next.id
                                state.switchPointer(next.position)
                                tracker.resetTracking()
                                tracker.addPosition(next.uptimeMillis, next.position)
                                continue
                            }
                            active?.let { tracker.addPosition(it.uptimeMillis, it.position) }
                            break
                        }
                        if (active.positionChangedIgnoreConsumed() && active.isConsumed) {
                            cancelled = true
                            break
                        }
                        tracker.addPosition(active.uptimeMillis, active.position)
                        with(state) { move(active.position, scope) }
                    }
                    completedNormally = true
                } finally {
                    state.touching = false
                    val velocity = if (!completedNormally || cancelled) null else tracker.calculateVelocity()
                    with(state) { release(velocity?.x ?: 0f, velocity?.y ?: 0f, scope) }
                }
            }
        }
        .graphicsLayer {
            state.width = size.width
            state.height = size.height
            state.widthDp = size.width / density
            state.heightDp = size.height / density
            val press = state.press.value
            scaleX = press + state.scaleX.value - 1f
            scaleY = press + state.scaleY.value - 1f
            translationX = state.translationX.value
            translationY = state.translationY.value
        }
}
