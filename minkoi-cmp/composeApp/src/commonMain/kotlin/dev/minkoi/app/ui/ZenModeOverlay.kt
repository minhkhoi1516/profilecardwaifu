package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.minkoi.app.bridge.LyricLine
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.liquid.InteractiveHighlight
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tanh

/**
 * 100% Pure AndroidLiquidGlass Zen Mode Overlay — EXACT MINKOI 5.5 Rules:
 * - Zen Lyrics (`ZenInkLine`): ZERO blur box, ZERO background rectangle — pure crisp outlined typography
 *   directly floating over the anime wallpaper (`/* The dock owns glass; lyrics own only glyphs and their immediate edges. */`)!
 * - Zen Mini Dock: 100% Pure AndroidLiquidGlass shell with interactive fluid `tanh` elasticity + refractive swell
 *   directly on the dock bar itself (NOT rigid/stiff!). Separate Desktop 1-row vs Mobile 2-row geometry.
 */
@Composable
fun ZenModeLiquidOverlay(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    track: MinkoiTrack,
    isPlaying: Boolean,
    progress01: Float,
    showZenLyrics: Boolean,
    activeLyric: LyricLine?,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val discSpin = rememberInfiniteTransition(label = "zenDiscSpin")
    val spinDeg by discSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing)),
        label = "zenDeg",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExitZen,
            ),
    ) {
        // 1. Top Floating Pure Liquid Glass Exit Hint
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = if (isDesktop) 520.dp else 320.dp)
                .pointerHoverIcon(PointerIcon.Hand)
                .drawBackdrop(
                    backdrop = stageBackdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(8.dp.toPx())
                        lens(12.dp.toPx(), 16.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.72f) },
                    shadow = { Shadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.22f)) },
                    onDrawSurface = {
                        drawRect(if (colors.isDark) Color(0x5210141E) else Color(0xB8F5F2EA))
                    },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MinkoiVectorIcon(MinkoiIcon.WaifuSparkle, colors.accentInk, size = 12.dp)
            Text(
                text = "Nhấn phím Z, Esc hoặc chạm bất kỳ đâu để quay lại",
                color = colors.labelPrimary,
                fontFamily = fonts.pickBody("Nhấn phím Z, Esc hoặc chạm bất kỳ đâu để quay lại"),
                fontSize = if (isDesktop) 11.5.sp else 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }

        // 2. Bottom Stack: PURE BORDERLESS ZEN INK LYRICS (NO BLUR BOX!) + Elastic AndroidLiquidGlass Zen Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = if (isDesktop) 20.dp else 12.dp, vertical = if (isDesktop) 26.dp else 18.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            AnimatedVisibility(
                visible = showZenLyrics && activeLyric != null,
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(220)),
            ) {
                AnimatedContent(
                    targetState = activeLyric,
                    transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) },
                    label = "zenLyricLine",
                ) { line ->
                    if (line != null) {
                        // PURE ZEN INK: ZERO background, ZERO blur rectangle, ONLY crisp outlined glyphs!
                        Column(
                            modifier = Modifier
                                .widthIn(max = if (isDesktop) 680.dp else 356.dp)
                                .padding(horizontal = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (line.jp.isNotBlank()) {
                                ZenInkText(
                                    text = line.jp,
                                    color = Color(0xFFFAFBFF),
                                    fontFamily = fonts.pickDisplay(line.jp),
                                    fontSize = if (isDesktop) 23.sp else 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    strokeDp = 3.2.dp,
                                )
                            }
                            if (line.romaji.isNotBlank()) {
                                ZenInkText(
                                    text = line.romaji,
                                    color = Color(0xFFF2F4FA),
                                    fontFamily = fonts.pickBody(line.romaji),
                                    fontSize = if (isDesktop) 14.5.sp else 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    strokeDp = 2.4.dp,
                                )
                            }
                            if (line.vi.isNotBlank()) {
                                ZenInkText(
                                    text = line.vi,
                                    color = Color(0xFFEEF1F8),
                                    fontFamily = fonts.pickBody(line.vi),
                                    fontSize = if (isDesktop) 14.sp else 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    strokeDp = 2.4.dp,
                                )
                            }
                        }
                    }
                }
            }

            if (isDesktop) {
                DesktopZenLiquidDock(
                    stageBackdrop = stageBackdrop,
                    track = track,
                    isPlaying = isPlaying,
                    spinDeg = spinDeg,
                    progress01 = progress01,
                    showZenLyrics = showZenLyrics,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    onExitZen = onExitZen,
                )
            } else {
                MobileZenLiquidDock(
                    stageBackdrop = stageBackdrop,
                    track = track,
                    isPlaying = isPlaying,
                    progress01 = progress01,
                    showZenLyrics = showZenLyrics,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    onExitZen = onExitZen,
                )
            }
        }
    }
}

/**
 * Exact Compose equivalent of MINKOI 5.5 `css/lyrics-trilingual.css:96-106`:
 * `-webkit-text-stroke: 1.5px #11141b; paint-order: stroke fill; text-shadow: 0 1px 2px, 0 2px 4px`.
 * ZERO blur box, ZERO card background — pure floating lyrics directly over the anime art!
 */
@Composable
private fun ZenInkText(
    text: String,
    color: Color,
    fontFamily: FontFamily?,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    strokeDp: Dp,
) {
    val density = LocalDensity.current
    val strokePx = with(density) { strokeDp.toPx() }
    val shadow = TextShadow(
        color = Color(0xDE0C0F15),
        offset = Offset(0f, 2f),
        blurRadius = 6f,
    )
    Box(contentAlignment = Alignment.Center) {
        // Outline stroke pass behind fill (`paint-order: stroke fill`)
        Text(
            text = text,
            style = TextStyle(
                color = Color(0xEA11141B),
                fontFamily = fontFamily,
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = TextAlign.Center,
                drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
                shadow = shadow,
            ),
        )
        // Crisp luminous foreground fill
        Text(
            text = text,
            style = TextStyle(
                color = color,
                fontFamily = fontFamily,
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = TextAlign.Center,
                shadow = shadow,
            ),
        )
    }
}

@Composable
private fun DesktopZenLiquidDock(
    stageBackdrop: Backdrop,
    track: MinkoiTrack,
    isPlaying: Boolean,
    spinDeg: Float,
    progress01: Float,
    showZenLyrics: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val scope = rememberCoroutineScope()
    val dockHighlight = remember(scope) { InteractiveHighlight(animationScope = scope) }

    Box(
        modifier = Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .drawBackdrop(
                backdrop = stageBackdrop,
                shape = { Capsule() },
                effects = {
                    val p = dockHighlight.pressProgress
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 20.dp.toPx() + 5.dp.toPx() * p,
                        refractionAmount = 24.dp.toPx() + 8.dp.toPx() * p,
                        chromaticAberration = true,
                    )
                },
                highlight = { Highlight.Default.copy(alpha = 0.85f + 0.15f * dockHighlight.pressProgress) },
                shadow = { Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.42f)) },
                layerBlock = {
                    val width = size.width.coerceAtLeast(1f)
                    val height = size.height.coerceAtLeast(1f)
                    val p = dockHighlight.pressProgress
                    val swell = lerp(1f, 1.032f, p)
                    val maxOff = size.minDimension.coerceAtLeast(1f)
                    val off = dockHighlight.offset
                    translationX = maxOff * tanh(0.06f * off.x / maxOff)
                    translationY = maxOff * tanh(0.06f * off.y / maxOff)
                    val ang = atan2(off.y, off.x)
                    val maxStretch = 4.dp.toPx() / height
                    scaleX = swell + maxStretch * abs(cos(ang) * off.x / size.maxDimension.coerceAtLeast(1f)) * (width / height).fastCoerceAtMost(1f)
                    scaleY = swell + maxStretch * abs(sin(ang) * off.y / size.maxDimension.coerceAtLeast(1f)) * (height / width).fastCoerceAtMost(1f)
                },
                onDrawSurface = { drawRect(Color(0x64121622)) },
            )
            .then(dockHighlight.modifier)
            .then(dockHighlight.gestureModifier)
            .clip(Capsule()),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer { if (isPlaying) rotationZ = spinDeg },
                contentAlignment = Alignment.Center,
            ) {
                MinkoiVectorIcon(MinkoiIcon.Disc, colors.primary, size = 28.dp)
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = track.name,
                    color = Color.White,
                    fontFamily = fonts.pickDisplay(track.name),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    color = colors.primary,
                    fontFamily = fonts.pickBody(track.artist),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZenDockControls(
                    stageBackdrop = stageBackdrop,
                    isPlaying = isPlaying,
                    showZenLyrics = showZenLyrics,
                    btnSize = 36.dp,
                    playSize = 40.dp,
                    iconSize = 15.dp,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    onExitZen = onExitZen,
                )
            }
        }

        ZenDockProgressRail(
            progress01 = progress01,
            accent = colors.primary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 26.dp),
        )
    }
}

@Composable
private fun MobileZenLiquidDock(
    stageBackdrop: Backdrop,
    track: MinkoiTrack,
    isPlaying: Boolean,
    progress01: Float,
    showZenLyrics: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val dockShape = remember { RoundedCornerShape(24.dp) }
    val scope = rememberCoroutineScope()
    val dockHighlight = remember(scope) { InteractiveHighlight(animationScope = scope) }

    Box(
        modifier = Modifier
            .widthIn(max = 366.dp)
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .drawBackdrop(
                backdrop = stageBackdrop,
                shape = { dockShape },
                effects = {
                    val p = dockHighlight.pressProgress
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 16.dp.toPx() + 5.dp.toPx() * p,
                        refractionAmount = 20.dp.toPx() + 8.dp.toPx() * p,
                        chromaticAberration = true,
                    )
                },
                highlight = { Highlight.Default.copy(alpha = 0.82f + 0.16f * dockHighlight.pressProgress) },
                shadow = { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.44f)) },
                layerBlock = {
                    val p = dockHighlight.pressProgress
                    val swell = lerp(1f, 1.032f, p)
                    val maxOff = size.minDimension.coerceAtLeast(1f)
                    val off = dockHighlight.offset
                    translationX = maxOff * tanh(0.06f * off.x / maxOff)
                    translationY = maxOff * tanh(0.06f * off.y / maxOff)
                    scaleX = swell
                    scaleY = swell
                },
                onDrawSurface = { drawRect(Color(0x6E121622)) },
            )
            .then(dockHighlight.modifier)
            .then(dockHighlight.gestureModifier)
            .clip(dockShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 11.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = track.name,
                    color = Color.White,
                    fontFamily = fonts.pickDisplay(track.name),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = track.artist,
                    color = colors.primary,
                    fontFamily = fonts.pickBody(track.artist),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZenDockControls(
                    stageBackdrop = stageBackdrop,
                    isPlaying = isPlaying,
                    showZenLyrics = showZenLyrics,
                    btnSize = 42.dp,
                    playSize = 46.dp,
                    iconSize = 16.dp,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    onExitZen = onExitZen,
                )
            }
        }

        ZenDockProgressRail(
            progress01 = progress01,
            accent = colors.primary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun ZenDockControls(
    stageBackdrop: Backdrop,
    isPlaying: Boolean,
    showZenLyrics: Boolean,
    btnSize: Dp,
    playSize: Dp,
    iconSize: Dp,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
) {
    val colors = CouiTheme.colors
    LiquidButton(
        onClick = onPrev,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
    ) {
        MinkoiVectorIcon(MinkoiIcon.Prev, Color.White, size = iconSize)
    }
    LiquidButton(
        onClick = onTogglePlay,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Tinted,
        tint = colors.primary,
        minWidth = playSize,
        minHeight = playSize,
        contentPadding = PaddingValues(0.dp),
    ) {
        MinkoiVectorIcon(if (isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play, Color.White, size = iconSize + 1.dp)
    }
    LiquidButton(
        onClick = onNext,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
    ) {
        MinkoiVectorIcon(MinkoiIcon.Next, Color.White, size = iconSize)
    }
    LiquidButton(
        onClick = onToggleZenLyrics,
        backdrop = stageBackdrop,
        isDark = true,
        style = if (showZenLyrics) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
        tint = colors.primary,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
    ) {
        MinkoiVectorIcon(MinkoiIcon.ClosedCaption, Color.White, size = iconSize)
    }
    LiquidButton(
        onClick = onExitZen,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
    ) {
        MinkoiVectorIcon(MinkoiIcon.ZenCompress, Color.White, size = iconSize)
    }
}

@Composable
private fun ZenDockProgressRail(
    progress01: Float,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .background(Color.White.copy(alpha = 0.16f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress01.coerceIn(0f, 1f))
                .height(2.5.dp)
                .background(accent),
        )
    }
}
