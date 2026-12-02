// Pure port of Kyant0/AndroidLiquidGlass (LiquidBottomTabs) adapted for MINKOI 5.5 `#audio-category-nav`
// Horizontal scrollable category pill bar (`All (34) · Yêu thích · Alya Kujou 4 · Shiina Mahiru 10 ...`)
// with a gliding optical refractive Liquid Glass lens pill bending & dispersing labels underneath.
package dev.minkoi.app.liquid

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import dev.minkoi.app.ui.MinkoiIcon
import dev.minkoi.app.ui.MinkoiVectorIcon
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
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
)

/**
 * Pure AndroidLiquidGlass horizontal category bar for MINKOI 5.5 `#audio-category-nav`.
 * Tap any category OR drag the refractive liquid glass capsule across categories —
 * optical lens + RGB chromatic aberration bends the labels directly underneath!
 */
@Composable
fun LiquidCategoryNavBar(
    tabs: List<CategoryNavTab>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    backdrop: Backdrop,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    tabItemWidth: Dp = 128.dp,
) {
    if (tabs.isEmpty()) return

    val density = LocalDensity.current
    val tabWidthPx = with(density) { tabItemWidth.toPx() }
    val totalBarWidth = tabItemWidth * tabs.size + 8.dp
    val scrollState = rememberScrollState()
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    val containerColor =
        if (!isDark) Color(0xFFFAFAFA).copy(alpha = 0.56f)
        else Color(0xFF131722).copy(alpha = 0.54f)

    val tabsBackdrop = rememberLayerBackdrop()
    val animationScope = rememberCoroutineScope()

    var currentIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabs.lastIndex)) }
    val offsetAnimation = remember { Animatable(0f) }
    val panelOffset by remember(density) {
        derivedStateOf {
            val denom = (tabWidthPx * tabs.size).coerceAtLeast(1f)
            val fraction = (offsetAnimation.value / denom).fastCoerceIn(-1f, 1f)
            with(density) { 4.dp.toPx() * fraction.sign * EaseOut.transform(abs(fraction)) }
        }
    }

    val dampedDragAnimation = remember(animationScope, tabs.size, tabWidthPx) {
        DampedDragAnimation(
            animationScope = animationScope,
            initialValue = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat(),
            valueRange = 0f..(tabs.lastIndex).toFloat(),
            visibilityThreshold = 0.001f,
            initialScale = 1f,
            pressedScale = 1.18f,
            onDragStarted = {},
            onDragStopped = {
                val targetIndex = targetValue.fastRoundToInt().fastCoerceIn(0, tabs.lastIndex)
                currentIndex = targetIndex
                animateToValue(targetIndex.toFloat())
                animationScope.launch {
                    offsetAnimation.animateTo(0f, spring(1f, 300f, 0.5f))
                }
            },
            onDrag = { _, dragAmount ->
                updateValue(
                    (targetValue + dragAmount.x / tabWidthPx.coerceAtLeast(1f))
                        .fastCoerceIn(0f, tabs.lastIndex.toFloat()),
                )
                animationScope.launch {
                    offsetAnimation.snapTo(offsetAnimation.value + dragAmount.x)
                }
            },
        )
    }

    LaunchedEffect(selectedIndex) {
        val clamped = selectedIndex.coerceIn(0, tabs.lastIndex)
        if (currentIndex != clamped) {
            currentIndex = clamped
            dampedDragAnimation.animateToValue(clamped.toFloat())
        }
        // Keep active pill centered inside horizontal viewport
        if (viewportWidthPx > 0) {
            val targetScroll = ((clamped + 0.5f) * tabWidthPx - viewportWidthPx / 2f)
                .toInt()
                .coerceIn(0, scrollState.maxValue)
            scrollState.animateScrollTo(targetScroll)
        }
    }

    LaunchedEffect(dampedDragAnimation) {
        snapshotFlow { currentIndex }
            .drop(1)
            .collectLatest { idx ->
                dampedDragAnimation.animateToValue(idx.toFloat())
                onSelectIndex(idx)
            }
    }

    val interactiveHighlight = remember(animationScope, tabWidthPx) {
        InteractiveHighlight(
            animationScope = animationScope,
            position = { size, _ ->
                Offset(
                    x = (dampedDragAnimation.value + 0.5f) * tabWidthPx + panelOffset,
                    y = size.height / 2f,
                )
            },
        )
    }

    // Outer viewport capsule container clipped smoothly to Capsule()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { viewportWidthPx = it.width }
            .drawBackdrop(
                backdrop = backdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(7.dp.toPx())
                    lens(16.dp.toPx(), 16.dp.toPx())
                },
                highlight = { Highlight.Default.copy(alpha = if (isDark) 0.55f else 0.85f) },
                shadow = { Shadow(radius = 8.dp, color = Color.Black.copy(alpha = if (isDark) 0.24f else 0.08f)) },
                onDrawSurface = { drawRect(containerColor) },
            )
            .height(48.dp)
            .clip(Capsule())
            .horizontalScroll(scrollState),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .width(totalBarWidth)
                .height(48.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            // Visible tabs row
            Row(
                modifier = Modifier
                    .graphicsLayer { translationX = panelOffset }
                    .then(interactiveHighlight.modifier)
                    .height(48.dp)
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
                        onClick = {
                            currentIndex = idx
                            dampedDragAnimation.animateToValue(idx.toFloat())
                            onSelectIndex(idx)
                        },
                    )
                }
            }

            // Hidden accent-tinted capture layer refracted inside the sliding liquid glass lens
            // Includes blurred container backdrop (exact Kyant0 pattern) so unblurred wallpaper
            // never bleeds through and reduces active tab text contrast!
            val activeLensTint = if (isDark) Color.White else Color(0xFF0369A1)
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
                            blur(8.dp.toPx())
                        },
                        onDrawSurface = { drawRect(containerColor) },
                    )
                    .height(40.dp)
                    .padding(horizontal = 4.dp)
                    .graphicsLayer(colorFilter = ColorFilter.tint(activeLensTint)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, tab ->
                    CategoryTabLabelCell(
                        tab = tab,
                        selected = true,
                        accentColor = activeLensTint,
                        isDark = isDark,
                        width = tabItemWidth,
                        pressScale = { lerp(1f, 1.12f, dampedDragAnimation.pressProgress) },
                        onClick = {},
                    )
                }
            }

            // Gliding refractive Liquid Glass capsule indicator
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
                                accentColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                                alpha = 1f - progress * 0.75f,
                            )
                            drawRect(
                                if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
                                alpha = 1f - progress,
                            )
                        },
                    )
                    .width(tabItemWidth)
                    .height(40.dp),
            )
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
    onClick: () -> Unit,
) {
    val labelColor = when {
        selected -> if (isDark) Color.White else Color(0xFF0F172A)
        isDark -> Color.White.copy(alpha = 0.74f)
        else -> Color(0xFF1E293B).copy(alpha = 0.72f)
    }
    val countColor = if (selected) accentColor else labelColor.copy(alpha = 0.65f)

    Row(
        modifier = Modifier
            .width(width)
            .height(40.dp)
            .clip(Capsule())
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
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
            tint = tab.iconTint ?: if (selected) accentColor else labelColor,
            size = 13.dp,
        )
        Text(
            text = tab.label,
            color = labelColor,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Text(
            text = "${tab.count}",
            color = countColor,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
