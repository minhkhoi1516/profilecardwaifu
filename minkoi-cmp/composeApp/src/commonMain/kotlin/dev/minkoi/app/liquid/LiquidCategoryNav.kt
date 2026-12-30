// Pure port of Kyant0/AndroidLiquidGlass (LiquidBottomTabs) adapted for MINKOI 5.5 `#audio-category-nav`
// - Natural per-tab width via onPlaced (ZERO `...` truncation) + dynamic Liquid Glass pill translationX + width
// - Soft horizontal edge alpha-fade mask (`CompositingStrategy.Offscreen + BlendMode.DstIn`)
// - Dual-drag:
//   1. Kiểu 1: Grab & drag the active Liquid Glass pill (1:1 tracking, 1.15x swell, edge auto-pan, snap on release)
//   2. Kiểu 2: Free drag/swipe outside active pill (`6dp` slop + click cancellation + exponentialDecay fling) + PC mouse wheel
package dev.minkoi.app.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastRoundToInt
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.minkoi.app.coui.CouiTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

@Immutable
data class CategoryNavTab(
    val id: String,
    val iconGlyph: String?,
    val label: String,
    val count: Int,
    val accentColor: Color,
)

object CategoryNavDragDecision {
    fun shouldCancelTabClick(totalDragPx: Float, slopPx: Float): Boolean {
        if (!totalDragPx.isFinite()) return false
        val safeSlop = if (slopPx.isFinite() && slopPx > 0f) slopPx else 0f
        return abs(totalDragPx) > safeSlop
    }
}

private class TabLayoutMetrics(
    private val defaultWidthPx: Float,
    private val defaultGapPx: Float,
    private val defaultPadPx: Float,
) {
    var leftsPx = FloatArray(0)
    var widthsPx = FloatArray(0)
    var revision by mutableIntStateOf(0)
    var ready by mutableStateOf(false)

    fun ensureSize(count: Int) {
        if (leftsPx.size == count) return
        leftsPx = FloatArray(count) { i -> defaultPadPx + i * (defaultWidthPx + defaultGapPx) }
        widthsPx = FloatArray(count) { defaultWidthPx }
        ready = false
        revision++
    }

    fun updateTab(index: Int, leftPx: Float, widthPx: Float, isLast: Boolean) {
        if (index !in leftsPx.indices || widthPx <= 1f) return
        if (abs(leftsPx[index] - leftPx) > 0.5f || abs(widthsPx[index] - widthPx) > 0.5f) {
            leftsPx[index] = leftPx
            widthsPx[index] = widthPx
            revision++
        }
        if (isLast && !ready) {
            ready = true
        }
    }

    fun tabCenterPx(index: Int): Float {
        if (leftsPx.isEmpty()) return 0f
        val i = index.coerceIn(0, leftsPx.lastIndex)
        return leftsPx[i] + widthsPx[i] * 0.5f
    }

    fun totalSpanPx(): Float {
        if (leftsPx.isEmpty()) return 1f
        return (leftsPx.last() + widthsPx.last()).coerceAtLeast(1f)
    }

    fun fractionalIndexToBounds(value: Float): Pair<Float, Float> {
        if (leftsPx.isEmpty()) return 0f to defaultWidthPx
        val lastIdx = leftsPx.lastIndex
        val clamped = value.fastCoerceIn(0f, lastIdx.toFloat())
        val i0 = floor(clamped).toInt().coerceIn(0, lastIdx)
        val i1 = (i0 + 1).coerceIn(0, lastIdx)
        val frac = (clamped - i0).coerceIn(0f, 1f)
        val left = lerp(leftsPx[i0], leftsPx[i1], frac)
        val width = lerp(widthsPx[i0], widthsPx[i1], frac)
        return left to width
    }

    fun pxToFractionalIndex(centerPx: Float): Float {
        val lastIdx = leftsPx.lastIndex
        if (lastIdx <= 0) return 0f
        val firstC = tabCenterPx(0)
        val lastC = tabCenterPx(lastIdx)
        if (centerPx <= firstC) return 0f
        if (centerPx >= lastC) return lastIdx.toFloat()
        for (i in 0 until lastIdx) {
            val c0 = tabCenterPx(i)
            val c1 = tabCenterPx(i + 1)
            if (centerPx <= c1) {
                val span = (c1 - c0).coerceAtLeast(1f)
                return i + ((centerPx - c0) / span).coerceIn(0f, 1f)
            }
        }
        return lastIdx.toFloat()
    }
}

private class Kieu2DragState {
    var didCancelTabClick: Boolean = false
    var flingJob: Job? = null
}

private val NAV_JP_RE = Regex("[\\u3040-\\u309F\\u30A0-\\u30FF\\u4E00-\\u9FFF\\u3005\\u3006\\uFF66-\\uFF9F]")

private fun resolveIconGlyph(rawGlyph: String?): Pair<String, Boolean>? {
    if (rawGlyph.isNullOrBlank()) return null
    val trimmed = rawGlyph.trim()
    if (trimmed.startsWith("fa-")) {
        val code = when (trimmed) {
            "fa-layer-group", "fa-layers" -> "\uF5FD"
            "fa-heart" -> "\uF004"
            "fa-star" -> "\uF005"
            "fa-music" -> "\uF001"
            "fa-headphones" -> "\uF025"
            "fa-bolt" -> "\uF0E7"
            "fa-microphone" -> "\uF130"
            "fa-guitar" -> "\uF7A6"
            "fa-sparkles" -> "\u2726"
            "fa-record-vinyl", "fa-compact-disc" -> "\uF51F"
            else -> "\uF001"
        }
        val isPua = code.first().code in 0xE000..0xF8FF
        return code to isPua
    }
    val firstCode = trimmed.first().code
    val isPua = firstCode in 0xE000..0xF8FF
    return trimmed to isPua
}

@Composable
fun LiquidCategoryNavBar(
    tabs: List<CategoryNavTab>,
    selectedId: String,
    onSelect: (String) -> Unit,
    backdrop: Backdrop,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    preferLightRestingGlass: Boolean = false,
    /** Legacy mobile collapses `.audio-category-nav` to 48px (`style-responsive.css:392-394`). */
    barHeight: Dp = 54.dp,
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val metrics = remember(density) {
        with(density) {
            TabLayoutMetrics(
                defaultWidthPx = 120.dp.toPx(),
                defaultGapPx = 2.dp.toPx(),
                defaultPadPx = 2.dp.toPx(),
            )
        }
    }
    metrics.ensureSize(tabs.size)

    val selectedIndex = remember(tabs, selectedId) {
        tabs.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    }

    val latestTabs by rememberUpdatedState(tabs)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestViewportWidthPx by rememberUpdatedState(viewportWidthPx)
    val kieu2State = remember { Kieu2DragState() }

    val containerColor =
        if (!isDark) Color(0xFFF6F3EB).copy(alpha = 0.72f)
        else Color(0xFF141822).copy(alpha = 0.66f)

    val tabsBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()

    var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabs.lastIndex)) }
    val safeCurrentIndex = currentIndex.coerceIn(0, tabs.lastIndex)
    val offsetAnimation = remember { Animatable(0f) }
    var dragCenterPx by remember { mutableFloatStateOf(0f) }

    val panelOffsetState = remember(density, metrics) {
        derivedStateOf {
            metrics.revision
            val totalSpan = metrics.totalSpanPx()
            val fraction = (offsetAnimation.value / totalSpan).fastCoerceIn(-1f, 1f)
            with(density) { 4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
        }
    }

    val dampedDragAnimation = remember(animationScope, metrics) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat(),
            initialValueRange = 0f..tabs.lastIndex.toFloat().coerceAtLeast(0f),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.15f,
            consumeAxis = true,
            isVertical = false,
            onDragStarted = {
                kieu2State.flingJob?.cancel()
                val (l, w) = metrics.fractionalIndexToBounds(targetValue)
                dragCenterPx = l + w * 0.5f
            },
            onDragStopped = {
                val maxIdx = latestTabs.lastIndex.coerceAtLeast(0)
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, maxIdx)
                val changed = targetIndex != currentIndex
                currentIndex = targetIndex
                animateToValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
                if (changed) {
                    latestTabs.getOrNull(targetIndex)?.id?.let(latestOnSelect)
                }
            },
            onDrag = { _, dragAmount ->
                val maxIdx = latestTabs.lastIndex.coerceAtLeast(0)
                val firstC = metrics.tabCenterPx(0)
                val lastC = metrics.tabCenterPx(maxIdx)
                dragCenterPx = (dragCenterPx + dragAmount.x).coerceIn(firstC, lastC)
                val nextVal = metrics.pxToFractionalIndex(dragCenterPx)
                updateValue(nextVal)
                animationScope.launch {
                    offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    val vw = latestViewportWidthPx
                    if (vw > 0 && scrollState.maxValue > 0) {
                        val edgePad = with(density) { 82.dp.toPx() }
                        val visibleLeft = scrollState.value.toFloat()
                        val visibleRight = visibleLeft + vw
                        if (dragCenterPx < visibleLeft + edgePad) {
                            val target = (dragCenterPx - edgePad).toInt().coerceIn(0, scrollState.maxValue)
                            scrollState.scrollTo(target)
                        } else if (dragCenterPx > visibleRight - edgePad) {
                            val target = (dragCenterPx + edgePad - vw).toInt().coerceIn(0, scrollState.maxValue)
                            scrollState.scrollTo(target)
                        }
                    }
                }
            },
        )
    }

    SideEffect {
        dampedDragAnimation.dynamicValueRange = 0f..tabs.lastIndex.toFloat().coerceAtLeast(0f)
    }

    // Center active tab smoothly when selection changes externally (without interrupting Kiểu 2 panning)
    LaunchedEffect(selectedIndex, tabs.size, viewportWidthPx, metrics.ready) {
        val clamped = selectedIndex.coerceIn(0, tabs.lastIndex)
        if (currentIndex != clamped) {
            currentIndex = clamped
            dampedDragAnimation.animateToValue(clamped.toFloat())
        }
        if (viewportWidthPx > 0 && metrics.ready) {
            val targetCenter = metrics.tabCenterPx(clamped)
            val targetScroll = (targetCenter - viewportWidthPx / 2f)
                .toInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetScroll)
        }
    }

    val currentPillBoundsState = remember(metrics) {
        derivedStateOf {
            metrics.revision
            metrics.fractionalIndexToBounds(dampedDragAnimation.value)
        }
    }
    val latestPillBoundsState by rememberUpdatedState(currentPillBoundsState)

    val activeAccent = tabs.getOrNull(safeCurrentIndex)?.accentColor?.takeIf { it.isSpecified } ?: accentColor

    val interactiveHighlight = remember(animationScope, currentPillBoundsState, panelOffsetState) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                val (l, w) = currentPillBoundsState.value
                Offset(
                    x = l + w * 0.5f + panelOffsetState.value,
                    y = size.height / 2f,
                )
            },
        )
    }

    val fadeWidthPx = with(density) { 34.dp.toPx() }
    val outerCapsuleShape = remember { Capsule() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .onSizeChanged { viewportWidthPx = it.width }
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 1. Stationary Pure AndroidLiquidGlass Trough Capsule
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { outerCapsuleShape },
                    effects = {
                        vibrancy()
                        blur(10.dp.toPx())
                        // Smooth tier keeps the trough crisp at rest (0 refraction shader
                        // passes) and promotes the optical lens only while the pill is active.
                        val progress = dampedDragAnimation.pressProgress
                        val liveLens = shouldUseLiveLiquidLens(
                            preferLightRestingGlass = preferLightRestingGlass,
                            isHovered = false,
                            isPressed = dampedDragAnimation.isDragging ||
                                (progress.isFinite() && progress > 0.01f),
                            isDragging = dampedDragAnimation.isDragging,
                            pressProgress = progress,
                        )
                        if (liveLens) {
                            lens(14.dp.toPx(), 14.dp.toPx())
                        }
                    },
                    highlight = { Highlight.Default.copy(alpha = if (isDark) 0.50f else 0.80f) },
                    shadow = { Shadow(radius = 8.dp, color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)) },
                    onDrawSurface = { drawRect(containerColor) },
                ),
        )

        // 2. Scrollable Viewport with Soft DstIn Edge Dissolve + Dual-Drag (Kiểu 1 + Kiểu 2 + Wheel)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clipToBounds()
                // Zero offscreen layer is allocated when every tab already fits (no edge fade needed).
                .graphicsLayer(
                    compositingStrategy = if (scrollState.maxValue > 0) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    },
                )
                .drawWithContent {
                    drawContent()
                    val canLeft = scrollState.value > 2
                    val canRight = scrollState.value < scrollState.maxValue - 2
                    if ((canLeft || canRight) && size.width > fadeWidthPx * 2.2f) {
                        val f = (fadeWidthPx / size.width).coerceIn(0.03f, 0.24f)
                        val tip = (5.dp.toPx() / size.width).coerceIn(0.005f, 0.04f)
                        val stops = buildList {
                            if (canLeft) {
                                add(0f to Color.Transparent)
                                add(tip to Color.Transparent)
                                add((tip + f).coerceAtMost(0.42f) to Color.Black)
                            } else {
                                add(0f to Color.Black)
                            }
                            if (canRight) {
                                add((1f - tip - f).coerceAtLeast(0.58f) to Color.Black)
                                add((1f - tip) to Color.Transparent)
                                add(1f to Color.Transparent)
                            } else {
                                add(1f to Color.Black)
                            }
                        }.toTypedArray()
                        drawRect(
                            brush = Brush.horizontalGradient(colorStops = stops),
                            blendMode = BlendMode.DstIn,
                        )
                    }
                }
                // Kiểu 2A: PC Mouse Wheel / Trackpad Horizontal Scroll
                .pointerInput(scrollState, density) {
                    val stepPx = with(density) { 48.dp.toPx() }
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            if (event.type == PointerEventType.Scroll && scrollState.maxValue > 0) {
                                val delta = event.changes.firstOrNull()?.scrollDelta ?: Offset.Zero
                                val wheelPx = (delta.y + delta.x) * stepPx
                                if (abs(wheelPx) > 0.1f) {
                                    kieu2State.flingJob?.cancel()
                                    val consumed = scrollState.dispatchRawDelta(wheelPx)
                                    if (abs(consumed) > 0.1f) {
                                        event.changes.forEach { it.consume() }
                                    }
                                }
                            }
                        }
                    }
                }
                // Kiểu 2B: Free Mouse-Drag / Touch-Swipe anywhere OUTSIDE active pill + Click Cancellation + Fling
                .pointerInput(scrollState, density) {
                    val dragSlopPx = with(density) { 6.dp.toPx() }
                    val decaySpec = exponentialDecay<Float>(frictionMultiplier = 1.85f)

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        kieu2State.flingJob?.cancel()
                        kieu2State.didCancelTabClick = false

                        // If pointer landed on the active Liquid Glass pill -> yield 100% to Kiểu 1
                        val contentX = down.position.x + scrollState.value
                        val (curLeft, curWidth) = latestPillBoundsState.value
                        if (contentX in (curLeft - 6f)..(curLeft + curWidth + 6f)) {
                            return@awaitEachGesture
                        }

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var accumX = 0f
                        var accumY = 0f
                        var absDragX = 0f
                        var lockedHorizontal = false
                        val pointerId = down.id

                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                if (!change.pressed) {
                                    if (lockedHorizontal) {
                                        change.consume()
                                        val vx = velocityTracker.calculateVelocity().x
                                        if (abs(vx) > 90f) {
                                            kieu2State.flingJob = animationScope.launch {
                                                var prev = 0f
                                                AnimationState(initialValue = 0f, initialVelocity = -vx)
                                                    .animateDecay(decaySpec) {
                                                        val step = value - prev
                                                        prev = value
                                                        val consumed = scrollState.dispatchRawDelta(step)
                                                        if (abs(consumed) < 0.05f && abs(step) > 0.5f) {
                                                            cancelAnimation()
                                                        }
                                                    }
                                            }
                                        }
                                    }
                                    break
                                }

                                val delta = change.position - change.previousPosition
                                if (delta != Offset.Zero) {
                                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                                    accumX += delta.x
                                    accumY += delta.y
                                    absDragX += abs(delta.x)

                                    if (!lockedHorizontal) {
                                        if (abs(accumY) > dragSlopPx && abs(accumY) > abs(accumX) * 1.15f) {
                                            break
                                        }
                                        if (CategoryNavDragDecision.shouldCancelTabClick(absDragX, dragSlopPx) &&
                                            abs(accumX) >= abs(accumY)
                                        ) {
                                            lockedHorizontal = true
                                            kieu2State.didCancelTabClick = true
                                            scrollState.dispatchRawDelta(-accumX)
                                            change.consume()
                                        }
                                    } else {
                                        scrollState.dispatchRawDelta(-delta.x)
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            if (kieu2State.didCancelTabClick) {
                                animationScope.launch {
                                    kieu2State.didCancelTabClick = false
                                }
                            }
                        }
                    }
                }
                .horizontalScroll(scrollState, enabled = false),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier.height(54.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                // Hidden high-contrast refractive backdrop row sampled INSIDE the gliding optical glass lens
                val activeLensTint = if (isDark) Color.White else Color(0xFF1A6285)
                Row(
                    modifier = Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer { translationX = panelOffsetState.value }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { outerCapsuleShape },
                            effects = {
                                // This hidden row only feeds the refractive pill lens. In Smooth
                                // tier the lens is resting-off, so skip its full-width blur FBO
                                // until the pill is pressed/dragged.
                                val progress = dampedDragAnimation.pressProgress
                                val liveLensSource = shouldUseLiveLiquidLens(
                                    preferLightRestingGlass = preferLightRestingGlass,
                                    isHovered = false,
                                    isPressed = dampedDragAnimation.isDragging ||
                                        (progress.isFinite() && progress > 0.01f),
                                    isDragging = dampedDragAnimation.isDragging,
                                    pressProgress = progress,
                                )
                                if (liveLensSource) {
                                    vibrancy()
                                    blur(10.dp.toPx())
                                }
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .height(40.dp)
                        .graphicsLayer(colorFilter = ColorFilter.tint(activeLensTint)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(2.dp))
                    tabs.forEach { tab ->
                        CategoryTabLabelCell(
                            tab = tab,
                            selected = true,
                            fallbackAccent = activeLensTint,
                            isDark = isDark,
                            pressScale = { lerp(1f, 1.08f, dampedDragAnimation.pressProgress) },
                            clickable = false,
                            onClick = {},
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                }

                // Visible Natural-Width Category Tabs (ZERO truncation!)
                Row(
                    modifier = Modifier
                        .graphicsLayer { translationX = panelOffsetState.value }
                        .then(interactiveHighlight.drawModifier)
                        .selectableGroup()
                        .height(46.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(2.dp))
                    tabs.forEachIndexed { idx, tab ->
                        CategoryTabLabelCell(
                            tab = tab,
                            selected = idx == safeCurrentIndex,
                            fallbackAccent = accentColor,
                            isDark = isDark,
                            pressScale = { lerp(1f, 1.05f, dampedDragAnimation.pressProgress) },
                            clickable = true,
                            onClick = {
                                if (kieu2State.didCancelTabClick) return@CategoryTabLabelCell
                                if (currentIndex != idx) {
                                    currentIndex = idx
                                    dampedDragAnimation.animateToValue(idx.toFloat())
                                }
                                latestOnSelect(tab.id)
                            },
                            modifier = Modifier.onPlaced { coords ->
                                metrics.updateTab(
                                    index = idx,
                                    leftPx = coords.positionInParent().x,
                                    widthPx = coords.size.width.toFloat(),
                                    isLast = idx == tabs.lastIndex,
                                )
                            },
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                }

                // Kiểu 1: Gliding Optical Refractive Liquid Glass Lens Pill (dynamic translationX + width + 1.15x swell)
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = currentPillBoundsState.value.first + panelOffsetState.value
                        }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .drawBackdrop(
                            backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                            shape = { outerCapsuleShape },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                // Smooth tier at rest keeps a crisp crystal-glass pill with ZERO
                                // refraction work; the live optical lens promotes on hover/press/drag.
                                val liveLens = shouldUseLiveLiquidLens(
                                    preferLightRestingGlass = preferLightRestingGlass,
                                    isHovered = false,
                                    isPressed = progress.isFinite() && progress > 0.01f,
                                    isDragging = dampedDragAnimation.isDragging,
                                    pressProgress = progress,
                                )
                                if (liveLens) {
                                    lens(
                                        refractionHeight = 3.dp.toPx() + 9.dp.toPx() * progress,
                                        refractionAmount = 5.dp.toPx() + 17.dp.toPx() * progress,
                                        chromaticAberration = progress > 0.08f,
                                    )
                                }
                            },
                            highlight = {
                                val progress = dampedDragAnimation.pressProgress
                                Highlight.Default.copy(alpha = 0.65f + 0.35f * progress)
                            },
                            shadow = {
                                val progress = dampedDragAnimation.pressProgress
                                Shadow(radius = 8.dp, alpha = 0.25f + 0.55f * progress)
                            },
                            innerShadow = {
                                val progress = dampedDragAnimation.pressProgress
                                InnerShadow(radius = 6.dp * progress, alpha = progress)
                            },
                            layerBlock = {
                                scaleX = dampedDragAnimation.scaleX
                                scaleY = dampedDragAnimation.scaleY
                                val velocity = dampedDragAnimation.velocity / 10f
                                scaleX /= 1f - (velocity * 0.70f).fastCoerceIn(-0.18f, 0.18f)
                                scaleY *= 1f - (velocity * 0.22f).fastCoerceIn(-0.18f, 0.18f)
                            },
                            onDrawSurface = {
                                val progress = dampedDragAnimation.pressProgress
                                drawRect(
                                    activeAccent.copy(alpha = if (isDark) 0.16f else 0.12f),
                                    alpha = 1f - progress * 0.75f,
                                )
                                drawRect(
                                    if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.04f),
                                    alpha = 1f - progress,
                                )
                            },
                        )
                        .layout { measurable, constraints ->
                            val rawWidthPx = currentPillBoundsState.value.second.coerceAtLeast(64f).fastRoundToInt()
                            val widthPx = constraints.constrainWidth(rawWidthPx)
                            val heightPx = constraints.constrainHeight(38.dp.roundToPx())
                            val placeable = measurable.measure(Constraints.fixed(widthPx, heightPx))
                            layout(widthPx, heightPx) {
                                placeable.place(0, 0)
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun CategoryTabLabelCell(
    tab: CategoryNavTab,
    selected: Boolean,
    fallbackAccent: Color,
    isDark: Boolean,
    pressScale: () -> Float,
    clickable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts
    val tabAccent = if (tab.accentColor.isSpecified) tab.accentColor else fallbackAccent
    val labelColor = when {
        selected -> if (isDark) Color(0xFFF3F5F8) else Color(0xFF1F242C)
        isDark -> Color(0xFFA3AAB7)
        else -> Color(0xFF5D6876)
    }
    val pillBg = if (selected) {
        tabAccent.copy(alpha = if (isDark) 0.26f else 0.18f)
    } else {
        if (isDark) Color(0x14FFFFFF) else Color(0x1232302B)
    }
    val resolvedIcon = remember(tab.iconGlyph) { resolveIconGlyph(tab.iconGlyph) }

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(Capsule())
            .then(
                if (clickable) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .selectable(
                            selected = selected,
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                            onClick = onClick,
                        )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                val s = if (selected) pressScale() else 1f
                scaleX = s
                scaleY = s
            }
            .padding(horizontal = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (resolvedIcon != null) {
            val (glyph, isFaPua) = resolvedIcon
            val canRenderFa = !isFaPua || fonts.faSolid != FontFamily.Default
            if (canRenderFa) {
                Text(
                    text = glyph,
                    color = if (selected) tabAccent else labelColor.copy(alpha = 0.85f),
                    fontFamily = if (isFaPua) fonts.faSolid else fonts.sans,
                    fontWeight = if (isFaPua) FontWeight.Black else FontWeight.SemiBold,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        Text(
            text = tab.label,
            color = labelColor,
            fontFamily = if (NAV_JP_RE.containsMatchIn(tab.label)) fonts.jp else fonts.sans,
            fontSize = 11.4.sp,
            // Identical weight & size between visible & hidden refractive layer so lens refraction aligns 0.0px
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
        Box(
            modifier = Modifier
                .clip(Capsule())
                .background(pillBg)
                .padding(horizontal = 5.5.dp, vertical = 1.5.dp),
        ) {
            Text(
                text = "${tab.count}",
                color = if (selected) labelColor else labelColor.copy(alpha = 0.85f),
                fontFamily = fonts.mono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}
