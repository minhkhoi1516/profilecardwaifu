package dev.minkoi.app.ui.mobile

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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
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
import dev.minkoi.app.ui.shared.ClockLabel
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import top.yukonga.miuix.kmp.basic.Text

/**
 * Dedicated compact 1-row MINKOI 5.5 Mobile Header (`< 861dp`):
 * - Soft COUI glass with the `MK` monogram, `MINKOI` `V5` wordmark and ICT clock.
 * - Right: 3 pure AndroidLiquidGlass action buttons (`Zen ⛶`, `More ⋮` opening Miuix BottomSheet,
 *   `Theme ☀/☾`), matching the legacy 5.5 header order.
 */
@Composable
fun MobileHeader(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onOpenMore: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val headerShape = remember { CouiSquircleShape(25.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = remember(state.isDark) { CouiMaterialBlurDefaults.header(state.isDark) }
    val monoShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val capsuleShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = headerShape,
                edgeRefraction = 9.dp,
                elasticStretch = if (state.isReducedMotion) 0.dp else 12.dp,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // On narrow screens the wall clock lives under the wordmark.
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
                            text = "V5.6",
                            color = colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                            maxLines = 1,
                        )
                    }
                }
                if (compact) {
                    ClockLabel(
                        wallClock = state.wallClock,
                        color = colors.labelPrimary,
                        fontFamily = fonts.mono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .couiMaterialBlur(
                                stageBackdrop, CouiMaterialBlurDefaults.clock(state.isDark), capsuleShape,
                                elasticStretch = if (state.isReducedMotion) 0.dp else 6.dp,
                            )
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
        }

        // Right: ICT wall-clock pill on roomy phones (stacked under the wordmark when compact)
        // + compact Liquid Glass actions.
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!compact) Box(
                modifier = Modifier
                    .couiMaterialBlur(
                        stageBackdrop, CouiMaterialBlurDefaults.clock(state.isDark), capsuleShape,
                        elasticStretch = if (state.isReducedMotion) 0.dp else 7.dp,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                ClockLabel(
                    wallClock = state.wallClock,
                    color = colors.labelPrimary,
                    fontFamily = fonts.mono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Expand,
                    family = fonts.faSolid,
                    size = 13.5.dp,
                    tint = colors.labelPrimary,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "Mở chế độ Zen" },
                )
            }

            LiquidButton(
                onClick = onOpenMore,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.EllipsisVertical,
                    family = fonts.faSolid,
                    size = 13.5.dp,
                    tint = colors.labelPrimary,
                    modifier = Modifier.clearAndSetSemantics { contentDescription = "Tùy chọn" },
                )
            }

            LiquidButton(
                onClick = actions.onToggleTheme,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = if (state.isDark) MinkoiIcons.Sun else MinkoiIcons.Moon,
                    family = fonts.faSolid,
                    size = 13.5.dp,
                    tint = colors.labelPrimary,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = if (state.isDark) "Đổi sang giao diện sáng" else "Đổi sang giao diện tối"
                    },
                )
            }
        }
    }
}
