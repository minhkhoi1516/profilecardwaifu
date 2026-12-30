package dev.minkoi.app.ui.zen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastCoerceAtMost
import androidx.compose.ui.util.lerp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.couiElasticGlass
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiTouchMotion
import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.ZenBreathingPhase
import dev.minkoi.app.effects.rememberDocumentVisibilityEpoch
import dev.minkoi.app.liquid.DampedDragAnimation
import dev.minkoi.app.liquid.InteractiveHighlight
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidSlider
import dev.minkoi.app.liquid.shouldUseLiveLiquidLens
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.TimedLyricFill
import dev.minkoi.app.ui.shared.pickTextFont
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.anim.folmeSpring
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Exact 3-phase spatial morph parameters shared across main card, brand header,
 * live banner stage, and Zen mini dock (ported verbatim from MINKOI 5.5 `js/features.js:175-205`).
 */
@Immutable
data class ZenMorphState(
    val cardAlpha: Float,
    val cardTranslateYDp: Float,
    val cardScale: Float,
    val headerAlpha: Float,
    val headerTranslateYDp: Float,
    val headerScale: Float,
    val bannerScale: Float,
    val dockAlpha: Float,
    val dockTranslateYDp: Float,
    val dockScale: Float,
)

private fun easeOutQuad(t: Float): Float = t * (2f - t)

/**
 * Computes MINKOI 5.5's exact 3-phase Player <-> Zen spatial choreography for spring progress [f] in `[0, 1]`:
 * - Phase 1 (`0.00 -> 0.56`): card & header fade out (`easeOutQuad`) while sliding and subtly scaling.
 * - Phase 2 (`0.32 -> 1.00`): Zen dock rises from `+18dp` and scales `0.94 -> 1.0` with `easeOutQuad` alpha.
 * - Continuous (`0.00 -> 1.00`): wallpaper banner eases smoothly into `1.018x` ambient drift handoff.
 */
fun computeZenMorphState(f: Float): ZenMorphState {
    val clamped = if (f.isNaN()) 0f else f.coerceIn(0f, 1f)
    val cardFade = easeOutQuad(1f - (clamped / 0.56f).coerceIn(0f, 1f))
    val dockProgress = ((clamped - 0.32f) / 0.68f).coerceIn(0f, 1f)
    val dockAlpha = easeOutQuad(dockProgress)
    return ZenMorphState(
        cardAlpha = cardFade,
        cardTranslateYDp = 18f * clamped,
        cardScale = 1f - 0.034f * clamped,
        headerAlpha = cardFade,
        headerTranslateYDp = -12f * clamped,
        headerScale = 1f - 0.014f * clamped,
        bannerScale = 1f + 0.018f * clamped,
        dockAlpha = dockAlpha,
        dockTranslateYDp = (1f - dockProgress) * 18f,
        dockScale = 0.94f + 0.06f * dockProgress,
    )
}

/**
 * 100% Pure AndroidLiquidGlass Zen Mode Overlay + Borderless [ZenInkText] Lyrics:
 * - Unmounts completely (zero UI nodes, zero hit-testing, zero GPU cost) when `!isZenMode && zenProgress() <= 0.005f`.
 * - Reads `zenProgress()`, `progressFraction()`, and `currentTimeMs()` inside `graphicsLayer` / `Canvas` / `derivedStateOf`
 *   to achieve zero per-frame root recompositions.
 * - [ZenInkText] renders **borderless glyphs + crisp outline stroke + soft drop shadow** directly over the anime wallpaper:
 *   ZERO blur box, ZERO translucent pill, ZERO dark background rectangle, ZERO border card!
 * - `#zen-mini-dock` and all dock controls are 100% pure AndroidLiquidGlass (`drawBackdrop(vibrancy + blur + lens)`,
 *   `LiquidButton(..., alwaysLiveBackdrop = true)`, and interactive `tanh` fluid drag swell via [InteractiveHighlight]).
 */
@Composable
fun ZenModeOverlay(
    zenProgress: () -> Float,
    isZenMode: Boolean,
    isMobile: Boolean,
    track: MinkoiTrack,
    persona: MinkoiPersona,
    isPlaying: Boolean,
    progressFraction: () -> Float,
    lyricsDoc: LyricsDocument?,
    currentTimeMs: () -> Long,
    userOffsetSec: Float,
    layerMode: LyricsLayerMode,
    showZenLyrics: Boolean,
    stageBackdrop: Backdrop,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
    rotateBanners: Boolean = true,
    onToggleRotateBanners: () -> Unit = {},
    isDocumentHidden: () -> Boolean = { false },
    modifier: Modifier = Modifier,
    isDark: Boolean = true,
    effectiveTier: PerfTier = PerfTier.High,
    wallpaperInkSample: WallpaperInkSample = WallpaperInkSample.DefaultDarkScene,
    zenColorPreset: ZenLyricColorPreset = ZenLyricColorPreset.Auto,
    zenCustomHex: Long = 0xFFC084FCL,
    zenLayerHarmony: ZenLyricLayerHarmony = ZenLyricLayerHarmony.Unified,
    lyricPercent: Int = 100,
    onCommitLyricPercent: (Int) -> Unit = {},
    estimateLyricGaps: Boolean = false,
    onToggleEstimateLyricGaps: () -> Unit = {},
    paletteOpen: () -> Boolean = { false },
    onToggleZenPalette: () -> Unit = {},
    onCloseZenPalette: () -> Unit = {},
    onSelectZenColorPreset: (ZenLyricColorPreset) -> Unit = {},
    onSelectZenCustomHex: (Long) -> Unit = {},
    onToggleZenLayerHarmony: () -> Unit = {},
    alwaysLiveDockBackdrop: Boolean = true,
    isReducedMotion: Boolean = false,
) {
    val latestZenProgress by rememberUpdatedState(zenProgress)
    val isMounted by remember(isZenMode) {
        derivedStateOf { isZenMode || latestZenProgress() > 0.005f }
    }
    if (!isMounted) return

    val isDockVisible by remember {
        derivedStateOf { latestZenProgress() > 0.32f }
    }

    val fonts = CouiTheme.fonts
    val personaAccent = remember(persona.accentHex) { Color(persona.accentHex) }
    val personaAccentSecondary = remember(persona.accentSecondaryHex) { Color(persona.accentSecondaryHex) }
    val lyricAccent = Color(persona.zenLyricAccentHex)
    val lyricSecondary = Color(persona.zenLyricSecondaryHex)
    val resolvedZenColors = remember(
        zenColorPreset, zenCustomHex, zenLayerHarmony, lyricAccent, lyricSecondary, wallpaperInkSample,
    ) {
        resolveZenLyricColors(
            preset = zenColorPreset,
            customHex = zenCustomHex,
            harmony = zenLayerHarmony,
            personaAccent = lyricAccent,
            sample = wallpaperInkSample,
            personaAccentSecondary = lyricSecondary,
        )
    }
    val backdropDismissInteraction = remember { MutableInteractionSource() }
    val hintInteraction = remember { MutableInteractionSource() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isZenMode) {
                    Modifier.clickable(
                        interactionSource = backdropDismissInteraction,
                        indication = null,
                        onClick = { if (paletteOpen()) onCloseZenPalette() else onExitZen() },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // Scale continuously across phones, tablets and large displays. Limit the
        // influence of width in landscape, where the dock also needs room.
        val usableWidth = minOf(maxWidth.value, maxHeight.value * 1.8f)
        // Preview locally during a drag; only commit to storage on release.
        val isZenPaletteOpen = paletteOpen()
        var previewPercent by remember(lyricPercent, isZenPaletteOpen) { mutableStateOf(lyricPercent) }
        val baseSp = (17f + usableWidth * .009f).coerceIn(20f, 40f) * (previewPercent / 100f)
        val bandWidth = minOf(maxWidth, maxOf(640.dp, (baseSp * 33f).dp))
        val compact = maxHeight < 480.dp

        // 1. Top Floating Pure AndroidLiquidGlass Exit Hint Pill (`.zen-hint-toast`)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 20.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = if (isMobile) 320.dp else 520.dp)
                .graphicsLayer {
                    val morph = computeZenMorphState(latestZenProgress())
                    alpha = morph.dockAlpha
                    translationY = -morph.dockTranslateYDp.dp.toPx()
                    scaleX = morph.dockScale
                    scaleY = morph.dockScale
                }
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(
                    interactionSource = hintInteraction,
                    indication = null,
                    onClick = onExitZen,
                )
                .couiMaterialBlur(
                    backdrop = stageBackdrop,
                    style = CouiMaterialBlurDefaults.zenHint(isDark),
                    shape = Capsule(),
                    cornerRadius = CouiSquircleDefaults.FullRadius,
                    edgeRefraction = 7.dp,
                    elasticStretch = if (isReducedMotion) 0.dp else 10.dp,
                )
                .clip(Capsule())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FaIcon(
                glyph = MinkoiIcons.Sparkles,
                family = fonts.faSolid,
                size = 12.dp,
                tint = CouiTheme.colors.accentInk,
            )
            Text(
                text = "Nhấn phím Z, Esc hoặc chạm bất kỳ đâu để quay lại",
                color = CouiMaterialBlurDefaults.zenHintTextColor(isDark),
                fontFamily = fonts.sans,
                fontSize = if (isMobile) 11.sp else 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }

        // 2. Bottom Stack: PURE BORDERLESS ZEN INK LYRICS + Elastic AndroidLiquidGlass `#zen-mini-dock`
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = if (isMobile) 12.dp else 20.dp,
                    end = if (isMobile) 12.dp else 20.dp,
                    top = if (isMobile) 76.dp else 64.dp,
                    bottom = if (compact) 8.dp else if (isMobile) 18.dp else 26.dp,
                )
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 18.dp, Alignment.Bottom),
        ) {
            // Borderless Zen Ink Lyrics (ZERO background, ZERO blur box, ZERO card!)
            AnimatedVisibility(
                visible = showZenLyrics,
                modifier = Modifier.weight(1f, fill = false).graphicsLayer {
                    val morph = computeZenMorphState(latestZenProgress())
                    alpha = morph.dockAlpha
                    translationY = (morph.dockTranslateYDp * 0.6f).dp.toPx()
                },
                enter = if (isReducedMotion) EnterTransition.None else fadeIn(),
                exit = if (isReducedMotion) ExitTransition.None else fadeOut(),
            ) {
                ZenAmbientLyricsBand(
                    baseSp = baseSp,
                    bandWidth = bandWidth,
                    trackTitle = track.name,
                    lyricsDoc = lyricsDoc?.takeIf { it.trackId == track.id },
                    currentTimeMs = currentTimeMs,
                    userOffsetSec = userOffsetSec,
                    layerMode = layerMode,
                    reducedMotion = isReducedMotion,
                    dynamicInk = zenColorPreset == ZenLyricColorPreset.Auto || zenColorPreset == ZenLyricColorPreset.Duet,
                    estimateLyricGaps = estimateLyricGaps,
                    resolvedColors = resolvedZenColors,
                )
            }

            // Pure AndroidLiquidGlass Mini Dock with 3-phase morph transform
            Column(
                modifier = Modifier.graphicsLayer {
                    val morph = computeZenMorphState(latestZenProgress())
                    alpha = morph.dockAlpha
                    translationY = morph.dockTranslateYDp.dp.toPx()
                    scaleX = morph.dockScale
                    scaleY = morph.dockScale
                },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                AnimatedVisibility(
                    visible = isZenPaletteOpen,
                    modifier = Modifier.weight(1f, fill = false),
                    enter = if (isReducedMotion) EnterTransition.None else
                        expandVertically(folmeSpring(damping = .84f, response = .34f), expandFrom = Alignment.Bottom, clip = false) +
                            scaleIn(folmeSpring(damping = .8f, response = .36f), initialScale = .94f,
                                transformOrigin = TransformOrigin(.5f, 1f)) +
                            fadeIn(tween(160)),
                    exit = if (isReducedMotion) ExitTransition.None else
                        shrinkVertically(folmeSpring(damping = .94f, response = .28f), shrinkTowards = Alignment.Bottom, clip = false) +
                            scaleOut(folmeSpring(damping = .94f, response = .28f), targetScale = .94f,
                                transformOrigin = TransformOrigin(.5f, 1f)) +
                            fadeOut(tween(125)),
                ) {
                    ZenPaletteSheet(
                        stageBackdrop = stageBackdrop,
                        reducedMotion = isReducedMotion,
                        accent = lyricAccent,
                        accentSecondary = lyricSecondary,
                        sceneTint = wallpaperInkSample.sceneTint,
                        preset = zenColorPreset,
                        customHex = zenCustomHex,
                        harmony = zenLayerHarmony,
                        lyricPercent = previewPercent,
                        onPreviewPercent = { previewPercent = it },
                        onCommitPercent = {
                            previewPercent = it
                            onCommitLyricPercent(it)
                        },
                        onSelectPreset = onSelectZenColorPreset,
                        onSelectCustomHex = onSelectZenCustomHex,
                        onToggleHarmony = onToggleZenLayerHarmony,
                        estimateLyricGaps = estimateLyricGaps,
                        onToggleEstimateLyricGaps = onToggleEstimateLyricGaps,
                        onClose = onCloseZenPalette,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }
                if (isMobile) {
                    MobileZenLiquidDock(
                        stageBackdrop = stageBackdrop,
                        track = track,
                        accentPrimary = personaAccent,
                        accentSecondary = personaAccentSecondary,
                        isPlaying = isPlaying,
                        progressFraction = progressFraction,
                        showZenLyrics = showZenLyrics,
                        onPrev = onPrev,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onToggleZenLyrics = onToggleZenLyrics,
                        rotateBanners = rotateBanners,
                        onToggleRotateBanners = onToggleRotateBanners,
                        onExitZen = onExitZen,
                        isZenPaletteOpen = isZenPaletteOpen,
                        onToggleZenPalette = onToggleZenPalette,
                        alwaysLiveDockBackdrop = alwaysLiveDockBackdrop,
                        presetSwatchColor = resolvedZenColors.jpSung,
                        presetSwatchTint = resolvedZenColors.leadTint,
                    )
                } else {
                    DesktopZenLiquidDock(
                        stageBackdrop = stageBackdrop,
                        track = track,
                        accentPrimary = personaAccent,
                        accentSecondary = personaAccentSecondary,
                        isPlaying = isPlaying,
                        isDockVisible = isDockVisible,
                        isDocumentHidden = isDocumentHidden,
                        progressFraction = progressFraction,
                        showZenLyrics = showZenLyrics,
                        onPrev = onPrev,
                        onTogglePlay = onTogglePlay,
                        onNext = onNext,
                        onToggleZenLyrics = onToggleZenLyrics,
                        rotateBanners = rotateBanners,
                        onToggleRotateBanners = onToggleRotateBanners,
                        onExitZen = onExitZen,
                        isZenPaletteOpen = isZenPaletteOpen,
                        onToggleZenPalette = onToggleZenPalette,
                        alwaysLiveDockBackdrop = alwaysLiveDockBackdrop,
                        presetSwatchColor = resolvedZenColors.jpSung,
                        presetSwatchTint = resolvedZenColors.leadTint,
                    )
                }
            }
        }
    }
}

private class HeldLineHolder {
    var value: LyricLine? = null
}

/**
 * Driven by [LyricsEngine.computeZenBreathing] inside `derivedStateOf` so it only recomposes
 * when `(lineIndex, phase)` actually transitions — never per frame while `currentTimeMs` advances.
 *
 * Strictly borderless: renders ONLY [ZenInkText] glyphs floating directly over the artwork.
 */
@Composable
private fun ZenAmbientLyricsBand(
    baseSp: Float,
    bandWidth: Dp,
    trackTitle: String,
    lyricsDoc: LyricsDocument?,
    currentTimeMs: () -> Long,
    userOffsetSec: Float,
    layerMode: LyricsLayerMode,
    reducedMotion: Boolean,
    dynamicInk: Boolean = false,
    estimateLyricGaps: Boolean = false,
    resolvedColors: ZenLyricResolvedColors = resolveZenLyricColors(
        preset = ZenLyricColorPreset.Auto,
        customHex = 0xFFC084FCL,
        harmony = ZenLyricLayerHarmony.Unified,
        personaAccent = Color(0xFF38BDF8),
        sample = WallpaperInkSample.DefaultDarkScene,
    ),
) {
    val fonts = CouiTheme.fonts
    val fallback = remember(lyricsDoc, layerMode) {
        when {
            lyricsDoc == null -> null
            lyricsDoc.isInstrumental || lyricsDoc.syncLevel == LyricsSyncLevel.Instrumental -> "Bản không lời"
            lyricsDoc.syncLevel == LyricsSyncLevel.Plain -> "Lời chưa có thời gian · xem toàn bài trong Lyrics"
            lyricsDoc.syncLevel == LyricsSyncLevel.Restricted ||
                lyricsDoc.syncLevel == LyricsSyncLevel.Unavailable || lyricsDoc.lines.isEmpty() -> "Chưa có lời cho bài này"
            lyricsDoc.lines.none { line ->
                (layerMode.showJp && line.jp.isNotBlank()) ||
                    (layerMode.showRomaji && line.romaji.isNotBlank()) ||
                    (layerMode.showVi && line.vi.isNotBlank())
            } -> "Tầng lời đã chọn chưa có nội dung"
            else -> null
        }
    }
    if (fallback != null) {
        Column(
            modifier = Modifier.widthIn(max = bandWidth).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ZenInkText(trackTitle, resolvedColors.jpSung, pickTextFont(trackTitle, fonts.display, fonts.jp),
                (baseSp * .9f).sp, FontWeight.Bold, resolvedColors)
            ZenInkText(fallback, resolvedColors.viColor, fonts.sans,
                (baseSp * .8f).sp, FontWeight.Medium, resolvedColors)
        }
        return
    }
    val latestCurrentTimeMs by rememberUpdatedState(currentTimeMs)
    val docOffset = lyricsDoc?.offsetMs ?: 0L
    val userOffset = if (userOffsetSec.isFinite()) (userOffsetSec.toDouble() * 1000.0).roundToLong() else 0L
    val wordSynced = isZenWordSynced(lyricsDoc?.syncLevel)

    val breathing by remember(lyricsDoc, userOffset, estimateLyricGaps) {
        derivedStateOf {
            val doc = lyricsDoc ?: return@derivedStateOf -1 to ZenBreathingPhase.Hidden
            val effectiveMs = maxOf(0L, latestCurrentTimeMs() + docOffset + userOffset)
            val state = LyricsEngine.computeZenBreathing(doc, effectiveMs, estimateLyricGaps)
            state.lineIndex to state.phase
        }
    }

    val heldLineHolder = remember(lyricsDoc) { HeldLineHolder() }
    val (lineIndex, breathingPhase) = breathing
    val activeLine = lyricsDoc?.lines?.getOrNull(lineIndex)
    val isVisiblePhase = breathingPhase == ZenBreathingPhase.Visible ||
        breathingPhase == ZenBreathingPhase.TailHold
    val shouldShow = isVisiblePhase && activeLine != null

    val breathingAlphaState = animateFloatAsState(
        targetValue = if (shouldShow) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else if (shouldShow) 155 else 280,
            easing = FastOutSlowInEasing,
        ),
        label = "zenLyricBreathingAlpha",
    )
    val isLyricsVisible by remember(shouldShow) {
        derivedStateOf { shouldShow || breathingAlphaState.value > 0.005f }
    }
    val breathingShiftDpState = animateFloatAsState(
        targetValue = when {
            shouldShow -> 0f
            reducedMotion -> 0f
            !isLyricsVisible -> 6f
            breathingPhase == ZenBreathingPhase.BreathingOut -> -3f
            else -> 4f
        },
        animationSpec = tween(
            durationMillis = if (shouldShow) 155 else if (!isLyricsVisible) 1 else 280,
            easing = FastOutSlowInEasing,
        ),
        label = "zenLyricBreathingY",
    )

    val displayLine = if (shouldShow) activeLine else heldLineHolder.value
    SideEffect {
        if (shouldShow) {
            heldLineHolder.value = activeLine
        } else if (!isLyricsVisible) {
            heldLineHolder.value = null
        }
    }
    if (!isLyricsVisible || displayLine == null) return

    // PURE BORDERLESS CONTAINER: ZERO background, ZERO blur box, ZERO border card!
    Box(
        modifier = Modifier
            .widthIn(max = bandWidth)
            .padding(horizontal = 10.dp)
            .graphicsLayer {
                alpha = breathingAlphaState.value
                translationY = breathingShiftDpState.value.dp.toPx()
            },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = displayLine,
            transitionSpec = {
                val transition = if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    // Fade through so outgoing and incoming glyphs never sit on top of each other.
                    fadeIn(tween(175, delayMillis = 90)) togetherWith fadeOut(tween(90))
                }
                transition.using(null)
            },
            label = "zenLyricLine",
        ) { line ->
            val tintStep by remember(line, docOffset, userOffset, dynamicInk, reducedMotion) {
                derivedStateOf {
                    if (!dynamicInk || reducedMotion) return@derivedStateOf 0
                    val elapsed = (latestCurrentTimeMs() + docOffset + userOffset - line.startMs).coerceAtLeast(0L)
                    val duration = ((line.endMs ?: line.startMs + 2000L) - line.startMs).coerceIn(700L, 2500L)
                    ((elapsed.coerceAtMost(duration) * 8L) / duration).toInt()
                }
            }
            val lineInk = remember(resolvedColors, tintStep) { resolvedColors.withCueTint(tintStep) }
            val showJp = layerMode.showJp && line.jp.isNotBlank()
            val showRomaji = layerMode.showRomaji && line.romaji.isNotBlank()
            val showVi = layerMode.showVi && line.vi.isNotBlank()
            val hasAnyEnabledText = showJp || showRomaji || showVi

            Column(
                // Keep every layer reachable on long cues without displacing playback controls.
                modifier = Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showJp) {
                    ZenInkText(
                        text = line.jp,
                        color = lineInk.jpSung,
                        fontFamily = pickTextFont(line.jp, fonts.display, fonts.jp),
                        fontSize = baseSp.sp,
                        fontWeight = FontWeight.Bold,
                        ink = lineInk,
                        sweepLine = line.takeIf { wordSynced && LyricsEngine.containsJapanese(line.jp) },
                        nowMs = { latestCurrentTimeMs() + docOffset + userOffset },
                        useLeadTint = true,
                    )
                }
                if (showRomaji) {
                    ZenInkText(
                        text = line.romaji,
                        color = lineInk.romajiColor,
                        fontFamily = pickTextFont(line.romaji, fonts.sans, fonts.jp),
                        fontSize = (baseSp * if (showJp || showVi) .76f else 1f).sp,
                        fontWeight = FontWeight.SemiBold,
                        ink = lineInk,
                        sweepLine = line.takeIf { wordSynced && !LyricsEngine.containsJapanese(line.jp) },
                        nowMs = { latestCurrentTimeMs() + docOffset + userOffset },
                        useLeadTint = !showJp,
                    )
                }
                if (showVi) {
                    ZenInkText(
                        text = line.vi,
                        color = lineInk.viColor,
                        fontFamily = pickTextFont(line.vi, fonts.sans, fonts.jp),
                        fontSize = (baseSp * if (showJp) .82f else 1f).sp,
                        fontWeight = FontWeight.Medium,
                        ink = lineInk,
                    )
                }
                if (!hasAnyEnabledText) {
                    val fallbackText = line.jp.ifBlank { line.romaji }.ifBlank { line.vi }
                    if (fallbackText.isNotBlank()) {
                        ZenInkText(
                            text = fallbackText,
                            color = lineInk.jpSung,
                            fontFamily = pickTextFont(fallbackText, fonts.display, fonts.jp),
                            fontSize = baseSp.sp,
                            fontWeight = FontWeight.Bold,
                            ink = lineInk,
                            useLeadTint = true,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Exact Compose equivalent of MINKOI 5.5 `css/lyrics-trilingual.css:96-106` & `js/lyrics/zen-ink.js`:
 * `-webkit-text-stroke + paint-order: stroke fill + soft dual drop shadow`.
 *
 * CRITICAL: ZERO blur box, ZERO translucent pill, ZERO dark background rectangle, ZERO border card —
 * purely borderless glyphs + crisp outline stroke + soft drop shadow directly over the anime wallpaper.
 */
@Composable
private fun ZenInkText(
    text: String,
    color: Color,
    fontFamily: FontFamily?,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    ink: ZenLyricResolvedColors,
    sweepLine: LyricLine? = null,
    nowMs: () -> Long = { 0L },
    useLeadTint: Boolean = false,
) {
    val density = LocalDensity.current
    val strokePx = with(density) {
        // A rim sized for Japanese display text crowds the counters of small subtitles.
        minOf(ink.outlineWidthDp.dp.toPx(), fontSize.toPx() * if (ink.leadTint != null) .115f else .15f)
    }
    val strokeShadow = TextShadow(
        color = ink.groundingShadowColor,
        offset = Offset(0f, 2f),
        blurRadius = with(density) { ink.groundingShadowBlurDp.dp.toPx() },
    )
    val glow = if (ink.neonGlowBlurDp > 0f) TextShadow(
        color = ink.neonGlowColor,
        blurRadius = with(density) { ink.neonGlowBlurDp.dp.toPx() },
    ) else null
    Box(contentAlignment = Alignment.Center) {
        // Outline stroke pass behind fill (`paint-order: stroke fill`)
        Text(
            text = text,
            modifier = Modifier.clearAndSetSemantics {},
            style = TextStyle(
                color = ink.outlineColor,
                fontFamily = fontFamily,
                fontSize = fontSize,
                fontWeight = fontWeight,
                textAlign = TextAlign.Center,
                drawStyle = Stroke(width = strokePx, join = StrokeJoin.Round),
                shadow = strokeShadow,
            ),
        )
        // Crisp luminous foreground fill directly over stroke
        val baseFillStyle = TextStyle(
            color = color,
            fontFamily = fontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            textAlign = TextAlign.Center,
            shadow = glow,
        )
        val tint = ink.leadTint
        val leadBrush = if (useLeadTint && tint != null) {
            remember(color, tint) {
                Brush.horizontalGradient(0f to color, .38f to color, .60f to tint, 1f to tint)
            }
        } else null
        if (sweepLine != null) {
            TimedLyricFill(text, sweepLine, baseFillStyle, ink.jpUnsung, nowMs, sungBrush = leadBrush)
        } else {
            Text(text = text, style = if (leadBrush != null) baseFillStyle.copy(brush = leadBrush) else baseFillStyle)
        }
    }
}

/**
 * LTPO idle-parking spinning disc icon: runs `withFrameNanos` ONLY while `isPlaying && isVisible && !isDocumentHidden()`,
 * applying rotation inside `graphicsLayer` with zero Compose recompositions per frame.
 */
@Composable
private fun ZenDockDiscIcon(
    isPlaying: Boolean,
    isVisible: Boolean,
    isDocumentHidden: () -> Boolean,
    tint: Color,
) {
    val fonts = CouiTheme.fonts
    val spinDeg = remember { mutableFloatStateOf(0f) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestIsVisible by rememberUpdatedState(isVisible)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)
    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    LaunchedEffect(isPlaying, isVisible, visibilityEpoch) {
        if (!latestIsPlaying || !latestIsVisible || latestIsDocumentHidden()) return@LaunchedEffect
        var lastNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (!latestIsPlaying || !latestIsVisible || latestIsDocumentHidden()) {
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                    spinDeg.floatValue = (spinDeg.floatValue + dt * (360f / 6f)) % 360f
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = Modifier
            .size(36.dp)
            .graphicsLayer {
                rotationZ = spinDeg.floatValue
            },
        contentAlignment = Alignment.Center,
    ) {
        FaIcon(
            glyph = MinkoiIcons.CompactDisc,
            family = fonts.faSolid,
            size = 26.dp,
            tint = tint,
        )
    }
}

@Composable
private fun DesktopZenLiquidDock(
    stageBackdrop: Backdrop,
    track: MinkoiTrack,
    accentPrimary: Color,
    accentSecondary: Color,
    isPlaying: Boolean,
    isDockVisible: Boolean,
    isDocumentHidden: () -> Boolean,
    progressFraction: () -> Float,
    showZenLyrics: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
    rotateBanners: Boolean,
    onToggleRotateBanners: () -> Unit,
    isZenPaletteOpen: Boolean = false,
    onToggleZenPalette: () -> Unit = {},
    alwaysLiveDockBackdrop: Boolean = true,
    presetSwatchColor: Color = Color(0xFFFAFBFF),
    presetSwatchTint: Color? = null,
) {
    val fonts = CouiTheme.fonts
    val scope = rememberCoroutineScope()
    val dockHighlight = remember(scope) { InteractiveHighlight(animationScope = scope) }
    val dockShape = remember { Capsule() }
    val absorbTapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .widthIn(max = 580.dp)
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .then(dockHighlight.gestureModifier)
            .clickable(
                interactionSource = absorbTapInteraction,
                indication = null,
                onClick = {},
            )
            .drawBackdrop(
                backdrop = stageBackdrop,
                shape = { dockShape },
                effects = {
                    val p = dockHighlight.pressProgress
                    val hover = dockHighlight.hoverProgress
                    vibrancy()
                    blur(10.dp.toPx())
                    // Smooth tier resting dock keeps frosted blur with zero chromatic lens
                    // passes; the live optical lens promotes on hover/press (High keeps it live).
                    if (shouldUseLiveLiquidLens(
                            preferLightRestingGlass = !alwaysLiveDockBackdrop,
                            isHovered = hover.isFinite() && hover > 0.01f,
                            isPressed = p.isFinite() && p > 0.01f,
                            isDragging = false,
                            pressProgress = p,
                        )
                    ) {
                        lens(
                            refractionHeight = 20.dp.toPx() + 5.dp.toPx() * p,
                            refractionAmount = 24.dp.toPx() + 8.dp.toPx() * p,
                            chromaticAberration = true,
                        )
                    }
                },
                highlight = { Highlight.Default.copy(alpha = 0.85f + 0.15f * dockHighlight.pressProgress) },
                shadow = { Shadow(radius = 22.dp, color = Color.Black.copy(alpha = 0.42f)) },
                layerBlock = {
                    val width = size.width.coerceAtLeast(1f)
                    val height = size.height.coerceAtLeast(1f)
                    val p = dockHighlight.pressProgress
                    val swell = lerp(1f, 1.032f, p)
                    val maxOff = size.minDimension.coerceAtLeast(1f)
                    val off = dockHighlight.offset
                    translationX = maxOff * tanh(0.06f * off.x / maxOff)
                    translationY = maxOff * tanh(0.06f * off.y / maxOff)
                    val ang = atan2(off.y, off.x)
                    val maxStretch = 4.dp.toPx() / height
                    scaleX = swell +
                        maxStretch * abs(cos(ang) * off.x / size.maxDimension.coerceAtLeast(1f)) *
                        (width / height).fastCoerceAtMost(1f)
                    scaleY = swell +
                        maxStretch * abs(sin(ang) * off.y / size.maxDimension.coerceAtLeast(1f)) *
                        (height / width).fastCoerceAtMost(1f)
                },
                onDrawSurface = { drawRect(Color(0x64121622)) },
            )
            .clip(dockShape)
            .then(dockHighlight.drawModifier),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZenDockDiscIcon(
                isPlaying = isPlaying,
                isVisible = isDockVisible,
                isDocumentHidden = isDocumentHidden,
                tint = accentPrimary,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = track.name,
                    color = Color.White,
                    fontFamily = pickTextFont(track.name, fonts.display, fonts.jp),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    color = accentPrimary,
                    fontFamily = pickTextFont(track.artist, fonts.sans, fonts.jp),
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
                    accentPrimary = accentPrimary,
                    isPlaying = isPlaying,
                    showZenLyrics = showZenLyrics,
                    btnSize = 36.dp,
                    playSize = 40.dp,
                    iconSize = 15.dp,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    rotateBanners = rotateBanners,
                    onToggleRotateBanners = onToggleRotateBanners,
                    onExitZen = onExitZen,
                    isZenPaletteOpen = isZenPaletteOpen,
                    onToggleZenPalette = onToggleZenPalette,
                    alwaysLiveDockBackdrop = alwaysLiveDockBackdrop,
                    presetSwatchColor = presetSwatchColor,
                    presetSwatchTint = presetSwatchTint,
                )
            }
        }

        ZenDockProgressRail(
            progressFraction = progressFraction,
            accentPrimary = accentPrimary,
            accentSecondary = accentSecondary,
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
    accentPrimary: Color,
    accentSecondary: Color,
    isPlaying: Boolean,
    progressFraction: () -> Float,
    showZenLyrics: Boolean,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
    rotateBanners: Boolean,
    onToggleRotateBanners: () -> Unit,
    isZenPaletteOpen: Boolean = false,
    onToggleZenPalette: () -> Unit = {},
    alwaysLiveDockBackdrop: Boolean = true,
    presetSwatchColor: Color = Color(0xFFFAFBFF),
    presetSwatchTint: Color? = null,
) {
    val fonts = CouiTheme.fonts
    val dockShape = remember { RoundedCornerShape(24.dp) }
    val scope = rememberCoroutineScope()
    val dockHighlight = remember(scope) { InteractiveHighlight(animationScope = scope) }
    val absorbTapInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .widthIn(max = 366.dp)
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .then(dockHighlight.gestureModifier)
            .clickable(
                interactionSource = absorbTapInteraction,
                indication = null,
                onClick = {},
            )
            .drawBackdrop(
                backdrop = stageBackdrop,
                shape = { dockShape },
                effects = {
                    val p = dockHighlight.pressProgress
                    val hover = dockHighlight.hoverProgress
                    vibrancy()
                    blur(10.dp.toPx())
                    if (shouldUseLiveLiquidLens(
                            preferLightRestingGlass = !alwaysLiveDockBackdrop,
                            isHovered = hover.isFinite() && hover > 0.01f,
                            isPressed = p.isFinite() && p > 0.01f,
                            isDragging = false,
                            pressProgress = p,
                        )
                    ) {
                        lens(
                            refractionHeight = 16.dp.toPx() + 5.dp.toPx() * p,
                            refractionAmount = 20.dp.toPx() + 8.dp.toPx() * p,
                            chromaticAberration = true,
                        )
                    }
                },
                highlight = { Highlight.Default.copy(alpha = 0.82f + 0.16f * dockHighlight.pressProgress) },
                shadow = { Shadow(radius = 20.dp, color = Color.Black.copy(alpha = 0.44f)) },
                layerBlock = {
                    val p = dockHighlight.pressProgress
                    val swell = lerp(1f, 1.032f, p)
                    val maxOff = size.minDimension.coerceAtLeast(1f)
                    val off = dockHighlight.offset
                    translationX = maxOff * tanh(0.06f * off.x / maxOff)
                    translationY = maxOff * tanh(0.06f * off.y / maxOff)
                    scaleX = swell
                    scaleY = swell
                },
                onDrawSurface = { drawRect(Color(0x6E121622)) },
            )
            .clip(dockShape)
            .then(dockHighlight.drawModifier),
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
                    fontFamily = pickTextFont(track.name, fonts.display, fonts.jp),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = track.artist,
                    color = accentPrimary,
                    fontFamily = pickTextFont(track.artist, fonts.sans, fonts.jp),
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
                    accentPrimary = accentPrimary,
                    isPlaying = isPlaying,
                    showZenLyrics = showZenLyrics,
                    btnSize = 36.dp,
                    playSize = 46.dp,
                    iconSize = 16.dp,
                    onPrev = onPrev,
                    onTogglePlay = onTogglePlay,
                    onNext = onNext,
                    onToggleZenLyrics = onToggleZenLyrics,
                    rotateBanners = rotateBanners,
                    onToggleRotateBanners = onToggleRotateBanners,
                    onExitZen = onExitZen,
                    isZenPaletteOpen = isZenPaletteOpen,
                    onToggleZenPalette = onToggleZenPalette,
                    alwaysLiveDockBackdrop = alwaysLiveDockBackdrop,
                    presetSwatchColor = presetSwatchColor,
                    presetSwatchTint = presetSwatchTint,
                )
            }
        }

        ZenDockProgressRail(
            progressFraction = progressFraction,
            accentPrimary = accentPrimary,
            accentSecondary = accentSecondary,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 20.dp),
        )
    }
}

@Composable
private fun ZenDockControls(
    stageBackdrop: Backdrop,
    accentPrimary: Color,
    isPlaying: Boolean,
    showZenLyrics: Boolean,
    btnSize: Dp,
    playSize: Dp,
    iconSize: Dp,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onToggleZenLyrics: () -> Unit,
    onExitZen: () -> Unit,
    rotateBanners: Boolean,
    onToggleRotateBanners: () -> Unit,
    isZenPaletteOpen: Boolean = false,
    onToggleZenPalette: () -> Unit = {},
    alwaysLiveDockBackdrop: Boolean = true,
    presetSwatchColor: Color = Color(0xFFFAFBFF),
    presetSwatchTint: Color? = null,
) {
    val fonts = CouiTheme.fonts
    LiquidButton(
        onClick = onPrev,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(MinkoiIcons.BackwardStep, fonts.faSolid, size = iconSize, tint = Color.White)
    }
    LiquidButton(
        onClick = onTogglePlay,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Tinted,
        tint = accentPrimary,
        minWidth = playSize,
        minHeight = playSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(
            glyph = if (isPlaying) MinkoiIcons.Pause else MinkoiIcons.Play,
            family = fonts.faSolid,
            size = iconSize + 1.dp,
            tint = Color.White,
        )
    }
    LiquidButton(
        onClick = onNext,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(MinkoiIcons.ForwardStep, fonts.faSolid, size = iconSize, tint = Color.White)
    }
    LiquidButton(
        onClick = onToggleZenLyrics,
        backdrop = stageBackdrop,
        isDark = true,
        style = if (showZenLyrics) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
        tint = accentPrimary,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(MinkoiIcons.ClosedCaptioning, fonts.faSolid, size = iconSize, tint = Color.White)
    }
    LiquidButton(
        onClick = onToggleZenPalette,
        modifier = Modifier.semantics {
            contentDescription = "Màu và cỡ chữ Zen"
            stateDescription = if (isZenPaletteOpen) "Đang mở" else "Đang đóng"
        },
        backdrop = stageBackdrop,
        isDark = true,
        style = if (isZenPaletteOpen) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
        tint = presetSwatchColor,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        Box(
            modifier = Modifier
                .size(iconSize + 4.dp)
                .clip(CircleShape)
                .background(remember(presetSwatchColor, presetSwatchTint) {
                    presetSwatchTint?.let {
                        Brush.horizontalGradient(.0f to presetSwatchColor, .48f to presetSwatchColor, .52f to it, 1f to it)
                    } ?: SolidColor(presetSwatchColor)
                })
                .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
        )
    }
    LiquidButton(
        onClick = onToggleRotateBanners,
        modifier = Modifier.semantics {
            contentDescription = "Tự đổi hình nền"
            stateDescription = if (rotateBanners) "Bật" else "Tắt"
        },
        backdrop = stageBackdrop,
        isDark = true,
        style = if (rotateBanners) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
        tint = accentPrimary,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(MinkoiIcons.RotateLeft, fonts.faSolid, size = iconSize, tint = Color.White)
    }
    LiquidButton(
        onClick = onExitZen,
        backdrop = stageBackdrop,
        isDark = true,
        style = LiquidButtonStyle.Transparent,
        minWidth = btnSize,
        minHeight = btnSize,
        contentPadding = PaddingValues(0.dp),
        alwaysLiveBackdrop = alwaysLiveDockBackdrop,
    ) {
        FaIcon(MinkoiIcons.Compress, fonts.faSolid, size = iconSize, tint = Color.White)
    }
}

/**
 * Draws the playback progress rail inside [Canvas] so updating `progressFraction()` triggers
 * draw-only invalidation with zero Compose recompositions per tick.
 */
@Composable
private fun ZenDockProgressRail(
    progressFraction: () -> Float,
    accentPrimary: Color,
    accentSecondary: Color,
    modifier: Modifier = Modifier,
) {
    val latestProgress by rememberUpdatedState(progressFraction)
    val trackBrush = remember(accentPrimary, accentSecondary) {
        Brush.horizontalGradient(listOf(accentPrimary, accentSecondary))
    }
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp)
            .graphicsLayer(),
    ) {
        val raw = latestProgress()
        val frac = if (raw.isFinite()) raw.coerceIn(0f, 1f) else 0f
        val r = size.height * 0.5f
        val corner = CornerRadius(r, r)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.14f),
            cornerRadius = corner,
        )
        if (frac > 0.001f) {
            drawRoundRect(
                brush = trackBrush,
                size = Size(size.width * frac, size.height),
                cornerRadius = corner,
            )
        }
    }
}

private val zenFeaturedPalettes = listOf(ZenLyricColorPreset.Auto, ZenLyricColorPreset.Duet, ZenLyricColorPreset.Ivory)

@Composable
private fun ZenPaletteSheet(
    stageBackdrop: Backdrop,
    reducedMotion: Boolean,
    accent: Color,
    accentSecondary: Color,
    sceneTint: Color?,
    preset: ZenLyricColorPreset,
    customHex: Long,
    harmony: ZenLyricLayerHarmony,
    lyricPercent: Int,
    onPreviewPercent: (Int) -> Unit,
    onCommitPercent: (Int) -> Unit,
    onSelectPreset: (ZenLyricColorPreset) -> Unit,
    onSelectCustomHex: (Long) -> Unit,
    onToggleHarmony: () -> Unit,
    estimateLyricGaps: Boolean,
    onToggleEstimateLyricGaps: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts
    val text = Color(0xFFF6F7FC)
    val muted = Color(0xFFD8DCE7)
    val rim = Color.White.copy(alpha = .19f)
    val recessed = Color(0x42101725)
    val selectedFill = accent.copy(alpha = .23f)
    val selectedRim = accent.copy(alpha = .65f)
    val sheetShape = remember { CouiSquircleShape(28.dp, CouiSquircleDefaults.Weight) }
    // The lens samples a rounded rectangle; the outer clip preserves the COUI contour.
    val opticalShape = remember { RoundedCornerShape(20.dp) }
    val previewShape = remember { CouiSquircleShape(15.dp, CouiSquircleDefaults.Weight) }
    val pillShape = remember { Capsule() }
    val glassTint = remember {
        Brush.verticalGradient(listOf(Color(0x80202837), Color(0xB0121622)))
    }
    var showMore by remember { mutableStateOf(false) }
    val extraPresets = remember {
        ZenLyricColorPreset.entries.filter { it !in zenFeaturedPalettes && it != ZenLyricColorPreset.Custom }
    }
    val darkSample = remember(sceneTint) { WallpaperInkSample.DefaultDarkScene.copy(sceneTint = sceneTint) }
    val brightSample = remember(sceneTint) { WallpaperInkSample(true, 1.1f, 16f, .9f, .06f, sceneTint) }
    val preview = remember(preset, customHex, harmony, accent, accentSecondary, darkSample, brightSample) {
        listOf(darkSample, brightSample).map { sample ->
            resolveZenLyricColors(preset, customHex, harmony, accent, sample, accentSecondary)
        }
    }

    val paletteScroll = rememberScrollState()
    Column(
        modifier = modifier
            .widthIn(max = 368.dp)
            .fillMaxWidth()
            // Keep the slider under the pointer even when sample text reflows.
            .height(390.dp)
            .couiElasticGlass(
                stretch = if (reducedMotion) 0.dp else 12.dp,
                shape = sheetShape,
                pullFromControls = false,
                scroll = paletteScroll,
                material = Modifier.shadow(16.dp, sheetShape, clip = false).clip(sheetShape)
                    .drawBackdrop(
                        backdrop = stageBackdrop,
                        shape = { opticalShape },
                        effects = {
                            vibrancy()
                            blur(10.dp.toPx())
                            lens(
                                refractionHeight = 20.dp.toPx(),
                                refractionAmount = 24.dp.toPx(),
                                chromaticAberration = true,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = .85f) },
                        shadow = null,
                        onDrawSurface = { drawRect(glassTint) },
                    ),
            )
            .border(1.dp, rim, sheetShape)
            .verticalScroll(paletteScroll)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Màu và cỡ chữ Zen",
                color = text,
                fontFamily = fonts.sans,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            LiquidButton(
                onClick = onClose,
                backdrop = stageBackdrop,
                isDark = true,
                style = LiquidButtonStyle.Surface,
                minWidth = 56.dp,
                minHeight = 44.dp,
                useCouiTouchMotion = true,
                motionEnabled = !reducedMotion,
            ) {
                Text("Đóng", color = muted, fontFamily = fonts.sans, fontSize = 12.sp)
            }
        }

        ZenLyricSizeSlider(stageBackdrop, accent, lyricPercent, onPreviewPercent, onCommitPercent, reducedMotion)

        val sampleScale = lyricPercent / 100f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            for ((index, ink) in preview.withIndex()) {
                val light = index == 1
                val sampleBackground = if (light) Color(0xFFE6DED1) else Color(0xFF202837)
                val label = if (light) Color(0xFF484450) else Color(0xFFD0D3DB)
                Column(
                    modifier = Modifier.weight(1f).clip(previewShape).background(sampleBackground)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(if (light) "Nền sáng" else "Nền tối", color = label, fontFamily = fonts.sans, fontSize = 10.sp)
                    ZenInkText("ヒーローじゃないから", ink.jpSung, fonts.jp, (14 * sampleScale).sp, FontWeight.Bold, ink, useLeadTint = true)
                    ZenInkText("Hiiroo janai kara", ink.romajiColor, fonts.sans, (11 * sampleScale).sp, FontWeight.Medium, ink)
                    ZenInkText("Vì mình đâu phải anh hùng", ink.viColor, fonts.sans, (12 * sampleScale).sp, FontWeight.Medium, ink)
                }
            }
        }

        ZenPalettePresetTrack(stageBackdrop, preset, accent, text, reducedMotion, onSelectPreset)

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            LiquidButton(
                onClick = onToggleHarmony,
                backdrop = stageBackdrop,
                isDark = true,
                modifier = Modifier.weight(1f),
                style = LiquidButtonStyle.Surface,
                minHeight = 44.dp,
                useCouiTouchMotion = true,
                motionEnabled = !reducedMotion,
            ) {
                Text(harmony.labelVi, color = muted, fontFamily = fonts.sans, fontSize = 12.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            LiquidButton(
                onClick = { showMore = !showMore },
                backdrop = stageBackdrop,
                isDark = true,
                modifier = Modifier.weight(1f),
                style = LiquidButtonStyle.Surface,
                minHeight = 44.dp,
                useCouiTouchMotion = true,
                motionEnabled = !reducedMotion,
            ) {
                Text(if (showMore) "Thu gọn" else if (preset in zenFeaturedPalettes) "Màu khác"
                    else "${preset.labelVi} · Màu khác", color = muted, fontFamily = fonts.sans,
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (showMore) {
            for (options in extraPresets.chunked(3)) {
                Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (option in options) {
                        ZenPaletteSwatch(Color(option.swatchHex), option.labelVi, preset == option,
                            selectedFill = selectedFill, selectedRim = selectedRim, labelColor = muted,
                            reducedMotion = reducedMotion,
                            onClick = { onSelectPreset(option) }, modifier = Modifier.weight(1f))
                    }
                }
            }
            Text("Màu tùy chỉnh", color = muted, fontFamily = fonts.sans, fontSize = 11.sp)
            for (swatches in ZEN_CUSTOM_SWATCHES.chunked(6)) {
                Row(Modifier.fillMaxWidth().selectableGroup()) {
                    for (hex in swatches) {
                        ZenPaletteSwatch(Color(hex), "Màu #${(hex and 0xFFFFFFL).toString(16).padStart(6, '0')}",
                            preset == ZenLyricColorPreset.Custom && customHex == hex,
                            selectedFill = selectedFill, selectedRim = selectedRim, labelColor = muted,
                            reducedMotion = reducedMotion,
                            onClick = { onSelectCustomHex(hex) }, modifier = Modifier.weight(1f), showLabel = false)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp)
                    .then(if (reducedMotion) Modifier else Modifier.couiTouchMotion(interactionSource = null))
                    .clip(previewShape).background(recessed).border(1.dp, rim, previewShape)
                    .toggleable(estimateLyricGaps, role = Role.Switch, onValueChange = { onToggleEstimateLyricGaps() })
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Ẩn trong khoảng nghỉ dài", color = text, fontFamily = fonts.sans, fontSize = 12.sp)
                    Text("Ước lượng cho bài thiếu mốc kết thúc", color = muted, fontFamily = fonts.sans, fontSize = 10.sp)
                }
                Text(
                    if (estimateLyricGaps) "Bật" else "Tắt",
                    color = text,
                    fontFamily = fonts.sans,
                    fontSize = 11.sp,
                    modifier = Modifier.clip(pillShape).background(if (estimateLyricGaps) selectedFill else recessed)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun ZenLyricSizeSlider(
    backdrop: Backdrop,
    accent: Color,
    percent: Int,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit,
    reducedMotion: Boolean,
) {
    val fonts = CouiTheme.fonts
    val range = zenLyricPercentRange.first.toFloat()..zenLyricPercentRange.last.toFloat()
    fun normalize(value: Float) = if (value.isFinite()) value.roundToInt().coerceIn(zenLyricPercentRange) else 100

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Cỡ chữ", color = Color.White, fontFamily = fonts.sans, fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("$percent%", color = Color.White, fontFamily = fonts.mono, fontSize = 13.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 12.dp))
            LiquidButton(
                onClick = { onCommit(100) },
                backdrop = backdrop,
                isDark = true,
                style = if (percent == 100) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = accent,
                minHeight = 40.dp,
                motionEnabled = !reducedMotion,
                useCouiTouchMotion = true,
            ) {
                Text("Tự động", color = Color.White, fontFamily = fonts.sans, fontSize = 12.sp)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            @Composable
            fun Step(delta: Int) {
                val next = (percent + delta).coerceIn(zenLyricPercentRange)
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .semantics { contentDescription = if (delta < 0) "Giảm cỡ chữ" else "Tăng cỡ chữ" }
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(enabled = next != percent, role = Role.Button) { onCommit(next) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("A", color = Color.White.copy(alpha = if (next == percent) .45f else 1f),
                        fontFamily = fonts.sans, fontSize = if (delta < 0) 13.sp else 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            Step(-5)
            LiquidSlider(
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = "Cỡ chữ lời Zen"
                    stateDescription = "$percent%"
                    progressBarRangeInfo = ProgressBarRangeInfo(percent.toFloat(), range)
                    setProgress { raw ->
                        val next = normalize(raw)
                        if (next != percent) onCommit(next)
                        next != percent
                    }
                },
                value = { percent.toFloat() },
                onValueChange = { onPreview(normalize(it)) },
                onValueChangeFinished = { onCommit(normalize(it)) },
                valueRange = range,
                visibilityThreshold = .1f,
                backdrop = backdrop,
                accentColor = accent,
                isDark = true,
                thumbWidth = 40.dp,
                thumbHeight = 24.dp,
            )
            Step(5)
        }
    }
}

@Composable
private fun ZenPalettePresetTrack(
    backdrop: Backdrop,
    preset: ZenLyricColorPreset,
    accent: Color,
    text: Color,
    reducedMotion: Boolean,
    onSelectPreset: (ZenLyricColorPreset) -> Unit,
) {
    val shape = remember { Capsule() }
    val selectedIndex = zenFeaturedPalettes.indexOf(preset)
    val lastIndex = zenFeaturedPalettes.lastIndex
    val direction = if (LocalLayoutDirection.current == LayoutDirection.Ltr) 1f else -1f
    val selectPreset by rememberUpdatedState(onSelectPreset)
    val currentIndex by rememberUpdatedState(selectedIndex)
    val scope = rememberCoroutineScope()
    val lensMotion = remember(scope) {
        DampedDragAnimation(
            animationScope = scope,
            initialValue = selectedIndex.coerceAtLeast(0).toFloat(),
            initialValueRange = 0f..lastIndex.toFloat(),
            visibilityThreshold = .001f,
            initialScale = 1f,
            pressedScale = 1.15f,
            onDragStarted = {},
            onDragStopped = {},
            onDrag = { _, _ -> },
            scaleDampingRatio = .82f,
            scaleStiffness = 205f,
        )
    }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (!reducedMotion && selectedIndex >= 0 && lensMotion.targetValue != selectedIndex.toFloat()) {
            lensMotion.syncExternalValue(selectedIndex.toFloat())
        }
    }
    var dragging by remember { mutableStateOf(false) }
    var dragIndex by remember { mutableStateOf<Float?>(null) }
    val visibility = animateFloatAsState(
        targetValue = if (dragging || selectedIndex >= 0) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(140),
    )
    val fonts = CouiTheme.fonts

    BoxWithConstraints(
        Modifier.fillMaxWidth()
            .selectableGroup()
            .pointerInput(direction, reducedMotion, lensMotion) {
                var dragTarget = 0f
                val cellWidth = { (size.width - 6.dp.toPx()).coerceAtLeast(1f) / zenFeaturedPalettes.size }
                val trackIndex = { x: Float ->
                    val fromStart = if (direction > 0f) x else size.width - x
                    ((fromStart - 3.dp.toPx()) / cellWidth() - .5f).coerceIn(0f, lastIndex.toFloat())
                }
                detectHorizontalDragGestures(
                    onDragStart = { point ->
                        dragging = true
                        dragTarget = trackIndex(point.x)
                        if (reducedMotion) {
                            dragIndex = dragTarget
                        } else {
                            lensMotion.press()
                            lensMotion.updateValue(dragTarget)
                        }
                    },
                    onDragEnd = {
                        val target = dragTarget.roundToLong().toInt()
                        if (!reducedMotion) lensMotion.animateToValue(target.toFloat())
                        selectPreset(zenFeaturedPalettes[target])
                        dragging = false
                        dragIndex = null
                    },
                    onDragCancel = {
                        dragging = false
                        dragIndex = null
                        if (!reducedMotion) {
                            if (currentIndex >= 0) lensMotion.animateToValue(currentIndex.toFloat())
                            else lensMotion.release()
                        }
                    },
                ) { change, _ ->
                    change.consume()
                    val next = trackIndex(change.position.x)
                    if (next != dragTarget) {
                        dragTarget = next
                        if (reducedMotion) dragIndex = next else lensMotion.updateValue(next)
                    }
                }
            },
    ) {
        val cellWidth = (maxWidth - 6.dp).coerceAtLeast(0.dp) / zenFeaturedPalettes.size
        Box(
            Modifier.matchParentSize()
                .background(Color(0x50101725), shape)
                .border(1.dp, Color.White.copy(alpha = .18f), shape),
        )
        if (selectedIndex >= 0 || dragging || visibility.value > .005f) {
            Box(
                Modifier.align(Alignment.CenterStart).padding(start = 3.dp).width(cellWidth).height(44.dp)
                    .graphicsLayer {
                        val position = if (reducedMotion) dragIndex ?: selectedIndex.toFloat() else lensMotion.value
                        translationX = direction * position.coerceIn(0f, lastIndex.toFloat()) * cellWidth.toPx()
                        alpha = visibility.value
                    }
                    .drawBackdrop(
                        backdrop = backdrop,
                        shape = { shape },
                        effects = {
                            val press = if (reducedMotion) 0f else lensMotion.pressProgress
                            vibrancy()
                            blur(2.5.dp.toPx())
                            lens(
                                refractionHeight = 10.dp.toPx() + 8.dp.toPx() * press,
                                refractionAmount = 17.dp.toPx() + 15.dp.toPx() * press,
                                chromaticAberration = true,
                            )
                        },
                        highlight = { Highlight.Default.copy(alpha = .9f + .1f * lensMotion.pressProgress) },
                        shadow = { Shadow(radius = 8.dp, alpha = .25f + .55f * lensMotion.pressProgress) },
                        layerBlock = {
                            if (!reducedMotion) {
                                val velocity = lensMotion.velocity / 10f
                                scaleX = lensMotion.scaleX / (1f - (velocity * .52f).coerceIn(-.13f, .13f))
                                scaleY = lensMotion.scaleY * (1f - (velocity * .17f).coerceIn(-.13f, .13f))
                            }
                        },
                        onDrawSurface = {
                            val press = if (reducedMotion) 0f else lensMotion.pressProgress
                            drawRect(Color(0xFF141A28), alpha = .26f - .14f * press)
                            drawRect(accent, alpha = .13f - .09f * press)
                        },
                    )
            )
        }
        Row(Modifier.fillMaxWidth().padding(3.dp)) {
            for (option in zenFeaturedPalettes) {
                val selected = preset == option
                Box(
                    Modifier.weight(1f).heightIn(min = 44.dp).clip(shape)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .selectable(selected, role = Role.RadioButton, onClick = {
                            if (!reducedMotion) lensMotion.animateToValue(zenFeaturedPalettes.indexOf(option).toFloat())
                            selectPreset(option)
                        })
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option.labelVi,
                        color = text,
                        fontFamily = fonts.sans,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        style = TextStyle(shadow = TextShadow(Color.Black, Offset(0f, 1f), 3f)),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun ZenPaletteSwatch(
    color: Color,
    label: String,
    selected: Boolean,
    selectedFill: Color,
    selectedRim: Color,
    labelColor: Color,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val shape = remember { Capsule() }
    Row(
        modifier = modifier.defaultMinSize(minHeight = 44.dp)
            .then(if (reducedMotion) Modifier else Modifier.couiTouchMotion(interactionSource = null))
            .clip(shape)
            .background(if (selected) selectedFill else Color.Transparent)
            .border(1.dp, if (selected) selectedRim else Color.Transparent, shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { if (!showLabel) contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(if (showLabel) 12.dp else 22.dp).background(color, CircleShape)
                .border(1.dp, if (selected) Color.White else Color.White.copy(alpha = .25f), CircleShape),
        )
        if (showLabel) {
            Text(label, color = labelColor, fontFamily = CouiTheme.fonts.sans, fontSize = 10.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
