package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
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
import dev.minkoi.app.coui.couiRubberSheetStretch
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidSlider
import kotlinx.coroutines.launch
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

/** Exact 6 MINKOI 5.5 Lyrics Engine V2 display layer combinations (`index.html:443-448`). */
enum class LyricsLayerMode(
    val key: String,
    val label: String,
    val showJp: Boolean,
    val showRomaji: Boolean,
    val showVi: Boolean,
) {
    All("jp,romaji,vi", "Nhật + Romaji + Việt", true, true, true),
    JpVi("jp,vi", "Nhật + Việt", true, false, true),
    JpRomaji("jp,romaji", "Nhật + Romaji", true, true, false),
    JpOnly("jp", "Chỉ Nhật", true, false, false),
    RomajiOnly("romaji", "Chỉ Romaji", false, true, false),
    ViOnly("vi", "Chỉ Việt", false, false, true);

    companion object {
        fun fromKey(key: String?): LyricsLayerMode =
            entries.firstOrNull { it.key == key } ?: All
    }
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

private fun formatLrcTimestamp(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val mins = safe / 60_000L
    val secs = (safe % 60_000L) / 1000L
    val cs = (safe % 1000L) / 10L
    val mm = if (mins < 10) "0$mins" else "$mins"
    val ss = if (secs < 10) "0$secs" else "$secs"
    val cc = if (cs < 10) "0$cs" else "$cs"
    return "[$mm:$ss.$cc]"
}

fun serializeLyricsToLrc(lines: List<LyricLine>): String = buildString {
    lines.forEach { l ->
        val ts = formatLrcTimestamp(l.startMs)
        val main = listOf(l.jp, l.romaji, l.vi).filter { it.isNotBlank() }.joinToString(" | ")
        append(ts).append(' ').append(main).append('\n')
    }
}

fun parseLrcText(raw: String): List<LyricLine> {
    val regex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]\s*(.*)""")
    val parsed = mutableListOf<LyricLine>()
    raw.lines().forEach { line ->
        val m = regex.find(line.trim()) ?: return@forEach
        val mins = m.groupValues[1].toLongOrNull() ?: 0L
        val secs = m.groupValues[2].toLongOrNull() ?: 0L
        val fracRaw = m.groupValues[3]
        val fracMs = when (fracRaw.length) {
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            3 -> fracRaw.toLongOrNull() ?: 0L
            else -> 0L
        }
        val startMs = mins * 60_000L + secs * 1000L + fracMs
        val body = m.groupValues[4].trim()
        if (body.isNotEmpty()) {
            val parts = body.split("|").map { it.trim() }
            val jp = parts.getOrNull(0) ?: body
            val romaji = parts.getOrNull(1) ?: ""
            val vi = parts.getOrNull(2) ?: ""
            parsed.add(LyricLine(startMs = startMs, endMs = startMs + 4000L, jp = jp, romaji = romaji, vi = vi))
        }
    }
    return parsed.sortedBy { it.startMs }
}

/**
 * Desktop-anchored pure Miuix `OverlayListPopup` (`video_20261201_213910.mp4`).
 * On Mobile, callers use [MiuixMobileOptionSheet] so phones ALWAYS get ergonomic native Bottom Sheets!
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
 * Mobile-native Miuix `OverlayBottomSheet` for Speed / Sleep / EQ / More menus (`style-responsive.css:700-727`),
 * ensuring Mobile NEVER spawns awkward desktop dropdowns!
 */
@Composable
fun MiuixMobileOptionSheet(
    show: Boolean,
    title: String,
    subtitle: String,
    stageBackdrop: Backdrop,
    items: List<DropdownItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = title,
                        color = colors.labelPrimary,
                        fontFamily = fonts.pickDisplay(title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = colors.labelTertiary,
                            fontFamily = fonts.pickBody(subtitle),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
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
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 14.dp)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 400.dp)
                    .couiOverScrollVertical()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                items.forEachIndexed { idx, item ->
                    val active = idx == selectedIndex
                    CouiButton(
                        onClick = {
                            onSelect(idx)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        variant = if (active) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = item.text,
                                    color = if (active) colors.accentInk else colors.labelPrimary,
                                    fontFamily = fonts.pickBody(item.text),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                item.summary?.takeIf { it.isNotBlank() }?.let { sum ->
                                    Text(
                                        text = sum,
                                        color = colors.labelTertiary,
                                        fontFamily = fonts.pickBody(sum),
                                        fontSize = 11.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (active) {
                                MinkoiVectorIcon(MinkoiIcon.Check, colors.accentInk, size = 14.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Platform-separated modal shell:
 * - On **Desktop (`isDesktop == true`)**: True centered floating Desktop Glass Dialog with Miuix spring
 *   scale+fade transition, translucent COUI MaterialBlur, soft COUI rubber pull elasticity (`couiRubberSheetStretch`),
 *   click-outside dimmed scrim, and ZERO mobile bottom-sheet drag handle!
 * - On **Mobile (`isDesktop == false`)**: Native ergonomic Miuix `OverlayBottomSheet` with COUI MaterialBlur!
 */
@Composable
private fun MinkoiAdaptiveModal(
    show: Boolean,
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    maxWidth: Dp,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = CouiTheme.colors
    val blurStyle = CouiMaterialBlurDefaults.dialog(colors.isDark)

    if (isDesktop) {
        val dialogShape = remember { CouiSquircleShape(26.dp, CouiSquircleDefaults.Weight) }
        AnimatedVisibility(
            visible = show,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (colors.isDark) 0.44f else 0.26f))
                    .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .animateEnterExit(
                            enter = scaleIn(
                                initialScale = 0.93f,
                                animationSpec = spring(dampingRatio = 0.80f, stiffness = 360f),
                            ) + fadeIn(tween(170)),
                            exit = scaleOut(
                                targetScale = 0.95f,
                                animationSpec = tween(130),
                            ) + fadeOut(tween(120)),
                        )
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .couiRubberSheetStretch(maxPullPx = 30f)
                        .couiMaterialBlur(
                            backdrop = stageBackdrop,
                            style = blurStyle,
                            shape = dialogShape,
                            cornerRadius = 26.dp,
                        )
                        .clickable(interactionSource = null, indication = null) {}
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                ) {
                    content()
                }
            }
        }
    } else {
        val sheetShape = remember { CouiSquircleShape(28.dp, CouiSquircleDefaults.Weight) }
        OverlayBottomSheet(
            show = show,
            title = null,
            onDismissRequest = onDismiss,
            sheetMaxWidth = maxWidth,
            surface = {
                Modifier.couiMaterialBlur(
                    backdrop = stageBackdrop,
                    style = blurStyle,
                    shape = sheetShape,
                    cornerRadius = 28.dp,
                )
            },
        ) {
            content()
        }
    }
}

/**
 * Full MINKOI 5.5 Searchable Playlist & Per-Track Favorites Modal (`#playlist-menu`):
 * - Real-time search by title, artist, or persona name across all 34 tracks!
 * - Per-track Heart button (`♥`) matching original 5.5!
 * - Centered Floating Desktop Glass Dialog on PC; native Miuix `OverlayBottomSheet` on Mobile!
 */
@Composable
fun MiuixSearchablePlaylistSheet(
    show: Boolean,
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    tracks: List<MinkoiTrack>,
    activeTrackId: Int,
    favorites: Map<Int, Boolean>,
    bitmaps: Map<String, ImageBitmap>,
    categoryTitle: String,
    onSelectTrack: (MinkoiTrack) -> Unit,
    onToggleTrackFavorite: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    var searchQuery by remember(show) { mutableStateOf("") }

    val visibleTracks = remember(tracks, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) tracks
        else {
            MinkoiCatalog.tracks.filter { t ->
                val p = MinkoiCatalog.personaByKey(t.personaKey)
                t.name.lowercase().contains(q) ||
                    t.artist.lowercase().contains(q) ||
                    p.name.lowercase().contains(q)
            }
        }
    }

    MinkoiAdaptiveModal(
        show = show,
        isDesktop = isDesktop,
        stageBackdrop = stageBackdrop,
        maxWidth = if (isDesktop) 560.dp else 600.dp,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isDesktop) 0.dp else 6.dp, bottom = if (isDesktop) 2.dp else 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Danh sách phát · $categoryTitle",
                        color = colors.labelPrimary,
                        fontFamily = fonts.pickDisplay("Danh sách phát · $categoryTitle"),
                        fontSize = 16.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${visibleTracks.size} bản nhạc · Chạm ♥ để lưu vào Yêu thích",
                        color = colors.labelTertiary,
                        fontFamily = fonts.pickBody("Chạm ♥ để lưu vào Yêu thích"),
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
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 14.dp)
                }
            }

            // Real-time Playlist Search Box (`#playlist-search`)
            val searchShape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(searchShape)
                    .background(colors.secondaryButton, searchShape)
                    .border(0.85.dp, colors.divider, searchShape)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MinkoiVectorIcon(MinkoiIcon.Search, colors.labelTertiary, size = 13.dp)
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Tìm kiếm trong 34 bản nhạc, ca sĩ hoặc waifu...",
                            color = colors.labelTertiary,
                            fontFamily = fonts.pickBody("Tìm kiếm trong 34 bản nhạc"),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = colors.labelPrimary,
                            fontFamily = fonts.pickBody(searchQuery),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        cursorBrush = SolidColor(colors.primary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable { searchQuery = "" },
                        contentAlignment = Alignment.Center,
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.Close, colors.labelTertiary, size = 11.dp)
                    }
                }
            }

            // Scrollable Track Rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 420.dp)
                    .couiOverScrollVertical()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                if (visibleTracks.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Không tìm thấy bài hát phù hợp với \"$searchQuery\".",
                            color = colors.labelTertiary,
                            fontFamily = fonts.pickBody("Không tìm thấy"),
                            fontSize = 13.sp,
                        )
                    }
                } else {
                    val rowShape = remember { CouiSquircleShape(15.dp, CouiSquircleDefaults.Weight) }
                    visibleTracks.forEach { t ->
                        val active = t.id == activeTrackId
                        val isFav = favorites[t.id] == true
                        val owner = MinkoiCatalog.personaByKey(t.personaKey)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(
                                    if (active) colors.primaryHalftone else colors.secondaryButton,
                                    rowShape,
                                )
                                .border(
                                    width = if (active) 1.1.dp else 0.75.dp,
                                    color = if (active) colors.primary.copy(alpha = 0.72f) else colors.divider,
                                    shape = rowShape,
                                )
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable {
                                    onSelectTrack(t)
                                    onDismiss()
                                }
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(owner.accent.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                bitmaps[owner.avatarPath]?.let { bmp ->
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = owner.name,
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    text = t.name,
                                    color = if (active) colors.accentInk else colors.labelPrimary,
                                    fontFamily = fonts.pickDisplay(t.name),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${t.artist} · ${t.durationLabel}",
                                    color = colors.labelTertiary,
                                    fontFamily = fonts.pickBody(t.artist),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isFav) Color(0x26F43F5E) else Color.Transparent,
                                    )
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onToggleTrackFavorite(t.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                MinkoiVectorIcon(
                                    icon = if (isFav) MinkoiIcon.HeartFilled else MinkoiIcon.HeartOutline,
                                    tint = if (isFav) Color(0xFFF43F5E) else colors.labelTertiary,
                                    size = 14.dp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact MINKOI 5.5 `#viz-menu` ("Your soundstage") Modal:
 * Centered floating Desktop Glass Dialog on PC, native Miuix `OverlayBottomSheet` on Mobile,
 * with the 4 SVG-style mini previews (`VizMiniPreviewIcon`) + checkmark + 2 pure AndroidLiquidGlass sliders!
 */
@Composable
fun MiuixVisualizerBottomSheet(
    show: Boolean,
    isDesktop: Boolean,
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
    val fonts = CouiTheme.fonts

    MinkoiAdaptiveModal(
        show = show,
        isDesktop = isDesktop,
        stageBackdrop = stageBackdrop,
        maxWidth = 520.dp,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isDesktop) 0.dp else 6.dp, bottom = if (isDesktop) 2.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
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
                        fontFamily = fonts.pickDisplay("Your soundstage"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Đổi kiểu trực tiếp · nhạc vẫn tiếp tục",
                        color = colors.labelSecondary,
                        fontFamily = fonts.pickBody("Đổi kiểu trực tiếp · nhạc vẫn tiếp tục"),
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
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 14.dp)
                }
            }

            // 2×2 COUI Squircle Style Cards WITH authentic 5.5 Mini SVG Preview icons + Check!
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
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                VizMiniPreviewIcon(
                                    styleId = opt.id,
                                    tint = if (active) colors.accentInk else colors.labelSecondary,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = opt.name,
                                        color = if (active) colors.accentInk else colors.labelPrimary,
                                        fontFamily = fonts.pickDisplay(opt.name),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = opt.note,
                                        color = colors.labelTertiary,
                                        fontFamily = fonts.pickBody(opt.note),
                                        fontSize = 10.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (active) {
                                    MinkoiVectorIcon(MinkoiIcon.Check, colors.accentInk, size = 12.dp)
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Độ nổi bật", color = colors.labelSecondary, fontFamily = fonts.pickBody("Độ nổi bật"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(intensity * 100).roundToInt()}%", color = colors.accentInk, fontFamily = fonts.mono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                    Text("Bám nhạc", color = colors.labelSecondary, fontFamily = fonts.pickBody("Bám nhạc"), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(reactivity * 100).roundToInt()}%", color = colors.accentInk, fontFamily = fonts.mono, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
 * Full MINKOI 5.5 Lyrics Engine V2 Miuix `OverlayBottomSheet` (`index.html:430-486`):
 * - `LIVE LYRICS` + `LINE SYNC` mono badges
 * - `Toàn bài` / `Focus` view toggle
 * - All 6 layer modes (`Nhật+Romaji+Việt`, `Nhật+Việt`, `Nhật+Romaji`, `Chỉ Nhật`, `Chỉ Romaji`, `Chỉ Việt`)
 * - All 5 offset nudge controls (`-1s`, `-0.2s`, `0.0s`, `+0.2s`, `+1s`)
 * - `Theo lời` recenter button
 * - `Tap to Sync` live timing stamp capture mode (persisted in localStorage!)
 * - `Editor` panel (view/copy/import LRC & restore original!)
 */
@Composable
fun MiuixTrilingualLyricsSheet(
    show: Boolean,
    isDesktop: Boolean,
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
    onUpdateCustomLyrics: (List<LyricLine>) -> Unit,
    onResetCustomLyrics: () -> Unit,
    onCopyLrcText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val effectiveMs = ((currentTimeSec + offsetSec) * 1000f).toLong()
    val activeLineIdx = remember(lyrics, effectiveMs) {
        lyrics.indexOfLast { effectiveMs >= it.startMs }
    }

    var focusMode by remember { mutableStateOf(false) }
    var tapSyncActive by remember(track.id, show) { mutableStateOf(false) }
    var tapSyncCursor by remember(track.id, show) { mutableIntStateOf(0) }
    var editorOpen by remember(track.id, show) { mutableStateOf(false) }
    var editorText by remember(track.id, lyrics) { mutableStateOf(serializeLyricsToLrc(lyrics)) }

    val listScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    fun scrollToLine(idx: Int) {
        if (idx < 0 || lyrics.isEmpty()) return
        val approxRowHeightPx = with(density) {
            when {
                layerMode.showJp && layerMode.showRomaji && layerMode.showVi -> 86.dp.toPx()
                (if (layerMode.showJp) 1 else 0) + (if (layerMode.showRomaji) 1 else 0) + (if (layerMode.showVi) 1 else 0) == 2 -> 68.dp.toPx()
                else -> 52.dp.toPx()
            }
        }
        val targetPx = ((idx - 1).coerceAtLeast(0) * approxRowHeightPx).roundToInt()
        scope.launch { listScroll.animateScrollTo(targetPx.coerceIn(0, listScroll.maxValue)) }
    }

    LaunchedEffect(activeLineIdx, show, layerMode, editorOpen) {
        if (show && !editorOpen && !tapSyncActive && activeLineIdx >= 0) {
            scrollToLine(activeLineIdx)
        }
    }

    MinkoiAdaptiveModal(
        show = show,
        isDesktop = isDesktop,
        stageBackdrop = stageBackdrop,
        maxWidth = 660.dp,
        onDismiss = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = if (isDesktop) 0.dp else 6.dp, bottom = if (isDesktop) 2.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 1. Top Badge Row (`LIVE LYRICS` · `LINE SYNC` · `Toàn bài / Focus` · Close X)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val badgeShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                    Row(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(colors.primaryHalftone, badgeShape)
                            .border(0.75.dp, colors.primary.copy(alpha = 0.4f), badgeShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.WaifuSparkle, colors.accentInk, size = 10.dp)
                        Text("LIVE LYRICS", color = colors.accentInk, fontFamily = fonts.mono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(colors.secondaryButton, badgeShape)
                            .border(0.75.dp, colors.divider, badgeShape)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("LINE SYNC", color = colors.labelSecondary, fontFamily = fonts.mono, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                    LiquidButton(
                        onClick = { focusMode = !focusMode },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (focusMode) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 26.dp,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.AlignLeft, if (focusMode) Color.White else colors.labelSecondary, size = 10.dp)
                        Text(
                            text = if (focusMode) "Focus" else "Toàn bài",
                            color = if (focusMode) Color.White else colors.labelPrimary,
                            fontFamily = fonts.pickBody("Toàn bài"),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
                    MinkoiVectorIcon(MinkoiIcon.Close, colors.labelPrimary, size = 14.dp)
                }
            }

            // 2. Track Title & Artist
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = track.name,
                    color = colors.labelPrimary,
                    fontFamily = fonts.pickDisplay(track.name),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${track.artist} · ${lyrics.size} câu",
                    color = colors.labelTertiary,
                    fontFamily = fonts.pickBody(track.artist),
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // 3. All 6 Display Layer Combinations (horizontally scrollable — never clips on 390px Mobile!)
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
                        minHeight = 29.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = mode.label,
                            color = if (active) Color.White else colors.labelPrimary,
                            fontFamily = fonts.pickBody(mode.label),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }

            // 4. All 5 Offset Nudge Controls (`-1s`, `-0.2s`, `0.0s`, `+0.2s`, `+1s`) + `Theo lời` recenter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(
                    -1.0f to "-1s",
                    -0.2f to "-0.2s",
                    0f to formatOffsetSec(offsetSec),
                    0.2f to "+0.2s",
                    1.0f to "+1s",
                ).forEach { (delta, lbl) ->
                    LiquidButton(
                        onClick = { if (delta == 0f) onResetOffset() else onAdjustOffset(delta) },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (delta == 0f && abs(offsetSec) > 0.05f) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 27.dp,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = lbl,
                            color = if (delta == 0f && abs(offsetSec) > 0.05f) Color.White else colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.size(4.dp))
                LiquidButton(
                    onClick = { scrollToLine(activeLineIdx.coerceAtLeast(0)) },
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = LiquidButtonStyle.Surface,
                    minHeight = 27.dp,
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Crosshairs, colors.accentInk, size = 10.dp)
                    Text("Theo lời", color = colors.labelPrimary, fontFamily = fonts.pickBody("Theo lời"), fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Tap to Sync Live Capture Banner
            if (tapSyncActive && !editorOpen && lyrics.isNotEmpty()) {
                val tapShape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(tapShape)
                        .background(colors.primaryHalftone, tapShape)
                        .border(1.dp, colors.primary.copy(alpha = 0.65f), tapShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Tap to Sync · Câu ${(tapSyncCursor + 1).coerceAtMost(lyrics.size)} / ${lyrics.size}",
                            color = colors.accentInk,
                            fontFamily = fonts.pickBody("Tap to Sync · Câu"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Chạm trực tiếp vào câu hoặc bấm Ghi mốc khi nhạc hát tới câu đó",
                            color = colors.labelSecondary,
                            fontFamily = fonts.pickBody("Chạm trực tiếp"),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    LiquidButton(
                        onClick = {
                            if (tapSyncCursor in lyrics.indices) {
                                val stampedMs = (currentTimeSec * 1000f).toLong().coerceAtLeast(0L)
                                val updated = lyrics.toMutableList()
                                val old = updated[tapSyncCursor]
                                updated[tapSyncCursor] = old.copy(startMs = stampedMs, endMs = stampedMs + 4000L)
                                onUpdateCustomLyrics(updated)
                                val nextIdx = (tapSyncCursor + 1).coerceAtMost(lyrics.lastIndex)
                                tapSyncCursor = nextIdx
                                scrollToLine(nextIdx)
                            }
                        },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = LiquidButtonStyle.Tinted,
                        tint = colors.primary,
                        minHeight = 30.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 4.dp),
                    ) {
                        Text("Ghi mốc (${formatTimeSec(currentTimeSec)})", color = Color.White, fontFamily = fonts.pickBody("Ghi mốc"), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. MAIN BODY: Either Studio LRC Editor OR Synchronized Trilingual Lyrics List
            if (editorOpen) {
                val edShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Studio Lyrics Editor (LRC · Định dạng: [mm:ss.cc] Nhật | Romaji | Việt)",
                        color = colors.labelSecondary,
                        fontFamily = fonts.pickBody("Studio Lyrics Editor Định dạng"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(edShape)
                            .background(colors.secondaryButton, edShape)
                            .border(0.85.dp, colors.divider, edShape)
                            .padding(12.dp),
                    ) {
                        BasicTextField(
                            value = editorText,
                            onValueChange = { editorText = it },
                            textStyle = TextStyle(
                                color = colors.labelPrimary,
                                fontFamily = fonts.pickBody(editorText),
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                            ),
                            cursorBrush = SolidColor(colors.primary),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        LiquidButton(
                            onClick = { onCopyLrcText(editorText) },
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Surface,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text("Sao chép LRC", color = colors.labelPrimary, fontFamily = fonts.pickBody("Sao chép LRC"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                        LiquidButton(
                            onClick = {
                                onResetCustomLyrics()
                                editorOpen = false
                            },
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Surface,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        ) {
                            Text("Khôi phục gốc", color = colors.labelSecondary, fontFamily = fonts.pickBody("Khôi phục gốc"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                        LiquidButton(
                            onClick = {
                                val parsed = parseLrcText(editorText)
                                if (parsed.isNotEmpty()) {
                                    onUpdateCustomLyrics(parsed)
                                    editorOpen = false
                                }
                            },
                            backdrop = stageBackdrop,
                            isDark = colors.isDark,
                            style = LiquidButtonStyle.Tinted,
                            tint = colors.primary,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 5.dp),
                        ) {
                            Text("Áp dụng", color = Color.White, fontFamily = fonts.pickBody("Áp dụng"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (lyrics.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Bản nhạc hòa tấu hoặc chưa có lời đồng bộ cho bài này.",
                        color = colors.labelTertiary,
                        fontFamily = fonts.pickBody("Bản nhạc hòa tấu"),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 220.dp, max = 380.dp)
                        .couiOverScrollVertical()
                        .verticalScroll(listScroll),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lineShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
                    lyrics.forEachIndexed { idx, line ->
                        val isCurrent = idx == activeLineIdx
                        val isTapTarget = tapSyncActive && idx == tapSyncCursor
                        val lineAlpha = if (focusMode && !isCurrent && activeLineIdx >= 0) 0.34f else 1f
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(lineAlpha)
                                .clip(lineShape)
                                .background(
                                    when {
                                        isTapTarget -> colors.primary.copy(alpha = 0.24f)
                                        isCurrent -> colors.primaryHalftone
                                        colors.isDark -> Color(0x14FFFFFF)
                                        else -> Color(0xB8FAF7F0)
                                    },
                                    lineShape,
                                )
                                .border(
                                    width = if (isCurrent || isTapTarget) 1.2.dp else 0.75.dp,
                                    color = if (isCurrent || isTapTarget) colors.primary.copy(alpha = 0.75f) else colors.divider,
                                    shape = lineShape,
                                )
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable {
                                    if (tapSyncActive) {
                                        val stampedMs = (currentTimeSec * 1000f).toLong().coerceAtLeast(0L)
                                        val updated = lyrics.toMutableList()
                                        updated[idx] = line.copy(startMs = stampedMs, endMs = stampedMs + 4000L)
                                        onUpdateCustomLyrics(updated)
                                        tapSyncCursor = (idx + 1).coerceAtMost(lyrics.lastIndex)
                                    } else {
                                        onSeekToMs(line.startMs)
                                    }
                                }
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
                                        color = if (isCurrent) colors.accentInk else colors.labelPrimary,
                                        fontFamily = fonts.pickDisplay(line.jp),
                                        fontSize = if (isCurrent) 15.5.sp else 14.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                                Text(
                                    text = formatTimeSec(line.startMs / 1000f),
                                    color = colors.labelTertiary,
                                    fontFamily = fonts.mono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (layerMode.showRomaji && line.romaji.isNotBlank()) {
                                Text(
                                    text = line.romaji,
                                    color = colors.labelSecondary,
                                    fontFamily = fonts.pickBody(line.romaji),
                                    fontSize = 12.sp,
                                )
                            }
                            if (layerMode.showVi && line.vi.isNotBlank()) {
                                Text(
                                    text = line.vi,
                                    color = if (isCurrent) colors.labelPrimary else colors.labelSecondary,
                                    fontFamily = fonts.pickBody(line.vi),
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }

            // 6. Lyrics Footer (`Nhấp câu để tua nhanh` | `Editor` + `Tap to Sync`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Nhấp câu để tua nhanh",
                    color = colors.labelTertiary,
                    fontFamily = fonts.pickBody("Nhấp câu để tua nhanh"),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidButton(
                        onClick = {
                            editorOpen = !editorOpen
                            if (editorOpen) {
                                tapSyncActive = false
                                editorText = serializeLyricsToLrc(lyrics)
                            }
                        },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (editorOpen) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 32.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.Sliders, if (editorOpen) Color.White else colors.labelSecondary, size = 12.dp)
                        Text("Editor", color = if (editorOpen) Color.White else colors.labelPrimary, fontFamily = fonts.pickBody("Editor"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    LiquidButton(
                        onClick = {
                            tapSyncActive = !tapSyncActive
                            if (tapSyncActive) {
                                editorOpen = false
                                tapSyncCursor = activeLineIdx.coerceAtLeast(0)
                            }
                        },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (tapSyncActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 32.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.Bullseye, if (tapSyncActive) Color.White else colors.labelSecondary, size = 12.dp)
                        Text("Tap to Sync", color = if (tapSyncActive) Color.White else colors.labelPrimary, fontFamily = fonts.pickBody("Tap to Sync"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
