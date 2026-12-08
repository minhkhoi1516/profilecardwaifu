package dev.minkoi.app.ui.desktop

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import dev.minkoi.app.coui.CouiTheme
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class ScrollbarThumbMetrics(
    val thumbHeightPx: Float,
    val thumbTopPx: Float,
    val scrollableTrackPx: Float,
)

/**
 * Pure geometry for [DesktopScrollbar]: computes vertical pill thumb height and top offset.
 * Returns `null` when content fits without scrolling (`maxScrollValuePx <= 0`).
 */
fun computeScrollbarThumbMetrics(
    viewportHeightPx: Float,
    scrollValuePx: Int,
    maxScrollValuePx: Int,
    minThumbHeightPx: Float = 36f,
): ScrollbarThumbMetrics? {
    if (!viewportHeightPx.isFinite() || viewportHeightPx <= 1f || maxScrollValuePx <= 0) {
        return null
    }
    val safeMinThumb = if (minThumbHeightPx.isFinite() && minThumbHeightPx > 0f) minThumbHeightPx else 36f
    val contentHeightPx = viewportHeightPx + maxScrollValuePx.toFloat()
    val rawThumb = viewportHeightPx * (viewportHeightPx / contentHeightPx)
    val thumbHeightPx = rawThumb.coerceIn(min(safeMinThumb, viewportHeightPx), viewportHeightPx)
    val scrollableTrackPx = (viewportHeightPx - thumbHeightPx).coerceAtLeast(0f)
    val fraction = (scrollValuePx.toFloat() / maxScrollValuePx.toFloat()).coerceIn(0f, 1f)
    val thumbTopPx = scrollableTrackPx * fraction
    return ScrollbarThumbMetrics(
        thumbHeightPx = thumbHeightPx,
        thumbTopPx = thumbTopPx,
        scrollableTrackPx = scrollableTrackPx,
    )
}

/**
 * Maps a desired thumb top coordinate back to a clamped [ScrollState] offset in `[0, maxScrollValuePx]`.
 */
fun computeScrollTargetFromThumbTop(
    thumbTopPx: Float,
    scrollableTrackPx: Float,
    maxScrollValuePx: Int,
): Int {
    if (maxScrollValuePx <= 0 || !scrollableTrackPx.isFinite() || scrollableTrackPx <= 0f) {
        return 0
    }
    val safeTop = if (thumbTopPx.isFinite()) thumbTopPx else 0f
    val fraction = (safeTop / scrollableTrackPx).coerceIn(0f, 1f)
    return (fraction * maxScrollValuePx.toFloat()).roundToInt().coerceIn(0, maxScrollValuePx)
}

/**
 * Maps a direct track click position (`pointerYPx`) to a centered scroll target for track jump.
 */
fun computeScrollTargetFromTrackClick(
    pointerYPx: Float,
    metrics: ScrollbarThumbMetrics,
    maxScrollValuePx: Int,
): Int {
    val safeY = if (pointerYPx.isFinite()) pointerYPx else 0f
    val centeredThumbTop = safeY - metrics.thumbHeightPx * 0.5f
    return computeScrollTargetFromThumbTop(
        thumbTopPx = centeredThumbTop,
        scrollableTrackPx = metrics.scrollableTrackPx,
        maxScrollValuePx = maxScrollValuePx,
    )
}

/**
 * Interactive right-edge vertical scrollbar for the dedicated Desktop shell:
 * - `10.dp` hit zone pinned to the right edge with `PointerIcon.Hand`.
 * - `6.dp` translucent pill thumb widening smoothly to `8.dp` on hover/drag.
 * - Supports both smooth thumb dragging and track-click jump.
 * - Auto-hides cleanly when `scrollState.maxValue == 0`.
 */
@Composable
fun DesktopScrollbar(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
) {
    if (scrollState.maxValue <= 0) return

    val colors = CouiTheme.colors
    val density = LocalDensity.current
    val minThumbPx = with(density) { 40.dp.toPx() }

    var trackHeightPx by remember { mutableFloatStateOf(0f) }
    var isHovered by remember { mutableStateOf(false) }
    var isDragging by remember { mutableStateOf(false) }

    val engaged = isHovered || isDragging
    val thumbWidthDp by animateDpAsState(
        targetValue = if (engaged) 8.dp else 6.dp,
        animationSpec = tween(durationMillis = 150),
        label = "desktopScrollbarWidth",
    )
    val thumbAlpha by animateFloatAsState(
        targetValue = when {
            isDragging -> 0.86f
            isHovered -> 0.68f
            scrollState.isScrollInProgress -> 0.54f
            else -> 0.34f
        },
        animationSpec = tween(durationMillis = 180),
        label = "desktopScrollbarAlpha",
    )

    val thumbColor = if (colors.isDark) Color(0xFFE6E9F2) else Color(0xFF2B313B)
    val trackHaloColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF262B33).copy(alpha = 0.07f)
    val rimColor = if (colors.isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.52f)

    Box(
        modifier = modifier
            .fillMaxHeight()
            .width(10.dp)
            .padding(vertical = 8.dp)
            .onSizeChanged { trackHeightPx = it.height.toFloat() }
            .pointerHoverIcon(PointerIcon.Hand)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val isTouch = event.changes.firstOrNull()?.type == PointerType.Touch
                            when (event.type) {
                                PointerEventType.Enter, PointerEventType.Move -> isHovered = !isTouch
                                PointerEventType.Exit -> isHovered = false
                            }
                        }
                    } finally {
                        isHovered = false
                    }
                }
            }
            .pointerInput(scrollState, minThumbPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val maxVal = scrollState.maxValue
                    val metrics = computeScrollbarThumbMetrics(
                        viewportHeightPx = trackHeightPx,
                        scrollValuePx = scrollState.value,
                        maxScrollValuePx = maxVal,
                        minThumbHeightPx = minThumbPx,
                    ) ?: return@awaitEachGesture

                    isDragging = true
                    down.consume()

                    val pointerY = down.position.y
                    val hitThumb = pointerY >= metrics.thumbTopPx &&
                        pointerY <= metrics.thumbTopPx + metrics.thumbHeightPx

                    val grabOffsetY = if (hitThumb) {
                        pointerY - metrics.thumbTopPx
                    } else {
                        val jumpTarget = computeScrollTargetFromTrackClick(
                            pointerYPx = pointerY,
                            metrics = metrics,
                            maxScrollValuePx = maxVal,
                        )
                        scrollState.dispatchRawDelta((jumpTarget - scrollState.value).toFloat())
                        metrics.thumbHeightPx * 0.5f
                    }

                    val pointerId = down.id
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            change.consume()

                            val curMax = scrollState.maxValue
                            val curMetrics = computeScrollbarThumbMetrics(
                                viewportHeightPx = trackHeightPx,
                                scrollValuePx = scrollState.value,
                                maxScrollValuePx = curMax,
                                minThumbHeightPx = minThumbPx,
                            ) ?: break
                            val desiredTop = change.position.y - grabOffsetY
                            val target = computeScrollTargetFromThumbTop(
                                thumbTopPx = desiredTop,
                                scrollableTrackPx = curMetrics.scrollableTrackPx,
                                maxScrollValuePx = curMax,
                            )
                            val delta = (target - scrollState.value).toFloat()
                            if (delta != 0f) {
                                scrollState.dispatchRawDelta(delta)
                            }
                        }
                    } finally {
                        isDragging = false
                    }
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val metrics = computeScrollbarThumbMetrics(
                viewportHeightPx = size.height,
                scrollValuePx = scrollState.value,
                maxScrollValuePx = scrollState.maxValue,
                minThumbHeightPx = minThumbPx,
            ) ?: return@Canvas

            val w = thumbWidthDp.toPx().coerceAtMost(size.width)
            val left = (size.width - w - 1.dp.toPx()).coerceAtLeast(0f)

            if (engaged) {
                val trackW = 4.dp.toPx()
                val trackLeft = left + (w - trackW) * 0.5f
                drawRoundRect(
                    color = trackHaloColor,
                    topLeft = Offset(trackLeft, 0f),
                    size = Size(trackW, size.height),
                    cornerRadius = CornerRadius(trackW * 0.5f, trackW * 0.5f),
                )
            }

            val radius = CornerRadius(w * 0.5f, w * 0.5f)
            drawRoundRect(
                color = thumbColor.copy(alpha = thumbAlpha),
                topLeft = Offset(left, metrics.thumbTopPx),
                size = Size(w, metrics.thumbHeightPx),
                cornerRadius = radius,
            )
            drawRoundRect(
                color = rimColor.copy(alpha = (thumbAlpha * 0.7f).coerceIn(0f, 1f)),
                topLeft = Offset(left, metrics.thumbTopPx),
                size = Size(w, metrics.thumbHeightPx),
                cornerRadius = radius,
                style = Stroke(width = 0.75.dp.toPx()),
            )
        }
    }
}
