// Pure port of Kyant0/AndroidLiquidGlass (LiquidBottomTabs) adapted for MINKOI 5.5 `#audio-category-nav`
// Horizontal scrollable category pill bar (`All (34) · Yêu thích · Alya Kujou 4 · Shiina Mahiru 10 ...`)
// with a gliding optical refractive Liquid Glass lens pill bending & dispersing labels underneath.
package dev.minkoi.app.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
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
    tabItemWidth: Dp = 148.dp,
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val tabWidthPx = with(density) { tabItemWidth.toPx() }
    val totalBarWidth = tabItemWidth * tabs.size + 8.dp
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val latestOnSelect by rememberUpdatedState(onSelectIndex)
    val latestTabsLastIndex by rememberUpdatedState(tabs.lastIndex)
    val latestTabWidthPx by rememberUpdatedState(tabWidthPx)

    val containerColor =
        if (!isDark) Color(0xFFF6F3EB).copy(alpha = 0.72f)
        else Color(0xFF141822).copy(alpha = 0.66f)

    val tabsBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()

    var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabs.lastIndex)) }
    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density) {
        derivedStateOf {
            val denom = (latestTabWidthPx * tabs.size).coerceAtLeast(1f)
            val fraction = (offsetAnimation.value / denom).fastCoerceIn(-1f, 1f)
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
            pressedScale = 1.16f,
            consumeHorizontal = true,
            onDragStarted = {},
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
                val maxIdx = latestTabsLastIndex.toFloat().coerceAtLeast(0f)
                val nextVal = (targetValue + dragAmount.x / latestTabWidthPx.coerceAtLeast(1f))
                    .fastCoerceIn(0f, maxIdx)
                updateValue(nextVal)
                animationScope.launch {
                    offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                    if (viewportWidthPx > 0) {
                        val pillCenterX = (nextVal + 0.5f) * latestTabWidthPx
                        val edgePad = latestTabWidthPx * 0.65f
                        val visibleLeft = scrollState.value.toFloat()
                        val visibleRight = visibleLeft + viewportWidthPx
                        if (pillCenterX < visibleLeft + edgePad) {
                            val target = (pillCenterX - edgePad).toInt().coerceIn(0, scrollState.maxValue)
                            scrollState.scrollTo(target)
                        } else if (pillCenterX > visibleRight - edgePad) {
                            val target = (pillCenterX + edgePad - viewportWidthPx).toInt().coerceIn(0, scrollState.maxValue)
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

    LaunchedEffect(selectedIndex, viewportWidthPx, tabs.size) {
        val clamped = selectedIndex.coerceIn(0, tabs.lastIndex)
        if (currentIndex != clamped) {
            currentIndex = clamped
            dampedDragAnimation.animateToValue(clamped.toFloat())
        }
        if (viewportWidthPx > 0) {
            val targetScroll = ((clamped + 0.5f) * tabWidthPx - viewportWidthPx / 2f)
                .toInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetScroll)
        }
    }

    val interactiveHighlight = remember(animationScope) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    x = (dampedDragAnimation.value + 0.5f) * latestTabWidthPx + panelOffset,
                    y = size.height / 2f,
                )
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .onSizeChanged { viewportWidthPx = it.width },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { Capsule() },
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

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .horizontalScroll(scrollState),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .width(totalBarWidth)
                    .height(54.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val activeLensTint = if (isDark) Color.White else Color(0xFF1A6285)
                Row(
                    modifier = Modifier
                        .clearAndSetSemantics {}
                        .alpha(0f)
                        .layerBackdrop(tabsBackdrop)
                        .graphicsLayer { translationX = panelOffset }
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { Capsule() },
                            effects = {
                                vibrancy()
                                blur(10.dp.toPx())
                            },
                            onDrawSurface = { drawRect(containerColor) },
                        )
                        .height(40.dp)
                        .padding(horizontal = 4.dp)
                        .graphicsLayer(colorFilter = ColorFilter.tint(activeLensTint)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEach { tab ->
                        CategoryTabLabelCell(
                            tab = tab,
                            selected = true,
                            accentColor = activeLensTint,
                            isDark = isDark,
                            width = tabItemWidth,
                            pressScale = { lerp(1f, 1.10f, dampedDragAnimation.pressProgress) },
                            clickable = false,
                            onClick = {},
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .graphicsLayer { translationX = panelOffset }
                        .then(interactiveHighlight.modifier)
                        .height(46.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        CategoryTabLabelCell(
                            tab = tab,
                            selected = idx == currentIndex,
                            accentColor = accentColor,
                            isDark = isDark,
                            width = tabItemWidth,
                            pressScale = { lerp(1f, 1.07f, dampedDragAnimation.pressProgress) },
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
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .graphicsLayer {
                            translationX = dampedDragAnimation.value * tabWidthPx + panelOffset
                        }
                        .then(interactiveHighlight.gestureModifier)
                        .then(dampedDragAnimation.modifier)
                        .drawBackdrop(
                            backdrop = rememberCombinedBackdrop(backdrop, tabsBackdrop),
                            shape = { Capsule() },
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
                        .width(tabItemWidth)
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
    width: Dp,
    pressScale: () -> Float,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val fonts = CouiTheme.fonts
    val labelColor = when {
        selected -> if (isDark) Color(0xFFF1F2F5) else Color(0xFF262B33)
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
        modifier = Modifier
            .width(width)
            .height(38.dp)
            .clip(Capsule())
            .then(
                if (clickable) {
                    Modifier.clickable(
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
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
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
            fontSize = 11.2.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (!tab.inlineCountParens) {
            Box(
                modifier = Modifier
                    .clip(Capsule())
                    .background(pillBg)
                    .padding(horizontal = 5.dp, vertical = 1.5.dp),
            ) {
                Text(
                    text = "${tab.count}",
                    color = if (selected) labelColor else labelColor.copy(alpha = 0.85f),
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
