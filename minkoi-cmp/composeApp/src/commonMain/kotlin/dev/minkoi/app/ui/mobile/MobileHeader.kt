package dev.minkoi.app.ui.mobile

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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import top.yukonga.miuix.kmp.basic.Text

/**
 * Dedicated compact 1-row MINKOI 5.5 Mobile Header (`< 861dp`):
 * - Pure COUI 17 `CouiMaterialBlurDefaults.header(isDark)` + `CouiSquircleShape(20.dp)` surface.
 * - Left: `MK` monogram, `MINKOI` `V5` brand mark, and compact pulsing status indicator.
 * - Right: 2 pure AndroidLiquidGlass action buttons (`More ⋮` opening Miuix BottomSheet, `Theme ☀/☾`).
 *   (Zen entry lives on the dedicated floating bottom-right `#zen-fab` in [MinkoiMobileLayout].)
 */
@Composable
fun MobileHeader(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onOpenMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val headerShape = remember { CouiSquircleShape(20.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = remember(state.isDark) { CouiMaterialBlurDefaults.header(state.isDark) }
    val monoShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val capsuleShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }

    val pulseInf = rememberInfiniteTransition(label = "mobileStatusPulse")
    val pulseAlpha = pulseInf.animateFloat(
        initialValue = 0.50f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "mobileStatusDotAlpha",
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
                cornerRadius = 20.dp,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Compact Brand Monogram + MINKOI V5 + Live Status Micro-Row
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MINKOI",
                        color = colors.labelPrimary,
                        fontFamily = fonts.display,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.2.sp,
                        maxLines = 1,
                    )
                    Box(
                        modifier = Modifier
                            .clip(capsuleShape)
                            .background(colors.transparentButton, capsuleShape)
                            .border(0.75.dp, colors.cardBorder, capsuleShape)
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = "V5",
                            color = colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .graphicsLayer { alpha = if (presenceOnline) pulseAlpha.value else 0.7f }
                            .clip(CircleShape)
                            .background(if (presenceOnline) Color(0xFF10B981) else colors.labelTertiary),
                    )
                    Text(
                        text = statusLabel,
                        color = if (presenceOnline) colors.positiveInk else colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Right: Compact Pure AndroidLiquidGlass Actions (`More ⋮`, `Theme ☀/☾`)
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = onOpenMore,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 12.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.EllipsisVertical,
                    family = fonts.faSolid,
                    size = 13.5.dp,
                    tint = colors.labelPrimary,
                )
            }

            LiquidButton(
                onClick = actions.onToggleTheme,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 12.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = if (state.isDark) MinkoiIcons.Sun else MinkoiIcons.Moon,
                    family = fonts.faSolid,
                    size = 13.5.dp,
                    tint = colors.labelPrimary,
                )
            }
        }
    }
}
