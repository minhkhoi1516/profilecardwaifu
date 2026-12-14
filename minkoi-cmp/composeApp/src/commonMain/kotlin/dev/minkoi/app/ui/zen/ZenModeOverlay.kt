package dev.minkoi.app.ui.zen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.graphics.Shadow as TextShadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.ZenBreathingPhase
import dev.minkoi.app.effects.rememberDocumentVisibilityEpoch
import dev.minkoi.app.liquid.InteractiveHighlight
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.ui.shared.FaIcon
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.TimedLyricFill
import dev.minkoi.app.ui.shared.pickTextFont
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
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
    isZenPaletteOpen: Boolean = false,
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
    val resolvedZenColors = remember(
        zenColorPreset, zenCustomHex, zenLayerHarmony, personaAccent, personaAccentSecondary, wallpaperInkSample,
    ) {
        resolveZenLyricColors(
            preset = zenColorPreset,
            customHex = zenCustomHex,
            harmony = zenLayerHarmony,
            personaAccent = personaAccent,
            sample = wallpaperInkSample,
            personaAccentSecondary = personaAccentSecondary,
        )
    }
    val backdropDismissInteraction = remember { MutableInteractionSource() }
    val hintInteraction = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (isZenMode) {
                    Modifier.clickable(
                        interactionSource = backdropDismissInteraction,
                        indication = null,
                        onClick = if (isZenPaletteOpen) onCloseZenPalette else onExitZen,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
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
                    horizontal = if (isMobile) 12.dp else 20.dp,
                    vertical = if (isMobile) 18.dp else 26.dp,
                )
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Borderless Zen Ink Lyrics (ZERO background, ZERO blur box, ZERO card!)
            AnimatedVisibility(
                visible = showZenLyrics,
                modifier = Modifier.graphicsLayer {
                    val morph = computeZenMorphState(latestZenProgress())
                    alpha = morph.dockAlpha
                    translationY = (morph.dockTranslateYDp * 0.6f).dp.toPx()
                },
                enter = if (isReducedMotion) EnterTransition.None else fadeIn(),
                exit = if (isReducedMotion) ExitTransition.None else fadeOut(),
            ) {
                ZenAmbientLyricsBand(
                    isMobile = isMobile,
                    trackTitle = track.name,
                    lyricsDoc = lyricsDoc?.takeIf { it.trackId == track.id },
                    currentTimeMs = currentTimeMs,
                    userOffsetSec = userOffsetSec,
                    layerMode = layerMode,
                    reducedMotion = isReducedMotion,
                    dynamicInk = zenColorPreset == ZenLyricColorPreset.Auto,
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
                if (isZenPaletteOpen) {
                    ZenPaletteStrip(
                        stageBackdrop = stageBackdrop,
                        preset = zenColorPreset,
                        customHex = zenCustomHex,
                        harmony = zenLayerHarmony,
                        onSelectPreset = onSelectZenColorPreset,
                        onSelectCustomHex = onSelectZenCustomHex,
                        onToggleHarmony = onToggleZenLayerHarmony,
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
                        presetSwatchColor = Color(zenColorPreset.swatchHex),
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
                        presetSwatchColor = Color(zenColorPreset.swatchHex),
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
    isMobile: Boolean,
    trackTitle: String,
    lyricsDoc: LyricsDocument?,
    currentTimeMs: () -> Long,
    userOffsetSec: Float,
    layerMode: LyricsLayerMode,
    reducedMotion: Boolean,
    dynamicInk: Boolean = false,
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
            modifier = Modifier.widthIn(max = if (isMobile) 356.dp else 620.dp).padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ZenInkText(trackTitle, resolvedColors.jpSung, pickTextFont(trackTitle, fonts.display, fonts.jp),
                if (isMobile) 16.sp else 20.sp, FontWeight.Bold, resolvedColors)
            ZenInkText(fallback, resolvedColors.viColor, fonts.sans,
                if (isMobile) 12.5.sp else 14.sp, FontWeight.Medium, resolvedColors)
        }
        return
    }
    val latestCurrentTimeMs by rememberUpdatedState(currentTimeMs)
    val docOffset = lyricsDoc?.offsetMs ?: 0L
    val userOffset = if (userOffsetSec.isFinite()) (userOffsetSec.toDouble() * 1000.0).roundToLong() else 0L
    val wordSynced = isZenWordSynced(lyricsDoc?.syncLevel)

    val breathing by remember(lyricsDoc, userOffset) {
        derivedStateOf {
            val doc = lyricsDoc ?: return@derivedStateOf -1 to ZenBreathingPhase.Hidden
            val effectiveMs = maxOf(0L, latestCurrentTimeMs() + docOffset + userOffset)
            val state = LyricsEngine.computeZenBreathing(doc, effectiveMs)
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
            .widthIn(max = if (isMobile) 356.dp else 680.dp)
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
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (showJp) {
                    ZenInkText(
                        text = line.jp,
                        color = lineInk.jpSung,
                        fontFamily = pickTextFont(line.jp, fonts.display, fonts.jp),
                        fontSize = if (isMobile) 18.sp else 23.sp,
                        fontWeight = FontWeight.Bold,
                        ink = lineInk,
                        sweepLine = line.takeIf { wordSynced && LyricsEngine.containsJapanese(line.jp) },
                        nowMs = { latestCurrentTimeMs() + docOffset + userOffset },
                    )
                }
                if (showRomaji) {
                    ZenInkText(
                        text = line.romaji,
                        color = lineInk.romajiColor,
                        fontFamily = pickTextFont(line.romaji, fonts.sans, fonts.jp),
                        fontSize = if (isMobile) 12.5.sp else 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        ink = lineInk,
                        sweepLine = line.takeIf { wordSynced && !LyricsEngine.containsJapanese(line.jp) },
                        nowMs = { latestCurrentTimeMs() + docOffset + userOffset },
                    )
                }
                if (showVi) {
                    ZenInkText(
                        text = line.vi,
                        color = lineInk.viColor,
                        fontFamily = pickTextFont(line.vi, fonts.sans, fonts.jp),
                        fontSize = if (isMobile) 12.5.sp else 14.sp,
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
                            fontSize = if (isMobile) 17.sp else 21.sp,
                            fontWeight = FontWeight.Bold,
                            ink = lineInk,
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
) {
    val density = LocalDensity.current
    val strokePx = with(density) {
        // A rim sized for Japanese display text crowds the counters of small subtitles.
        minOf(ink.outlineWidthDp.dp.toPx(), fontSize.toPx() * 0.15f)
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
        val fillStyle = TextStyle(
            color = color,
            fontFamily = fontFamily,
            fontSize = fontSize,
            fontWeight = fontWeight,
            textAlign = TextAlign.Center,
            shadow = glow,
        )
        if (sweepLine != null) {
            TimedLyricFill(text, sweepLine, fillStyle, ink.jpUnsung, nowMs)
        } else {
            Text(text = text, style = fillStyle)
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
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 20.dp.toPx() + 5.dp.toPx() * p,
                        refractionAmount = 24.dp.toPx() + 8.dp.toPx() * p,
                        chromaticAberration = true,
                    )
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
                    vibrancy()
                    blur(10.dp.toPx())
                    lens(
                        refractionHeight = 16.dp.toPx() + 5.dp.toPx() * p,
                        refractionAmount = 20.dp.toPx() + 8.dp.toPx() * p,
                        chromaticAberration = true,
                    )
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
                .background(presetSwatchColor)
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
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(3.dp),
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
                brush = Brush.horizontalGradient(listOf(accentPrimary, accentSecondary)),
                size = Size(size.width * frac, size.height),
                cornerRadius = corner,
            )
        }
    }
}

/**
 * Compact COUI-blurred Zen lyric color palette strip (`height <= 136dp`), rendered right above the
 * dock inside the bottom `Column` so it never collides with the lyrics or the top hint pill.
 *
 * Contains the 7 non-custom presets, the 12 curated custom swatches and the `Đồng bộ / Phân tầng dịu`
 * harmony toggle. Dismissal is handled by the shell (first `Escape` / outside tap closes ONLY the
 * palette), so this composable renders no scrim of its own.
 */
@Composable
private fun ZenPaletteStrip(
    stageBackdrop: Backdrop,
    preset: ZenLyricColorPreset,
    customHex: Long,
    harmony: ZenLyricLayerHarmony,
    onSelectPreset: (ZenLyricColorPreset) -> Unit,
    onSelectCustomHex: (Long) -> Unit,
    onToggleHarmony: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val stripShape = remember { CouiSquircleShape(20.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = remember { CouiMaterialBlurDefaults.dialog(true) }
    val presets = remember { ZenLyricColorPreset.entries.filter { it != ZenLyricColorPreset.Custom } }

    Column(
        modifier = modifier
            .widthIn(max = 330.dp)
            .heightIn(max = 136.dp)
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = stripShape,
            )
            .clip(stripShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Màu chữ Zen",
                color = colors.labelPrimary,
                fontFamily = fonts.sans,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = harmony.labelVi,
                color = colors.accentInk,
                fontFamily = fonts.sans,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(Capsule())
                    .clickable(onClick = onToggleHarmony)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Text(
                text = "Đóng",
                color = colors.labelTertiary,
                fontFamily = fonts.sans,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(Capsule())
                    .clickable(onClick = onClose)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (option in presets) {
                ZenPaletteSwatch(
                    color = Color(option.swatchHex),
                    selected = preset == option,
                    onClick = { onSelectPreset(option) },
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (hex in ZEN_CUSTOM_SWATCHES) {
                ZenPaletteSwatch(
                    color = Color(hex),
                    selected = preset == ZenLyricColorPreset.Custom && customHex == hex,
                    onClick = { onSelectCustomHex(hex) },
                    size = 15.dp,
                )
            }
        }
    }
}

@Composable
private fun ZenPaletteSwatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    size: androidx.compose.ui.unit.Dp = 17.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick),
    )
}
