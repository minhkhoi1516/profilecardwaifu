// Ported from Kyant0/AndroidLiquidGlass (LiquidSlider.kt) — Apache-2.0
// Enhanced with MINKOI 5.5 `#seek-tip` hover/scrub lyric preview pill + vertical EQ slider.
package dev.minkoi.app.liquid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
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
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.data.MinkoiCatalog
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs

@Immutable
data class SeekTooltipPayload(
    val timeLabel: String,
    val lyricLine: String?,
)

private val SEEK_TIP_WHITESPACE_RE = Regex("\\s+")
private val SEEK_TIP_JP_RE = Regex("[\\u3040-\\u309F\\u30A0-\\u30FF\\u4E00-\\u9FFF\\u3005\\u3006\\uFF66-\\uFF9F]")

fun computeSeekTooltipCenterX(
    posFrac: Float,
    trackWidthPx: Float,
    tipWidthPx: Float,
    edgePadPx: Float = 8f,
): Float {
    if (!trackWidthPx.isFinite() || trackWidthPx <= 0f) return 0f
    val safeFrac = if (posFrac.isFinite()) posFrac.coerceIn(0f, 1f) else 0f
    val safeTip = if (tipWidthPx.isFinite() && tipWidthPx > 0f) tipWidthPx else 0f
    val safePad = if (edgePadPx.isFinite() && edgePadPx > 0f) edgePadPx else 0f

    val halfTip = safeTip * 0.5f
    val minCenter = safePad + halfTip
    val maxCenter = trackWidthPx - safePad - halfTip
    if (minCenter >= maxCenter) {
        return trackWidthPx * 0.5f
    }
    return (safeFrac * trackWidthPx).coerceIn(minCenter, maxCenter)
}

fun buildSeekTooltipPayload(
    posFrac: Float,
    durationSec: Double,
    lyricPeek: ((Double) -> String?)? = null,
): SeekTooltipPayload {
    if (!durationSec.isFinite() || durationSec <= 0.0) {
        return SeekTooltipPayload(
            timeLabel = MinkoiCatalog.formatTimeSec(0.0),
            lyricLine = null,
        )
    }
    val safeFrac = if (posFrac.isFinite()) posFrac.coerceIn(0f, 1f).toDouble() else 0.0
    val previewSec = (safeFrac * durationSec).coerceIn(0.0, durationSec)
    val timeLabel = MinkoiCatalog.formatTimeSec(previewSec)
    val lyricLine = lyricPeek?.invoke(previewSec)
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.replace(SEEK_TIP_WHITESPACE_RE, " ")
    return SeekTooltipPayload(
        timeLabel = timeLabel,
        lyricLine = lyricLine,
    )
}

/**
 * Pure keyboard seek mapping for the Liquid seek slider.
 *
 * `ArrowLeft`/`ArrowDown` and `ArrowRight`/`ArrowUp` step by [stepSec], `Home`/`End` jump to the
 * range bounds, and the result is always clamped into [valueRange]. Returns `null` when the key is
 * unrelated (caller must not consume it) or when inputs are degenerate.
 */
fun liquidKeyboardSeekTarget(
    key: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    stepSec: Float = 5f,
): Float? {
    if (!value.isFinite()) return null
    val start = valueRange.start
    val end = valueRange.endInclusive
    if (!start.isFinite() || !end.isFinite()) return null
    if (end < start) return null
    val step = if (stepSec.isFinite() && stepSec > 0f) stepSec else 5f
    val candidate = when (key) {
        "ArrowLeft", "ArrowDown" -> value - step
        "ArrowRight", "ArrowUp" -> value + step
        "Home", "MoveHome" -> start
        "End", "MoveEnd" -> end
        else -> return null
    }
    return candidate.coerceIn(start, end)
}

/**
 * Pure `Smooth`-tier resting-glass gate.
 *
 * When `preferLightRestingGlass == false` (High tier) the control always keeps live optical
 * refraction. When `true` (Smooth tier) the control renders crisp `drawWithCache` crystal glass at
 * rest — 0 FBO passes — and promotes to live optical lens only while hovered, pressed, dragged or
 * still finishing its release bounce (`pressProgress > 0.01f`).
 */
fun shouldUseLiveLiquidLens(
    preferLightRestingGlass: Boolean,
    isHovered: Boolean,
    isPressed: Boolean,
    isDragging: Boolean,
    pressProgress: Float,
): Boolean {
    if (!preferLightRestingGlass) return true
    if (isHovered || isPressed || isDragging) return true
    return pressProgress.isFinite() && pressProgress > 0.01f
}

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
    thumbWidth: Dp = 36.dp,
    thumbHeight: Dp = 20.dp,
    tooltipDurationSec: Double? = null,
    lyricPeekProvider: ((Double) -> String?)? = null,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    preferLightRestingGlass: Boolean = false,
    onHoverOrScrubChanged: ((Boolean) -> Unit)? = null,
) {
    val fonts = CouiTheme.fonts
    val trackColor =
        if (!isDark) Color(0xFF32302B).copy(alpha = 0.14f)
        else Color(0xFFFFFFFF).copy(alpha = 0.13f)

    val trackBackdrop = rememberLayerBackdrop()
    var isHovering by remember { mutableStateOf(false) }
    var hoverX by remember { mutableFloatStateOf(0f) }
    var tipWidthPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(thumbHeight + 14.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val trackWidth = constraints.maxWidth.coerceAtLeast(1)
        val density = LocalDensity.current
        val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
        val animationScope = rememberCoroutineScope()

        val latestValue by rememberUpdatedState(value)
        val latestRange by rememberUpdatedState(valueRange)
        val latestTrackWidth by rememberUpdatedState(trackWidth)
        val latestIsLtr by rememberUpdatedState(isLtr)
        val latestOnValueChange by rememberUpdatedState(onValueChange)
        val latestOnFinished by rememberUpdatedState(onValueChangeFinished)
        val latestTooltipDurationSec by rememberUpdatedState(tooltipDurationSec)
        val latestLyricPeekProvider by rememberUpdatedState(lyricPeekProvider)

        fun fractionToValue(xPx: Float): Float {
            val frac = (xPx / latestTrackWidth.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val norm = if (latestIsLtr) frac else 1f - frac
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
                consumeAxis = true,
                isVertical = false,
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
                    val next = (if (latestIsLtr) targetValue + delta else targetValue - delta)
                        .coerceIn(latestRange)
                    updateValue(next)
                    latestOnValueChange(next)
                },
            )
        }

        SideEffect {
            dampedDragAnimation.dynamicValueRange = valueRange
        }

        // Report hover/scrub activity so callers can drive HUD/aux affordances without polling.
        LaunchedEffect(dampedDragAnimation, onHoverOrScrubChanged) {
            snapshotFlow {
                isHovering ||
                    dampedDragAnimation.isDragging ||
                    (dampedDragAnimation.pressProgress.isFinite() && dampedDragAnimation.pressProgress > 0.01f)
            }.collect { active ->
                onHoverOrScrubChanged?.invoke(active)
            }
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow {
                val range = latestRange
                latestValue().coerceIn(range) to dampedDragAnimation.isDragging
            }.collect { (externalValue, dragging) ->
                if (!dragging) {
                    dampedDragAnimation.syncExternalValue(externalValue)
                }
            }
        }

        val hoverMod = Modifier.pointerInput(Unit) {
            awaitPointerEventScope {
                try {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val durationEnabled = latestTooltipDurationSec != null
                        val firstChange = ev.changes.firstOrNull()
                        val isTouch = firstChange?.type == PointerType.Touch
                        when (ev.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                if (durationEnabled && !isTouch && firstChange != null) {
                                    isHovering = true
                                    hoverX = firstChange.position.x.coerceIn(0f, latestTrackWidth.toFloat())
                                } else if (isTouch || !durationEnabled) {
                                    isHovering = false
                                }
                            }
                            PointerEventType.Exit -> {
                                isHovering = false
                            }
                        }
                    }
                } finally {
                    isHovering = false
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(thumbHeight + 14.dp)
                .pointerHoverIcon(PointerIcon.Hand)
                .then(hoverMod)
                .then(dampedDragAnimation.modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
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
                    .liquidSliderThumbBackdrop(
                        backdrop = backdrop,
                        trackBackdrop = trackBackdrop,
                        dampedDragAnimation = dampedDragAnimation,
                        isVertical = false,
                        preferLightRestingGlass = preferLightRestingGlass,
                        isHovered = isHovering,
                    )
                    .size(thumbWidth, thumbHeight),
            )

            // Floating Seek Hover / Scrub Timestamp + Lyric Preview Pill (`SeekHoverTooltip`)
            val activeDuration = latestTooltipDurationSec
            if (activeDuration != null && (dampedDragAnimation.isDragging || isHovering)) {
                val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-6f)
                val normFrac: Float
                val visualFrac: Float
                if (dampedDragAnimation.isDragging) {
                    normFrac = ((dampedDragAnimation.targetValue.coerceIn(valueRange) - valueRange.start) / span)
                        .coerceIn(0f, 1f)
                    visualFrac = if (isLtr) normFrac else 1f - normFrac
                } else {
                    visualFrac = (hoverX / trackWidth.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
                    normFrac = if (isLtr) visualFrac else 1f - visualFrac
                }

                val payload = buildSeekTooltipPayload(
                    posFrac = normFrac,
                    durationSec = activeDuration,
                    lyricPeek = latestLyricPeekProvider,
                )
                val edgePadPx = with(density) { 8.dp.toPx() }
                val centerX = computeSeekTooltipCenterX(
                    posFrac = visualFrac,
                    trackWidthPx = trackWidth.toFloat(),
                    tipWidthPx = tipWidthPx,
                    edgePadPx = edgePadPx,
                )
                val maxPillWidthDp = with(density) {
                    (trackWidth - edgePadPx * 2f).coerceAtLeast(72f).toDp()
                }
                val tipYOffsetPx = with(density) { (-32).dp.toPx() }

                Row(
                    modifier = Modifier
                        .widthIn(max = maxPillWidthDp)
                        .onSizeChanged { tipWidthPx = it.width.toFloat() }
                        .graphicsLayer {
                            translationX = centerX - tipWidthPx * 0.5f
                            translationY = tipYOffsetPx
                            alpha = if (tipWidthPx > 0f) 1f else 0f
                        }
                        .clip(Capsule())
                        .background(if (isDark) Color(0xEB1B1F27) else Color(0xF5FAF7F0))
                        .border(
                            0.75.dp,
                            if (isDark) Color(0x2EFFFFFF) else Color(0x2832302B),
                            Capsule(),
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = payload.timeLabel,
                        color = accentColor,
                        fontFamily = fonts.mono,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    val lyric = payload.lyricLine
                    if (lyric != null) {
                        Text(
                            text = lyric,
                            color = if (isDark) Color(0xFFF1F2F5) else Color(0xFF262B33),
                            fontFamily = if (SEEK_TIP_JP_RE.containsMatchIn(lyric)) fonts.jp else fonts.sans,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidVerticalSlider(
    value: () -> Float,
    onValueChange: (Float) -> Unit,
    backdrop: Backdrop,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = -12f..12f,
    trackWidth: Dp = 6.dp,
    thumbWidth: Dp = 26.dp,
    thumbHeight: Dp = 18.dp,
    onValueChangeFinished: ((Float) -> Unit)? = null,
    preferLightRestingGlass: Boolean = false,
) {
    val trackColor =
        if (!isDark) Color(0xFF32302B).copy(alpha = 0.14f)
        else Color(0xFFFFFFFF).copy(alpha = 0.13f)
    val zeroTickColor =
        if (!isDark) Color(0xFF32302B).copy(alpha = 0.34f)
        else Color(0xFFFFFFFF).copy(alpha = 0.34f)

    val trackBackdrop = rememberLayerBackdrop()

    BoxWithConstraints(
        modifier = modifier.defaultMinSize(minWidth = thumbWidth + 14.dp, minHeight = 132.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        val density = LocalDensity.current
        val trackHeight = if (constraints.hasBoundedHeight) {
            constraints.maxHeight.coerceAtLeast(1)
        } else {
            with(density) { 140.dp.toPx().fastRoundToInt().coerceAtLeast(1) }
        }
        val animationScope = rememberCoroutineScope()

        val latestValue by rememberUpdatedState(value)
        val latestRange by rememberUpdatedState(valueRange)
        val latestTrackHeight by rememberUpdatedState(trackHeight)
        val latestOnValueChange by rememberUpdatedState(onValueChange)
        val latestOnFinished by rememberUpdatedState(onValueChangeFinished)

        fun yToValue(yPx: Float): Float {
            val fracFromTop = (yPx / latestTrackHeight.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            val norm = 1f - fracFromTop
            return (latestRange.start + (latestRange.endInclusive - latestRange.start) * norm)
                .coerceIn(latestRange)
        }

        val dampedDragAnimation = remember(animationScope) {
            DampedDragAnimation(
                animationScope = animationScope,
                initialValue = value().coerceIn(valueRange),
                initialValueRange = valueRange,
                visibilityThreshold = 0.02f,
                initialScale = 1f,
                pressedScale = 1.38f,
                consumeAxis = true,
                isVertical = true,
                onDragStarted = { downPos ->
                    val tapped = yToValue(downPos.y)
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
                    val delta = -span * (dragAmount.y / latestTrackHeight.toFloat().coerceAtLeast(1f))
                    val next = (targetValue + delta).coerceIn(latestRange)
                    updateValue(next)
                    latestOnValueChange(next)
                },
            )
        }

        SideEffect {
            dampedDragAnimation.dynamicValueRange = valueRange
        }

        LaunchedEffect(dampedDragAnimation) {
            snapshotFlow {
                val range = latestRange
                latestValue().coerceIn(range) to dampedDragAnimation.isDragging
            }.collect { (externalValue, dragging) ->
                if (!dragging) {
                    dampedDragAnimation.syncExternalValue(externalValue)
                }
            }
        }

        val span = valueRange.endInclusive - valueRange.start
        val hasZeroMark = span > 0f && 0f in valueRange
        val zeroProgress = if (hasZeroMark) ((0f - valueRange.start) / span).coerceIn(0f, 1f) else 0f

        Box(
            modifier = Modifier
                .width(thumbWidth + 14.dp)
                .then(if (constraints.hasBoundedHeight) Modifier.fillMaxHeight() else Modifier.height(140.dp))
                .pointerHoverIcon(PointerIcon.Hand)
                .then(dampedDragAnimation.modifier),
            contentAlignment = Alignment.TopCenter,
        ) {
            // Vertical Track + Center 0dB Mark + Center-Anchored Accent Fill
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(trackBackdrop),
            ) {
                val trackW = trackWidth.toPx().coerceAtLeast(1f)
                val centerX = size.width * 0.5f
                val left = centerX - trackW * 0.5f
                val corner = CornerRadius(trackW * 0.5f, trackW * 0.5f)

                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(trackW, size.height),
                    cornerRadius = corner,
                )

                val zeroY = size.height * (1f - zeroProgress)
                if (hasZeroMark) {
                    val tickHalf = trackW * 0.5f + 4.dp.toPx()
                    drawLine(
                        color = zeroTickColor,
                        start = Offset(centerX - tickHalf, zeroY),
                        end = Offset(centerX + tickHalf, zeroY),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                val curY = size.height * (1f - dampedDragAnimation.progress)
                val fillTop = minOf(zeroY, curY)
                val fillHeight = abs(curY - zeroY)
                if (fillHeight > 0.5f) {
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(left, fillTop),
                        size = Size(trackW, fillHeight),
                        cornerRadius = corner,
                    )
                }
            }

            // Gliding Live Liquid Glass Capsule Thumb
            Box(
                Modifier
                    .graphicsLayer {
                        val travel = (trackHeight - size.height).coerceAtLeast(0f)
                        translationY = travel * (1f - dampedDragAnimation.progress)
                    }
                    .liquidSliderThumbBackdrop(
                        backdrop = backdrop,
                        trackBackdrop = trackBackdrop,
                        dampedDragAnimation = dampedDragAnimation,
                        isVertical = true,
                        preferLightRestingGlass = preferLightRestingGlass,
                    )
                    .size(thumbWidth, thumbHeight),
            )
        }
    }
}

@Composable
private fun Modifier.liquidSliderThumbBackdrop(
    backdrop: Backdrop,
    trackBackdrop: LayerBackdrop,
    dampedDragAnimation: DampedDragAnimation,
    isVertical: Boolean,
    preferLightRestingGlass: Boolean = false,
    isHovered: Boolean = false,
): Modifier {
    val pressProgress = dampedDragAnimation.pressProgress
    val useLiveLens = shouldUseLiveLiquidLens(
        preferLightRestingGlass = preferLightRestingGlass,
        isHovered = isHovered,
        isPressed = pressProgress.isFinite() && pressProgress > 0.01f,
        isDragging = dampedDragAnimation.isDragging,
        pressProgress = pressProgress,
    )
    if (!useLiveLens) {
        // Smooth-tier resting crystal glass: crisp capsule + bounce, ZERO backdrop FBOs/frame.
        return this
            .graphicsLayer {
                scaleX = dampedDragAnimation.scaleX
                scaleY = dampedDragAnimation.scaleY
            }
            .background(color = Color(0xFFF8F6F0), shape = Capsule())
    }
    return drawBackdrop(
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
        if (isVertical) {
            scaleY /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
            scaleX *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
        } else {
            scaleX /= 1f - (velocity * 0.75f).fastCoerceIn(-0.2f, 0.2f)
            scaleY *= 1f - (velocity * 0.25f).fastCoerceIn(-0.2f, 0.2f)
        }
    },
    onDrawSurface = {
        val progress = dampedDragAnimation.pressProgress
        drawRect(Color(0xFFF8F6F0).copy(alpha = 1f - progress))
    },
)
}
