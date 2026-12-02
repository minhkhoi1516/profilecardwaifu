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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
 * 100% Pure AndroidLiquidGlass Zen Mode Overlay (A1 approved):
 * - Floating top exit hint capsule (pure Liquid Glass)
 * - Floating Zen Ink trilingual lyrics directly above the dock (when CC enabled)
 * - Floating `#zen-mini-dock` refractive Liquid Glass capsule + 5 pure transparent `LiquidButton`s
 *   (Prev, Play/Pause, Next, CC, Exit Zen) + luminous thin progress rail!
 * - ZERO COUI physics mixed into any Liquid Glass Zen component.
 */
@Composable
fun ZenModeLiquidOverlay(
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
    val discSpin = rememberInfiniteTransition(label = "zenDiscSpin")
    val spinDeg by discSpin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(7500, easing = LinearEasing)),
        label = "zenDeg",
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExitZen,
            ),
    ) {
        val isCompact = maxWidth < 500.dp
        val btnSize = if (isCompact) 32.dp else 36.dp
        val playSize = if (isCompact) 36.dp else 40.dp
        val btnGap = if (isCompact) 4.dp else 6.dp
        val iconSz = if (isCompact) 14.dp else 15.dp
        // Top Floating Liquid Glass Exit Hint
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .drawBackdrop(
                    backdrop = stageBackdrop,
                    shape = { Capsule() },
                    effects = {
                        vibrancy()
                        blur(6.dp.toPx())
                        lens(12.dp.toPx(), 16.dp.toPx())
                    },
                    highlight = { Highlight.Default.copy(alpha = 0.72f) },
                    shadow = { Shadow(radius = 12.dp, color = Color.Black.copy(alpha = 0.22f)) },
                    onDrawSurface = {
                        drawRect(if (colors.isDark) Color(0x4510141E) else Color(0x52FFFFFF))
                    },
                )
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Nhấn phím Z, Esc hoặc chạm nền bất kỳ đâu để quay lại",
                color = colors.labelPrimary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }

        // Bottom Stack: Zen Ink Floating Lyrics + Pure AndroidLiquidGlass Zen Mini Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedVisibility(
                visible = showZenLyrics && activeLyric != null,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(180)),
            ) {
                AnimatedContent(
                    targetState = activeLyric,
                    transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                    label = "zenLyricLine",
                ) { line ->
                    if (line != null) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 680.dp)
                                .drawBackdrop(
                                    backdrop = stageBackdrop,
                                    shape = { Capsule() },
                                    effects = {
                                        vibrancy()
                                        blur(10.dp.toPx())
                                        lens(10.dp.toPx(), 14.dp.toPx())
                                    },
                                    highlight = { Highlight.Default.copy(alpha = 0.45f) },
                                    onDrawSurface = {
                                        drawRect(if (colors.isDark) Color(0x520C101A) else Color(0x66FFFFFF))
                                    },
                                )
                                .padding(horizontal = 24.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (line.jp.isNotBlank()) {
                                Text(
                                    text = line.jp,
                                    color = colors.labelPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (line.romaji.isNotBlank()) {
                                Text(
                                    text = line.romaji,
                                    color = colors.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            if (line.vi.isNotBlank()) {
                                Text(
                                    text = line.vi,
                                    color = colors.labelSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // SIGNATURE PURE ANDROID LIQUID GLASS ZEN MINI DOCK
            Box(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}, // Consume tap so touching dock doesn't exit Zen Mode
                    )
                    .drawBackdrop(
                        backdrop = stageBackdrop,
                        shape = { Capsule() },
                        effects = {
                            vibrancy()
                            blur(8.dp.toPx())
                            lens(
                                refractionHeight = 20.dp.toPx(),
                                refractionAmount = 24.dp.toPx(),
                                chromaticAberration = true,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = 0.85f) },
                        shadow = { Shadow(radius = 22.dp, color = Color.Black.copy(alpha = if (colors.isDark) 0.42f else 0.18f)) },
                        onDrawSurface = {
                            drawRect(if (colors.isDark) Color(0x52121622) else Color(0x58FFFFFF))
                        },
                    )
                    .clip(Capsule()),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = if (isCompact) 10.dp else 14.dp,
                            end = if (isCompact) 8.dp else 10.dp,
                            top = 10.dp,
                            bottom = 12.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Spinning Accent Vinyl Disc
                    Box(
                        modifier = Modifier
                            .size(if (isCompact) 30.dp else 36.dp)
                            .graphicsLayer { if (isPlaying) rotationZ = spinDeg },
                        contentAlignment = Alignment.Center,
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.Disc, colors.primary, size = if (isCompact) 25.dp else 30.dp)
                    }

                    // Track title & artist
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = track.name,
                            color = colors.labelPrimary,
                            fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = track.artist,
                            color = colors.primary,
                            fontSize = if (isCompact) 10.5.sp else 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    // 5 Pure Transparent LiquidButtons (Prev, Play/Pause, Next, CC, Exit Zen)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(btnGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidButton(
                            onClick = onPrev,
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Transparent,
                            minWidth = btnSize,
                            minHeight = btnSize,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            MinkoiVectorIcon(MinkoiIcon.Prev, colors.labelPrimary, size = iconSz)
                        }
                        LiquidButton(
                            onClick = onTogglePlay,
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Tinted,
                            tint = colors.primary,
                            minWidth = playSize,
                            minHeight = playSize,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            MinkoiVectorIcon(
                                icon = if (isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play,
                                tint = Color.White,
                                size = if (isCompact) 15.dp else 16.dp,
                            )
                        }
                        LiquidButton(
                            onClick = onNext,
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Transparent,
                            minWidth = btnSize,
                            minHeight = btnSize,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            MinkoiVectorIcon(MinkoiIcon.Next, colors.labelPrimary, size = iconSz)
                        }
                        LiquidButton(
                            onClick = onToggleZenLyrics,
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = if (showZenLyrics) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
                            tint = colors.primary,
                            minWidth = btnSize,
                            minHeight = btnSize,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            MinkoiVectorIcon(
                                icon = MinkoiIcon.ClosedCaption,
                                tint = if (showZenLyrics) Color.White else colors.labelPrimary,
                                size = iconSz,
                            )
                        }
                        LiquidButton(
                            onClick = onExitZen,
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Transparent,
                            minWidth = btnSize,
                            minHeight = btnSize,
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            MinkoiVectorIcon(MinkoiIcon.ZenCompress, colors.labelPrimary, size = iconSz)
                        }
                    }
                }

                // Luminous progress track along the very bottom rim
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(colors.divider),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress01.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(colors.primary),
                    )
                }
            }
        }
    }
}
