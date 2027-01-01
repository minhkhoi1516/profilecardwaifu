package dev.minkoi.app.ui.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiTouchMotion
import dev.minkoi.app.data.ActiveLyricsInterlude
import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.LyricsInterludeGap
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsPresentationRow
import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.ui.zen.ZenLyricColorPreset
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.perf.PerfMode
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.effects.MINKOI_VIZ_STYLES
import dev.minkoi.app.effects.VizMiniPreviewIcon
import dev.minkoi.app.effects.normalizeVisualizerStyleId
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidSlider
import dev.minkoi.app.liquid.LiquidVerticalSlider
import dev.minkoi.app.miuix.DesktopAnchoredPopover
import dev.minkoi.app.miuix.MinkoiMiuixSwitch
import dev.minkoi.app.miuix.MinkoiOverlayId
import dev.minkoi.app.miuix.OverlayCoordinator
import dev.minkoi.app.miuix.PopoverPlacement
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.TimedLyricFill
import dev.minkoi.app.ui.shared.MinkoiUiState
import dev.minkoi.app.ui.shared.pickTextFont
import dev.minkoi.app.ui.shared.sanitizeFiniteFloat
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Mounts all 6 non-blocking desktop anchored popovers (`More`, `Sleep`, `EQ`, `Playlist`,
 * `Visualizer`, `Lyrics V2`) via pure Miuix [DesktopAnchoredPopover] with ZERO darkened scrim
 * and ZERO mobile drag handles.
 */
@Composable
fun DesktopPopoverHost(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    overlayCoordinator: OverlayCoordinator,
    stageBackdrop: Backdrop,
    livePlaybackMs: () -> Long,
) {
    val density = LocalDensity.current
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    val lyricsMaxHeight = if (windowHeightPx > 0) {
        val vh76 = with(density) { (windowHeightPx * 0.76f).toDp() }
        minOf(540.dp, vh76.coerceAtLeast(280.dp))
    } else {
        540.dp
    }

    // 1. More (`240dp`, `BelowRight` on `"more"`)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.More,
        anchor = overlayCoordinator.anchor("more"),
        placement = PopoverPlacement.BelowRight,
        width = 240.dp,
        maxHeight = 420.dp,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        MoreMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.More) },
            showHeader = false,
        )
    }

    // 2. Sleep Timer (`280dp`, `BelowLeft` on `"sleep"`)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.Sleep,
        anchor = overlayCoordinator.anchor("sleep"),
        placement = PopoverPlacement.BelowLeft,
        width = 280.dp,
        maxHeight = 460.dp,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        SleepMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Sleep) },
        )
    }

    // 3. Studio 5-Band EQ (`330dp`, `BelowCenter` on `"eq"`)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.Eq,
        anchor = overlayCoordinator.anchor("eq"),
        placement = PopoverPlacement.BelowCenter,
        width = 330.dp,
        maxHeight = 560.dp,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        EqMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Eq) },
        )
    }

    // 4. Playlist (`350dp × max 520dp`, `BelowRight` on `"playlist"`)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.Playlist,
        anchor = overlayCoordinator.anchor("playlist"),
        placement = PopoverPlacement.BelowRight,
        width = 350.dp,
        maxHeight = 520.dp,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        PlaylistMenuContent(
            state = state,
            actions = actions,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Playlist) },
        )
    }

    // 5. Visualizer (`344dp`, `BesideStageRight` on `"avatarStage"` — never covers dancing Avatar!)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.Visualizer,
        anchor = overlayCoordinator.anchor("avatarStage") ?: overlayCoordinator.anchor("vizBtn"),
        placement = PopoverPlacement.BesideStageRight,
        width = 344.dp,
        maxHeight = 480.dp,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        VisualizerMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Visualizer) },
        )
    }

    // 6. Lyrics V2 (`440dp × min(540dp, 76vh)`, `RightColumnLyrics` on `"lyrics"` — never covers left Avatar!)
    DesktopAnchoredPopover(
        coordinator = overlayCoordinator,
        id = MinkoiOverlayId.Lyrics,
        anchor = overlayCoordinator.anchor("lyrics"),
        placement = PopoverPlacement.RightColumnLyrics,
        width = 440.dp,
        maxHeight = lyricsMaxHeight,
        stageBackdrop = stageBackdrop,
        reducedMotion = state.isReducedMotion,
    ) {
        LyricsMenuContent(
            state = state,
            actions = actions,
            stageBackdrop = stageBackdrop,
            livePlaybackMs = livePlaybackMs,
            onDismiss = { overlayCoordinator.close(MinkoiOverlayId.Lyrics) },
        )
    }
}

// ============================================================================
// 1. MORE MENU CONTENT (5 items — strictly NO legacy Frosted / Liquid toggle)
// ============================================================================

@Composable
fun MoreMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    onDismiss: () -> Unit,
    showHeader: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (showHeader) {
            PopoverHeaderRow(
                iconGlyph = MinkoiIcons.EllipsisVertical,
                iconFamily = fonts.faSolid,
                title = "TÙY CHỌN BỔ SUNG",
                onDismiss = onDismiss,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
            PopoverDivider()
        }

        MoreActionRow(
            iconGlyph = MinkoiIcons.Link,
            label = "Sao chép liên kết",
            onClick = {
                actions.onCopyProfileLink()
                onDismiss()
            },
        )
        MoreActionRow(
            iconGlyph = MinkoiIcons.ArrowUpFromBracket,
            label = "Chia sẻ hồ sơ",
            onClick = {
                actions.onShareProfile()
                onDismiss()
            },
        )
        MoreActionRow(
            iconGlyph = MinkoiIcons.Camera,
            label = "Chụp ảnh thẻ",
            trailingBadge = "PNG 1200×675",
            trailingActive = false,
            onClick = {
                actions.onCaptureSnapshotPng()
                onDismiss()
            },
        )

        PopoverDivider(modifier = Modifier.padding(vertical = 3.dp))

        MoreActionRow(
            iconGlyph = MinkoiIcons.VolumeLow,
            label = "Âm thanh tương tác",
            trailingBadge = if (state.sfxEnabled) "Bật" else "Tắt",
            trailingActive = state.sfxEnabled,
            onClick = actions.onToggleSfx,
        )
        MoreActionRow(
            iconGlyph = MinkoiIcons.HandPointer,
            label = "Rung khi chạm",
            trailingBadge = when {
                !state.isHapticSupported -> "Không hỗ trợ"
                state.hapticEnabled -> "Bật"
                else -> "Tắt"
            },
            trailingActive = state.isHapticSupported && state.hapticEnabled,
            onClick = { if (state.isHapticSupported) actions.onToggleHaptic() },
        )
        // Generic performance tier selector — strictly `Tự động` / `Cao` / `Mượt`, zero
        // hardware/GPU strings (capability detection stays internal to `perf/` + `bridge/`).
        MoreActionRow(
            iconGlyph = MinkoiIcons.Bolt,
            label = "Hiệu năng",
            trailingBadge = state.perfMode.labelVi,
            trailingActive = state.perfMode != PerfMode.Auto,
            onClick = { actions.onCyclePerfMode() },
        )
    }
}

@Composable
private fun MoreActionRow(
    iconGlyph: String,
    label: String,
    onClick: () -> Unit,
    trailingBadge: String? = null,
    trailingActive: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val rowShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
    val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val interaction = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .couiTouchMotion(interactionSource = interaction)
            .clip(rowShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FaIcon(
            glyph = iconGlyph,
            family = fonts.faSolid,
            size = 13.dp,
            tint = if (trailingActive) colors.accentInk else colors.labelSecondary,
        )
        Text(
            text = label,
            color = colors.labelPrimary,
            fontFamily = fonts.sans,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailingBadge != null) {
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(
                        if (trailingActive) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.16f)
                        else colors.secondaryButton,
                        pillShape,
                    )
                    .border(
                        0.75.dp,
                        if (trailingActive) colors.primary.copy(alpha = 0.45f) else colors.divider,
                        pillShape,
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            ) {
                Text(
                    text = trailingBadge,
                    color = if (trailingActive) colors.accentInk else colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

// ============================================================================
// 2. SLEEP TIMER CONTENT (`Tắt hẹn giờ`, 15..60 phút, `Hết bài hiện tại` + countdown)
// ============================================================================

@Composable
fun SleepMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val itemShape = remember { CouiSquircleShape(13.dp, CouiSquircleDefaults.Weight) }
    val bannerShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PopoverHeaderRow(
            iconGlyph = MinkoiIcons.Clock,
            iconFamily = fonts.faRegular,
            title = "HẸN GIỜ TẮT NHẠC",
            onDismiss = onDismiss,
        )

        if (state.sleepMode != "off") {
            val statusText = when {
                state.sleepMode == "track" -> "Sẽ dừng sau khi hết bài hiện tại"
                state.sleepRemainingSec != null && state.sleepRemainingSec > 0 ->
                    "Còn lại ${MinkoiCatalog.formatTimeSec(state.sleepRemainingSec.toDouble())}"
                else -> "Hẹn giờ đang hoạt động"
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bannerShape)
                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f), bannerShape)
                    .border(0.85.dp, colors.primary.copy(alpha = 0.36f), bannerShape)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Moon,
                    family = fonts.faSolid,
                    size = 11.5.dp,
                    tint = colors.accentInk,
                )
                Text(
                    text = statusText,
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            MinkoiCatalog.sleepOptions.forEach { option ->
                val selected = option.id == state.sleepMode
                val icon = when (option.id) {
                    "off" -> MinkoiIcons.Xmark
                    "track" -> MinkoiIcons.Moon
                    else -> MinkoiIcons.Clock
                }
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerHoverIcon(PointerIcon.Hand)
                        .couiTouchMotion(interactionSource = interaction)
                        .clip(itemShape)
                        .background(
                            if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
                            else Color.Transparent,
                            itemShape,
                        )
                        .border(
                            0.85.dp,
                            if (selected) colors.primary.copy(alpha = 0.44f) else Color.Transparent,
                            itemShape,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                actions.onSelectSleepMode(option.id)
                                onDismiss()
                            },
                        )
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaIcon(
                        glyph = icon,
                        family = fonts.faSolid,
                        size = 12.5.dp,
                        tint = if (selected) colors.accentInk else colors.labelSecondary,
                    )
                    Text(
                        text = option.label,
                        color = if (selected) colors.accentInk else colors.labelPrimary,
                        fontFamily = fonts.sans,
                        fontSize = 12.5.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    if (selected) {
                        FaIcon(
                            glyph = MinkoiIcons.Check,
                            family = fonts.faSolid,
                            size = 12.dp,
                            tint = colors.accentInk,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 3. STUDIO 5-BAND EQUALIZER CONTENT (5 LiquidVerticalSliders + 6 Presets + MiuixSwitch)
// ============================================================================

@Composable
fun EqMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val bandsBoxShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
    val presetShape = remember { CouiSquircleShape(13.dp, CouiSquircleDefaults.Weight) }
    val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Sliders,
                    family = fonts.faSolid,
                    size = 12.dp,
                    tint = colors.accentInk,
                )
                Text(
                    text = "STUDIO 5-BAND EQUALIZER",
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp,
                )
                if (state.eqPresetId == "custom") {
                    Box(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f), pillShape)
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "CUSTOM",
                            color = colors.accentInk,
                            fontFamily = fonts.mono,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            PopoverCloseIconButton(onClick = onDismiss)
        }

        // 5 Vertical AndroidLiquidGlass EQ Sliders (`60Hz`, `250Hz`, `1kHz`, `4kHz`, `12kHz`, `-12..+12dB`)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(bandsBoxShape)
                .background(colors.cardInnerSurface, bandsBoxShape)
                .border(0.85.dp, colors.cardBorder, bandsBoxShape)
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MinkoiCatalog.eqBandLabels.forEachIndexed { idx, freqLabel ->
                val bandGain = sanitizeFiniteFloat(state.eqGains.getOrElse(idx) { 0f }, -12f, 12f, 0f)
                val roundedDb = bandGain.roundToInt()
                val dbText = "${if (roundedDb > 0) "+" else ""}${roundedDb}dB"

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = dbText,
                        color = if (roundedDb != 0) colors.accentInk else colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )

                    LiquidVerticalSlider(
                        value = { sanitizeFiniteFloat(state.eqGains.getOrElse(idx) { 0f }, -12f, 12f, 0f) },
                        onValueChange = { raw ->
                            val snapped = sanitizeFiniteFloat(raw, -12f, 12f, 0f).roundToInt().coerceIn(-12, 12).toFloat()
                            actions.onEqBandChange(idx, snapped)
                        },
                        backdrop = stageBackdrop,
                        accentColor = colors.primary,
                        isDark = state.isDark,
                        valueRange = -12f..12f,
                        trackWidth = 5.dp,
                        thumbWidth = 22.dp,
                        thumbHeight = 14.dp,
                        modifier = Modifier.height(132.dp),
                        preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                    )

                    Text(
                        text = freqLabel,
                        color = colors.labelSecondary,
                        fontFamily = fonts.mono,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }

        // Scrollable 6 Studio Presets
        Text(
            text = "CÁC BỘ LỌC TỐI ƯU SẴN (PRESETS)",
            color = colors.labelTertiary,
            fontFamily = fonts.mono,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.9.sp,
            modifier = Modifier.padding(top = 2.dp),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 178.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            MinkoiCatalog.eqPresets.forEach { preset ->
                val selected = preset.id == state.eqPresetId
                val interaction = remember { MutableInteractionSource() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerHoverIcon(PointerIcon.Hand)
                        .couiTouchMotion(interactionSource = interaction)
                        .clip(presetShape)
                        .background(
                            if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
                            else Color.Transparent,
                            presetShape,
                        )
                        .border(
                            0.85.dp,
                            if (selected) colors.primary.copy(alpha = 0.42f) else colors.divider.copy(alpha = 0.55f),
                            presetShape,
                        )
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = { actions.onSelectEqPreset(preset.id) },
                        )
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaIcon(
                        glyph = MinkoiIcons.eqPresetGlyph(preset.iconGlyph),
                        family = fonts.faSolid,
                        size = 13.dp,
                        tint = if (selected) colors.accentInk else colors.labelSecondary,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = preset.name,
                            color = if (selected) colors.accentInk else colors.labelPrimary,
                            fontFamily = fonts.sans,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = preset.desc,
                            color = colors.labelTertiary,
                            fontFamily = fonts.sans,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (selected) {
                        FaIcon(
                            glyph = MinkoiIcons.Check,
                            family = fonts.faSolid,
                            size = 12.dp,
                            tint = colors.accentInk,
                        )
                    }
                }
            }
        }

        PopoverDivider()

        // Crossfade Toggle Row — 100% Pure Miuix Switch (`MinkoiMiuixSwitch`)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "Chuyển bài êm dịu (Crossfade)",
                    color = colors.labelPrimary,
                    fontFamily = fonts.sans,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Tự động hòa âm mượt mà khi đổi bài",
                    color = colors.labelTertiary,
                    fontFamily = fonts.sans,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            MinkoiMiuixSwitch(
                checked = state.isCrossfadeEnabled,
                onCheckedChange = actions.onToggleCrossfade,
            )
        }
    }
}

// ============================================================================
// 4. PLAYLIST CONTENT (`NOW` Mini-Header + Live Search + `FilterQuality.High` Thumbs + Hearts)
// ============================================================================

/**
 * Folds Vietnamese diacritics, full-width forms, combining marks and case so playlist
 * searches such as `dem mua ha` match `Đêm Mùa Hạ` without requiring a Vietnamese IME.
 */
internal fun normalizePlaylistSearchText(text: String): String = buildString(text.length) {
    for (raw in text) {
        val code = raw.code
        if (code in 0x0300..0x036F) continue
        val mapped = when {
            code in 0xFF01..0xFF5E -> (code - 0xFEE0).toChar()
            code == 0x3000 -> ' '
            else -> raw
        }
        val lower = mapped.lowercaseChar()
        if (lower.isWhitespace()) {
            append(' ')
            continue
        }
        append(
            when (lower) {
                'à', 'á', 'ạ', 'ả', 'ã', 'â', 'ầ', 'ấ', 'ậ', 'ẩ', 'ẫ', 'ă', 'ằ', 'ắ', 'ặ', 'ẳ', 'ẵ' -> 'a'
                'è', 'é', 'ẹ', 'ẻ', 'ẽ', 'ê', 'ề', 'ế', 'ệ', 'ể', 'ễ' -> 'e'
                'ì', 'í', 'ị', 'ỉ', 'ĩ' -> 'i'
                'ò', 'ó', 'ọ', 'ỏ', 'õ', 'ô', 'ồ', 'ố', 'ộ', 'ổ', 'ỗ', 'ơ', 'ờ', 'ớ', 'ợ', 'ở', 'ỡ' -> 'o'
                'ù', 'ú', 'ụ', 'ủ', 'ũ', 'ư', 'ừ', 'ứ', 'ự', 'ử', 'ữ' -> 'u'
                'ỳ', 'ý', 'ỵ', 'ỷ', 'ỹ' -> 'y'
                'đ' -> 'd'
                else -> lower
            },
        )
    }
}

/** Every whitespace-separated token must match somewhere across the track metadata. */
internal fun filterPlaylistTracksByQuery(tracks: List<MinkoiTrack>, query: String): List<MinkoiTrack> {
    val tokens = normalizePlaylistSearchText(query).split(' ').filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return tracks
    return tracks.filter { track ->
        val owner = MinkoiCatalog.personaByKey(track.personaKey)
        val haystack = normalizePlaylistSearchText(
            "${track.name} ${track.artist} ${track.versionLabel ?: track.version} ${owner.name}",
        )
        tokens.all { haystack.contains(it) }
    }
}

@Composable
fun PlaylistMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val nowCardShape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
    val searchShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
    val thumbShape = remember { CouiSquircleShape(9.dp, CouiSquircleDefaults.Weight) }
    val rowShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
    val badgeShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val favoriteRose = Color(0xFFF43F5E)

    val headerTitle = remember(state.activeFilter, state.filteredTracks.size) {
        when (state.activeFilter) {
            "favorites" -> "YÊU THÍCH · ${state.filteredTracks.size} TRACKS"
            "all" -> "ALL TRACKS · ${state.filteredTracks.size}"
            else -> "${MinkoiCatalog.personaByKey(state.activeFilter).name.uppercase()} · ${state.filteredTracks.size} TRACKS"
        }
    }

    val visibleTracks = remember(state.filteredTracks, state.playlistSearchQuery) {
        filterPlaylistTracksByQuery(state.filteredTracks, state.playlistSearchQuery)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(state.currentTrack.id, state.activeFilter) {
        if (state.playlistSearchQuery.isBlank()) {
            val activeIdx = visibleTracks.indexOfFirst { it.id == state.currentTrack.id }
            if (activeIdx >= 0) {
                listState.scrollToItem((activeIdx - 2).coerceAtLeast(0))
            }
        }
    }

    val currentOwner = remember(state.currentTrack.personaKey) {
        MinkoiCatalog.personaByKey(state.currentTrack.personaKey)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PopoverHeaderRow(
            iconGlyph = MinkoiIcons.ListUl,
            iconFamily = fonts.faSolid,
            title = headerTitle,
            onDismiss = onDismiss,
        )

        // Now Playing Mini-Header (`NOW` badge)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(nowCardShape)
                .background(colors.cardInnerSurface, nowCardShape)
                .border(0.9.dp, colors.primary.copy(alpha = 0.36f), nowCardShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val nowBmp = state.avatarBitmaps[currentOwner.avatarPath]
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(thumbShape)
                    .background(Color(currentOwner.accentHex).copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                if (nowBmp != null) {
                    Image(
                        bitmap = nowBmp,
                        contentDescription = state.currentTrack.name,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = currentOwner.name.take(1),
                        color = Color(currentOwner.accentHex),
                        fontFamily = fonts.display,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = state.currentTrack.name,
                    color = colors.labelPrimary,
                    fontFamily = pickTextFont(state.currentTrack.name, fonts.display, fonts.jp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.currentTrack.artist,
                    color = colors.labelSecondary,
                    fontFamily = pickTextFont(state.currentTrack.artist, fonts.sans, fonts.jp),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier
                    .clip(badgeShape)
                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.15f), badgeShape)
                    .border(0.75.dp, colors.primary.copy(alpha = 0.42f), badgeShape)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Music,
                    family = fonts.faSolid,
                    size = 9.dp,
                    tint = colors.accentInk,
                )
                Text(
                    text = "NOW",
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
            }
        }

        // Live Search Input (`BasicTextField` + clear `×`)
        val latestOnTextInputFocusChange by rememberUpdatedState(actions.onTextInputFocusChange)
        DisposableEffect(Unit) {
            onDispose { latestOnTextInputFocusChange(false) }
        }
        val searchFieldState = rememberSyncedTextFieldState(
            externalText = state.playlistSearchQuery,
            onExternalChange = actions.onPlaylistSearchChange,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(searchShape)
                .background(colors.secondaryButton, searchShape)
                .border(0.85.dp, colors.divider, searchShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FaIcon(
                glyph = MinkoiIcons.MagnifyingGlass,
                family = fonts.faSolid,
                size = 12.dp,
                tint = colors.labelTertiary,
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (searchFieldState.text.isEmpty()) {
                    Text(
                        text = "Search track or artist...",
                        color = colors.labelTertiary,
                        fontFamily = fonts.sans,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    state = searchFieldState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(
                        color = colors.labelPrimary,
                        fontFamily = fonts.sans,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { latestOnTextInputFocusChange(it.isFocused) },
                )
            }
            if (searchFieldState.text.isNotEmpty()) {
                val clearInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clip(CircleShape)
                        .background(colors.transparentButton)
                        .clickable(
                            interactionSource = clearInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                searchFieldState.setTextAndPlaceCursorAtEnd("")
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    FaIcon(
                        glyph = MinkoiIcons.Xmark,
                        family = fonts.faSolid,
                        size = 10.dp,
                        tint = colors.labelSecondary,
                    )
                }
            }
        }

        // Track Rows List
        if (visibleTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 26.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Không tìm thấy bài hát phù hợp",
                    color = colors.labelTertiary,
                    fontFamily = fonts.sans,
                    fontSize = 12.sp,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(visibleTracks, key = { _, t -> t.id }) { _, track ->
                    val isCurrent = track.id == state.currentTrack.id
                    val isFav = track.id in state.favoriteIds
                    val owner = MinkoiCatalog.personaByKey(track.personaKey)
                    val bmp = state.avatarBitmaps[owner.avatarPath]
                    val rowInteraction = remember { MutableInteractionSource() }
                    val favInteraction = remember { MutableInteractionSource() }

                    val subtitle = buildString {
                        append(track.artist)
                        if (!track.versionLabel.isNullOrBlank()) {
                            append(" · ")
                            append(track.versionLabel)
                        }
                        if (state.activeFilter == "all" || state.activeFilter == "favorites") {
                            append(" · ")
                            append(owner.name)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerHoverIcon(PointerIcon.Hand)
                            .couiTouchMotion(interactionSource = rowInteraction)
                            .clip(rowShape)
                            .background(
                                if (isCurrent) colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
                                else Color.Transparent,
                                rowShape,
                            )
                            .border(
                                0.8.dp,
                                if (isCurrent) colors.primary.copy(alpha = 0.40f) else Color.Transparent,
                                rowShape,
                            )
                            .clickable(
                                interactionSource = rowInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    actions.onSelectTrack(track)
                                    onDismiss()
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(thumbShape)
                                .background(Color(owner.accentHex).copy(alpha = 0.18f))
                                .border(
                                    width = if (isCurrent) 1.25.dp else 0.6.dp,
                                    color = if (isCurrent) colors.primary else colors.divider,
                                    shape = thumbShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = track.name,
                                    contentScale = ContentScale.Crop,
                                    filterQuality = FilterQuality.High,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Text(
                                    text = owner.name.take(1),
                                    color = Color(owner.accentHex),
                                    fontFamily = fonts.display,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.36f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    FaIcon(
                                        glyph = MinkoiIcons.VolumeHigh,
                                        family = fonts.faSolid,
                                        size = 11.dp,
                                        tint = Color.White,
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = track.name,
                                color = if (isCurrent) colors.accentInk else colors.labelPrimary,
                                fontFamily = pickTextFont(track.name, fonts.sans, fonts.jp),
                                fontSize = 12.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = subtitle,
                                color = colors.labelTertiary,
                                fontFamily = pickTextFont(subtitle, fonts.sans, fonts.jp),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = favInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { actions.onToggleFavorite(track.id) },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            FaIcon(
                                glyph = MinkoiIcons.Heart,
                                family = if (isFav) fonts.faSolid else fonts.faRegular,
                                size = 12.5.dp,
                                tint = if (isFav) favoriteRose else colors.labelTertiary,
                            )
                        }

                        Text(
                            text = track.durationLabel,
                            color = colors.labelTertiary,
                            fontFamily = fonts.mono,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

// ============================================================================
// 5. VISUALIZER MENU CONTENT (2×2 Pure COUI Style Cards + 2 Horizontal LiquidSliders)
// ============================================================================

@Composable
fun VisualizerMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val activeStyleId = remember(state.visualizerStyle) { normalizeVisualizerStyleId(state.visualizerStyle) }
    val cardShape = remember { CouiSquircleShape(15.dp, CouiSquircleDefaults.Weight) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Your soundstage",
                    color = colors.labelPrimary,
                    fontFamily = fonts.display,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Đổi kiểu trực tiếp · nhạc vẫn tiếp tục",
                    color = colors.labelTertiary,
                    fontFamily = fonts.sans,
                    fontSize = 11.sp,
                )
            }
            PopoverCloseIconButton(onClick = onDismiss)
        }

        // 2×2 Pure COUI Style Cards with `VizMiniPreviewIcon`
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MINKOI_VIZ_STYLES.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowItems.forEach { option ->
                        val selected = option.id == activeStyleId
                        val wash = if (selected) {
                            colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                        } else {
                            Color.Transparent
                        }
                        CouiButton(
                            onClick = { actions.onSelectVisualizerStyle(option.id) },
                            variant = CouiButtonVariant.Secondary,
                            shape = cardShape,
                            borderColor = if (selected) colors.primary.copy(alpha = 0.72f) else colors.divider,
                            contentPadding = PaddingValues(0.dp),
                            onHaptic = if (state.hapticEnabled) actions.onTriggerHaptic else null,
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(if (wash.alpha > 0f) Modifier.background(wash) else Modifier)
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            ) {
                                if (selected) {
                                    FaIcon(
                                        glyph = MinkoiIcons.Check,
                                        family = fonts.faSolid,
                                        size = 11.dp,
                                        tint = colors.accentInk,
                                        modifier = Modifier.align(Alignment.TopEnd),
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    VizMiniPreviewIcon(
                                        styleId = option.id,
                                        accentColor = colors.primary,
                                        isDark = state.isDark,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = option.name,
                                            color = if (selected) colors.accentInk else colors.labelPrimary,
                                            fontFamily = fonts.sans,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = option.note,
                                            color = colors.labelTertiary,
                                            fontFamily = fonts.sans,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        PopoverDivider()

        // 2 Horizontal AndroidLiquidGlass Sliders (`Độ nổi bật 55–140%`, `Bám nhạc 45–145%`)
        val safeVizIntensity = sanitizeFiniteFloat(state.vizIntensity, 0.55f, 1.40f, 1.0f)
        val safeVizReactivity = sanitizeFiniteFloat(state.vizReactivity, 0.45f, 1.45f, 1.0f)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Độ nổi bật",
                        color = colors.labelSecondary,
                        fontFamily = fonts.sans,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${(safeVizIntensity * 100f).roundToInt()}%",
                        color = colors.accentInk,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LiquidSlider(
                    value = { sanitizeFiniteFloat(state.vizIntensity, 0.55f, 1.40f, 1.0f) },
                    onValueChange = { raw ->
                        val safeRaw = sanitizeFiniteFloat(raw, 0.55f, 1.40f, 1.0f)
                        val snapped = ((safeRaw * 20f).roundToInt() / 20f).coerceIn(0.55f, 1.40f)
                        actions.onVizIntensityChange(snapped)
                    },
                    backdrop = stageBackdrop,
                    accentColor = colors.primary,
                    isDark = state.isDark,
                    valueRange = 0.55f..1.40f,
                    visibilityThreshold = 0.005f,
                    trackHeight = 5.5.dp,
                    thumbWidth = 30.dp,
                    thumbHeight = 18.dp,
                    preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Bám nhạc",
                        color = colors.labelSecondary,
                        fontFamily = fonts.sans,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "${(safeVizReactivity * 100f).roundToInt()}%",
                        color = colors.accentInk,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                LiquidSlider(
                    value = { sanitizeFiniteFloat(state.vizReactivity, 0.45f, 1.45f, 1.0f) },
                    onValueChange = { raw ->
                        val safeRaw = sanitizeFiniteFloat(raw, 0.45f, 1.45f, 1.0f)
                        val snapped = ((safeRaw * 20f).roundToInt() / 20f).coerceIn(0.45f, 1.45f)
                        actions.onVizReactivityChange(snapped)
                    },
                    backdrop = stageBackdrop,
                    accentColor = colors.primary,
                    isDark = state.isDark,
                    valueRange = 0.45f..1.45f,
                    visibilityThreshold = 0.005f,
                    trackHeight = 5.5.dp,
                    thumbWidth = 30.dp,
                    thumbHeight = 18.dp,
                    preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                )
            }
        }
    }
}

// ============================================================================
// 6. LYRICS V2 CONTENT (Live Lyrics + 6-Layer Child Dropdown + Offset + Tap-to-Sync + Editor)
// ============================================================================

@Composable
fun LyricsMenuContent(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    stageBackdrop: Backdrop,
    onDismiss: () -> Unit,
    livePlaybackMs: () -> Long,
    modifier: Modifier = Modifier,
) {
    if (state.isLyricsEditorOpen) {
        LyricsEditorSubView(
            state = state,
            actions = actions,
            onDismiss = onDismiss,
            modifier = modifier,
        )
        return
    }

    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val scope = rememberCoroutineScope()
    val doc = state.lyricsDoc
    val isFullView = state.lyricsViewMode.equals("full", ignoreCase = true)
    val isFloatingView = state.lyricsViewMode.equals("floating", ignoreCase = true)

    var showLayerDropdown by remember { mutableStateOf(false) }
    var userScrolledAway by remember(state.currentTrack.id) { mutableStateOf(false) }
    var manualScrollEpoch by remember(state.currentTrack.id) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()

    val lyricOffsetMs = (doc?.offsetMs ?: 0L) +
        if (state.lyricsOffsetSec.isFinite()) (state.lyricsOffsetSec * 1000f).roundToLong() else 0L
    val effectiveMs = remember(state.currentTimeSec, doc?.offsetMs, state.lyricsOffsetSec) {
        val trackMs = if (state.currentTimeSec.isFinite()) (state.currentTimeSec * 1000.0).roundToLong() else 0L
        val docOff = doc?.offsetMs ?: 0L
        val userOff = if (state.lyricsOffsetSec.isFinite()) (state.lyricsOffsetSec.toDouble() * 1000.0).roundToLong() else 0L
        maxOf(0L, trackMs + docOff + userOff)
    }

    val activeLineIndex = remember(doc, effectiveMs) {
        if (doc == null || doc.isInstrumental || doc.syncLevel == LyricsSyncLevel.Plain ||
            doc.syncLevel == LyricsSyncLevel.Unavailable || doc.syncLevel == LyricsSyncLevel.Restricted
        ) {
            -1
        } else {
            LyricsEngine.computeZenBreathing(doc, effectiveMs).lineIndex
        }
    }

    // UI-only instrumental interlude rows: `doc.lines` itself is never mutated (Task 2 contract).
    val presentationRows = remember(doc, state.lyricsDiagnostics) {
        if (doc == null) {
            emptyList()
        } else {
            LyricsEngine.buildPresentationRows(doc, state.lyricsDiagnostics?.longGaps ?: emptyList())
        }
    }
    val activeRowIndex = remember(presentationRows, activeLineIndex) {
        if (activeLineIndex < 0 || presentationRows.isEmpty()) {
            activeLineIndex
        } else {
            LyricsEngine.lineIndexToPresentationRow(presentationRows, activeLineIndex)
        }
    }
    val activeInterlude = remember(doc, effectiveMs) {
        LyricsEngine.findActiveInterlude(doc, effectiveMs)
    }

    LaunchedEffect(activeRowIndex, activeLineIndex, isFullView, userScrolledAway, state.isTapSyncMode) {
        if (activeLineIndex >= 0 && !isFullView && !userScrolledAway && !state.isTapSyncMode) {
            val targetRow = if (presentationRows.isEmpty()) activeLineIndex else activeRowIndex
            if (targetRow >= 0) {
                val vh = listState.layoutInfo.viewportSize.height
                val centerOffset = if (vh > 0) -(vh / 3) else -80
                listState.animateScrollToItem(targetRow, scrollOffset = centerOffset)
            }
        }
    }

    LaunchedEffect(isFullView) {
        if (!isFullView) {
            userScrolledAway = false
        }
    }

    LaunchedEffect(userScrolledAway, manualScrollEpoch, isFullView, state.isTapSyncMode) {
        if (!userScrolledAway || isFullView || state.isTapSyncMode) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.first { !it }
        delay(3200L)
        userScrolledAway = false
    }

    val userScrollDetector = remember(state.currentTrack.id) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    userScrolledAway = true
                    manualScrollEpoch++
                }
                return Offset.Zero
            }
        }
    }

    val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val chipShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val dropdownShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
    val lineShape = remember { CouiSquircleShape(13.dp, CouiSquircleDefaults.Weight) }

    val syncBadgeText = remember(doc) {
        val base = when (doc?.syncLevel) {
            LyricsSyncLevel.Syllable -> "SYLLABLE"
            LyricsSyncLevel.Word -> "WORD"
            LyricsSyncLevel.Line -> "LINE SYNC"
            LyricsSyncLevel.Plain -> "PLAIN"
            LyricsSyncLevel.Instrumental -> "INSTRUMENTAL"
            LyricsSyncLevel.Restricted -> "RESTRICTED"
            LyricsSyncLevel.Unavailable, null -> "UNAVAILABLE"
        }
        val suffix = when {
            doc?.isCustomImported == true -> " · CUSTOM"
            doc?.status == "draft" -> " · DRAFT"
            else -> ""
        }
        base + suffix
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 1. Top Badge Row (`LIVE LYRICS` + Sync Badge + Close)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(colors.primary.copy(alpha = if (colors.isDark) 0.20f else 0.14f), pillShape)
                        .border(0.75.dp, colors.primary.copy(alpha = 0.42f), pillShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaIcon(
                        glyph = MinkoiIcons.Sparkles,
                        family = fonts.faSolid,
                        size = 10.dp,
                        tint = colors.accentInk,
                    )
                    Text(
                        text = "LIVE LYRICS",
                        color = colors.accentInk,
                        fontFamily = fonts.mono,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(colors.secondaryButton, pillShape)
                        .border(0.75.dp, colors.divider, pillShape)
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = syncBadgeText,
                        color = colors.labelSecondary,
                        fontFamily = fonts.mono,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            PopoverCloseIconButton(onClick = onDismiss)
        }

        // 2. Track Title & Artist
        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = state.currentTrack.name,
                color = colors.labelPrimary,
                fontFamily = pickTextFont(state.currentTrack.name, fonts.display, fonts.jp),
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = state.currentTrack.artist,
                color = colors.labelSecondary,
                fontFamily = pickTextFont(state.currentTrack.artist, fonts.sans, fonts.jp),
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 3. View Mode (`Toàn bài / Focus`), 6-Layer Child Dropdown Trigger (`Hiển thị lời`), and 5 Offset Buttons
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LyricsMicroButton(
                label = when {
                    isFullView -> "Toàn bài"
                    state.lyricsViewMode.equals("karaoke", ignoreCase = true) -> "Karaoke"
                    else -> "Floating"
                },
                iconGlyph = MinkoiIcons.AlignLeft,
                active = isFullView,
                onClick = actions.onToggleLyricsViewMode,
            )

            LyricsMicroButton(
                label = "Hiển thị lời",
                iconGlyph = MinkoiIcons.Language,
                trailingGlyph = MinkoiIcons.ChevronDown,
                active = showLayerDropdown,
                onClick = { showLayerDropdown = !showLayerDropdown },
            )

            // 5 Offset Buttons (`-1s`, `-0.2s`, `0.0s`, `+0.2s`, `+1s`)
            Row(
                modifier = Modifier
                    .clip(chipShape)
                    .background(colors.secondaryButton, chipShape)
                    .border(0.75.dp, colors.divider, chipShape)
                    .padding(horizontal = 3.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OffsetNudgePill("-1s") { actions.onNudgeLyricsOffset(-1f) }
                OffsetNudgePill("-0.2s") { actions.onNudgeLyricsOffset(-0.2f) }
                OffsetNudgePill(
                    label = formatSignedTenthsSec(state.lyricsOffsetSec),
                    highlight = abs(state.lyricsOffsetSec) >= 0.05f,
                    onClick = actions.onResetLyricsOffset,
                )
                OffsetNudgePill("+0.2s") { actions.onNudgeLyricsOffset(0.2f) }
                OffsetNudgePill("+1s") { actions.onNudgeLyricsOffset(1f) }
            }
        }

        // Tap-to-Sync Calibration Banner
        AnimatedVisibility(visible = state.isTapSyncMode) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(chipShape)
                    .background(colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.12f), chipShape)
                    .border(0.85.dp, colors.primary.copy(alpha = 0.45f), chipShape)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Bullseye,
                    family = fonts.faSolid,
                    size = 12.dp,
                    tint = colors.accentInk,
                )
                Text(
                    text = "Tap to Sync: Chạm đúng câu đang hát để tự động căn chỉnh thời gian",
                    color = colors.accentInk,
                    fontFamily = fonts.sans,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        PopoverDivider()

        // 4. Main Lyrics Body + Floating `Theo lời` Recenter + Anchored 6-Layer Child Dropdown
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 180.dp),
        ) {
            when {
                doc == null -> {
                    LyricsEmptyStateCard(
                        iconGlyph = MinkoiIcons.CompactDisc,
                        title = "Đang nạp lời bài hát...",
                        subtitle = "Kiểm tra track & nguồn dữ liệu đồng bộ.",
                    )
                }

                doc.syncLevel == LyricsSyncLevel.Restricted -> {
                    LyricsEmptyStateCard(
                        iconGlyph = MinkoiIcons.CircleInfo,
                        title = "SOURCE RESTRICTED · KHÔNG HỖ TRỢ OVERLAY",
                        subtitle = "Nguồn phát hiện tại không cho phép hiển thị karaoke đồng bộ.",
                    )
                }

                doc.isInstrumental || doc.syncLevel == LyricsSyncLevel.Instrumental -> {
                    LyricsEmptyStateCard(
                        iconGlyph = MinkoiIcons.CompactDisc,
                        title = "INSTRUMENTAL TRACK",
                        subtitle = "Bản hòa tấu không lời. Hãy thả mình vào giai điệu nguyên bản.",
                        ctaLabel = if (state.currentTrack.id == 14) "Mở Editor để xem transcript đối chiếu" else null,
                        onCtaClick = if (state.currentTrack.id == 14) actions.onOpenLyricsEditor else null,
                    )
                }

                doc.syncLevel == LyricsSyncLevel.Unavailable || doc.lines.isEmpty() -> {
                    LyricsEmptyStateCard(
                        iconGlyph = MinkoiIcons.Music,
                        title = "Chưa có lyrics được xác minh cho bài này",
                        subtitle = "Hệ thống không tự bịa lời hoặc timestamp giả. Bạn có thể nạp file .json, .ttml, .elrc hoặc .lrc trong Studio Lyrics Editor.",
                        ctaLabel = "Mở Lyrics Editor / Import",
                        onCtaClick = actions.onOpenLyricsEditor,
                    )
                }

                else -> {
                    val isWordMode = doc.syncLevel == LyricsSyncLevel.Word || doc.syncLevel == LyricsSyncLevel.Syllable
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .nestedScroll(userScrollDetector),
                        contentPadding = PaddingValues(top = 6.dp, bottom = 46.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(
                            presentationRows,
                            key = { _, row ->
                                when (row) {
                                    is LyricsPresentationRow.LineRow -> "l_${row.lineIndex}_${row.line.startMs}"
                                    is LyricsPresentationRow.InterludeRow -> "g_${row.gap.afterLineIndex}"
                                }
                            },
                        ) { _, row ->
                            when (row) {
                                is LyricsPresentationRow.InterludeRow -> {
                                    LyricsInterludeRow(
                                        gap = row.gap,
                                        activeInterlude = activeInterlude,
                                        isFullView = isFullView,
                                    )
                                }

                                is LyricsPresentationRow.LineRow -> {
                                    val idx = row.lineIndex
                                    val line = row.line
                                    val isActive = idx == activeLineIndex
                                    val isPast = activeLineIndex >= 0 && idx < activeLineIndex
                                    val rowAlpha = when {
                                        isActive || userScrolledAway || state.isTapSyncMode ||
                                            doc.syncLevel == LyricsSyncLevel.Plain -> 1f
                                        isFullView -> 0.88f
                                        isFloatingView -> when (abs(idx - activeLineIndex.coerceAtLeast(0))) {
                                            0, 1 -> 0.76f
                                            2 -> 0.58f
                                            else -> 0.40f
                                        }
                                        isPast -> 0.44f
                                        else -> 0.64f
                                    }
                                    val clickableLine = line.startMs >= 0L
                                    val rowInteraction = remember { MutableInteractionSource() }
                                    val altTap = remember { mutableStateOf(false) }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(rowAlpha)
                                            .then(if (clickableLine) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
                                            .clip(lineShape)
                                            .background(
                                                if (isActive) colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.11f)
                                                else Color.Transparent,
                                                lineShape,
                                            )
                                            .border(
                                                width = if (isActive) 0.9.dp else 0.dp,
                                                color = if (isActive) colors.primary.copy(alpha = 0.42f) else Color.Transparent,
                                                shape = lineShape,
                                            )
                                            .then(
                                                if (clickableLine) {
                                                    Modifier.pointerInput(Unit) {
                                                        awaitEachGesture {
                                                            val down = awaitFirstDown(
                                                                requireUnconsumed = false,
                                                                pass = PointerEventPass.Initial,
                                                            )
                                                            altTap.value = currentEvent.keyboardModifiers.isAltPressed
                                                            try {
                                                                do {
                                                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                                                    val pointer = event.changes.firstOrNull { it.id == down.id }
                                                                } while (pointer?.pressed == true)
                                                            } finally {
                                                                altTap.value = false
                                                            }
                                                        }
                                                    }.clickable(
                                                        interactionSource = rowInteraction,
                                                        indication = null,
                                                        role = Role.Button,
                                                        onClick = {
                                                            if (state.isTapSyncMode || altTap.value) {
                                                                actions.onTapSyncLine(line, idx)
                                                            } else {
                                                                userScrolledAway = false
                                                                actions.onSeekToLyricLine(line, idx)
                                                            }
                                                        },
                                                    )
                                                } else {
                                                    Modifier
                                                },
                                            )
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = if (line.startMs >= 0L) MinkoiCatalog.formatTimeSec(line.startMs / 1000.0) else "••",
                                            color = if (isActive) colors.accentInk else colors.labelTertiary,
                                            fontFamily = fonts.mono,
                                            fontSize = 10.sp,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            modifier = Modifier
                                                .width(34.dp)
                                                .padding(top = 2.dp),
                                        )

                                        LyricLineLayersColumn(
                                            line = line,
                                            layerMode = state.lyricsLayerMode,
                                            isActive = isActive,
                                            isWordMode = isWordMode,
                                            nowMs = { livePlaybackMs() + lyricOffsetMs },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Floating `Theo lời` Recenter Button when user scrolled away
                    androidx.compose.animation.AnimatedVisibility(
                        visible = userScrolledAway && activeLineIndex >= 0 && !isFullView,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 8.dp),
                    ) {
                        LiquidButton(
                            onClick = {
                                userScrolledAway = false
                                scope.launch {
                                    val vh = listState.layoutInfo.viewportSize.height
                                    val centerOffset = if (vh > 0) -(vh / 3) else -80
                                    listState.animateScrollToItem(activeLineIndex, scrollOffset = centerOffset)
                                }
                            },
                            backdrop = stageBackdrop,
                            isDark = state.isDark,
                            style = LiquidButtonStyle.Tinted,
                            tint = colors.primary,
                            minHeight = 32.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            FaIcon(
                                glyph = MinkoiIcons.Crosshairs,
                                family = fonts.faSolid,
                                size = 11.dp,
                                tint = Color.White,
                            )
                            Text(
                                text = "Theo lời",
                                color = Color.White,
                                fontFamily = fonts.sans,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            // Anchored Child `Hiển thị lời` 6-Layer Dropdown Overlay
            if (showLayerDropdown) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(9f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showLayerDropdown = false },
                        ),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .zIndex(10f)
                        .width(216.dp)
                        .clip(dropdownShape)
                        .background(
                            if (state.isDark) Color(0xF51A1E28) else Color(0xFAF7F4EC),
                            dropdownShape,
                        )
                        .border(1.dp, colors.cardBorder, dropdownShape)
                        .verticalScroll(rememberScrollState())
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    LyricsLayerMode.entries.forEach { mode ->
                        val selected = mode == state.lyricsLayerMode
                        val optInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clip(chipShape)
                                .background(
                                    if (selected) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                                    else Color.Transparent,
                                    chipShape,
                                )
                                .clickable(
                                    interactionSource = optInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = {
                                        actions.onSelectLyricsLayerMode(mode)
                                        showLayerDropdown = false
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) colors.accentInk else colors.labelPrimary,
                                fontFamily = fonts.sans,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            )
                            if (selected) {
                                FaIcon(
                                    glyph = MinkoiIcons.Check,
                                    family = fonts.faSolid,
                                    size = 11.dp,
                                    tint = colors.accentInk,
                                )
                            }
                        }
                    }
                }
            }
        }

        PopoverDivider()

        // 5. Footer (`Nhấp câu để tua nhanh` | `Editor` · `Tap to Sync`)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.ArrowPointer,
                    family = fonts.faSolid,
                    size = 10.5.dp,
                    tint = colors.labelTertiary,
                )
                Text(
                    text = if (state.isTapSyncMode) "Chạm câu để đồng bộ" else "Nhấp câu để tua nhanh",
                    color = colors.labelTertiary,
                    fontFamily = fonts.sans,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LyricsMicroButton(
                    label = "Editor",
                    iconGlyph = MinkoiIcons.Sliders,
                    active = false,
                    onClick = actions.onOpenLyricsEditor,
                )
                LyricsMicroButton(
                    label = "Tap to Sync",
                    iconGlyph = MinkoiIcons.Bullseye,
                    active = state.isTapSyncMode,
                    onClick = actions.onToggleTapSyncMode,
                )
                LyricsMicroButton(
                    label = "Spotify",
                    iconGlyph = MinkoiIcons.Spotify,
                    active = false,
                    onClick = actions.onOpenSpotifyMetadata,
                )
                LyricsMicroButton(
                    label = "Đối chiếu cũ",
                    iconGlyph = MinkoiIcons.CircleInfo,
                    active = false,
                    onClick = actions.onCompareLegacyLyrics,
                )
                LyricsMicroButton(
                    label = "Màu Zen",
                    iconGlyph = MinkoiIcons.WandMagicSparkles,
                    active = state.zenLyricColorPreset != ZenLyricColorPreset.Auto,
                    onClick = {
                        val presets = ZenLyricColorPreset.entries.filter { it != ZenLyricColorPreset.Custom }
                        val idx = presets.indexOf(state.zenLyricColorPreset)
                        val next = presets[(idx + 1).mod(presets.size)]
                        actions.onSelectZenColorPreset(next)
                    },
                )
                if (state.currentTrack.id == 14) {
                    LyricsMicroButton(
                        label = "Transcript 14",
                        iconGlyph = MinkoiIcons.Music,
                        active = false,
                        onClick = actions.onInspectTrack14Transcript,
                    )
                }
            }
        }
    }
}

/**
 * UI-only instrumental interlude row (`Nhạc dạo · Xs`) with a leaf `Canvas` progress bar.
 *
 * This row exists ONLY in the presentation list built by
 * `LyricsEngine.buildPresentationRows(...)` — `LyricsDocument.lines` is never mutated (Task 2
 * contract), so native `isInterlude` lines are never duplicated.
 */
@Composable
private fun LyricsInterludeRow(
    gap: LyricsInterludeGap,
    activeInterlude: ActiveLyricsInterlude?,
    isFullView: Boolean,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val seconds = gap.durationMs.coerceAtLeast(0L) / 1000.0
    val label = "Nhạc dạo · " + formatInterludeSeconds(seconds) + "s"
    val liveProgress = if (activeInterlude != null &&
        activeInterlude.afterLineIndex == gap.afterLineIndex &&
        activeInterlude.startMs == gap.startMs
    ) {
        activeInterlude.progress
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = liveProgress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 180),
        label = "zenInterludeProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isFullView) 0.92f else 0.72f)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            color = colors.labelTertiary,
            fontFamily = fonts.mono,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
        ) {
            val radius = size.height / 2f
            drawRoundRect(
                color = colors.labelTertiary.copy(alpha = 0.18f),
                cornerRadius = CornerRadius(radius, radius),
            )
            if (animatedProgress > 0f) {
                drawRoundRect(
                    color = colors.accentInk.copy(alpha = 0.85f),
                    size = Size(size.width * animatedProgress, size.height),
                    cornerRadius = CornerRadius(radius, radius),
                )
            }
        }
    }
}

private fun formatInterludeSeconds(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0.0) return "0.0"
    val whole = seconds.toInt()
    val tenths = ((seconds - whole) * 10).toInt().coerceIn(0, 9)
    return "$whole.$tenths"
}

@Composable
private fun LyricLineLayersColumn(
    line: LyricLine,
    layerMode: LyricsLayerMode,
    isActive: Boolean,
    isWordMode: Boolean,
    nowMs: () -> Long,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts

    val showJp = layerMode.showJp && line.jp.isNotBlank()
    val showRomaji = layerMode.showRomaji && line.romaji.isNotBlank()
    val showVi = layerMode.showVi && line.vi.isNotBlank()
    val hasAny = showJp || showRomaji || showVi

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (showJp) {
            if (isWordMode && isActive && line.tokens.isNotEmpty() && LyricsEngine.containsJapanese(line.jp)) {
                TimedLyricFill(
                    text = line.jp,
                    line = line,
                    style = TextStyle(
                        color = colors.accentInk, fontFamily = fonts.jp,
                        fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold,
                    ),
                    unsung = colors.labelSecondary,
                    nowMs = nowMs,
                )
            } else {
                Text(
                    text = line.jp,
                    color = if (isActive) colors.labelPrimary else colors.labelPrimary.copy(alpha = 0.90f),
                    fontFamily = pickTextFont(line.jp, fonts.display, fonts.jp),
                    fontSize = if (isActive) 14.5.sp else 13.5.sp,
                    lineHeight = 20.sp,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                )
            }
        }
        if (showRomaji) {
            if (isWordMode && isActive && line.tokens.isNotEmpty() && !LyricsEngine.containsJapanese(line.jp)) {
                TimedLyricFill(
                    text = line.romaji,
                    line = line,
                    style = TextStyle(
                        color = colors.accentInk, fontFamily = fonts.sans,
                        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold,
                    ),
                    unsung = colors.labelSecondary,
                    nowMs = nowMs,
                )
            } else {
                Text(
                    text = line.romaji,
                    color = if (isActive) colors.accentInk else colors.labelSecondary,
                    fontFamily = pickTextFont(line.romaji, fonts.sans, fonts.jp),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
        if (showVi) {
            Text(
                text = line.vi,
                color = if (isActive) colors.labelPrimary.copy(alpha = 0.92f) else colors.labelTertiary,
                fontFamily = fonts.sans,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                fontWeight = if (isActive) FontWeight.Medium else FontWeight.Normal,
            )
        }
        if (!hasAny) {
            val fallback = line.jp.ifBlank { line.romaji }.ifBlank { line.vi }
            if (fallback.isNotBlank()) {
                Text(
                    text = fallback,
                    color = colors.labelSecondary,
                    fontFamily = pickTextFont(fallback, fonts.sans, fonts.jp),
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun LyricsEmptyStateCard(
    iconGlyph: String,
    title: String,
    subtitle: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.primary.copy(alpha = if (colors.isDark) 0.16f else 0.12f))
                .border(0.85.dp, colors.primary.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            FaIcon(
                glyph = iconGlyph,
                family = fonts.faSolid,
                size = 18.dp,
                tint = colors.accentInk,
            )
        }
        Text(
            text = title,
            color = colors.labelPrimary,
            fontFamily = fonts.display,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitle,
            color = colors.labelTertiary,
            fontFamily = fonts.sans,
            fontSize = 11.5.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
        )
        if (ctaLabel != null && onCtaClick != null) {
            LyricsMicroButton(
                label = ctaLabel,
                iconGlyph = MinkoiIcons.Sliders,
                active = true,
                onClick = onCtaClick,
            )
        }
    }
}

@Composable
private fun LyricsEditorSubView(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val doc: LyricsDocument? = state.lyricsDoc
    val diag = state.lyricsDiagnostics
    val chipShape = remember { CouiSquircleShape(11.dp, CouiSquircleDefaults.Weight) }
    val editorShape = remember { CouiSquircleShape(13.dp, CouiSquircleDefaults.Weight) }
    val missingCount = remember(doc) {
        doc?.lines?.count { !it.isInterlude && (it.jp.isBlank() || it.romaji.isBlank() || it.vi.isBlank()) } ?: 0
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Editor Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "LYRICS DIAGNOSTICS & IMPORT EDITOR",
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    maxLines = 1,
                )
                Text(
                    text = state.currentTrack.name,
                    color = colors.labelPrimary,
                    fontFamily = pickTextFont(state.currentTrack.name, fonts.display, fonts.jp),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LyricsMicroButton(
                    label = "Quay lại Lyrics",
                    iconGlyph = MinkoiIcons.RotateLeft,
                    active = false,
                    onClick = actions.onCloseLyricsEditor,
                )
                PopoverCloseIconButton(onClick = onDismiss)
            }
        }

        PopoverDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // 2×2 Diagnostics Meta Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EditorMetaChip(
                    label = "Sync Level",
                    value = doc?.syncLevel?.wireName ?: "unavailable",
                    modifier = Modifier.weight(1f),
                )
                EditorMetaChip(
                    label = "Source",
                    value = doc?.source ?: "none",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                EditorMetaChip(
                    label = "Confidence",
                    value = doc?.confidence ?: "none",
                    modifier = Modifier.weight(1f),
                )
                EditorMetaChip(
                    label = "Lines / Tokens",
                    value = "${diag?.lineCount ?: doc?.lines?.size ?: 0} / ${diag?.timedTokenCount ?: 0}",
                    modifier = Modifier.weight(1f),
                )
            }

            // Diagnostics Errors / Warnings or Healthy Banner
            val errors = diag?.errors.orEmpty()
            val warnings = diag?.warnings.orEmpty()
            if (errors.isEmpty() && warnings.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chipShape)
                        .background(colors.positiveBg, chipShape)
                        .border(0.8.dp, colors.positiveBorder, chipShape)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FaIcon(
                        glyph = MinkoiIcons.CircleCheck,
                        family = fonts.faSolid,
                        size = 12.dp,
                        tint = colors.positiveInk,
                    )
                    Text(
                        text = "Timing & metadata kiểm tra hợp lệ, không phát hiện lỗi xung đột.",
                        color = colors.positiveInk,
                        fontFamily = fonts.sans,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(chipShape)
                        .background(colors.cardInnerSurface, chipShape)
                        .border(0.8.dp, colors.divider, chipShape)
                        .padding(9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    errors.forEach { err ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            FaIcon(
                                glyph = MinkoiIcons.Xmark,
                                family = fonts.faSolid,
                                size = 11.dp,
                                tint = Color(0xFFF43F5E),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Text(
                                text = err,
                                color = Color(0xFFF43F5E),
                                fontFamily = fonts.sans,
                                fontSize = 10.5.sp,
                                lineHeight = 14.5.sp,
                            )
                        }
                    }
                    warnings.forEach { warn ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            FaIcon(
                                glyph = MinkoiIcons.CircleInfo,
                                family = fonts.faSolid,
                                size = 11.dp,
                                tint = if (colors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Text(
                                text = warn,
                                color = colors.labelSecondary,
                                fontFamily = fonts.sans,
                                fontSize = 10.5.sp,
                                lineHeight = 14.5.sp,
                            )
                        }
                    }
                }
            }

            // Label + `Chọn file` Upload Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Sửa JSON ba tầng (jp / romaji / vi), hoặc nạp TTML / ELRC / LRC:",
                    color = colors.labelSecondary,
                    fontFamily = fonts.sans,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.weight(1f),
                )
                LyricsMicroButton(
                    label = "Chọn file",
                    iconGlyph = MinkoiIcons.Upload,
                    active = false,
                    onClick = actions.onPickLyricsFile,
                )
            }

            // Multiline BasicTextField for 3-layer JSON / LRC / ELRC / TTML
            val latestOnTextInputFocusChange by rememberUpdatedState(actions.onTextInputFocusChange)
            DisposableEffect(Unit) {
                onDispose { latestOnTextInputFocusChange(false) }
            }
            val editorFieldState = rememberSyncedTextFieldState(
                externalText = state.lyricsEditorDraft,
                onExternalChange = actions.onLyricsEditorDraftChange,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 124.dp, max = 180.dp)
                    .clip(editorShape)
                    .background(colors.secondaryButton, editorShape)
                    .border(0.9.dp, colors.divider, editorShape)
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
            ) {
                if (editorFieldState.text.isEmpty()) {
                    Text(
                        text = "[00:12.50]<00:12.50>君<00:12.90>の<00:13.30>こと<00:13.90>\nhoặc dán JSON 3 tầng / XML TTML (<tt xmlns='http://www.w3.org/ns/ttml'>...)",
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                    )
                }
                BasicTextField(
                    state = editorFieldState,
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 6),
                    textStyle = TextStyle(
                        color = colors.labelPrimary,
                        fontFamily = fonts.mono,
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                    ),
                    cursorBrush = SolidColor(colors.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 104.dp)
                        .onFocusChanged { latestOnTextInputFocusChange(it.isFocused) },
                )
            }

            // Preview / Diagnostics Feedback Line
            Text(
                text = state.lyricsEditorPreviewMsg?.takeIf { it.isNotBlank() }
                    ?: "$missingCount câu cần bổ sung tầng lời. Bản sửa chỉ lưu trên trình duyệt này.",
                color = colors.labelSecondary,
                fontFamily = fonts.sans,
                fontSize = 10.5.sp,
                lineHeight = 14.5.sp,
            )

            // Editor Action Buttons (`Kiểm tra định dạng`, `Áp dụng cho bài này`, `Xuất LRC`, `Xuất JSON ba tầng`, Track 14 Ref, `Khôi phục gốc`)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LyricsMicroButton(
                    label = "Kiểm tra định dạng",
                    iconGlyph = MinkoiIcons.WandMagicSparkles,
                    active = false,
                    onClick = actions.onPreviewLyricsDraft,
                )
                LyricsMicroButton(
                    label = "Áp dụng cho bài này",
                    iconGlyph = MinkoiIcons.Check,
                    active = true,
                    onClick = actions.onApplyLyricsDraft,
                )
                LyricsMicroButton(
                    label = "Xuất LRC",
                    iconGlyph = MinkoiIcons.Download,
                    active = false,
                    onClick = actions.onExportLyricsLrc,
                )
                LyricsMicroButton(
                    label = "Xuất JSON ba tầng",
                    iconGlyph = MinkoiIcons.Download,
                    active = false,
                    onClick = actions.onExportLyricsJson,
                )
                if (state.currentTrack.id == 14) {
                    LyricsMicroButton(
                        label = "Xem transcript chưa xác minh bản audio",
                        iconGlyph = MinkoiIcons.CircleInfo,
                        active = false,
                        onClick = actions.onLoadTrack14ReferenceTranscript,
                    )
                }
                if (doc?.isCustomImported == true) {
                    LyricsMicroButton(
                        label = "Khôi phục gốc",
                        iconGlyph = MinkoiIcons.RotateLeft,
                        active = false,
                        danger = true,
                        onClick = actions.onRestoreDefaultLyrics,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorMetaChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val shape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.secondaryButton, shape)
            .border(0.75.dp, colors.divider, shape)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = label,
            color = colors.labelTertiary,
            fontFamily = fonts.mono,
            fontSize = 9.sp,
            maxLines = 1,
        )
        Text(
            text = value,
            color = colors.labelPrimary,
            fontFamily = fonts.mono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LyricsMicroButton(
    label: String,
    iconGlyph: String,
    active: Boolean,
    onClick: () -> Unit,
    trailingGlyph: String? = null,
    danger: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val shape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val interaction = remember { MutableInteractionSource() }
    val dangerRose = Color(0xFFF43F5E)

    val bg = when {
        danger -> dangerRose.copy(alpha = if (colors.isDark) 0.18f else 0.12f)
        active -> colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.15f)
        else -> colors.secondaryButton
    }
    val border = when {
        danger -> dangerRose.copy(alpha = 0.45f)
        active -> colors.primary.copy(alpha = 0.48f)
        else -> colors.divider
    }
    val fg = when {
        danger -> dangerRose
        active -> colors.accentInk
        else -> colors.labelPrimary
    }

    Row(
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .couiTouchMotion(interactionSource = interaction)
            .clip(shape)
            .background(bg, shape)
            .border(0.8.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp, vertical = 5.5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FaIcon(
            glyph = iconGlyph,
            family = fonts.faSolid,
            size = 10.5.dp,
            tint = fg,
        )
        Text(
            text = label,
            color = fg,
            fontFamily = fonts.sans,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingGlyph != null) {
            FaIcon(
                glyph = trailingGlyph,
                family = fonts.faSolid,
                size = 9.dp,
                tint = fg,
            )
        }
    }
}

@Composable
private fun OffsetNudgePill(
    label: String,
    highlight: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val shape = remember { CouiSquircleShape(8.dp, CouiSquircleDefaults.Weight) }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .clip(shape)
            .background(
                if (highlight) colors.primary.copy(alpha = if (colors.isDark) 0.22f else 0.14f)
                else Color.Transparent,
                shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (highlight) colors.accentInk else colors.labelPrimary,
            fontFamily = fonts.mono,
            fontSize = 10.sp,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

// ============================================================================
// Shared Popover Chrome Helpers
// ============================================================================

@Composable
private fun PopoverHeaderRow(
    iconGlyph: String,
    iconFamily: FontFamily,
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            FaIcon(
                glyph = iconGlyph,
                family = iconFamily,
                size = 12.dp,
                tint = colors.accentInk,
            )
            Text(
                text = title,
                color = colors.accentInk,
                fontFamily = fonts.mono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PopoverCloseIconButton(onClick = onDismiss)
    }
}

@Composable
private fun PopoverCloseIconButton(
    onClick: () -> Unit,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(28.dp)
            .pointerHoverIcon(PointerIcon.Hand)
            .couiTouchMotion(interactionSource = interaction)
            .clip(CircleShape)
            .background(colors.secondaryButton)
            .border(0.75.dp, colors.divider, CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        FaIcon(
            glyph = MinkoiIcons.Xmark,
            family = fonts.faSolid,
            size = 11.dp,
            tint = colors.labelSecondary,
        )
    }
}

@Composable
private fun PopoverDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(CouiTheme.colors.divider),
    )
}

private fun formatSignedTenthsSec(value: Float): String {
    val tenths = (if (value.isFinite()) value else 0f).let { (it * 10f).roundToInt() }
    if (tenths == 0) return "0.0s"
    val sign = if (tenths > 0) "+" else "-"
    val absTenths = abs(tenths)
    return "$sign${absTenths / 10}.${absTenths % 10}s"
}

/**
 * Pure echo-filtering state machine for bidirectional [TextFieldState] <-> external `String` sync.
 *
 * Prevents async `snapshotFlow -> onChange -> recomposition -> LaunchedEffect` echoes from
 * overwriting newer keystrokes, cancelling active IME composition, or jumping the cursor to end
 * during rapid typing / Backspace / Vietnamese & Japanese IME input, while immediately applying
 * genuinely external mutations (`Chọn file`, Track 14 reference load, track switch, clear).
 */
internal class TextFieldEchoFilter(
    initialText: String = "",
    private val maxPending: Int = 16,
) {
    private val pendingEchoes = ArrayDeque<String>(maxPending)
    private var lastSyncedText: String = initialText

    val pendingCount: Int get() = pendingEchoes.size

    /**
     * Records a local change observed from `TextFieldState`.
     * Returns `true` if the value differs from [lastSyncedText] and should be forwarded upstream.
     */
    fun consumeLocalChange(newText: String): Boolean {
        if (newText == lastSyncedText) return false
        lastSyncedText = newText
        if (pendingEchoes.size >= maxPending) {
            pendingEchoes.removeFirst()
        }
        pendingEchoes.addLast(newText)
        return true
    }

    /**
     * Decides whether an incoming [externalText] prop should overwrite the live [TextFieldState].
     * - Matching a pending local echo pops through that index and returns `false`.
     * - Matching [currentFieldText] clears stale echoes and returns `false`.
     * - Otherwise clears stale echoes, updates [lastSyncedText], and returns `true`.
     */
    fun shouldApplyExternal(externalText: String, currentFieldText: String): Boolean {
        val matchIdx = pendingEchoes.indexOf(externalText)
        if (matchIdx >= 0) {
            repeat(matchIdx + 1) { pendingEchoes.removeFirst() }
            return false
        }
        pendingEchoes.clear()
        lastSyncedText = externalText
        return externalText != currentFieldText
    }
}

@Composable
internal fun rememberSyncedTextFieldState(
    externalText: String,
    onExternalChange: (String) -> Unit,
): TextFieldState {
    val fieldState = rememberTextFieldState(initialText = externalText)
    val echoFilter = remember(fieldState) { TextFieldEchoFilter(initialText = externalText) }
    val latestOnChange by rememberUpdatedState(onExternalChange)

    LaunchedEffect(externalText) {
        val current = fieldState.text.toString()
        if (echoFilter.shouldApplyExternal(externalText, current)) {
            fieldState.setTextAndPlaceCursorAtEnd(externalText)
        }
    }

    LaunchedEffect(fieldState) {
        snapshotFlow { fieldState.text.toString() }.collect { next ->
            if (echoFilter.consumeLocalChange(next)) {
                latestOnChange(next)
            }
        }
    }

    return fieldState
}
