package dev.minkoi.app.ui.desktop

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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import dev.minkoi.app.ui.shared.SeekTimeKind
import dev.minkoi.app.ui.shared.SeekTimeText
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidCategoryNavBar
import dev.minkoi.app.liquid.LiquidSlider
import dev.minkoi.app.miuix.AnchorBoundsPx
import dev.minkoi.app.miuix.MinkoiOverlayId
import dev.minkoi.app.miuix.OverlayCoordinator
import dev.minkoi.app.ui.shared.AudioErrorAlertBanner
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.BackgroundPlaybackNoticeBanner
import dev.minkoi.app.ui.shared.MinkoiFooter
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import dev.minkoi.app.ui.shared.VolumeRow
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

private class AnchorBoundsCache {
    var value: AnchorBoundsPx? = null
}

@Composable
private fun Modifier.registerOverlayAnchor(
    key: String,
    overlayCoordinator: OverlayCoordinator,
): Modifier {
    val cache = remember(key) { AnchorBoundsCache() }
    val latestCoordinator by rememberUpdatedState(overlayCoordinator)
    return this.onGloballyPositioned { coords ->
        val rect = coords.boundsInRoot()
        val bounds = AnchorBoundsPx(rect.left, rect.top, rect.right, rect.bottom)
        if (bounds.width > 0f && bounds.height > 0f && cache.value != bounds) {
            cache.value = bounds
            latestCoordinator.registerAnchor(key, bounds)
        }
    }
}

/**
 * Dedicated MINKOI 5.5 Desktop Studio Shell (`>= 861dp`):
 * - Pure COUI 17 `DesktopHeader` & `#main-card` (`CouiMaterialBlur`, `CouiSquircleShape`,
 *   `couiOverScrollVertical`, `couiRubberSheetStretch(enabled = { scrollState.maxValue == 0 })`,
 *   and 3×3 `WaifuPersonaCard` collection grid).
 * - Pure AndroidLiquidGlass `#audio-category-nav`, `LiquidButton`s (resting `alwaysLiveBackdrop = false`,
 *   Hero Play `alwaysLiveBackdrop = true`), Seek `LiquidSlider` with hover-without-click lyric preview,
 *   and integrated Volume `LiquidSlider`.
 * - Registers root [AnchorBoundsPx] into [overlayCoordinator] for all 6 non-blocking Desktop popovers
 *   (`"more"`, `"sleep"`, `"eq"`, `"lyrics"`, `"playlist"`, `"avatarStage"`, `"vizBtn"`).
 * - Reads [zenProgress] strictly inside `graphicsLayer` (`computeZenMorphState`) for ZERO per-frame
 *   recompositions during the Zen spring morph.
 * - Pinned interactive right-edge [DesktopScrollbar].
 */
@Composable
fun MinkoiDesktopLayout(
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
    val cardRadius = 30.dp
    val cardShape = remember { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
    val cardBlur = remember(state.isDark) { CouiMaterialBlurDefaults.card(state.isDark) }
    val latestZenProgress by rememberUpdatedState(zenProgress)
    val visibilityEpoch = rememberDocumentVisibilityEpoch()
    val isPageVisible = remember(visibilityEpoch, isDocumentHidden) { !isDocumentHidden() }
    val headerScrollThreshold = with(LocalDensity.current) { 12.dp.roundToPx() }
    val isHeaderScrolled by remember(scrollState, headerScrollThreshold) {
        derivedStateOf { scrollState.value > headerScrollThreshold }
    }

    // Recompose at most once on Zen threshold crossings — zero per-frame recompositions during spring morph.
    val isZenScrollLocked by remember {
        derivedStateOf { latestZenProgress() > 0.05f }
    }
    val isCardVisible by remember {
        derivedStateOf { latestZenProgress() < 0.56f }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .couiOverScrollVertical()
                .couiRubberSheetStretch(
                    enabled = { scrollState.maxValue == 0 && latestZenProgress() < 0.02f },
                )
                .verticalScroll(scrollState, overscrollEffect = null, enabled = !isZenScrollLocked)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1040.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 1. Global Luxury Brand Header (pure COUI 17)
                DesktopHeader(
                    state = state,
                    actions = actions,
                    stageBackdrop = stageBackdrop,
                    onMorePositioned = { overlayCoordinator.registerAnchor("more", it) },
                    onMoreClick = actions.onToggleMore,
                    isMoreOpen = overlayCoordinator.isOpen(MinkoiOverlayId.More),
                    isPulseActive = isCardVisible && isPageVisible,
                    isScrolled = isHeaderScrolled,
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
                        isReducedMotion = state.isReducedMotion,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                // 2. Main Editorial 2-Column Bento Card (pure COUI 17)
                Box(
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
                            edgeRefraction = 12.dp,
                            elasticStretch = if (state.isReducedMotion) 0.dp else 20.dp,
                        ),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        DesktopLeftColumn(
                            state = state,
                            actions = actions,
                            reactivityStore = reactivityStore,
                            mediaBridge = mediaBridge,
                            overlayCoordinator = overlayCoordinator,
                            cardBackdrop = cardBackdrop,
                            isCardVisible = isCardVisible,
                            modifier = Modifier
                                .width(352.dp)
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                        )

                        // Soft Vertical Gradient Column Divider
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(690.dp)
                                .align(Alignment.CenterVertically)
                                .background(
                                    Brush.verticalGradient(
                                        colorStops = arrayOf(
                                            0.0f to Color.Transparent,
                                            0.16f to colors.divider,
                                            0.84f to colors.divider,
                                            1.0f to Color.Transparent,
                                        ),
                                    ),
                                ),
                        )

                        DesktopRightColumn(
                            state = state,
                            actions = actions,
                            reactivityStore = reactivityStore,
                            overlayCoordinator = overlayCoordinator,
                            cardBackdrop = cardBackdrop,
                            isCardVisible = isCardVisible,
                            isDocumentHidden = isDocumentHidden,
                            isPageVisible = isPageVisible,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 26.dp, vertical = 20.dp),
                            playbackClock = playbackClock,
                        )
                    }
                }
            }
        }

        // 3. Pinned Interactive Right-Edge Desktop Vertical Scrollbar
        DesktopScrollbar(
            scrollState = scrollState,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .graphicsLayer {
                    alpha = computeZenMorphState(latestZenProgress()).cardAlpha
                },
        )
    }
}

@Composable
private fun DesktopLeftColumn(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    reactivityStore: AudioReactivityStore,
    mediaBridge: MinkoiMediaBridge,
    overlayCoordinator: OverlayCoordinator,
    cardBackdrop: Backdrop,
    isCardVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val handleShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
    val bioShape = remember { CouiSquircleShape(18.dp, CouiSquircleDefaults.Weight) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Live 4-Mode Soundstage Visualizer + Pop-out Chibi Stage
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
            isMobile = false,
            onAvatarClick = actions.onCycleAvatarPersona,
            onOpenVisualizerMenu = { overlayCoordinator.toggle(MinkoiOverlayId.Visualizer) },
            onStagePositioned = { overlayCoordinator.registerAnchor("avatarStage", it) },
            onVizButtonPositioned = { overlayCoordinator.registerAnchor("vizBtn", it) },
            isVisible = isCardVisible,
            personaKey = state.currentPersona.key,
            haloRayCount = PerfTierConfig.forTier(state.effectivePerfTier).haloRayCount,
            isReducedMotion = state.isReducedMotion,
        )

        // Creator Identity Header (`MinKoi ✓`, `@minkoi`, Role · Title)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "MinKoi",
                    color = colors.labelPrimary,
                    fontFamily = fonts.display,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp,
                )
                VerifiedCheckBadge(size = 19.dp)
            }

            Box(
                modifier = Modifier
                    .clip(handleShape)
                    .background(colors.secondaryButton, handleShape)
                    .border(0.75.dp, colors.divider, handleShape)
                    .padding(horizontal = 11.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "@minkoi",
                    color = colors.labelSecondary,
                    fontFamily = fonts.mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            val tagline = "${state.currentPersona.role.uppercase()} · ${state.currentPersona.title.uppercase()}"
            Text(
                text = tagline,
                color = colors.accentInk,
                fontFamily = pickTextFont(tagline, fonts.mono, fonts.jp),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.85.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
            )
        }

        // Exact MINKOI 5.5 Editorial Bio Pill (`☺` replaced by FaIcon per Zero-Tofu Gate)
        val bioText = "Tuturu tôi chỉ muốn bình yên"
        Box(
            modifier = Modifier
                .clip(bioShape)
                .background(colors.cardInnerSurface, bioShape)
                .border(0.85.dp, colors.divider, bioShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bioText,
                    color = colors.labelSecondary,
                    fontFamily = pickTextFont(bioText, fonts.sans, fonts.jp),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                )
                FaIcon(
                    glyph = MinkoiIcons.FaceSmile,
                    family = fonts.faRegular,
                    size = 12.dp,
                    tint = colors.labelSecondary,
                )
            }
        }

        Spacer(Modifier.height(2.dp))

        // 2-Col Social Destination Pills (Discord + GitHub row 1, full-width TikTok row 2, WITH external ↗ arrows)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MinkoiCatalog.socialLinks.take(2).forEach { link ->
                DesktopSocialLiquidButton(
                    name = link.name,
                    brandGlyph = if (link.key == "discord") MinkoiIcons.Discord else MinkoiIcons.GitHub,
                    backdrop = cardBackdrop,
                    onClick = { actions.onOpenExternalUrl(link.url) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        MinkoiCatalog.socialLinks.getOrNull(2)?.let { tiktok ->
            DesktopSocialLiquidButton(
                name = tiktok.name,
                brandGlyph = MinkoiIcons.TikTok,
                backdrop = cardBackdrop,
                onClick = { actions.onOpenExternalUrl(tiktok.url) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DesktopSocialLiquidButton(
    name: String,
    brandGlyph: String,
    backdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    LiquidButton(
        onClick = onClick,
        backdrop = backdrop,
        isDark = colors.isDark,
        style = LiquidButtonStyle.Surface,
        cornerRadius = 15.dp,
        minHeight = 42.dp,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 9.dp),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FaIcon(
                    glyph = brandGlyph,
                    family = fonts.faBrands,
                    size = 14.5.dp,
                    tint = colors.labelPrimary,
                )
                Text(
                    text = name,
                    color = colors.labelPrimary,
                    fontFamily = fonts.sans,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            FaIcon(
                glyph = MinkoiIcons.ArrowUpRightFromSquare,
                family = fonts.faSolid,
                size = 10.5.dp,
                tint = colors.labelTertiary,
            )
        }
    }
}

@Composable
private fun DesktopRightColumn(
    state: MinkoiUiState,
    actions: MinkoiUiActions,
    reactivityStore: AudioReactivityStore,
    overlayCoordinator: OverlayCoordinator,
    cardBackdrop: Backdrop,
    isCardVisible: Boolean,
    isDocumentHidden: () -> Boolean,
    isPageVisible: Boolean,
    modifier: Modifier = Modifier,
    playbackClock: PlaybackClockState? = null,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val curSpeed = MinkoiCatalog.speedPresets.getOrElse(state.speedIndex) { MinkoiCatalog.speedPresets[2] }
    val capsuleShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }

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

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. STUDIO AUDIO SUITE Header Row (Direct 1-Click `1.0X` Speed Pill + Track Counter)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "STUDIO AUDIO SUITE",
                color = colors.accentInk,
                fontFamily = fonts.mono,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.0.sp,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val speedActive = curSpeed.rate != 1.0f
                LiquidButton(
                    onClick = actions.onCycleSpeed,
                    backdrop = cardBackdrop,
                    isDark = state.isDark,
                    style = if (speedActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    minHeight = 30.dp,
                    contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                ) {
                    FaIcon(
                        glyph = MinkoiIcons.Bolt,
                        family = fonts.faSolid,
                        size = 10.5.dp,
                        tint = if (speedActive) Color.White else colors.labelSecondary,
                    )
                    Text(
                        text = curSpeed.label.uppercase(),
                        color = if (speedActive) Color.White else colors.labelPrimary,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(capsuleShape)
                        .background(colors.secondaryButton, capsuleShape)
                        .border(0.75.dp, colors.divider, capsuleShape)
                        .padding(horizontal = 11.dp, vertical = 5.5.dp),
                ) {
                    Text(
                        text = "${state.trackIndexDisplay} / ${state.totalTracksCount}",
                        color = colors.labelSecondary,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 2. `#audio-category-nav` — Pure AndroidLiquidGlass Sliding Category Bar
        LiquidCategoryNavBar(
            tabs = categoryTabs,
            selectedId = state.activeFilter,
            onSelect = actions.onSelectFilter,
            backdrop = cardBackdrop,
            accentColor = colors.primary,
            isDark = state.isDark,
            preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
        )

        // 3. `.now-playing-stage` — Vinyl Platter + Track Metadata + Favorite Heart + 12-Bar Live EQ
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
            activeFilter = state.activeFilter,
        )

        // 4. 4 Track Utility Buttons (`Sleep` · `EQ` · `Lyrics` · `Playlist`) -> Non-Blocking Anchored Popovers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val sleepActive = state.sleepMode != "off" || overlayCoordinator.isOpen(MinkoiOverlayId.Sleep)
            LiquidButton(
                onClick = { overlayCoordinator.toggle(MinkoiOverlayId.Sleep) },
                backdrop = cardBackdrop,
                isDark = state.isDark,
                style = if (sleepActive) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.registerOverlayAnchor("sleep", overlayCoordinator),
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
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.registerOverlayAnchor("eq", overlayCoordinator),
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
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.registerOverlayAnchor("lyrics", overlayCoordinator),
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
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.registerOverlayAnchor("playlist", overlayCoordinator),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.ListUl,
                    family = fonts.faSolid,
                    size = 15.dp,
                    tint = if (playlistOpen) Color.White else colors.labelPrimary,
                )
            }
        }

        // 5. Dual-Sided Time Display (Clickable Remaining Time Toggle) + Hover-Lyric-Preview Seek LiquidSlider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SeekTimeText(
                    kind = SeekTimeKind.Current,
                    fallbackCurrentTime = state.currentTime,
                    fallbackDurationSec = effectiveDurationSec,
                    playbackClock = playbackClock,
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                val timeToggleInteraction = remember { MutableInteractionSource() }
                SeekTimeText(
                    kind = if (state.isRemainingTimeMode) SeekTimeKind.Remaining else SeekTimeKind.Duration,
                    fallbackCurrentTime = state.currentTime,
                    fallbackDurationSec = effectiveDurationSec,
                    playbackClock = playbackClock,
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(
                            interactionSource = timeToggleInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = actions.onToggleRemainingTime,
                        ),
                )
            }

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

        // 6. 5 Transport Controls (`Shuffle`, `Prev`, `58dp` Play Hero with alwaysLiveBackdrop = true, `Next`, `Repeat`)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = actions.onToggleShuffle,
                backdrop = cardBackdrop,
                isDark = state.isDark,
                style = if (state.isShuffle) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                minWidth = 42.dp,
                minHeight = 42.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.Shuffle,
                    family = fonts.faSolid,
                    size = 14.5.dp,
                    tint = if (state.isShuffle) Color.White else colors.labelSecondary,
                )
            }

            LiquidButton(
                onClick = actions.onPrevTrack,
                backdrop = cardBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.BackwardStep,
                    family = fonts.faSolid,
                    size = 16.dp,
                    tint = colors.labelPrimary,
                )
            }

            LiquidButton(
                onClick = actions.onTogglePlay,
                backdrop = cardBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Tinted,
                tint = colors.primary,
                cornerRadius = 20.dp,
                minWidth = 58.dp,
                minHeight = 58.dp,
                contentPadding = PaddingValues(0.dp),
                alwaysLiveBackdrop = state.effectivePerfTier == PerfTier.High,
                pulseRim = state.isPlaying && isCardVisible && isPageVisible && !state.isReducedMotion,
            ) {
                FaIcon(
                    glyph = if (state.isPlaying) MinkoiIcons.Pause else MinkoiIcons.Play,
                    family = fonts.faSolid,
                    size = 19.dp,
                    tint = Color.White,
                )
            }

            LiquidButton(
                onClick = actions.onNextTrack,
                backdrop = cardBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = MinkoiIcons.ForwardStep,
                    family = fonts.faSolid,
                    size = 16.dp,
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
                minWidth = 42.dp,
                minHeight = 42.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                if (state.repeatMode == "one") {
                    RepeatOneBadge(tint = Color.White)
                } else {
                    FaIcon(
                        glyph = MinkoiIcons.Repeat,
                        family = fonts.faSolid,
                        size = 14.5.dp,
                        tint = if (repeatActive) Color.White else colors.labelSecondary,
                    )
                }
            }
        }

        // 7. Integrated Volume Capsule Dock
        VolumeRow(
            volume = state.volumePercent,
            muted = state.isMuted,
            modifier = Modifier
                .fillMaxWidth()
                .clip(capsuleShape)
                .background(colors.secondaryButton, capsuleShape)
                .border(0.75.dp, colors.divider, capsuleShape)
                .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
            spacing = 10.dp,
        ) { effectiveVol ->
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
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                FaIcon(
                    glyph = muteGlyph,
                    family = fonts.faSolid,
                    size = 14.dp,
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
                thumbWidth = 34.dp,
                thumbHeight = 19.dp,
                modifier = Modifier.weight(1f),
                preferLightRestingGlass = state.effectivePerfTier == PerfTier.Smooth,
            )

            Text(
                text = "${effectiveVol}%",
                color = colors.labelTertiary,
                fontFamily = fonts.mono,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(36.dp),
                textAlign = TextAlign.End,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

        // 8. 3×3 `WAIFU & THEME COLLECTION` Grid — 100% Pure COUI Squircle Cards
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
                        size = 11.5.dp,
                        tint = colors.accentInk,
                    )
                    Text(
                        text = "WAIFU & THEME COLLECTION",
                        color = colors.accentInk,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp,
                    )
                }
                Text(
                    text = "${MinkoiCatalog.personas.size} PERSONAS · CLICK TO EQUIP",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                )
            }

            val slots: List<MinkoiPersona?> = remember { MinkoiCatalog.personas + listOf(null) }
            val onHaptic = if (state.hapticEnabled) actions.onTriggerHaptic else null
            val warmupBanner by rememberUpdatedState(actions.onPersonaHoverWarmup)
            slots.chunked(3).forEach { rowSlots ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    rowSlots.forEach { slot ->
                        if (slot != null) {
                            WaifuPersonaCard(
                                persona = slot,
                                avatarBitmap = state.avatarBitmaps[slot.avatarPath],
                                isSelected = slot.key == state.currentPersona.key,
                                movingHighlight = !state.isReducedMotion,
                                onHaptic = onHaptic,
                                onClick = { actions.onSelectPersona(slot.key) },
                                modifier = Modifier.weight(1f).pointerInput(slot.key) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            if (event.changes.any { it.type == PointerType.Mouse }) {
                                                when (event.type) {
                                                    PointerEventType.Enter -> warmupBanner(slot.key, true)
                                                    PointerEventType.Exit, PointerEventType.Scroll -> warmupBanner(slot.key, false)
                                                }
                                            }
                                        }
                                    }
                                },
                            )
                        } else {
                            NewPersonaPlaceholderCard(
                                onClick = actions.onAddNewPersonaClick,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(3 - rowSlots.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        // 9. Dismissible background-playback optimization notice
        BackgroundPlaybackNoticeBanner(
            visible = !state.iqooNoticeDismissed,
            onDismiss = actions.onDismissIqooNotice,
            isReducedMotion = state.isReducedMotion,
        )

        // 10. Editorial Footer Credits
        MinkoiFooter()
    }
}
