package dev.minkoi.app.miuix

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import top.yukonga.miuix.kmp.basic.ListPopupDefaults
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private operator fun AnchorBoundsPx.contains(point: Offset): Boolean =
    point.x in left..right && point.y in top..bottom

/** Observe outside taps without inserting a full-screen hit target over the player's buttons. */
fun Modifier.desktopPopoverOutsideTap(coordinator: OverlayCoordinator): Modifier = pointerInput(coordinator) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val opened = coordinator.active
        val bounds = coordinator.desktopPopupBounds(opened) ?: return@awaitEachGesture
        if (down.position in bounds) return@awaitEachGesture
        while (true) {
            val pointer = awaitPointerEvent(PointerEventPass.Final).changes
                .firstOrNull { it.id == down.id } ?: break
            if ((pointer.position - down.position).getDistance() > viewConfiguration.touchSlop) break
            if (!pointer.pressed) {
                // If the clicked control has already opened a different menu, leave it open.
                coordinator.close(opened)
                break
            }
        }
    }
}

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
 * - Dismisses on outside taps through the root observer, with no scrim or hit-blocking layer.
 * - Uses Miuix list-popup fraction and opacity specs. The narrower scale range keeps forms readable.
 * - COUI `CouiMaterialBlurDefaults.dialog(isDark)` + `CouiSquircleShape(24.dp)` surface without mobile drag handle.
 * - Unmounts as soon as Miuix's exit opacity has settled.
 */
@Composable
fun DesktopAnchoredPopover(
    coordinator: OverlayCoordinator,
    id: MinkoiOverlayId,
    anchor: AnchorBoundsPx?,
    placement: PopoverPlacement,
    width: Dp,
    maxHeight: Dp,
    stageBackdrop: Backdrop,
    reducedMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val anchorHolder = remember { AnchorHolder() }
    if (anchor != null) {
        anchorHolder.value = anchor
    }
    val resolvedAnchor = anchor ?: anchorHolder.value
    val targetOpen = coordinator.isOpen(id) && resolvedAnchor != null
    val target = if (targetOpen) 1f else 0f
    val progress = animateFloatAsState(
        targetValue = target,
        animationSpec = if (reducedMotion) snap() else ListPopupDefaults.FractionAnimationSpec,
        label = "desktopPopoverScale",
    )
    val opacity = animateFloatAsState(
        targetValue = target,
        animationSpec = when {
            reducedMotion -> snap()
            targetOpen -> ListPopupDefaults.AlphaEnterAnimationSpec
            else -> ListPopupDefaults.AlphaExitAnimationSpec
        },
        label = "desktopPopoverOpacity",
    )

    val isAnimatingOpen by remember {
        derivedStateOf { opacity.value > 0.005f }
    }
    val isMounted = targetOpen || isAnimatingOpen
    if (!isMounted || resolvedAnchor == null) return

    val latestAnchor by rememberUpdatedState(resolvedAnchor)
    val latestPlacement by rememberUpdatedState(placement)

    val isDark = CouiTheme.colors.isDark
    val dialogStyle = remember(isDark) { CouiMaterialBlurDefaults.dialog(isDark) }
    val shape = remember { CouiSquircleShape(24.dp) }
    val originHolder = remember { PopoverTransformOriginHolder() }
    val exitLayer = rememberGraphicsLayer()
    val measuredHeight = remember { mutableIntStateOf(0) }

    val density = LocalDensity.current
    val edgePadPx = with(density) { 12.dp.toPx() }
    val gapPx = with(density) { 10.dp.toPx() }
    val targetWidthPx = with(density) { width.roundToPx() }.coerceAtLeast(1)
    val targetMaxHeightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)

    Layout(
        modifier = Modifier.fillMaxSize().zIndex(if (targetOpen) 1f else 0f),
        content = {
            Box(
                modifier = Modifier
                    .width(width)
                    .heightIn(max = maxHeight)
                    .graphicsLayer {
                        val p = progress.value
                        val scale = 0.90f + 0.10f * p
                        scaleX = scale
                        scaleY = scale
                        alpha = opacity.value
                        transformOrigin = TransformOrigin(originHolder.x, originHolder.y)
                    }
                    .onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInRoot()
                        coordinator.updateDesktopPopupBounds(
                            id,
                            AnchorBoundsPx(bounds.left, bounds.top, bounds.right, bounds.bottom),
                        )
                    }
                    .couiMaterialBlur(
                        backdrop = stageBackdrop,
                        style = dialogStyle,
                        shape = shape,
                    )
                    .clip(shape),
            ) {
                if (targetOpen) {
                    Box(
                        Modifier.onSizeChanged { measuredHeight.intValue = it.height }
                            .pointerInput(Unit) { detectTapGestures { } }
                            .drawWithContent {
                                exitLayer.record { this@drawWithContent.drawContent() }
                                drawLayer(exitLayer)
                            },
                    ) {
                        content()
                    }
                } else {
                    // Retain only the last painted content for exit. Its controls are gone immediately.
                    Box(
                        Modifier.width(width).height(with(density) { measuredHeight.intValue.toDp() })
                            .drawWithContent { drawLayer(exitLayer) },
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val vw = constraints.maxWidth.coerceAtLeast(1)
        val vh = constraints.maxHeight.coerceAtLeast(1)

        val maxAllowedW = (vw - (2f * edgePadPx).roundToInt()).coerceAtLeast(1)
        val maxAllowedH = (vh - (2f * edgePadPx).roundToInt()).coerceAtLeast(1)
        val popoverW = min(targetWidthPx, maxAllowedW)
        val popoverH = min(targetMaxHeightPx, maxAllowedH)
        val popoverPlaceable = measurables.single().measure(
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
            popoverPlaceable.placeRelative(
                x = placementResult.left.roundToInt(),
                y = placementResult.top.roundToInt(),
            )
        }
    }
}
