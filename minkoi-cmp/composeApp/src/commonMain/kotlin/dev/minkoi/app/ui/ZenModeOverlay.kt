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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import top.yukonga.miuix.kmp.basic.Text

/**
 * 100% Pure AndroidLiquidGlass Zen Mode Overlay — SEPARATED Desktop & Mobile geometry matching MINKOI 5.5!
 * - Desktop (`isDesktop = true`): Single-row wide Liquid Glass capsule dock (disc + title/artist + 5 buttons).
 * - Mobile (`isDesktop = false`): Two-row ergonomic Liquid Glass dock (`24dp` radius: title/artist centered on row 1,
 *   5 evenly spaced 42dp touch controls on row 2 — exact mirror of `css/style-responsive.css:121-153`!).
 * - Zen Ink Lyrics: luminance-adaptive crisp halo shadow readable over both bright & dark anime art!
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

        // 2. Bottom Stack: Zen Ink Floating Trilingual Lyrics + Desktop/Mobile Liquid Glass Mini Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = if (isDesktop) 20.dp else 12.dp, vertical = if (isDesktop) 26.dp else 18.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Zen Ink Floating Lyrics (crisp shadow readability over any anime wallpaper!)
            AnimatedVisibility(
                visible = showZenLyrics && activeLyric != null,
                enter = fadeIn(tween(260)),
                exit = fadeOut(tween(180)),
            ) {
                AnimatedContent(
                    targetState = activeLyric,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "zenLyricLine",
                ) { line ->
                    if (line != null) {
                        val inkShadow = TextShadow(
                            color = Color.Black.copy(alpha = 0.78f),
                            offset = Offset(0f, 2f),
                            blurRadius = 10f,
                        )
                        val lyricShape = remember { RoundedCornerShape(22.dp) }
                        Column(
                            modifier = Modifier
                                .widthIn(max = if (isDesktop) 680.dp else 356.dp)
                                .drawBackdrop(
                                    backdrop = stageBackdrop,
                                    shape = { lyricShape },
                                    effects = {
                                        vibrancy()
                                        blur(10.dp.toPx())
                                        lens(8.dp.toPx(), 12.dp.toPx())
                                    },
                                    highlight = { Highlight.Default.copy(alpha = 0.42f) },
                                    onDrawSurface = {
                                        drawRect(Color(0x6E0B0E16))
                                    },
                                )
                                .padding(horizontal = if (isDesktop) 24.dp else 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (line.jp.isNotBlank()) {
                                Text(
                                    text = line.jp,
                                    style = TextStyle(
                                        color = Color.White,
                                        fontFamily = fonts.pickDisplay(line.jp),
                                        fontSize = if (isDesktop) 17.sp else 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        shadow = inkShadow,
                                    ),
                                )
                            }
                            if (line.romaji.isNotBlank()) {
                                Text(
                                    text = line.romaji,
                                    style = TextStyle(
                                        color = colors.primary,
                                        fontFamily = fonts.pickBody(line.romaji),
                                        fontSize = if (isDesktop) 12.5.sp else 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        shadow = inkShadow,
                                    ),
                                )
                            }
                            if (line.vi.isNotBlank()) {
                                Text(
                                    text = line.vi,
                                    style = TextStyle(
                                        color = Color(0xFFE5E7EB),
                                        fontFamily = fonts.pickBody(line.vi),
                                        fontSize = if (isDesktop) 13.5.sp else 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        shadow = inkShadow,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // PURE ANDROID LIQUID GLASS `#zen-mini-dock` — DISTINCT DESKTOP vs MOBILE GEOMETRY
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

    Box(
        modifier = Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .drawBackdrop(
                backdrop = stageBackdrop,
                shape = { Capsule() },
                effects = {
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 20.dp.toPx(),
                        refractionAmount = 24.dp.toPx(),
                        chromaticAberration = true,
                    )
                },
                highlight = { Highlight.Default.copy(alpha = 0.85f) },
                shadow = { Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.42f)) },
                onDrawSurface = {
                    drawRect(Color(0x6E121622))
                },
            )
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
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 16.dp.toPx(),
                        refractionAmount = 20.dp.toPx(),
                        chromaticAberration = true,
                    )
                },
                highlight = { Highlight.Default.copy(alpha = 0.82f) },
                shadow = { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.44f)) },
                onDrawSurface = {
                    drawRect(Color(0x78121622))
                },
            )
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
    btnSize: androidx.compose.ui.unit.Dp,
    playSize: androidx.compose.ui.unit.Dp,
    iconSize: androidx.compose.ui.unit.Dp,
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
