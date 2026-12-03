// Pure port of Kyant0/AndroidLiquidGlass (LiquidBottomTabs) adapted for MINKOI 5.5 `#audio-category-nav`
// Horizontal scrollable category pill bar (`All (34) · Yêu thích 2 · Alya Kujou 4 · Shiina Mahiru 10 ...`)
// - Natural per-tab width (ZERO `...` truncation) + dynamic Liquid Glass pill width morphing
// - Soft horizontal edge alpha-fade mask (`DstIn`) so scrolled labels dissolve cleanly inside the capsule
// - BOTH interaction methods restored:
//   1. Grab & drag the active Liquid Glass pill across tabs with 1.16x optical lens refraction + edge auto-pan
//   2. Free drag/swipe anywhere on inactive tabs/rail (PC mouse OR touch) with inertial fling + mouse wheel horizontal scroll
package dev.minkoi.app.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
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
import dev.minkoi.app.ui.MinkoiIcon
import dev.minkoi.app.ui.MinkoiVectorIcon
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

@Immutable
data class CategoryNavTab(
    val key: String,
    val label: String,
    val count: Int,
    val icon: MinkoiIcon,
    val iconTint: Color? = null,
    val inlineCountParens: Boolean = false,
)

@Composable
fun LiquidCategoryNavBar(
    tabs: List<CategoryNavTab>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    backdrop: Backdrop,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    // Measured natural geometry (in content pixels relative to scrolled inner Box)
    val tabLeftsPx = remember(tabs.size) { FloatArray(tabs.size) { i -> with(density) { (8.dp + (i * 124).dp).toPx() } } }
    val tabWidthsPx = remember(tabs.size) { FloatArray(tabs.size) { with(density) { 120.dp.toPx() } } }
    var metricsRevision by remember(tabs.size) { mutableIntStateOf(0) }
    var metricsReady by remember(tabs.size) { mutableStateOf(false) }

    val latestOnSelect by rememberUpdatedState(onSelectIndex)
    val latestTabsLastIndex by rememberUpdatedState(tabs.lastIndex)

    fun tabCenterPx(index: Int): Float {
        val i = index.coerceIn(0, tabs.lastIndex)
        return tabLeftsPx[i] + tabWidthsPx[i] * 0.5f
    }

    fun fractionalIndexToBounds(value: Float): Pair<Float, Float> {
        val clamped = value.fastCoerceIn(0f, tabs.lastIndex.toFloat())
        val i0 = floor(clamped).toInt().coerceIn(0, tabs.lastIndex)
        val i1 = (i0 + 1).coerceIn(0, tabs.lastIndex)
        val frac = (clamped - i0).coerceIn(0f, 1f)
        val left = lerp(tabLeftsPx[i0], tabLeftsPx[i1], frac)
        val width = lerp(tabWidthsPx[i0], tabWidthsPx[i1], frac)
        return left to width
    }

    fun pxToFractionalIndex(centerPx: Float): Float {
        if (tabs.size <= 1) return 0f
        val firstC = tabCenterPx(0)
        val lastC = tabCenterPx(tabs.lastIndex)
        if (centerPx <= firstC) return 0f
        if (centerPx >= lastC) return tabs.lastIndex.toFloat()
        for (i in 0 until tabs.lastIndex) {
            val c0 = tabCenterPx(i)
            val c1 = tabCenterPx(i + 1)
            if (centerPx <= c1) {
                val span = (c1 - c0).coerceAtLeast(1f)
                return i + ((centerPx - c0) / span).coerceIn(0f, 1f)
            }
        }
        return tabs.lastIndex.toFloat()
    }

    val containerColor =
        if (!isDark) Color(0xFFF6F3EB).copy(alpha = 0.72f)
        else Color(0xFF141822).copy(alpha = 0.66f)

    val tabsBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()

    var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabs.lastIndex)) }
    val offsetAnimation = remember { Animatable(0f) }
    var dragCenterPx by remember { mutableFloatStateOf(0f) }

    val panelOffset by remember(density, metricsRevision) {
        derivedStateOf {
            val totalSpan = (tabLeftsPx.last() + tabWidthsPx.last()).coerceAtLeast(1f)
            val fraction = (offsetAnimation.value / totalSpan).fastCoerceIn(-1f, 1f)
            with(density) { 4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
        }
    }

    val dampedDragAnimation = remember(animationScope) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat(),
            initialValueRange = 0f..(tabs.lastIndex).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.15f,
            consumeHorizontal = true,
            onDragStarted = {
                val (l, w) = fractionalIndexToBounds(targetValue)
                dragCenterPx = l + w * 0.5f
            },
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, latestTabsLastIndex)
                val changed = targetIndex != currentIndex
                currentIndex = targetIndex
                animateToValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
                if (changed) {
                    latestOnSelect(targetIndex)
                }
            },
            onDrag = { _, dragAmount ->
                val firstC = tabCenterPx(0)
                val lastC = tabCenterPx(latestTabsLastIndex)
                dragCenterPx = (dragCenterPx + dragAmount.x).coerceIn(firstC, lastC)
                val nextVal = pxToFractionalIndex(dragCenterPx)
                updateValue(nextVal)
                animationScope.launch {
                    offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    if (viewportWidthPx > 0) {
                        val edgePad = with(density) { 82.dp.toPx() }
                        val visibleLeft = scrollState.value.toFloat()
                        val visibleRight = visibleLeft + viewportWidthPx
                        if (dragCenterPx < visibleLeft + edgePad) {
                            val target = (dragCenterPx - edgePad).toInt().coerceIn(0, scrollState.maxValue)
                            scrollState.scrollTo(target)
                        } else if (dragCenterPx > visibleRight - edgePad) {
                            val target = (dragCenterPx + edgePad - viewportWidthPx).toInt().coerceIn(0, scrollState.maxValue)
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

    // Center the active tab cleanly when selection changes externally (never interrupts manual Kiểu 2 scrolling!)
    LaunchedEffect(selectedIndex, viewportWidthPx, metricsReady) {
        val clamped = selectedIndex.coerceIn(0, tabs.lastIndex)
        if (currentIndex != clamped) {
            currentIndex = clamped
            dampedDragAnimation.animateToValue(clamped.toFloat())
        }
        if (viewportWidthPx > 0 && metricsReady) {
            val targetCenter = tabCenterPx(clamped)
            val targetScroll = (targetCenter - viewportWidthPx / 2f)
                .toInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetScroll)
        }
    }

    // Current interpolated Liquid Glass pill bounds (reactive to both drag & layout metrics)
    val currentPillBounds by remember(metricsRevision) {
        derivedStateOf { fractionalIndexToBounds(dampedDragAnimation.value) }
    }
    val pillLeftPx = currentPillBounds.first
    val pillWidthPx = currentPillBounds.second
    val latestPillBounds by rememberUpdatedState(currentPillBounds)

    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                val (l, w) = latestPillBounds
                Offset(
                    x = l + w * 0.5f + panelOffset,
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
            .height(54.dp)
            .onSizeChanged { viewportWidthPx = it.width }
            .pointerHoverIcon(PointerIcon.Hand),
        contentAlignment = Alignment.CenterStart,
    ) {
        // 1. Stationary Pure AndroidLiquidGlass Trough Capsule (`#audio-category-nav`)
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
                        lens(14.dp.toPx(), 14.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = if (isDark) 0.50f else 0.80f) },
                    shadow = { Shadow(radius = 8.dp, color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)) },
                    onDrawSurface = { drawRect(containerColor) },
                ),
        )

        // 2. Scrollable Viewport with Soft Left/Right Edge Alpha-Fade + Dual-Drag (Kiểu 1 + Kiểu 2 + Wheel!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .clipToBounds()
                // Soft edge dissolve whenever off-screen tabs exist on left/right (ZERO hard border chop!)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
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
                                    scrollState.dispatchRawDelta(wheelPx)
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    }
                }
                // Kiểu 2B: Free Mouse-Drag / Touch-Swipe anywhere OUTSIDE active glass pill + Inertial Fling
                .pointerInput(scrollState, density) {
                    val dragSlopPx = with(density) { 6.dp.toPx() }
                    val decaySpec = exponentialDecay<Float>(frictionMultiplier = 1.85f)
                    var flingJob: Job? = null

                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        flingJob?.cancel()

                        // If pointer landed on the active Liquid Glass pill -> yield 100% to Kiểu 1!
                        val contentX = down.position.x + scrollState.value
                        val (curLeft, curWidth) = latestPillBounds
                        if (contentX in (curLeft - 6f)..(curLeft + curWidth + 6f)) {
                            return@awaitEachGesture
                        }

                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var accumX = 0f
                        var accumY = 0f
                        var lockedHorizontal = false
                        val pointerId = down.id

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) {
                                if (lockedHorizontal) {
                                    change.consume() // Cancel child tab click after a pan gesture!
                                    val vx = velocityTracker.calculateVelocity().x
                                    if (abs(vx) > 90f) {
                                        flingJob = animationScope.launch {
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

                                if (!lockedHorizontal) {
                                    if (abs(accumY) > dragSlopPx && abs(accumY) > abs(accumX) * 1.15f) {
                                        // User is vertically scrolling the page — step aside cleanly
                                        break
                                    }
                                    if (abs(accumX) > dragSlopPx && abs(accumX) >= abs(accumY)) {
                                        lockedHorizontal = true
                                        scrollState.dispatchRawDelta(-accumX)
                                        change.consume()
                                    }
                                } else {
                                    scrollState.dispatchRawDelta(-delta.x)
                                    change.consume()
                                }
                            }
                        }
                    }
                }
                // `enabled = false` lets our unified Kiểu 2 handler own both Mouse & Touch pan without double-scroll
                // or competing against Kiểu 1 active-pill drag!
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
                        .graphicsLayer { translationX = panelOffset }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { outerCapsuleShape },
                            effects = {
                                vibrancy()
                                blur(10.dp.toPx())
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
                            accentColor = activeLensTint,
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
                        .graphicsLayer { translationX = panelOffset }
                        .then(interactiveHighlight.modifier)
                        .height(46.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.width(2.dp))
                    tabs.forEachIndexed { idx, tab ->
                        CategoryTabLabelCell(
                            tab = tab,
                            selected = idx == currentIndex,
                            accentColor = accentColor,
                            isDark = isDark,
                            pressScale = { lerp(1f, 1.05f, dampedDragAnimation.pressProgress) },
                            clickable = true,
                            onClick = {
                                if (currentIndex != idx) {
                                    currentIndex = idx
                                    dampedDragAnimation.animateToValue(idx.toFloat())
                                    latestOnSelect(idx)
                                } else {
                                    latestOnSelect(idx)
                                }
                            },
                            modifier = Modifier.onPlaced { coords ->
                                val x = coords.positionInParent().x
                                val w = coords.size.width.toFloat()
                                if (w > 1f && (abs(tabLeftsPx[idx] - x) > 0.5f || abs(tabWidthsPx[idx] - w) > 0.5f)) {
                                    tabLeftsPx[idx] = x
                                    tabWidthsPx[idx] = w
                                    metricsRevision++
                                    if (idx == tabs.lastIndex && !metricsReady) {
                                        metricsReady = true
                                    }
                                } else if (idx == tabs.lastIndex && w > 1f && !metricsReady) {
                                    metricsReady = true
                                }
                            },
                        )
                    }
                    Spacer(Modifier.width(2.dp))
                }

                // Kiểu 1: Gliding Optical Refractive Liquid Glass Lens Pill (dynamic width + 1.15x press swell!)
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            translationX = pillLeftPx + panelOffset
                        }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .drawBackdrop(
                            backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                            shape = { outerCapsuleShape },
                            effects = {
                                val progress = dampedDragAnimation.pressProgress
                                lens(
                                    refractionHeight = 3.dp.toPx() + 9.dp.toPx() * progress,
                                    refractionAmount = 5.dp.toPx() + 17.dp.toPx() * progress,
                                    chromaticAberration = progress > 0.08f,
                                )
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
                                    accentColor.copy(alpha = if (isDark) 0.16f else 0.12f),
                                    alpha = 1f - progress * 0.75f,
                                )
                                drawRect(
                                    if (isDark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.04f),
                                    alpha = 1f - progress,
                                )
                            },
                        )
                        .width(with(density) { pillWidthPx.coerceAtLeast(64f).toDp() })
                        .height(38.dp),
                )
            }
        }
    }
}

@Composable
private fun CategoryTabLabelCell(
    tab: CategoryNavTab,
    selected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    pressScale: () -> Float,
    clickable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts
    val labelColor = when {
        selected -> if (isDark) Color(0xFFF3F5F8) else Color(0xFF1F242C)
        isDark -> Color(0xFFA3AAB7)
        else -> Color(0xFF5D6876)
    }
    val displayLabel = if (tab.inlineCountParens) "${tab.label} (${tab.count})" else tab.label
    val pillBg = if (selected) {
        accentColor.copy(alpha = if (isDark) 0.26f else 0.18f)
    } else {
        if (isDark) Color(0x14FFFFFF) else Color(0x1232302B)
    }

    Row(
        modifier = modifier
            .height(38.dp)
            .clip(Capsule())
            .then(
                if (clickable) {
                    Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            role = Role.Tab,
                            onClick = onClick,
                        )
                } else Modifier,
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
        MinkoiVectorIcon(
            icon = tab.icon,
            tint = tab.iconTint ?: if (selected) labelColor else labelColor.copy(alpha = 0.85f),
            size = 13.dp,
        )
        Text(
            text = displayLabel,
            color = labelColor,
            fontFamily = fonts.pickMono(displayLabel),
            fontSize = 11.4.sp,
            // Keep identical weight between visible & refractive backdrop layer so refraction aligns 0.0px!
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
        if (!tab.inlineCountParens) {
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
}
