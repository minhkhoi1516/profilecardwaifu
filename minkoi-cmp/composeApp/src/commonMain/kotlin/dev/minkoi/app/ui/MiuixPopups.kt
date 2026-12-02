package dev.minkoi.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.bridge.LyricLine
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidSlider
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
data class VisualizerStyleOption(
    val id: String,
    val name: String,
    val note: String,
)

val MINKOI_VIZ_STYLES = listOf(
    VisualizerStyleOption("crown", "Aurora Crown", "Vòm đàn hồi"),
    VisualizerStyleOption("halo", "Spectral Halo", "Năng lượng 360°"),
    VisualizerStyleOption("manga", "Manga Soundwave", "Sóng âm mềm"),
    VisualizerStyleOption("kinetic", "Kinetic Orbit", "Quỹ đạo quán tính"),
)

enum class LyricsLayerMode(val label: String, val showJp: Boolean, val showRomaji: Boolean, val showVi: Boolean) {
    All("Nhật · Romaji · Việt", true, true, true),
    JpVi("Nhật · Việt", true, false, true),
    JpOnly("Chỉ Nhật", true, false, false),
    ViOnly("Chỉ Việt", false, false, true),
}

private fun formatOffsetSec(offsetSec: Float): String {
    val tenths = (offsetSec * 10f).roundToInt()
    val sign = when {
        tenths > 0 -> "+"
        tenths < 0 -> "-"
        else -> ""
    }
    val whole = abs(tenths) / 10
    val frac = abs(tenths) % 10
    return "$sign$whole.${frac}s"
}

/**
 * Pure Miuix `OverlayListPopup` anchored cleanly to its trigger button (matching `video_20261201_213910.mp4`).
 */
@Composable
fun MiuixAnchoredMenuPopup(
    show: Boolean,
    items: List<DropdownItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
    alignment: PopupPositionProvider.Align = PopupPositionProvider.Align.End,
    maxHeight: Dp = 420.dp,
) {
    OverlayListPopup(
        show = show,
        alignment = alignment,
        onDismissRequest = onDismiss,
        maxHeight = maxHeight,
    ) {
        ListPopupColumn {
            items.forEachIndexed { idx, item ->
                DropdownImpl(
                    item = item,
                    optionSize = items.size,
                    isSelected = idx == selectedIndex,
                    index = idx,
                    onSelectedIndexChange = { picked ->
                        onSelect(picked)
                        onDismiss()
                    },
                )
            }
        }
    }
}

/**
 * Miuix `OverlayBottomSheet` for MINKOI 5.5 `#viz-menu` ("Your soundstage"):
 * - Smooth Miuix spring open/close sheet motion
 * - COUI MaterialBlur surface + COUI Squircle style selector cards
 * - 2 pure AndroidLiquidGlass `LiquidSlider` controls (Độ nổi bật + Bám nhạc)
 */
@Composable
fun MiuixVisualizerBottomSheet(
    show: Boolean,
    stageBackdrop: Backdrop,
    selectedStyleId: String,
    intensity: Float,
    reactivity: Float,
    onSelectStyle: (String) -> Unit,
    onIntensityChange: (Float) -> Unit,
    onReactivityChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CouiTheme.colors
    val blurStyle = CouiMaterialBlurDefaults.dialog(colors.isDark)
    val sheetShape = remember { CouiSquircleShape(28.dp, CouiSquircleDefaults.Weight) }

    OverlayBottomSheet(
        show = show,
        title = null,
        onDismissRequest = onDismiss,
        sheetMaxWidth = 540.dp,
        surface = {
            Modifier.couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = sheetShape,
                cornerRadius = 28.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Dedicated non-overlapping header row (works cleanly on both 390px Mobile & 1440px PC)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Your soundstage",
                        color = colors.labelPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Đổi kiểu visualizer trực tiếp · nhạc vẫn tiếp tục phát",
                        color = colors.labelSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiquidButton(
                    onClick = onDismiss,
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = LiquidButtonStyle.Surface,
                    minWidth = 34.dp,
                    minHeight = 34.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 15.dp)
                }
            }

            // 2×2 COUI Squircle Style Cards
            MINKOI_VIZ_STYLES.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    pair.forEach { opt ->
                        val active = opt.id == selectedStyleId
                        CouiButton(
                            onClick = { onSelectStyle(opt.id) },
                            modifier = Modifier.weight(1f),
                            variant = if (active) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
                            cornerRadius = 18.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = opt.name,
                                    color = if (active) colors.primary else colors.labelPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = opt.note,
                                    color = colors.labelTertiary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            // 2 Pure AndroidLiquidGlass Sliders
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Độ nổi bật", color = colors.labelSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(intensity * 100).roundToInt()}%", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                LiquidSlider(
                    value = { intensity },
                    onValueChange = onIntensityChange,
                    valueRange = 0.55f..1.40f,
                    visibilityThreshold = 0.01f,
                    backdrop = stageBackdrop,
                    accentColor = colors.primary,
                    isDark = colors.isDark,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Bám nhạc", color = colors.labelSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(reactivity * 100).roundToInt()}%", color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                LiquidSlider(
                    value = { reactivity },
                    onValueChange = onReactivityChange,
                    valueRange = 0.45f..1.45f,
                    visibilityThreshold = 0.01f,
                    backdrop = stageBackdrop,
                    accentColor = colors.primary,
                    isDark = colors.isDark,
                )
            }
        }
    }
}

/**
 * Miuix `OverlayBottomSheet` for MINKOI 5.5 Trilingual Lyrics (`#lyrics-modal`):
 * - Opens/closes with smooth Miuix spring sheet motion
 * - Dedicated non-overlapping title + close row (zero collision on 390px Mobile!)
 * - Horizontally scrollable 4-pill layer switcher (zero clipping on 390px Mobile!)
 * - Real `js/lyrics/data/track-<id>.json` lines inside COUI MaterialBlur + COUI RK4 Overscroll list
 *   with smooth auto-scroll to the active lyric line & accurate offset rounding.
 */
@Composable
fun MiuixTrilingualLyricsSheet(
    show: Boolean,
    stageBackdrop: Backdrop,
    track: MinkoiTrack,
    lyrics: List<LyricLine>,
    currentTimeSec: Float,
    offsetSec: Float,
    layerMode: LyricsLayerMode,
    onSelectLayerMode: (LyricsLayerMode) -> Unit,
    onAdjustOffset: (Float) -> Unit,
    onResetOffset: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CouiTheme.colors
    val blurStyle = CouiMaterialBlurDefaults.dialog(colors.isDark)
    val sheetShape = remember { CouiSquircleShape(28.dp, CouiSquircleDefaults.Weight) }
    val effectiveMs = ((currentTimeSec + offsetSec) * 1000f).toLong()
    val activeLineIdx = remember(lyrics, effectiveMs) {
        lyrics.indexOfLast { effectiveMs >= it.startMs }
    }

    OverlayBottomSheet(
        show = show,
        title = null,
        onDismissRequest = onDismiss,
        sheetMaxWidth = 680.dp,
        surface = {
            Modifier.couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = sheetShape,
                cornerRadius = 28.dp,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Non-overlapping title + Close LiquidButton header (zero collision on Mobile!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = track.name,
                        color = colors.labelPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.artist} · ${lyrics.size} câu · Nhấp câu để tua",
                        color = colors.labelTertiary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                LiquidButton(
                    onClick = onDismiss,
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = LiquidButtonStyle.Surface,
                    minWidth = 34.dp,
                    minHeight = 34.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 15.dp)
                }
            }

            // Horizontally scrollable Layer Mode switcher (never overflows 390px!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LyricsLayerMode.entries.forEach { mode ->
                    val active = mode == layerMode
                    LiquidButton(
                        onClick = { onSelectLayerMode(mode) },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (active) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 30.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = mode.label,
                            color = if (active) Color.White else colors.labelPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Offset sync controls row (accurate rounding — zero float drift!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Độ trễ đồng bộ lời",
                    color = colors.labelSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf(
                        -0.2f to "-0.2s",
                        0f to formatOffsetSec(offsetSec),
                        0.2f to "+0.2s",
                    ).forEach { (delta, lbl) ->
                        LiquidButton(
                            onClick = { if (delta == 0f) onResetOffset() else onAdjustOffset(delta) },
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = if (delta == 0f && abs(offsetSec) > 0.05f) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                            tint = colors.primary,
                            minHeight = 28.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = lbl,
                                color = if (delta == 0f && abs(offsetSec) > 0.05f) Color.White else colors.labelPrimary,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Scrollable COUI RK4 Overscroll Trilingual Lyrics List with auto-follow
            val listScroll = rememberScrollState()
            val density = LocalDensity.current
            LaunchedEffect(activeLineIdx, show, layerMode) {
                if (show && activeLineIdx >= 0 && lyrics.isNotEmpty()) {
                    val approxRowHeightPx = with(density) {
                        when (layerMode) {
                            LyricsLayerMode.All -> 84.dp.toPx()
                            LyricsLayerMode.JpVi -> 66.dp.toPx()
                            else -> 50.dp.toPx()
                        }
                    }
                    val targetPx = ((activeLineIdx - 1).coerceAtLeast(0) * approxRowHeightPx).roundToInt()
                    listScroll.animateScrollTo(targetPx.coerceIn(0, listScroll.maxValue))
                }
            }

            if (lyrics.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Bản nhạc hòa tấu hoặc chưa có lời đồng bộ cho bài này.",
                        color = colors.labelTertiary,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 420.dp)
                        .couiOverScrollVertical()
                        .verticalScroll(listScroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lineShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
                    lyrics.forEachIndexed { idx, line ->
                        val isCurrent = idx == activeLineIdx
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(lineShape)
                                .background(
                                    if (isCurrent) colors.primaryHalftone
                                    else if (colors.isDark) Color(0x18FFFFFF) else Color(0xC0FFFFFF),
                                    lineShape,
                                )
                                .border(
                                    width = if (isCurrent) 1.2.dp else 0.75.dp,
                                    color = if (isCurrent) colors.primary.copy(alpha = 0.72f) else colors.divider,
                                    shape = lineShape,
                                )
                                .clickable { onSeekToMs(line.startMs) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (layerMode.showJp && line.jp.isNotBlank()) {
                                    Text(
                                        text = line.jp,
                                        color = if (isCurrent) colors.primary else colors.labelPrimary,
                                        fontSize = if (isCurrent) 15.5.sp else 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                Text(
                                    text = formatTimeSec(line.startMs / 1000f),
                                    color = colors.labelTertiary,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (layerMode.showRomaji && line.romaji.isNotBlank()) {
                                Text(
                                    text = line.romaji,
                                    color = colors.labelSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            if (layerMode.showVi && line.vi.isNotBlank()) {
                                Text(
                                    text = line.vi,
                                    color = if (isCurrent) colors.labelPrimary else colors.labelSecondary,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
