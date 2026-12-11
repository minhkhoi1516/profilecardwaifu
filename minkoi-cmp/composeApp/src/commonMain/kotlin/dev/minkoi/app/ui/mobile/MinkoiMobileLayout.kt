package dev.minkoi.app.ui.mobile

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.bridge.AudioReactivityStore
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.coui.couiRubberSheetStretch
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.effects.AvatarVisualizerStage
import dev.minkoi.app.effects.rememberDocumentVisibilityEpoch
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.perf.PerfTierConfig
import dev.minkoi.app.ui.shared.PlaybackClockState
import dev.minkoi.app.ui.shared.MobileClockSubRow
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidCategoryNavBar
import dev.minkoi.app.liquid.LiquidSlider
import dev.minkoi.app.miuix.MinkoiOverlayId
import dev.minkoi.app.miuix.OverlayCoordinator
import dev.minkoi.app.ui.shared.AudioErrorAlertBanner
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.BackgroundPlaybackNoticeBanner
import dev.minkoi.app.ui.shared.MinkoiFooter
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import dev.minkoi.app.ui.shared.NewPersonaPlaceholderCard
import dev.minkoi.app.ui.shared.RepeatOneBadge
import dev.minkoi.app.ui.shared.TrackMetaStage
import dev.minkoi.app.ui.shared.VerifiedCheckBadge
import dev.minkoi.app.ui.shared.WaifuPersonaCard
import dev.minkoi.app.ui.shared.buildCategoryNavTabs
import dev.minkoi.app.ui.shared.pickTextFont
import dev.minkoi.app.ui.shared.sanitizeFiniteFloat
import dev.minkoi.app.ui.zen.computeZenMorphState
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

/**
 * Dedicated MINKOI 5.5 Mobile Shell (`< 861dp`):
 * - Compact 1-row [MobileHeader] + 1-column `#main-card` (`CouiMaterialBlur` + `CouiSquircleShape`).
 * - Horizontal 3-capsule social row (`Discord / GitHub / TikTok`).
 * - Responsive 2-column (1-column `< 360dp`) Waifu & Theme Collection grid.
 * - Floating bottom-right `#zen-fab` (`LiquidButton`, `alwaysLiveBackdrop = true`).
 * - All 6 menus open pure Miuix [MobileBottomSheet] via [overlayCoordinator] (zero desktop popovers).
 * - Reads [zenProgress] strictly inside `graphicsLayer` (`computeZenMorphState`) for ZERO per-frame
 *   recompositions during the Zen spring morph.
 */
@Composable
fun MinkoiMobileLayout(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    reactivityStore: AudioReactivityStore,
    mediaBridge: MinkoiMediaBridge,
    overlayCoordinator: OverlayCoordinator,
    scrollState: ScrollState,
    stageBackdrop: Backdrop,
    cardBackdrop: Backdrop,
    zenProgress: () -> Float,
    isDocumentHidden: () -> Boolean,
    modifier: Modifier = Modifier,
    playbackClock: PlaybackClockState? = null,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val cardRadius = 26.dp
    val cardShape = remember { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
    val cardBlur = remember(state.isDark) { CouiMaterialBlurDefaults.card(state.isDark) }
    val handleShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val bioShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }
    val capsuleShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }

    val latestZenProgress by rememberUpdatedState(zenProgress)
    val visibilityEpoch = rememberDocumentVisibilityEpoch()
    val isPageVisible = remember(visibilityEpoch, isDocumentHidden) { !isDocumentHidden() }
    val isZenScrollLocked by remember {
        derivedStateOf { latestZenProgress() > 0.05f }
    }
    val isCardVisible by remember {
        derivedStateOf { latestZenProgress() < 0.56f }
    }

    val curSpeed = MinkoiCatalog.speedPresets.getOrElse(state.speedIndex) { MinkoiCatalog.speedPresets[2] }
    val categoryTabs = remember(colors.primary, state.favoriteIds) {
        buildCategoryNavTabs(
            activeAccent = colors.primary,
            favoriteIds = state.favoriteIds,
        )
    }
    val trackOwner = remember(state.currentTrack.personaKey) {
        MinkoiCatalog.personaByKey(state.currentTrack.personaKey)
    }
    val effectiveDurationSec = remember(state.durationSec, state.currentTrack.durationMs) {
        if (state.durationSec.isFinite() && state.durationSec > 0.0) {
            state.durationSec
        } else {
            (state.currentTrack.durationMs / 1000.0).coerceAtLeast(1.0)
        }
    }

    val density = LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val viewportWidthDp = if (containerWidthPx > 0) with(density) { containerWidthPx.toDp() } else 412.dp
    val waifuColumns = if (viewportWidthDp < 360.dp) 1 else 2
    // Legacy responsive sizes (`style-responsive.css:589-594` hero 60px / ctrl 46px, `:872-925`
    // below 360px hero 52px / ctrl 42px).
    val heroButtonSize = if (viewportWidthDp < 360.dp) 52.dp else 60.dp
    val stepButtonSize = if (viewportWidthDp < 360.dp) 42.dp else 46.dp

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .couiOverScrollVertical()
                .couiRubberSheetStretch(
                    enabled = { scrollState.maxValue == 0 && latestZenProgress() < 0.02f },
                )
                .verticalScroll(scrollState, enabled = !isZenScrollLocked)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Compact 1-Row Mobile Brand Header
                MobileHeader(
                    state = state,
                    actions = actions,
                    stageBackdrop = stageBackdrop,
                    onOpenMore = actions.onToggleMore,
                    isPulseActive = isCardVisible && isPageVisible,
                    playbackClock = playbackClock,
                    modifier = Modifier.graphicsLayer {
                        val morph = computeZenMorphState(latestZenProgress())
                        alpha = morph.headerAlpha
                        translationY = morph.headerTranslateYDp.dp.toPx()
                        scaleX = morph.headerScale
                        scaleY = morph.headerScale
                    },
                )

                // 1b. Inline audio error surface (generic copy, retry / skip)
                state.audioErrorMessage?.let { message ->
                    AudioErrorAlertBanner(
                        message = message,
                        onRetry = actions.onRetryAudio,
                        onSkip = actions.onSkipBrokenTrack,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                // 2. Single-Column `#main-card` (pure COUI 17)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val morph = computeZenMorphState(latestZenProgress())
                            alpha = morph.cardAlpha
                            translationY = morph.cardTranslateYDp.dp.toPx()
                            scaleX = morph.cardScale
                            scaleY = morph.cardScale
                        }
                        .couiMaterialBlur(
                            backdrop = stageBackdrop,
                            style = cardBlur,
                            shape = cardShape,
                            cornerRadius = cardRadius,
                        )
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // A. Soundstage Avatar + Creator Identity
                    AvatarVisualizerStage(
                        avatarBitmap = state.avatarBitmaps[state.currentPersona.avatarPath],
                        accentColor = colors.primary,
                        accentSecondary = colors.primarySecondary,
                        isDark = state.isDark,
                        isPlaying = state.isPlaying && isCardVisible,
                        visualizerStyle = state.visualizerStyle,
                        vizIntensity = state.vizIntensity,
                        vizReactivity = state.vizReactivity,
                        reactivityStore = reactivityStore,
                        mediaBridge = mediaBridge,
                        stageBackdrop = cardBackdrop,
                        isMobile = true,
                        onAvatarClick = actions.onCycleAvatarPersona,
                        onOpenVisualizerMenu = { overlayCoordinator.toggle(MinkoiOverlayId.Visualizer) },
                        onStagePositioned = {},
                        onVizButtonPositioned = {},
                        isVisible = isCardVisible,
                        personaKey = state.currentPersona.key,
                        haloRayCount = PerfTierConfig.forTier(state.effectivePerfTier).haloRayCount,
                        isReducedMotion = state.isReducedMotion,
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "MinKoi",
                                color = colors.labelPrimary,
                                fontFamily = fonts.display,
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp,
                            )
                            VerifiedCheckBadge(size = 17.dp)
                        }

                        Box(
                            modifier = Modifier
                                .clip(handleShape)
                                .background(colors.secondaryButton, handleShape)
                                .border(0.75.dp, colors.divider, handleShape)
                                .padding(horizontal = 10.dp, vertical = 3.5.dp),
                        ) {
                            Text(
                                text = "@minkoi",
                                color = colors.labelSecondary,
                                fontFamily = fonts.mono,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }

                        val tagline = "${state.currentPersona.role.uppercase()} · ${state.currentPersona.title.uppercase()}"
                        Text(
                            text = tagline,
                            color = colors.accentInk,
                            fontFamily = pickTextFont(tagline, fonts.mono, fonts.jp),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.75.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 14.sp,
                        )
                    }

                    val bioText = "Tuturu tôi chỉ muốn bình yên"
                    Box(
                        modifier = Modifier
                            .clip(bioShape)
                            .background(colors.cardInnerSurface, bioShape)
                            .border(0.85.dp, colors.divider, bioShape)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bioText,
                                color = colors.labelSecondary,
                                fontFamily = pickTextFont(bioText, fonts.sans, fonts.jp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                            FaIcon(
                                glyph = MinkoiIcons.FaceSmile,
                                family = fonts.faRegular,
                                size = 11.dp,
                                tint = colors.labelSecondary,
                            )
                        }
                    }

                    // B. Horizontal 3-Capsule Social Row (`Discord / GitHub / TikTok`)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MinkoiCatalog.socialLinks.forEach { link ->
                            val brandGlyph = when (link.key) {
                                "discord" -> MinkoiIcons.Discord
                                "github" -> MinkoiIcons.GitHub
                                else -> MinkoiIcons.TikTok
                            }
                            LiquidButton(
                                onClick = { actions.onOpenExternalUrl(link.url) },
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = LiquidButtonStyle.Surface,
                                minHeight = 38.dp,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 7.dp),
                                // Legacy `.social-link-pill` flex:1 with max-width 110px
                                modifier = Modifier
                                    .widthIn(max = 110.dp)
                                    .weight(1f),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FaIcon(
                                        glyph = brandGlyph,
                                        family = fonts.faBrands,
                                        size = 13.dp,
                                        tint = colors.labelPrimary,
                                    )
                                    Text(
                                        text = link.name,
                                        color = colors.labelPrimary,
                                        fontFamily = fonts.sans,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

                    // C. Studio Audio Suite (1-Column Mobile Stack)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(11.dp),
                    ) {
                        // Header Row: STUDIO AUDIO SUITE + Speed + Track Counter
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "STUDIO AUDIO SUITE",
                                color = colors.accentInk,
                                fontFamily = fonts.mono,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.6.sp,
                                maxLines = 1,
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                val speedActive = curSpeed.rate != 1.0f
                                LiquidButton(
                                    onClick = actions.onCycleSpeed,
                                    backdrop = cardBackdrop,
                                    isDark = state.isDark,
                                    style = if (speedActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                    tint = colors.primary,
                                    minHeight = 28.dp,
                                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                                ) {
                                    FaIcon(
                                        glyph = MinkoiIcons.Bolt,
                                        family = fonts.faSolid,
                                        size = 10.dp,
                                        tint = if (speedActive) Color.White else colors.labelSecondary,
                                    )
                                    Text(
                                        text = curSpeed.label.uppercase(),
                                        color = if (speedActive) Color.White else colors.labelPrimary,
                                        fontFamily = fonts.mono,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .clip(capsuleShape)
                                        .background(colors.secondaryButton, capsuleShape)
                                        .border(0.75.dp, colors.divider, capsuleShape)
                                        .padding(horizontal = 9.dp, vertical = 5.dp),
                                ) {
                                    Text(
                                        text = "${state.trackIndexDisplay}/${state.totalTracksCount}",
                                        color = colors.labelSecondary,
                                        fontFamily = fonts.mono,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        // `#audio-category-nav` — Pure AndroidLiquidGlass Sliding Category Bar
                        LiquidCategoryNavBar(
                            tabs = categoryTabs,
                            selectedId = state.activeFilter,
                            onSelect = actions.onSelectFilter,
                            backdrop = cardBackdrop,
                            accentColor = colors.primary,
                            isDark = state.isDark,
                            preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                            barHeight = 48.dp,
                        )

                        // `.now-playing-stage` — Vinyl Platter + Metadata + Heart (legacy hides
                        // `.live-visualizer-bars` on mobile: `style-responsive.css:513`)
                        TrackMetaStage(
                            track = state.currentTrack,
                            persona = trackOwner,
                            albumBitmap = state.avatarBitmaps[trackOwner.avatarPath],
                            isFavorite = state.currentTrack.id in state.favoriteIds,
                            isPlaying = state.isPlaying && isCardVisible,
                            reactivityStore = reactivityStore,
                            isDocumentHidden = isDocumentHidden,
                            stageBackdrop = cardBackdrop,
                            onCategoryClick = actions.onCategoryTagClick,
                            onToggleFavorite = { actions.onToggleFavorite(state.currentTrack.id) },
                            showLiveEqBars = false,
                        )

                        // 4 Utility Buttons (`Sleep`, `EQ`, `Lyrics`, `Playlist`) -> Miuix MobileBottomSheets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val sleepActive = state.sleepMode != "off" || overlayCoordinator.isOpen(MinkoiOverlayId.Sleep)
                            LiquidButton(
                                onClick = { overlayCoordinator.toggle(MinkoiOverlayId.Sleep) },
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (sleepActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                cornerRadius = 14.dp,
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.Clock,
                                    family = fonts.faRegular,
                                    size = 15.dp,
                                    tint = if (sleepActive) Color.White else colors.labelPrimary,
                                )
                            }

                            val eqActive = state.eqPresetId != "hifi" || overlayCoordinator.isOpen(MinkoiOverlayId.Eq)
                            LiquidButton(
                                onClick = { overlayCoordinator.toggle(MinkoiOverlayId.Eq) },
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (eqActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                cornerRadius = 14.dp,
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.Sliders,
                                    family = fonts.faSolid,
                                    size = 15.dp,
                                    tint = if (eqActive) Color.White else colors.labelPrimary,
                                )
                            }

                            val lyricsOpen = overlayCoordinator.isOpen(MinkoiOverlayId.Lyrics)
                            LiquidButton(
                                onClick = { overlayCoordinator.toggle(MinkoiOverlayId.Lyrics) },
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (lyricsOpen) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                cornerRadius = 14.dp,
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.QuoteRight,
                                    family = fonts.faSolid,
                                    size = 15.dp,
                                    tint = if (lyricsOpen) Color.White else colors.labelPrimary,
                                )
                            }

                            val playlistOpen = overlayCoordinator.isOpen(MinkoiOverlayId.Playlist)
                            LiquidButton(
                                onClick = { overlayCoordinator.toggle(MinkoiOverlayId.Playlist) },
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (playlistOpen) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                cornerRadius = 14.dp,
                                minWidth = 44.dp,
                                minHeight = 44.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.ListUl,
                                    family = fonts.faSolid,
                                    size = 15.dp,
                                    tint = if (playlistOpen) Color.White else colors.labelPrimary,
                                )
                            }
                        }

                        // Seek Timeline + Clickable Remaining Time Toggle
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            MobileClockSubRow(
                                fallbackCurrentSec = state.currentTimeSec,
                                fallbackDurationSec = effectiveDurationSec,
                                isRemainingTimeMode = state.isRemainingTimeMode,
                                playbackClock = playbackClock,
                                currentColor = colors.accentInk,
                                secondaryColor = colors.labelTertiary,
                                fontFamily = fonts.mono,
                                onToggleRemainingTime = actions.onToggleRemainingTime,
                            )

                            val maxDurFloat = sanitizeFiniteFloat(effectiveDurationSec.toFloat(), 1f, Float.MAX_VALUE, 1f)
                            LiquidSlider(
                                value = { sanitizeFiniteFloat(state.currentTimeSec.toFloat(), 0f, maxDurFloat, 0f) },
                                onValueChange = { raw ->
                                    if (raw.isFinite()) actions.onSeekPreview(raw.toDouble())
                                },
                                onValueChangeFinished = { raw ->
                                    if (raw.isFinite()) actions.onSeekCommit(raw.toDouble())
                                },
                                valueRange = 0f..maxDurFloat,
                                visibilityThreshold = 0.05f,
                                backdrop = cardBackdrop,
                                accentColor = colors.primary,
                                isDark = state.isDark,
                                tooltipDurationSec = effectiveDurationSec,
                                lyricPeekProvider = { previewSec ->
                                    LyricsEngine.peekLineAt(
                                        doc = state.lyricsDoc,
                                        previewSec = previewSec,
                                        userOffsetSec = state.lyricsOffsetSec,
                                        layerMode = state.lyricsLayerMode,
                                    )
                                },
                                preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                            )
                        }

                        // 5 Transport Controls (`Shuffle`, `Prev`, `Play Hero`, `Next`, `Repeat`)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiquidButton(
                                onClick = actions.onToggleShuffle,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (state.isShuffle) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.Shuffle,
                                    family = fonts.faSolid,
                                    size = 14.dp,
                                    tint = if (state.isShuffle) Color.White else colors.labelSecondary,
                                )
                            }

                            LiquidButton(
                                onClick = actions.onPrevTrack,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = LiquidButtonStyle.Surface,
                                cornerRadius = 14.dp,
                                minWidth = stepButtonSize,
                                minHeight = stepButtonSize,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.BackwardStep,
                                    family = fonts.faSolid,
                                    size = 15.dp,
                                    tint = colors.labelPrimary,
                                )
                            }

                            LiquidButton(
                                onClick = actions.onTogglePlay,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = LiquidButtonStyle.Tinted,
                                tint = colors.primary,
                                cornerRadius = 19.dp,
                                minWidth = heroButtonSize,
                                minHeight = heroButtonSize,
                                contentPadding = PaddingValues(0.dp),
                                alwaysLiveBackdrop = state.effectivePerfTier == PerfTier.High,
                            ) {
                                FaIcon(
                                    glyph = if (state.isPlaying) MinkoiIcons.Pause else MinkoiIcons.Play,
                                    family = fonts.faSolid,
                                    size = 18.dp,
                                    tint = Color.White,
                                )
                            }

                            LiquidButton(
                                onClick = actions.onNextTrack,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = LiquidButtonStyle.Surface,
                                cornerRadius = 14.dp,
                                minWidth = stepButtonSize,
                                minHeight = stepButtonSize,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.ForwardStep,
                                    family = fonts.faSolid,
                                    size = 15.dp,
                                    tint = colors.labelPrimary,
                                )
                            }

                            val repeatActive = state.repeatMode != "none"
                            LiquidButton(
                                onClick = actions.onCycleRepeat,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (repeatActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                minWidth = 40.dp,
                                minHeight = 40.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                if (state.repeatMode == "one") {
                                    RepeatOneBadge(tint = Color.White)
                                } else {
                                    FaIcon(
                                        glyph = MinkoiIcons.Repeat,
                                        family = fonts.faSolid,
                                        size = 14.dp,
                                        tint = if (repeatActive) Color.White else colors.labelSecondary,
                                    )
                                }
                            }
                        }

                        // Integrated Volume Capsule Dock
                        val effectiveVol = if (state.isMuted) 0 else state.volumePercent.coerceIn(0, 100)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(capsuleShape)
                                .background(colors.secondaryButton, capsuleShape)
                                .border(0.75.dp, colors.divider, capsuleShape)
                                .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val muteGlyph = when {
                                state.isMuted || effectiveVol == 0 -> MinkoiIcons.VolumeXmark
                                effectiveVol < 40 -> MinkoiIcons.VolumeLow
                                else -> MinkoiIcons.VolumeHigh
                            }
                            LiquidButton(
                                onClick = actions.onToggleMute,
                                backdrop = cardBackdrop,
                                isDark = state.isDark,
                                style = if (state.isMuted || effectiveVol == 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                                tint = colors.primary,
                                minWidth = 34.dp,
                                minHeight = 34.dp,
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                FaIcon(
                                    glyph = muteGlyph,
                                    family = fonts.faSolid,
                                    size = 13.5.dp,
                                    tint = if (state.isMuted || effectiveVol == 0) Color.White else colors.labelPrimary,
                                )
                            }

                            LiquidSlider(
                                value = { sanitizeFiniteFloat(effectiveVol.toFloat(), 0f, 100f, 0f) },
                                onValueChange = { raw ->
                                    actions.onVolumeChange(
                                        sanitizeFiniteFloat(raw, 0f, 100f, effectiveVol.toFloat()).roundToInt().coerceIn(0, 100),
                                    )
                                },
                                valueRange = 0f..100f,
                                visibilityThreshold = 0.5f,
                                backdrop = cardBackdrop,
                                accentColor = colors.primary,
                                isDark = state.isDark,
                                trackHeight = 5.5.dp,
                                thumbWidth = 32.dp,
                                thumbHeight = 18.dp,
                                modifier = Modifier.weight(1f),
                                preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
                            )

                            Text(
                                text = "${effectiveVol}%",
                                color = colors.labelTertiary,
                                fontFamily = fonts.mono,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.width(34.dp),
                                textAlign = TextAlign.End,
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

                    // D. Responsive 2-Col (1-Col `< 360dp`) Waifu & Theme Collection Grid
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FaIcon(
                                    glyph = MinkoiIcons.Sparkles,
                                    family = fonts.faSolid,
                                    size = 11.dp,
                                    tint = colors.accentInk,
                                )
                                Text(
                                    text = "WAIFU & THEME COLLECTION",
                                    color = colors.accentInk,
                                    fontFamily = fonts.mono,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp,
                                )
                            }
                            Text(
                                text = "8 PERSONAS",
                                color = colors.labelTertiary,
                                fontFamily = fonts.mono,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = 0.8.sp,
                            )
                        }

                        val slots: List<MinkoiPersona?> = remember { MinkoiCatalog.personas + listOf(null) }
                        val onHaptic = if (state.hapticEnabled) actions.onTriggerHaptic else null
                        slots.chunked(waifuColumns).forEach { rowSlots ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowSlots.forEach { slot ->
                                    if (slot != null) {
                                        WaifuPersonaCard(
                                            persona = slot,
                                            avatarBitmap = state.avatarBitmaps[slot.avatarPath],
                                            isSelected = slot.key == state.currentPersona.key,
                                            onHaptic = onHaptic,
                                            onClick = { actions.onSelectPersona(slot.key) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else {
                                        NewPersonaPlaceholderCard(
                                            onClick = actions.onAddNewPersonaClick,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // E. Dismissible background-playback optimization notice
                    BackgroundPlaybackNoticeBanner(
                        visible = !state.iqooNoticeDismissed,
                        onDismiss = actions.onDismissIqooNotice,
                    )

                    // F. Editorial Footer Credits
                    MinkoiFooter()
                }

                // Bottom breathing room so floating `#zen-fab` never obscures footer credits
                Spacer(Modifier.height(72.dp))
            }
        }

        // 3. Dedicated Mobile Floating Bottom-Right `#zen-fab` (`LiquidButton`, live backdrop)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 18.dp)
                .graphicsLayer {
                    val morph = computeZenMorphState(latestZenProgress())
                    alpha = morph.cardAlpha
                    scaleX = morph.cardScale
                    scaleY = morph.cardScale
                    translationY = morph.cardTranslateYDp.dp.toPx()
                },
        ) {
            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Tinted,
                tint = colors.primary,
                cornerRadius = 18.dp,
                minWidth = 52.dp,
                minHeight = 52.dp,
                contentPadding = PaddingValues(0.dp),
                alwaysLiveBackdrop = state.effectivePerfTier == PerfTier.High,
                enabled = !isZenScrollLocked,
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Expand,
                    family = fonts.faSolid,
                    size = 17.dp,
                    tint = Color.White,
                )
            }
        }
    }
}
