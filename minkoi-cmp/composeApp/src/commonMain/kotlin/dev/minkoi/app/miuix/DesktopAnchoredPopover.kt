package dev.minkoi.app.miuix

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PopoverPlacement {
    BelowLeft,
    BelowCenter,
    BelowRight,
    BesideStageRight,
    RightColumnLyrics,
}

@Immutable
data class PopoverLayoutPx(
    val left: Float,
    val top: Float,
    val originFracX: Float,
    val originFracY: Float,
    val flippedUp: Boolean,
)

/**
 * Pure placement geometry for desktop anchored popovers.
 *
 * - Keeps all popovers clamped inside `[edgePad, viewport - edgePad - size]` (or centered if narrow).
 * - Flips below-anchored placements above the trigger when bottom space is insufficient.
 * - Keeps `BesideStageRight` clear of the Avatar stage (`anchor.right + gap`, falling back left/below).
 * - Keeps `RightColumnLyrics` anchored over the right Audio Suite half (`>= 0.5 * viewportWidth`
 *   when viewport allows) so the left Avatar + live Visualizer stay uncovered.
 */
fun computeAnchoredPopoverLayout(
    anchor: AnchorBoundsPx,
    viewportWidth: Float,
    viewportHeight: Float,
    popoverWidth: Float,
    popoverHeight: Float,
    placement: PopoverPlacement,
    edgePad: Float = 12f,
    gap: Float = 10f,
): PopoverLayoutPx {
    val vw = finiteOrZero(viewportWidth).coerceAtLeast(0f)
    val vh = finiteOrZero(viewportHeight).coerceAtLeast(0f)
    val pw = finiteOrZero(popoverWidth).coerceAtLeast(0f)
    val ph = finiteOrZero(popoverHeight).coerceAtLeast(0f)
    val pad = finiteOrZero(edgePad).coerceAtLeast(0f)
    val g = finiteOrZero(gap).coerceAtLeast(0f)

    val aLeft = finiteOrZero(anchor.left)
    val aTop = finiteOrZero(anchor.top)
    val aRight = finiteOrZero(anchor.right).coerceAtLeast(aLeft)
    val aBottom = finiteOrZero(anchor.bottom).coerceAtLeast(aTop)
    val anchorCx = (aLeft + aRight) * 0.5f
    val anchorCy = (aTop + aBottom) * 0.5f

    val (minLeft, maxLeft) = clampBounds(viewport = vw, size = pw, edgePad = pad)
    val (minTop, maxTop) = clampBounds(viewport = vh, size = ph, edgePad = pad)

    fun verticalBelowOrFlip(): Pair<Float, Boolean> {
        val belowTop = aBottom + g
        val aboveTop = aTop - g - ph
        val fitsBelow = belowTop + ph <= vh - pad
        val spaceBelow = vh - pad - belowTop
        val spaceAbove = aTop - g - pad
        val flip = !fitsBelow && (aboveTop >= pad || spaceAbove > spaceBelow)
        val rawTop = if (flip) aboveTop else belowTop
        return rawTop.coerceIn(minTop, maxTop) to flip
    }

    val left: Float
    val top: Float
    val flippedUp: Boolean

    when (placement) {
        PopoverPlacement.BelowLeft -> {
            left = aLeft.coerceIn(minLeft, maxLeft)
            val (t, flip) = verticalBelowOrFlip()
            top = t
            flippedUp = flip
        }

        PopoverPlacement.BelowCenter -> {
            left = (anchorCx - pw * 0.5f).coerceIn(minLeft, maxLeft)
            val (t, flip) = verticalBelowOrFlip()
            top = t
            flippedUp = flip
        }

        PopoverPlacement.BelowRight -> {
            left = (aRight - pw).coerceIn(minLeft, maxLeft)
            val (t, flip) = verticalBelowOrFlip()
            top = t
            flippedUp = flip
        }

        PopoverPlacement.BesideStageRight -> {
            val rightCandidate = aRight + g
            val leftCandidate = aLeft - g - pw
            when {
                rightCandidate + pw <= vw - pad -> {
                    left = rightCandidate.coerceIn(minLeft, maxLeft)
                    top = aTop.coerceIn(minTop, maxTop)
                    flippedUp = false
                }
                leftCandidate >= pad -> {
                    left = leftCandidate.coerceIn(minLeft, maxLeft)
                    top = aTop.coerceIn(minTop, maxTop)
                    flippedUp = false
                }
                else -> {
                    left = (anchorCx - pw * 0.5f).coerceIn(minLeft, maxLeft)
                    val (t, flip) = verticalBelowOrFlip()
                    top = t
                    flippedUp = flip
                }
            }
        }

        PopoverPlacement.RightColumnLyrics -> {
            val rightColumnFloor = min(maxLeft, max(minLeft, vw * 0.5f))
            left = (anchorCx - pw * 0.5f).coerceIn(rightColumnFloor, maxLeft)
            val (t, flip) = verticalBelowOrFlip()
            top = t
            flippedUp = flip
        }
    }

    val originFracX = if (pw > 0f) ((anchorCx - left) / pw).coerceIn(0f, 1f) else 0.5f
    val originFracY = if (ph > 0f) {
        ((anchorCy - top) / ph).coerceIn(0f, 1f)
    } else if (flippedUp) {
        1f
    } else {
        0f
    }

    return PopoverLayoutPx(
        left = left,
        top = top,
        originFracX = originFracX,
        originFracY = originFracY,
        flippedUp = flippedUp,
    )
}

private fun finiteOrZero(value: Float): Float = if (value.isFinite()) value else 0f

private fun clampBounds(viewport: Float, size: Float, edgePad: Float): Pair<Float, Float> {
    if (viewport - 2f * edgePad >= size) {
        return edgePad to (viewport - edgePad - size)
    }
    val centered = ((viewport - size) * 0.5f).coerceAtLeast(0f)
    return centered to centered
}

private class PopoverTransformOriginHolder {
    var x: Float = 0.5f
    var y: Float = 0f
}

private class AnchorHolder {
    var value: AnchorBoundsPx? = null
}

/**
 * Non-blocking desktop anchored popover:
 * - Zero darkened fullscreen scrim (100% transparent outside tap catcher for live multitasking + backdrop clarity).
 * - Interruptible Miuix spring morph (`dampingRatio = 0.86f`, `stiffness = 420f`, scale `0.90f -> 1.0f`, alpha `0f -> 1f`).
 * - COUI `CouiMaterialBlurDefaults.dialog(isDark)` + `CouiSquircleShape(24.dp)` surface without mobile drag handle.
 * - Unmounts completely when `!visible && progress <= 0.005f` (zero hit-testing or GPU passes at rest).
 */
@Composable
fun DesktopAnchoredPopover(
    visible: Boolean,
    anchor: AnchorBoundsPx?,
    placement: PopoverPlacement,
    width: Dp,
    maxHeight: Dp,
    stageBackdrop: Backdrop,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val springSpec = remember {
        spring<Float>(
            dampingRatio = 0.86f,
            stiffness = 420f,
            visibilityThreshold = 0.001f,
        )
    }

    val anchorHolder = remember { AnchorHolder() }
    if (anchor != null) {
        anchorHolder.value = anchor
    }
    val resolvedAnchor = anchor ?: anchorHolder.value
    val targetOpen = visible && resolvedAnchor != null

    LaunchedEffect(targetOpen) {
        progress.animateTo(
            targetValue = if (targetOpen) 1f else 0f,
            animationSpec = springSpec,
        )
    }

    val isAnimatingOpen by remember {
        derivedStateOf { progress.value > 0.005f }
    }
    val isMounted = targetOpen || isAnimatingOpen
    if (!isMounted || resolvedAnchor == null) return

    val latestOnDismiss by rememberUpdatedState(onDismiss)
    val latestAnchor by rememberUpdatedState(resolvedAnchor)
    val latestPlacement by rememberUpdatedState(placement)

    val isDark = CouiTheme.colors.isDark
    val dialogStyle = remember(isDark) { CouiMaterialBlurDefaults.dialog(isDark) }
    val shape = remember { CouiSquircleShape(24.dp) }
    val originHolder = remember { PopoverTransformOriginHolder() }

    val density = LocalDensity.current
    val edgePadPx = with(density) { 12.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val targetWidthPx = with(density) { width.roundToPx() }.coerceAtLeast(1)
    val targetMaxHeightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            // 100% transparent tap catcher — never renders a dark scrim over the live stage.
            // Detaches immediately when visible becomes false so closing springs never block clicks.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (visible) {
                            Modifier.pointerInput(Unit) {
                                detectTapGestures { latestOnDismiss() }
                            }
                        } else {
                            Modifier
                        },
                    ),
            )

            Box(
                modifier = Modifier
                    .width(width)
                    .heightIn(max = maxHeight)
                    .graphicsLayer {
                        val p = progress.value
                        val scale = 0.90f + 0.10f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = p.coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(originHolder.x, originHolder.y)
                    }
                    .couiMaterialBlur(
                        backdrop = stageBackdrop,
                        style = dialogStyle,
                        shape = shape,
                    )
                    .clip(shape)
                    .pointerInput(Unit) {
                        // Absorb taps landing on blank surface padding so they don't fall through to dismiss layer.
                        detectTapGestures { }
                    },
            ) {
                content()
            }
        },
    ) { measurables, constraints ->
        val vw = constraints.maxWidth.coerceAtLeast(1)
        val vh = constraints.maxHeight.coerceAtLeast(1)

        val outsidePlaceable = measurables[0].measure(
            Constraints.fixed(width = vw, height = vh),
        )

        val maxAllowedW = (vw - (2f * edgePadPx).roundToInt()).coerceAtLeast(1)
        val maxAllowedH = (vh - (2f * edgePadPx).roundToInt()).coerceAtLeast(1)
        val popoverW = min(targetWidthPx, maxAllowedW)
        val popoverH = min(targetMaxHeightPx, maxAllowedH)
        val popoverPlaceable = measurables[1].measure(
            Constraints(
                minWidth = popoverW,
                maxWidth = popoverW,
                minHeight = 0,
                maxHeight = popoverH,
            ),
        )

        val placementResult = computeAnchoredPopoverLayout(
            anchor = latestAnchor,
            viewportWidth = vw.toFloat(),
            viewportHeight = vh.toFloat(),
            popoverWidth = popoverPlaceable.width.toFloat(),
            popoverHeight = popoverPlaceable.height.toFloat(),
            placement = latestPlacement,
            edgePad = edgePadPx,
            gap = gapPx,
        )
        originHolder.x = placementResult.originFracX
        originHolder.y = placementResult.originFracY

        layout(vw, vh) {
            outsidePlaceable.placeRelative(0, 0)
            popoverPlaceable.placeRelative(
                x = placementResult.left.roundToInt(),
                y = placementResult.top.roundToInt(),
            )
        }
    }
}
