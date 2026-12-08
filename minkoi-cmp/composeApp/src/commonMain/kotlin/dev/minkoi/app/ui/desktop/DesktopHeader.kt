package dev.minkoi.app.ui.desktop

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.miuix.AnchorBoundsPx
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import top.yukonga.miuix.kmp.basic.Text

private class HeaderAnchorCache {
    var bounds: AnchorBoundsPx? = null
}

/**
 * Dedicated MINKOI 5.5 Desktop Brand Header (`>= 861dp`):
 * - Pure COUI 17 `CouiMaterialBlurDefaults.header(isDark)` + `CouiSquircleShape(22.dp)` surface.
 * - Left: `MK` squircle monogram + `MINKOI` `V5` + `PERSONAL WAIFU ARCHIVE`.
 * - Right: live ICT clock pill, emerald pulsing status/presence pill, and 3 pure AndroidLiquidGlass
 *   `LiquidButton`s (`Zen`, `More ⋮` reporting root bounds via [onMorePositioned], `Theme`).
 */
@Composable
fun DesktopHeader(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onMorePositioned: (AnchorBoundsPx) -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
    isMoreOpen: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val headerShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = remember(state.isDark) { CouiMaterialBlurDefaults.header(state.isDark) }
    val monoShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
    val capsuleShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val anchorCache = remember { HeaderAnchorCache() }
    val latestOnMorePositioned by rememberUpdatedState(onMorePositioned)

    val pulseInf = rememberInfiniteTransition(label = "desktopStatusPulse")
    val pulseAlpha = pulseInf.animateFloat(
        initialValue = 0.52f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "statusDotAlpha",
    )

    val presenceOnline = state.discordPresence?.isOnline ?: true
    val statusLabel = state.discordPresence?.label?.takeIf { it.isNotBlank() }?.uppercase() ?: "AVAILABLE"

    Row(
        modifier = modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = headerShape,
                cornerRadius = 22.dp,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Brand Monogram + MINKOI V5 + PERSONAL WAIFU ARCHIVE
        Row(
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(monoShape)
                    .background(
                        Brush.linearGradient(
                            if (state.isDark) {
                                listOf(Color(0x28FFFFFF), colors.cardInnerSurface)
                            } else {
                                listOf(Color(0xF5FFFFFF), colors.cardInnerSurface)
                            },
                        ),
                        monoShape,
                    )
                    .border(1.dp, colors.cardBorder, monoShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "MK",
                    color = colors.labelPrimary,
                    fontFamily = fonts.display,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MINKOI",
                        color = colors.labelPrimary,
                        fontFamily = fonts.display,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.6.sp,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .clip(capsuleShape)
                            .background(colors.transparentButton, capsuleShape)
                            .border(0.75.dp, colors.cardBorder, capsuleShape)
                            .padding(horizontal = 7.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "V5",
                            color = colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = "PERSONAL WAIFU ARCHIVE",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Right: Live Clock + Status Pill + 3 Pure AndroidLiquidGlass Action Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .clip(capsuleShape)
                    .background(colors.secondaryButton, capsuleShape)
                    .border(0.75.dp, colors.divider, capsuleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Clock,
                    family = fonts.faRegular,
                    size = 12.dp,
                    tint = colors.accentInk,
                )
                Text(
                    text = state.clockText,
                    color = colors.labelPrimary,
                    fontFamily = fonts.mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Text(
                    text = "ICT",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier
                    .clip(capsuleShape)
                    .background(if (presenceOnline) colors.positiveBg else colors.secondaryButton, capsuleShape)
                    .border(0.85.dp, if (presenceOnline) colors.positiveBorder else colors.divider, capsuleShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = if (presenceOnline) pulseAlpha.value else 0.7f }
                        .clip(CircleShape)
                        .background(if (presenceOnline) Color(0xFF10B981) else colors.labelTertiary),
                )
                Text(
                    text = statusLabel,
                    color = if (presenceOnline) colors.positiveInk else colors.labelSecondary,
                    fontFamily = fonts.mono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                )
            }

            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Expand,
                    family = fonts.faSolid,
                    size = 14.dp,
                    tint = colors.labelPrimary,
                )
            }

            LiquidButton(
                onClick = { (onMoreClick ?: actions.onToggleMore).invoke() },
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (isMoreOpen) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val rect = coords.boundsInRoot()
                    val bounds = AnchorBoundsPx(rect.left, rect.top, rect.right, rect.bottom)
                    if (bounds.width > 0f && bounds.height > 0f && anchorCache.bounds != bounds) {
                        anchorCache.bounds = bounds
                        latestOnMorePositioned(bounds)
                    }
                },
            ) {
                FaIcon(
                    glyph = MinkoiIcons.EllipsisVertical,
                    family = fonts.faSolid,
                    size = 14.dp,
                    tint = if (isMoreOpen) Color.White else colors.labelPrimary,
                )
            }

            LiquidButton(
                onClick = actions.onToggleTheme,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = if (state.isDark) MinkoiIcons.Sun else MinkoiIcons.Moon,
                    family = fonts.faSolid,
                    size = 14.dp,
                    tint = colors.labelPrimary,
                )
            }
        }
    }
}
