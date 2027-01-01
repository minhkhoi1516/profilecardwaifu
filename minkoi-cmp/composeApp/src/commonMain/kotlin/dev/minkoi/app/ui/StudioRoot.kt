package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.minkoi.app.bridge.AudioReactivityStore
import dev.minkoi.app.bridge.DiscordPresenceState
import dev.minkoi.app.bridge.MinkoiFontPack
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.bridge.isValidDiscordUserId
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiPreBakedBackdrop
import dev.minkoi.app.coui.LocalCouiPreBakedBackdrop
import dev.minkoi.app.coui.LocalGlassPageScroll
import dev.minkoi.app.coui.MinkoiHybridTheme
import dev.minkoi.app.coui.couiViewportBucketPx
import dev.minkoi.app.coui.createPreBlurredWallpaper
import dev.minkoi.app.coui.sampleWallpaperZenInk
import dev.minkoi.app.data.BannerShuffleBag
import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDiagnosticsResult
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsSyncLevel
import dev.minkoi.app.data.MinkoiBannerMasters
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.bannerFace
import dev.minkoi.app.data.protectedBannerFrame
import dev.minkoi.app.effects.AdaptiveParticlesLayer
import dev.minkoi.app.effects.BannerDrift
import dev.minkoi.app.effects.FluidBackgroundShaderLayer
import dev.minkoi.app.effects.normalizeVisualizerStyleId
import dev.minkoi.app.effects.rememberDocumentVisibilityEpoch
import dev.minkoi.app.effects.MotionFrameWindow
import dev.minkoi.app.effects.rememberMotionPhase
import dev.minkoi.app.miuix.MinkoiOverlayId
import dev.minkoi.app.miuix.rememberOverlayCoordinator
import dev.minkoi.app.miuix.desktopPopoverOutsideTap
import dev.minkoi.app.perf.HardwareCapabilityProfile
import dev.minkoi.app.perf.PerfMode
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.perf.PerfTierConfig
import dev.minkoi.app.perf.PerfTierEngine
import dev.minkoi.app.ui.desktop.DesktopPopoverHost
import dev.minkoi.app.ui.desktop.MinkoiDesktopLayout
import dev.minkoi.app.ui.mobile.MinkoiMobileLayout
import dev.minkoi.app.ui.mobile.MobileSheetHost
import dev.minkoi.app.ui.shared.MinkoiIcons
import dev.minkoi.app.ui.shared.MinkoiToastHost
import dev.minkoi.app.ui.shared.ToastRequest
import dev.minkoi.app.ui.shared.MinkoiUiActions
import dev.minkoi.app.ui.shared.MinkoiUiState
import dev.minkoi.app.ui.shared.PlaybackClockState
import dev.minkoi.app.ui.shared.sanitizeFiniteDouble
import dev.minkoi.app.ui.shared.sanitizeFiniteFloat
import dev.minkoi.app.ui.zen.WallpaperInkSample
import dev.minkoi.app.ui.zen.ZenLyricColorPreset
import dev.minkoi.app.ui.zen.ZenLyricLayerHarmony
import dev.minkoi.app.ui.zen.zenLyricPercentRange
import dev.minkoi.app.ui.zen.ZenModeOverlay
import dev.minkoi.app.ui.zen.computeZenMorphState
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.Scaffold
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import top.yukonga.miuix.kmp.anim.folmeSpring
import kotlin.random.Random
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Clock
import kotlin.time.TimeSource

private const val KEY_THEME = "minkoi_theme"
private const val KEY_THEME_LEGACY = "mahikari_theme"
private const val KEY_FAV_TRACKS = "minkoi_fav_tracks"
private const val KEY_PLAYER_FILTER = "minkoi_player_filter"
private const val KEY_PLAYER_SHUFFLE = "minkoi_player_shuffle"
private const val KEY_PLAYER_REPEAT = "minkoi_player_repeat"
private const val KEY_PLAYER_SPEED_IDX = "minkoi_player_speed_idx"
private const val KEY_AUDIO_FX = "mahikari_audio_fx"
private const val KEY_EQ_CUSTOM_GAINS = "minkoi_eq_custom_gains"
private const val KEY_CROSSFADE = "minkoi_crossfade"
private const val KEY_VIZ_STYLE = "minkoi_visualizer_style"
private const val KEY_VIZ_INTENSITY = "minkoi_visualizer_intensity"
private const val KEY_VIZ_REACTIVITY = "minkoi_visualizer_reactivity"
private const val KEY_LYRICS_MODE = "minkoi_lyrics_mode"
private const val KEY_LYRICS_LAYERS = "minkoi_lyrics_layers"
private const val KEY_ZEN_LYRICS_VISIBLE = "minkoi_zen_lyrics_visible"
private const val KEY_ZEN_ROTATE_BANNERS = "minkoi_zen_rotate_banners"
private val ZenBannerDissolveEasing = CubicBezierEasing(.42f, 0f, .58f, 1f)
private const val KEY_SFX = "minkoi_sfx"
private const val KEY_HAPTIC = "minkoi_haptic"
private const val KEY_IQOO_DISMISSED = "minkoi_iqoo_dismissed"
private const val KEY_IQOO_DISMISSED_LEGACY = "minkoi_hide_iqoo_tip"
private const val KEY_LYRICS_CUSTOM_PREFIX = "minkoi_lyrics_custom_"
private const val KEY_LYRICS_OFFSET_PREFIX = "minkoi_lyrics_offset_"
private const val KEY_LYRICS_OFFSETS_V2 = "minkoi_lyrics_offsets_v2"
private const val KEY_LYRICS_CUSTOM_V2 = "minkoi_lyrics_custom_v2"
private const val KEY_PERF_MODE = "minkoi_perf_mode"
private const val KEY_ZEN_LYRIC_COLOR = "minkoi_zen_lyric_color"
private const val KEY_ZEN_LYRIC_CUSTOM_HEX = "minkoi_zen_lyric_custom_hex"
private const val KEY_ZEN_LYRIC_HARMONY = "minkoi_zen_lyric_harmony"
private const val KEY_ZEN_LYRIC_SIZE = "minkoi_zen_lyric_size"
private const val KEY_ZEN_ESTIMATE_LYRIC_GAPS = "minkoi_zen_estimate_lyric_gaps"
private const val KEY_ZEN_LYRIC_MOTION = "minkoi_zen_lyric_motion"
private const val KEY_PERSONA_INDEX = "minkoi_persona_index"
private const val KEY_PLAYER_TRACK_IDX = "minkoi_player_track_idx"
private const val KEY_PLAYER_VOLUME = "minkoi_player_volume"

private const val PROFILE_PUBLIC_URL = "https://pro5-waifu-minkoi.vercel.app"
private const val DISCORD_USER_ID = "" // Dormant by default — zero Lanyard HTTP requests when empty

@Immutable
private data class DisplayedBanner(
    val url: String,
    val bitmap: ImageBitmap?,
)

private fun parseIntSet(raw: String?): Set<Int> {
    if (raw.isNullOrBlank()) return emptySet()
    val result = LinkedHashSet<Int>()
    var cur = 0
    var inNum = false
    for (ch in raw) {
        if (ch in '0'..'9') {
            cur = cur * 10 + (ch - '0')
            inNum = true
        } else if (inNum) {
            result.add(cur)
            cur = 0
            inNum = false
        }
    }
    if (inNum) result.add(cur)
    return result
}

private fun serializeIntSet(ids: Set<Int>): String =
    ids.joinToString(prefix = "[", postfix = "]", separator = ",")

internal fun sanitizeFavoriteTrackIds(ids: Set<Int>): Set<Int> {
    if (ids.isEmpty()) return emptySet()
    val playable = MinkoiCatalog.displayPlaylist
    val validIds = playable.mapTo(HashSet(playable.size)) { it.id }
    return ids.filterTo(LinkedHashSet()) { it in validIds }
}

/**
 * Mirrors the inline boot script in `index.html`: a non-empty saved theme wins,
 * otherwise the operating system colour scheme decides the first frame.
 */
internal fun resolveInitialDarkTheme(savedTheme: String?, systemLight: Boolean): Boolean =
    if (!savedTheme.isNullOrEmpty()) savedTheme != "light" else !systemLight

/** Restores the persisted player volume while sanitising corrupt storage values. */
internal fun parseStoredVolumePercent(raw: String?): Int =
    raw?.trim()?.toIntOrNull()?.coerceIn(0, 100) ?: 45

/** Keys owned by a focused slider/seekbar; the global shortcut layer must defer them. */
private val SLIDER_OWNED_KEYS = setOf("ArrowLeft", "ArrowRight", "Home", "End")

internal fun shouldHandleGlobalShortcut(
    key: String,
    ctrlOrMeta: Boolean,
    domInInput: Boolean,
    composeTextInputFocused: Boolean,
    isSliderFocused: Boolean = false,
    shift: Boolean = false,
): Boolean {
    if (ctrlOrMeta) return false
    if (key == "Escape") return true
    if (domInInput || composeTextInputFocused) return false
    // A focused slider owns unshifted Arrow/Home/End; Shift+Arrow stays a global track shortcut.
    if (isSliderFocused && !shift && key in SLIDER_OWNED_KEYS) return false
    return true
}

/**
 * Resolved outcome of the migration check for per-track custom lyrics.
 *
 * The legacy 5.5 `minkoi_lyrics_custom_v2` map is only consulted when the wasm-era
 * `minkoi_lyrics_custom_<id>` key is **absent** (`null`). An empty string means the user
 * explicitly reset to the repository default and MUST NOT be resurrected from legacy storage.
 */
internal data class StoredCustomLyrics(
    val rawText: String?,
    val explicitlyReset: Boolean,
    val migratedFromLegacy: Boolean,
)

internal fun resolveStoredCustomLyrics(
    storedValue: String?,
    legacyRawJson: String?,
    track: MinkoiTrack,
): StoredCustomLyrics {
    if (storedValue != null) {
        if (storedValue.isBlank()) {
            return StoredCustomLyrics(rawText = null, explicitlyReset = true, migratedFromLegacy = false)
        }
        return StoredCustomLyrics(rawText = storedValue, explicitlyReset = false, migratedFromLegacy = false)
    }
    val legacy = runCatching { LyricsEngine.parseLegacyV2Custom(legacyRawJson, track) }.getOrNull()
    val trimmed = legacy?.takeIf { it.isNotBlank() }
    return StoredCustomLyrics(
        rawText = trimmed,
        explicitlyReset = false,
        migratedFromLegacy = trimmed != null,
    )
}

/** Convenience accessor for call sites that only need the effective raw custom text. */
internal fun resolveCustomLyricsRawText(
    storedValue: String?,
    legacyRawJson: String?,
    track: MinkoiTrack,
): String? = resolveStoredCustomLyrics(storedValue, legacyRawJson, track).rawText

/**
 * Ordered Escape resolution so overlays dismiss safest-first:
 * Zen palette → lyrics editor → playlist search clear → playlist close → Zen exit.
 */
internal enum class EscapeAction {
    CloseZenPalette,
    CloseLyricsEditor,
    ClearPlaylistSearch,
    ClosePlaylist,
    ExitZen,
    None,
}

internal fun resolveEscapeAction(
    playlistOpen: Boolean,
    playlistSearchQuery: String,
    isZenMode: Boolean,
    isZenPaletteOpen: Boolean,
    isLyricsEditorOpen: Boolean = false,
): EscapeAction {
    if (isZenPaletteOpen) return EscapeAction.CloseZenPalette
    if (isLyricsEditorOpen) return EscapeAction.CloseLyricsEditor
    if (playlistOpen) {
        return if (playlistSearchQuery.isBlank()) {
            EscapeAction.ClosePlaylist
        } else {
            EscapeAction.ClearPlaylistSearch
        }
    }
    if (isZenMode) return EscapeAction.ExitZen
    return EscapeAction.None
}

/**
 * Pure LRU eviction selector for the RAM-aware banner cache.
 *
 * [cacheKeysInLruOrder] is ordered oldest → newest. The active wallpaper and any in-flight
 * crossfade outgoing wallpaper are pinned in [protectedKeys] and are never evicted, even when
 * that means staying above [cap] for a moment (a torn live bitmap is far worse than one extra
 * cached entry).
 */
internal fun selectBannerEvictionKeys(
    cacheKeysInLruOrder: List<String>,
    cap: Int,
    protectedKeys: Set<String>,
): List<String> {
    if (cap <= 0 || cacheKeysInLruOrder.isEmpty()) return emptyList()
    val overflow = cacheKeysInLruOrder.size - cap
    if (overflow <= 0) return emptyList()
    val evicted = ArrayList<String>(overflow)
    for (key in cacheKeysInLruOrder) {
        if (evicted.size >= overflow) break
        if (key in protectedKeys) continue
        evicted += key
    }
    return evicted
}

private fun parseEqCustomGains(raw: String?): List<Float>? {
    if (raw.isNullOrBlank()) return null
    val parts = raw.split(',').mapNotNull { it.trim().toFloatOrNull()?.takeIf(Float::isFinite)?.coerceIn(-12f, 12f) }
    return if (parts.size == 5) parts else null
}

private fun serializeEqGains(gains: List<Float>): String =
    (0..4).joinToString(",") { idx -> (gains.getOrNull(idx) ?: 0f).coerceIn(-12f, 12f).toString() }

private fun buildFallbackLyricsDocument(track: MinkoiTrack): LyricsDocument {
    val isInst = track.id == 14 || track.version.equals("instrumental", ignoreCase = true)
    val doc = LyricsDocument(
        trackId = track.id,
        title = track.name,
        artist = track.artist,
        syncLevel = if (isInst) LyricsSyncLevel.Instrumental else LyricsSyncLevel.Unavailable,
        source = "minkoi-curated-meta",
        confidence = "none",
        durationMs = track.durationMs,
        isInstrumental = isInst,
        isCustomImported = false,
        lines = emptyList(),
        status = "verified",
    )
    return LyricsEngine.applyTrack14PolicyGuard(track, doc)
}

internal fun parseRepositoryLyricsSafely(rawJson: String?, track: MinkoiTrack): LyricsDocument {
    val parsed = if (!rawJson.isNullOrBlank()) {
        runCatching {
            LyricsEngine.parseRepositoryTrackJson(rawJson, track)
        }.getOrElse { buildFallbackLyricsDocument(track) }
    } else {
        buildFallbackLyricsDocument(track)
    }
    return LyricsEngine.applyTrack14PolicyGuard(track, parsed)
}

internal fun parseCustomLyricsSafely(customRaw: String, track: MinkoiTrack): LyricsDocument {
    val parsed = runCatching {
        LyricsEngine.parseAuto(customRaw, track, source = "custom-storage")
            .copy(isCustomImported = true)
    }.getOrElse { buildFallbackLyricsDocument(track) }
    return LyricsEngine.applyTrack14PolicyGuard(track, parsed)
}

/**
 * Root State Orchestration for the MINKOI 5.5 Hybrid Wasm Studio:
 * - Strict Desktop (`>= 861dp`) vs Mobile (`< 861dp`) layout & wallpaper pool separation.
 * - Wrapped in Miuix [Scaffold] so Miuix `OverlayBottomSheet` (`MiuixPopupHost`) works cleanly.
 * - Zero 30fps root recomposition: [AudioReactivityStore] is NEVER read in composition, `zenAnim`
 *   is read strictly inside `graphicsLayer` / lambda getters, coarse playback polls every `250ms`
 *   ONLY while playing (zero timers when paused), and Desktop ICT clock pauses when hidden/Zen/Mobile.
 */
@Composable
fun MinkoiStudioRoot(mediaBridge: MinkoiMediaBridge) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isDesktop = maxWidth >= 861.dp
        val isMobile = !isDesktop
        val viewportHeightDp = maxHeight
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val visibilityEpoch = rememberDocumentVisibilityEpoch()

        // ------------------------------------------------------------------
        // 1. High-Frequency & Imperative Holders (ZERO root recomposition)
        // ------------------------------------------------------------------
        val reactivityStore = remember { AudioReactivityStore() }
        val overlayCoordinator = rememberOverlayCoordinator()
        val scrollState = rememberScrollState()
        val stageBackdrop = rememberLayerBackdrop()
        val bannerBags = remember { HashMap<String, BannerShuffleBag>() }
        val recentMastersByPersona = remember { HashMap<String, MutableList<String>>() }

        // Silent capability probe (hardware strings stay inside bridge/ + perf/).
        val hardwareProfile: HardwareCapabilityProfile = remember { mediaBridge.probeHardwareProfile() }
        val perfEngine = remember(hardwareProfile, mediaBridge) {
            PerfTierEngine(
                hardware = hardwareProfile,
                initialMode = PerfMode.fromStorageKey(mediaBridge.readStorage(KEY_PERF_MODE)),
            )
        }
        val playbackClock = remember { PlaybackClockState() }

        // ------------------------------------------------------------------
        // 2. Restored Persistent State (all MINKOI 5.5 localStorage keys)
        // ------------------------------------------------------------------
        var fonts by remember { mutableStateOf(MinkoiFontPack()) }

        val initialSavedTheme = remember(mediaBridge) {
            mediaBridge.readStorage(KEY_THEME) ?: mediaBridge.readStorage(KEY_THEME_LEGACY)
        }
        var hasExplicitTheme by remember(mediaBridge) { mutableStateOf(!initialSavedTheme.isNullOrEmpty()) }
        var isDark by remember(mediaBridge) {
            mutableStateOf(resolveInitialDarkTheme(initialSavedTheme, mediaBridge.isSystemLightMode()))
        }
        var currentPersona by remember {
            val saved = mediaBridge.readStorage(KEY_PERSONA_INDEX)?.toIntOrNull()
                ?.let { MinkoiCatalog.personas.getOrNull(it) }
            mutableStateOf(saved ?: MinkoiCatalog.personas.first())
        }

        var favoriteIds by remember {
            val parsed = sanitizeFavoriteTrackIds(parseIntSet(mediaBridge.readStorage(KEY_FAV_TRACKS)))
            mutableStateOf(parsed)
        }
        var activeFilter by remember {
            val raw = mediaBridge.readStorage(KEY_PLAYER_FILTER)
            val candidate = when {
                raw == "all" -> "all"
                raw == "favorites" -> MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval("favorites", favoriteIds.size)
                raw != null && MinkoiCatalog.findPersonaByKey(raw) != null -> raw
                else -> currentPersona.key
            }
            mutableStateOf(candidate)
        }
        var isShuffle by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_PLAYER_SHUFFLE) == "true")
        }
        var repeatMode by remember {
            val saved = mediaBridge.readStorage(KEY_PLAYER_REPEAT)
            mutableStateOf(if (saved == "one" || saved == "none" || saved == "all") saved else "all")
        }
        var speedIndex by remember {
            val idx = mediaBridge.readStorage(KEY_PLAYER_SPEED_IDX)?.toIntOrNull() ?: 2
            mutableIntStateOf(idx.coerceIn(0, MinkoiCatalog.speedPresets.lastIndex))
        }
        var eqPresetId by remember {
            val saved = mediaBridge.readStorage(KEY_AUDIO_FX)
            val valid = saved == "custom" || MinkoiCatalog.eqPresets.any { it.id == saved }
            mutableStateOf(if (valid && saved != null) saved else "hifi")
        }
        var eqGains by remember {
            val initial = if (eqPresetId == "custom") {
                parseEqCustomGains(mediaBridge.readStorage(KEY_EQ_CUSTOM_GAINS)) ?: listOf(0f, 0f, 0f, 0f, 0f)
            } else {
                MinkoiCatalog.eqPresets.firstOrNull { it.id == eqPresetId }?.gains ?: listOf(0f, 0f, 0f, 0f, 0f)
            }
            mutableStateOf(initial)
        }
        var isCrossfadeEnabled by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_CROSSFADE) != "false")
        }
        var visualizerStyle by remember {
            val saved = mediaBridge.readStorage(KEY_VIZ_STYLE) ?: "crown"
            mutableStateOf(normalizeVisualizerStyleId(saved))
        }
        var vizIntensity by remember {
            val saved = mediaBridge.readStorage(KEY_VIZ_INTENSITY)?.toFloatOrNull()?.takeIf(Float::isFinite) ?: 1.0f
            mutableFloatStateOf(saved.coerceIn(0.55f, 1.40f))
        }
        var vizReactivity by remember {
            val saved = mediaBridge.readStorage(KEY_VIZ_REACTIVITY)?.toFloatOrNull()?.takeIf(Float::isFinite) ?: 1.0f
            mutableFloatStateOf(saved.coerceIn(0.45f, 1.45f))
        }
        var lyricsViewMode by remember {
            val saved = mediaBridge.readStorage(KEY_LYRICS_MODE)?.lowercase()
            mutableStateOf(when (saved) {
                "full", "floating" -> saved
                else -> "karaoke"
            })
        }
        var lyricsLayerMode by remember {
            mutableStateOf(LyricsLayerMode.fromKey(mediaBridge.readStorage(KEY_LYRICS_LAYERS)))
        }
        var showZenLyrics by remember {
            val saved = mediaBridge.readStorage(KEY_ZEN_LYRICS_VISIBLE)
            mutableStateOf(saved != "0" && saved != "false")
        }
        var sfxEnabled by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_SFX) != "false")
        }
        var hapticEnabled by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_HAPTIC) != "false")
        }
        var iqooNoticeDismissed by remember {
            val saved = mediaBridge.readStorage(KEY_IQOO_DISMISSED)
                ?: mediaBridge.readStorage(KEY_IQOO_DISMISSED_LEGACY)
            mutableStateOf(saved == "true" || saved == "1")
        }

        // --- Task 7: perf tier, Zen lyric colors, environment & error state -----------------
        var perfMode by remember { mutableStateOf(perfEngine.userMode) }
        var effectivePerfTier by remember { mutableStateOf(perfEngine.effectiveTier) }
        val perfConfig = remember(effectivePerfTier) { PerfTierConfig.forTier(effectivePerfTier) }
        var zenLyricColorPreset by remember {
            mutableStateOf(ZenLyricColorPreset.fromKey(mediaBridge.readStorage(KEY_ZEN_LYRIC_COLOR)))
        }
        var zenLyricCustomHex by remember {
            val saved = mediaBridge.readStorage(KEY_ZEN_LYRIC_CUSTOM_HEX)?.toLongOrNull()
            mutableLongStateOf(if (saved != null && saved != 0L) (saved or 0xFF000000L) else 0xFFC084FCL)
        }
        var zenLyricHarmony by remember {
            mutableStateOf(ZenLyricLayerHarmony.fromKey(mediaBridge.readStorage(KEY_ZEN_LYRIC_HARMONY)))
        }
        var zenLyricPercent by remember {
            val saved = mediaBridge.readStorage(KEY_ZEN_LYRIC_SIZE)?.toIntOrNull()
            mutableStateOf(saved?.takeIf { it in zenLyricPercentRange } ?: 100)
        }
        var estimateZenLyricGaps by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_ZEN_ESTIMATE_LYRIC_GAPS) != "0")
        }
        var zenLyricMotion by remember {
            mutableStateOf(mediaBridge.readStorage(KEY_ZEN_LYRIC_MOTION) != "0")
        }
        var isZenPaletteOpen by remember { mutableStateOf(false) }
        var isSliderFocused by remember { mutableStateOf(false) }
        var isReducedMotion by remember { mutableStateOf(mediaBridge.isReducedMotionPreferred()) }
        var isHapticSupported by remember { mutableStateOf(mediaBridge.isHapticSupported()) }
        var audioErrorMessage by remember { mutableStateOf<String?>(null) }
        var wallpaperInkSample by remember { mutableStateOf(WallpaperInkSample.DefaultDarkScene) }
        var preBakedBackdrop by remember { mutableStateOf<CouiPreBakedBackdrop?>(null) }
        // Keep the last baked Smooth backdrop so Auto tier hysteresis promoting back
        // to High and demoting again does not re-blur the whole wallpaper every cycle.
        var preBakedCacheKey by remember { mutableStateOf("") }
        var preBakedCacheBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
        var preBakedCache by remember { mutableStateOf<CouiPreBakedBackdrop?>(null) }

        // ------------------------------------------------------------------
        // 3. Playback, Lyrics, Sleep Timer, Zen, Banners, Clock & Toast State
        // ------------------------------------------------------------------
        val filteredTracks = remember(activeFilter, favoriteIds) {
            MinkoiCatalog.filteredTracks(activeFilter, favoriteIds)
        }
        val navList = remember(filteredTracks) {
            filteredTracks.ifEmpty { MinkoiCatalog.displayPlaylist }
        }
        val latestIsMobileState = rememberUpdatedState(isMobile)
        val latestNavListState = rememberUpdatedState(navList)

        var currentTrack by remember {
            val saved = mediaBridge.readStorage(KEY_PLAYER_TRACK_IDX)?.toIntOrNull()
                ?.let { MinkoiCatalog.displayPlaylist.getOrNull(it) }
                ?.takeIf { track -> navList.any { it.id == track.id } }
            mutableStateOf(saved ?: navList.firstOrNull() ?: MinkoiCatalog.displayPlaylist.first())
        }
        var isPlaying by remember { mutableStateOf(false) }
        var isScrubbing by remember { mutableStateOf(false) }
        var currentTimeSec by playbackClock.position
        var durationSec by remember { mutableStateOf(currentTrack.durationMs / 1000.0) }
        var isRemainingTimeMode by remember { mutableStateOf(false) }
        val volumePercent = remember(mediaBridge) {
            mutableIntStateOf(parseStoredVolumePercent(mediaBridge.readStorage(KEY_PLAYER_VOLUME)))
        }
        var isMuted by remember { mutableStateOf(false) }
        var playlistSearchQuery by remember { mutableStateOf("") }

        var sleepMode by remember { mutableStateOf("off") }
        var sleepRemainingSec by remember { mutableStateOf<Int?>(null) }
        var sleepFadeTriggered by remember { mutableStateOf(false) }
        var sleepSessionId by remember { mutableIntStateOf(0) }

        var lyricsDoc by remember { mutableStateOf<LyricsDocument?>(null) }
        var lyricsDiagnostics by remember { mutableStateOf<LyricsDiagnosticsResult?>(null) }
        var lyricsOffsetSec by remember { mutableFloatStateOf(0f) }
        var isTapSyncMode by remember { mutableStateOf(false) }
        var isLyricsEditorOpen by remember { mutableStateOf(false) }
        var lyricsEditorDraft by remember { mutableStateOf("") }
        var lyricsEditorPreviewMsg by remember { mutableStateOf<String?>(null) }
        var lyricsReloadEpoch by remember { mutableIntStateOf(0) }

        var isZenMode by remember { mutableStateOf(false) }
        var rotateZenBanners by remember(mediaBridge) {
            mutableStateOf(mediaBridge.readStorage(KEY_ZEN_ROTATE_BANNERS) != "0")
        }
        val zenAnim = animateFloatAsState(
            targetValue = if (isZenMode) 1f else 0f,
            animationSpec = if (isReducedMotion) snap() else folmeSpring(
                damping = 0.9f,
                response = 0.38f,
                visibilityThreshold = 0.001f,
            ),
            label = "zenMorph",
        )
        val isPageVisible = remember(visibilityEpoch, mediaBridge) { !mediaBridge.isDocumentHidden() }
        var isTextInputFocused by remember { mutableStateOf(false) }
        val wallClock = remember(mediaBridge) { mutableStateOf(mediaBridge.getCurrentClockText()) }
        var discordPresence by remember { mutableStateOf<DiscordPresenceState?>(null) }
        var avatarBitmaps by remember { mutableStateOf<Map<String, ImageBitmap>>(emptyMap()) }

        val toast = remember { mutableStateOf<ToastRequest?>(null) }

        fun showToast(message: String, iconGlyph: String = MinkoiIcons.Sparkles) {
            toast.value = ToastRequest(message, iconGlyph)
        }

        fun playSfxIfEnabled(kind: String) {
            if (sfxEnabled) mediaBridge.playUiSfx(kind)
        }

        fun triggerHapticIfEnabled(durationMs: Int = 10) {
            if (hapticEnabled) mediaBridge.triggerHaptic(durationMs)
        }

        var personaWarmup by remember { mutableStateOf<Pair<String, Job>?>(null) }
        val portraitViewport = maxWidth <= viewportHeightDp
        val latestPortraitViewport by rememberUpdatedState(portraitViewport)

        fun usesPhoneBanner(mobile: Boolean): Boolean = mobile && latestPortraitViewport

        fun pickNextBanner(persona: MinkoiPersona, mobile: Boolean, excludeUrl: String?, commit: Boolean = true): String {
            val phone = usesPhoneBanner(mobile)
            val pool = if (phone) persona.phoneBanners else persona.pcBanners
            if (pool.isEmpty()) return ""
            val bagKey = "${persona.key}:${if (phone) "phone" else "pc"}"
            val bag = bannerBags.getOrPut(bagKey) {
                BannerShuffleBag(pool = pool, masterOf = MinkoiBannerMasters::masterOf)
            }
            val recentMasters = recentMastersByPersona.getOrPut(persona.key) { mutableListOf() }
            val excluded = if (excludeUrl != null && pool.size > 1) setOf(excludeUrl) else emptySet()
            val pick = bag.peek(recentMasters = recentMasters, excluded = excluded)
                ?: bag.peek(recentMasters = emptyList(), excluded = emptySet())
            if (pick != null) {
                if (!commit) return pick.src
                bag.commit(pick)
                val master = MinkoiBannerMasters.masterOf(pick.src)
                recentMasters.remove(master)
                recentMasters.add(0, master)
                if (recentMasters.size > 4) {
                    recentMasters.subList(4, recentMasters.size).clear()
                }
                return pick.src
            }
            return pool.first()
        }

        var activeBannerUrl by remember {
            mutableStateOf(pickNextBanner(currentPersona, isMobile, null))
        }
        var displayedBanner by remember {
            mutableStateOf(DisplayedBanner(url = activeBannerUrl, bitmap = null))
        }
        val wallpaperTransition = updateTransition(displayedBanner, label = "minkoiWallpaper")
        val driftActive = displayedBanner.bitmap != null && isPageVisible && !isReducedMotion
        val driftFrames = remember { MotionFrameWindow() }
        val driftPhase = rememberMotionPhase(
            active = driftActive,
            observer = driftFrames,
            periodSeconds = if (isZenMode) 12f else 16f,
        )
        var lastBannerMobileMode by remember { mutableStateOf(isMobile) }

        // ------------------------------------------------------------------
        // 4. Core Domain Operations
        // ------------------------------------------------------------------
        fun syncMediaSession(track: MinkoiTrack = currentTrack, playing: Boolean = isPlaying) {
            mediaBridge.updateMediaSession(
                track = track,
                persona = MinkoiCatalog.personaByKey(track.personaKey),
                isPlaying = playing,
            )
        }

        fun clearActiveSleepFadeIfTriggered() {
            if (sleepFadeTriggered) {
                sleepFadeTriggered = false
                sleepMode = "off"
                sleepRemainingSec = null
            }
        }

        fun switchTrack(track: MinkoiTrack, autoPlay: Boolean, crossfade: Boolean) {
            if (sleepFadeTriggered) {
                mediaBridge.cancelActiveFade()
                clearActiveSleepFadeIfTriggered()
            }
            currentTrack = track
            currentTimeSec = 0.0
            durationSec = (track.durationMs / 1000.0).coerceAtLeast(1.0)
            isScrubbing = false
            isPlaying = autoPlay
            isTapSyncMode = false
            isLyricsEditorOpen = false
            lyricsEditorPreviewMsg = null
            mediaBridge.loadTrack(
                url = track.filePath,
                autoPlay = autoPlay,
                crossfade = crossfade && isCrossfadeEnabled,
            )
            syncMediaSession(track, autoPlay)
        }

        fun togglePlayPause() {
            if (isPlaying) {
                isPlaying = false
                mediaBridge.pause()
                currentTimeSec = mediaBridge.getCurrentTimeSec()
                clearActiveSleepFadeIfTriggered()
                syncMediaSession(currentTrack, false)
            } else {
                clearActiveSleepFadeIfTriggered()
                isPlaying = true
                mediaBridge.play()
                syncMediaSession(currentTrack, true)
            }
            playSfxIfEnabled("selection")
            triggerHapticIfEnabled(10)
        }

        fun nextTrack(fromEnded: Boolean = false) {
            val list = latestNavListState.value
            if (list.isEmpty()) return
            if (isShuffle && list.size > 1) {
                val candidates = list.filter { it.id != currentTrack.id }
                if (candidates.isNotEmpty()) {
                    val next = candidates[Random.nextInt(candidates.size)]
                    switchTrack(next, autoPlay = true, crossfade = !fromEnded && isPlaying)
                    return
                }
            }
            val curIdx = list.indexOfFirst { it.id == currentTrack.id }
            if (fromEnded && repeatMode == "none" && curIdx == list.lastIndex) {
                isPlaying = false
                mediaBridge.pause()
                currentTimeSec = 0.0
                syncMediaSession(currentTrack, false)
                return
            }
            val nextIdx = if (curIdx < 0) 0 else (curIdx + 1) % list.size
            switchTrack(list[nextIdx], autoPlay = true, crossfade = !fromEnded && isPlaying)
        }

        fun prevTrack() {
            val liveSec = if (isPlaying) mediaBridge.getCurrentTimeSec() else currentTimeSec
            if (liveSec > 3.0) {
                mediaBridge.seekTo(0.0)
                currentTimeSec = 0.0
                return
            }
            val list = latestNavListState.value
            if (list.isEmpty()) return
            val curIdx = list.indexOfFirst { it.id == currentTrack.id }
            val prevIdx = if (curIdx < 0) 0 else (curIdx - 1 + list.size) % list.size
            switchTrack(list[prevIdx], autoPlay = true, crossfade = isPlaying)
        }

        fun handleTrackEnded() {
            if (sleepMode == "track" || sleepFadeTriggered) {
                val wasTrackMode = sleepMode == "track"
                mediaBridge.cancelActiveFade()
                sleepMode = "off"
                sleepRemainingSec = null
                sleepFadeTriggered = false
                isPlaying = false
                mediaBridge.pause()
                syncMediaSession(currentTrack, false)
                showToast(
                    message = if (wasTrackMode) {
                        "Hẹn giờ: Đã dừng phát sau khi hết bài"
                    } else {
                        "Hẹn giờ: Đã dừng phát nhạc"
                    },
                    iconGlyph = MinkoiIcons.Moon,
                )
                return
            }
            if (repeatMode == "one") {
                mediaBridge.seekTo(0.0)
                currentTimeSec = 0.0
                mediaBridge.play()
                isPlaying = true
                syncMediaSession(currentTrack, true)
                return
            }
            nextTrack(fromEnded = true)
        }

        fun selectPersonaByKey(personaKey: String) {
            personaWarmup?.second?.cancel()
            personaWarmup = null
            val mobile = latestIsMobileState.value
            if (personaKey == currentPersona.key) {
                val nextUrl = pickNextBanner(currentPersona, mobile, activeBannerUrl)
                if (nextUrl.isNotBlank()) {
                    activeBannerUrl = nextUrl
                }
                playSfxIfEnabled("selection")
                triggerHapticIfEnabled(10)
                showToast("Đổi hình nền · ${currentPersona.name}", MinkoiIcons.Sparkles)
            } else {
                val nextPersona = MinkoiCatalog.personaByKey(personaKey)
                currentPersona = nextPersona
                val nextUrl = pickNextBanner(nextPersona, mobile, null)
                if (nextUrl.isNotBlank()) {
                    activeBannerUrl = nextUrl
                }
                playSfxIfEnabled("persona")
                triggerHapticIfEnabled(12)
                showToast("Visual Theme: ${nextPersona.name}", MinkoiIcons.WandMagicSparkles)
            }
        }

        fun setZenModeEnabled(enabled: Boolean) {
            if (isZenMode == enabled) return
            overlayCoordinator.closeAll()
            // Palette state must NEVER survive a Zen exit (covers the `z` key and Dock exit).
            isZenPaletteOpen = false
            isZenMode = enabled
            if (enabled) {
                playSfxIfEnabled("chime")
            }
            triggerHapticIfEnabled(10)
        }

        fun toggleMute() {
            val next = !isMuted
            isMuted = next
            clearActiveSleepFadeIfTriggered()
            mediaBridge.setMuted(next)
            playSfxIfEnabled("selection")
            showToast(if (next) "Đã tắt tiếng" else "Đã bật âm thanh", if (next) MinkoiIcons.VolumeXmark else MinkoiIcons.VolumeHigh)
        }

        fun toggleShuffle() {
            val next = !isShuffle
            isShuffle = next
            mediaBridge.writeStorage(KEY_PLAYER_SHUFFLE, next.toString())
            playSfxIfEnabled("selection")
            triggerHapticIfEnabled(8)
            showToast(if (next) "Phát ngẫu nhiên: Bật" else "Phát ngẫu nhiên: Tắt", MinkoiIcons.Shuffle)
        }

        fun cycleRepeat() {
            val next = when (repeatMode) {
                "all" -> "one"
                "one" -> "none"
                else -> "all"
            }
            repeatMode = next
            mediaBridge.writeStorage(KEY_PLAYER_REPEAT, next)
            playSfxIfEnabled("selection")
            triggerHapticIfEnabled(8)
            val msg = when (next) {
                "one" -> "Lặp lại: 1 bài hiện tại"
                "none" -> "Lặp lại: Tắt"
                else -> "Lặp lại: Toàn bộ danh sách"
            }
            showToast(msg, MinkoiIcons.Repeat)
        }

        fun seekRelative(deltaSec: Double) {
            if (!deltaSec.isFinite()) return
            val effDur = sanitizeFiniteDouble(
                durationSec,
                min = 1.0,
                fallback = (currentTrack.durationMs / 1000.0).coerceAtLeast(1.0),
            )
            val rawBase = if (isPlaying) mediaBridge.getCurrentTimeSec() else currentTimeSec
            val base = sanitizeFiniteDouble(rawBase, min = 0.0, max = effDur, fallback = 0.0)
            val target = sanitizeFiniteDouble(base + deltaSec, min = 0.0, max = effDur, fallback = base)
            mediaBridge.seekTo(target)
            currentTimeSec = target
        }

        // ------------------------------------------------------------------
        // 5. Lifecycle Effects (Bootstrap, Fonts, Avatars, Banners, Timers)
        // ------------------------------------------------------------------
        // Initial audio DSP + track bootstrap + async Font Pack + Persona Avatars
        LaunchedEffect(mediaBridge) {
            mediaBridge.setVolume(volumePercent.intValue)
            mediaBridge.setMuted(isMuted)
            mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[speedIndex].rate)
            mediaBridge.setEqGains(eqGains)
            mediaBridge.setCrossfadeEnabled(isCrossfadeEnabled)
            mediaBridge.loadTrack(currentTrack.filePath, autoPlay = false, crossfade = false)
            syncMediaSession(currentTrack, false)

            coroutineScope {
                launch {
                    fonts = mediaBridge.loadFonts()
                }
                // PNG decode and Skia pixel conversion run synchronously on the UI thread
                // after fetch. Two concurrent cache hits used to land in the same frame.
                launch {
                    val remaining = MinkoiCatalog.personas.map { it.avatarPath }.toMutableSet()
                    val ready = mutableMapOf<String, ImageBitmap>()
                    val pending = mutableMapOf<String, Deferred<() -> ImageBitmap?>>()
                    var first = true
                    while (remaining.isNotEmpty()) {
                        // A track or persona switch can change priority during startup.
                        val hero = currentPersona.avatarPath
                        val album = MinkoiCatalog.personaByKey(currentTrack.personaKey).avatarPath
                        val path = when {
                            hero in remaining -> hero
                            album in remaining -> album
                            else -> remaining.first()
                        }
                        // Keep network overlap, but queue compressed bytes, not decoded pixels.
                        remaining.remove(path)
                        val fetch = pending.remove(path) ?: async { mediaBridge.prepareAvatar(path) }
                        if (!first && pending.isEmpty()) {
                            remaining.firstOrNull()?.let { next ->
                                pending[next] = async { mediaBridge.prepareAvatar(next) }
                            }
                        }
                        val decode = fetch.await()
                        if (!first) {
                            withFrameNanos { }
                            snapshotFlow { scrollState.isScrollInProgress }.first { !it }
                        }
                        first = false
                        decode()?.let { ready[path] = it }
                        if (ready.isNotEmpty() && (path == hero || path == album || ready.size >= 2 || remaining.isEmpty())) {
                            avatarBitmaps = avatarBitmaps + ready
                            ready.clear()
                        }
                    }
                }
            }
        }

        // Breakpoint switch (`>= 861dp` <-> `< 861dp`): swap pcBanners <-> phoneBanners & close overlays
        LaunchedEffect(isMobile, portraitViewport) {
            if (lastBannerMobileMode != isMobile) {
                lastBannerMobileMode = isMobile
                overlayCoordinator.closeAll()
            }
            val pool = if (usesPhoneBanner(isMobile)) currentPersona.phoneBanners else currentPersona.pcBanners
            if (activeBannerUrl !in pool) {
                val nextUrl = pickNextBanner(currentPersona, isMobile, null)
                if (nextUrl.isNotBlank()) {
                    activeBannerUrl = nextUrl
                }
            }
        }

        val viewportWidthPx = with(density) { maxWidth.roundToPx() }
        val viewportHeightPx = with(density) { viewportHeightDp.roundToPx() }
        // Cover-crop can need a wider source than the visible portion of the viewport.
        val wallpaperEdge = if (isMobile) {
            maxOf(viewportHeightPx, (viewportWidthPx * 2.18f).roundToInt())
        } else {
            maxOf(viewportWidthPx, viewportHeightPx * 2)
        }
        val wallpaperDecodePx = ((wallpaperEdge + 255) / 256 * 256).coerceIn(256, 3840)
        val latestWallpaperDecodePx by rememberUpdatedState(wallpaperDecodePx)
        val ambientSubject = remember(displayedBanner, viewportWidthPx, viewportHeightPx) {
            val bitmap = displayedBanner.bitmap
            val face = bannerFace(displayedBanner.url)
            if (bitmap == null || face == null || viewportWidthPx <= 0 || viewportHeightPx <= 0) {
                null
            } else {
                val width = viewportWidthPx.toFloat()
                val height = viewportHeightPx.toFloat()
                val frame = protectedBannerFrame(bitmap.width.toFloat(), bitmap.height.toFloat(), width, height, face)
                Rect(
                    (frame.left + frame.width * face.left / 1000f) / width,
                    (frame.top + frame.height * face.top / 1000f) / height,
                    (frame.left + frame.width * face.right / 1000f) / width,
                    (frame.top + frame.height * face.bottom / 1000f) / height,
                )
            }
        }

        suspend fun loadBanner(url: String, decodePx: Int, speculative: Boolean = false): ImageBitmap? {
            if (MinkoiCatalog.hasNativeBannerPool(url)) return mediaBridge.loadImageBitmap(url, decodePx, speculative)
            val highResolutionUrl = "banners-4k/${url.removePrefix("assets/banners/")}"
            return mediaBridge.loadImageBitmap(highResolutionUrl, decodePx, speculative)
                ?: mediaBridge.loadImageBitmap(url, decodePx, speculative)
        }

        // Retain the previous picture until the bridge decodes its replacement.
        LaunchedEffect(mediaBridge, activeBannerUrl, wallpaperDecodePx) {
            val url = activeBannerUrl
            if (url.isBlank()) return@LaunchedEffect
            val loaded = loadBanner(url, wallpaperDecodePx)
            if (loaded != null) {
                displayedBanner = DisplayedBanner(url, loaded)
            }
        }

        LaunchedEffect(mediaBridge) {
            // A slow or failed image must not trap the user on the loading screen.
            kotlinx.coroutines.withTimeoutOrNull(2200L) {
                snapshotFlow { displayedBanner.bitmap != null }.first { it }
            }
            mediaBridge.notifyAppMounted()
        }

        // One wake-up per swap while listening. Pauses and hidden tabs preserve the remainder.
        val bannerCountdown = remember(isZenMode, rotateZenBanners, activeBannerUrl) {
            mutableLongStateOf(Random.nextLong(60_000L, 120_001L))
        }
        LaunchedEffect(bannerCountdown, isPlaying, isPageVisible) {
            if (!isZenMode || !rotateZenBanners || !isPlaying || !isPageVisible) return@LaunchedEffect
            val started = TimeSource.Monotonic.markNow()
            try {
                delay(bannerCountdown.longValue)
                if (isZenMode && rotateZenBanners && isPlaying && !mediaBridge.isDocumentHidden()) {
                    val next = pickNextBanner(currentPersona, latestIsMobileState.value, displayedBanner.url)
                    if (next.isNotBlank()) activeBannerUrl = next
                }
            } finally {
                bannerCountdown.longValue =
                    (bannerCountdown.longValue - started.elapsedNow().inWholeMilliseconds).coerceAtLeast(0L)
            }
        }

        // Pre-baked `Smooth` COUI wallpaper + Zen ink contrast sample.
        // Rebuilt ONLY when (banner url, bitmap, mode, tier, viewport bucket) change.
        val viewportWidthBucket = couiViewportBucketPx(viewportWidthPx, 0)
        val viewportHeightBucket = couiViewportBucketPx(0, viewportHeightPx)
        LaunchedEffect(
            displayedBanner.url,
            displayedBanner.bitmap,
            isDark,
            effectivePerfTier,
            viewportWidthBucket,
            viewportHeightBucket,
            isMobile,
            isReducedMotion,
        ) {
            val banner = displayedBanner
            val bitmap = banner.bitmap
            if (bitmap == null) {
                wallpaperInkSample = WallpaperInkSample.DefaultDarkScene
                preBakedBackdrop = null
                preBakedCacheKey = ""
                preBakedCacheBitmap = null
                preBakedCache = null
                return@LaunchedEffect
            }
            val face = bannerFace(banner.url)
            val sampledInk = runCatching {
                sampleWallpaperZenInk(
                    source = bitmap,
                    viewportW = viewportWidthPx,
                    viewportH = viewportHeightPx,
                    isMobile = isMobile,
                    bannerScale = 1f,
                    face = face,
                )
            }.getOrNull() ?: WallpaperInkSample.DefaultDarkScene
            if (isZenMode && !isReducedMotion) {
                snapshotFlow { wallpaperTransition.currentState == banner }.first { it }
            }
            wallpaperInkSample = sampledInk

            if (effectivePerfTier == PerfTier.Smooth && !isReducedMotion) {
                val cacheKey = "${banner.url}|$viewportWidthBucket|$viewportHeightBucket|${if (isDark) 1 else 0}"
                val cached = if (preBakedCacheKey == cacheKey && preBakedCacheBitmap === bitmap) {
                    preBakedCache
                } else {
                    null
                }
                if (cached != null) {
                    preBakedBackdrop = cached
                } else {
                    val blurred = runCatching {
                        createPreBlurredWallpaper(
                            source = bitmap,
                            viewportW = viewportWidthPx,
                            viewportH = viewportHeightPx,
                            isDark = isDark,
                            blurRadiusPx = CouiMaterialBlurDefaults.card(isDark).blurRadiusPx,
                            face = face,
                        )
                    }.getOrNull()
                    if (blurred == null) {
                        preBakedBackdrop = null
                    } else {
                        if (preBakedBackdrop != null) {
                            snapshotFlow { wallpaperTransition.currentState == banner }.first { it }
                        }
                        val built = CouiPreBakedBackdrop(
                            blurredBitmap = blurred,
                            viewportWidthPx = viewportWidthPx,
                            viewportHeightPx = viewportHeightPx,
                            usePreBakedSmooth = true,
                        )
                        preBakedCacheKey = cacheKey
                        preBakedCacheBitmap = bitmap
                        preBakedCache = built
                        preBakedBackdrop = built
                    }
                }
            } else {
                preBakedBackdrop = null
            }
        }

        // Measure steady foreground rendering only. Hidden tabs, wallpaper swaps,
        // and explicit quality modes must not contribute to an Auto decision.
        val isWallpaperTransitioning = wallpaperTransition.isRunning
        LaunchedEffect(perfEngine, isPageVisible, density.density, viewportWidthBucket) {
            perfEngine.resetCadence()
        }
        LaunchedEffect(perfEngine, perfMode, isPlaying, isZenMode, driftActive, isWallpaperTransitioning, density.density, viewportWidthBucket) {
            if (perfMode != PerfMode.Auto || !driftActive || isWallpaperTransitioning) {
                return@LaunchedEffect
            }
            perfEngine.resetFrameStreaks()
            delay(350L)
            val samples = driftFrames.samples
            while (true) {
                driftFrames.collect()
                val count = driftFrames.count
                val total = driftFrames.total
                if (!isPageVisible || mediaBridge.isDocumentHidden() || wallpaperTransition.isRunning) break
                if (count >= 8 || total >= 1_000f) {
                    samples.sort(0, count)
                    // Use the 20th percentile: a single short rAF interval after
                    // a stall doesn't prove that a faster display mode is active.
                    val tier = perfEngine.recordFrameWindow(
                        avgMs = total / count,
                        p95Ms = samples[((count - 1) * 0.95f).toInt()],
                        p10Ms = samples[((count - 1) * 0.20f).toInt()],
                    )
                    if (tier != effectivePerfTier) {
                        // Rebuilding a backdrop in the middle of a fling causes
                        // precisely the hitch the automatic mode is trying to avoid.
                        snapshotFlow { scrollState.isScrollInProgress }.first { !it }
                        effectivePerfTier = tier
                    }
                }
                if (!isPlaying) perfEngine.consumeIdleProbe()
                delay(if (isPlaying || perfEngine.idleProbesRemaining > 0) 600L else 3_000L)
            }
        }

        // Document chrome: per-track title + theme-color meta (prefers-color-scheme aware).
        LaunchedEffect(currentTrack.id, currentPersona.key) {
            mediaBridge.setDocumentTitle("${currentTrack.name} · ${currentPersona.name} — MINKOI")
        }
        LaunchedEffect(isDark) {
            mediaBridge.setDocumentTheme(isDark)
        }

        // Reactive prefers-reduced-motion.
        DisposableEffect(mediaBridge) {
            val unregister = mediaBridge.observeReducedMotion { reduced ->
                isReducedMotion = reduced
            }
            onDispose { unregister() }
        }

        // Follow live OS colour-scheme changes only while the user has not picked a theme.
        val latestHasExplicitTheme = rememberUpdatedState(hasExplicitTheme)
        DisposableEffect(mediaBridge) {
            val unregister = mediaBridge.observeSystemLightMode { systemLight ->
                if (!latestHasExplicitTheme.value) {
                    isDark = !systemLight
                }
            }
            onDispose { unregister() }
        }

        // `<audio>` error surface (generic copy only; zero device/brand names).
        DisposableEffect(mediaBridge) {
            val unregister = mediaBridge.setAudioErrorCallback(
                onError = { code, _ ->
                    audioErrorMessage = if (code > 0) {
                        "Không phát được bài này (mã lỗi $code)"
                    } else {
                        "Không phát được bài này"
                    }
                },
                onCleared = { audioErrorMessage = null },
            )
            onDispose { unregister() }
        }

        // 5.5 persistence: persona index, 0-based playlist index & mute-safe volume.
        LaunchedEffect(currentPersona.key) {
            val idx = MinkoiCatalog.personas.indexOfFirst { it.key == currentPersona.key }
            if (idx >= 0) mediaBridge.writeStorage(KEY_PERSONA_INDEX, idx.toString())
        }
        LaunchedEffect(currentTrack.id) {
            val idx = MinkoiCatalog.displayPlaylist.indexOfFirst { it.id == currentTrack.id }
            if (idx >= 0) mediaBridge.writeStorage(KEY_PLAYER_TRACK_IDX, idx.toString())
        }
        LaunchedEffect(mediaBridge) {
            snapshotFlow { volumePercent.intValue }.collect { percent ->
                mediaBridge.writeStorage(KEY_PLAYER_VOLUME, percent.toString())
            }
        }

        // Coarse playback polling (250ms ONLY while playing -> ZERO timers while paused for LTPO!)
        val latestHandleTrackEnded by rememberUpdatedState(::handleTrackEnded)
        LaunchedEffect(isPlaying, currentTrack.id) {
            if (!isPlaying) return@LaunchedEffect
            while (true) {
                if (mediaBridge.consumeTrackEnded()) {
                    latestHandleTrackEnded()
                    delay(250L)
                    continue
                }
                if (!isScrubbing) {
                    val livePos = mediaBridge.getCurrentTimeSec()
                    if (livePos.isFinite() && livePos >= 0.0) {
                        currentTimeSec = livePos
                    }
                }
                val liveDur = mediaBridge.getDurationSec()
                if (liveDur.isFinite() && liveDur > 0.0) {
                    durationSec = liveDur
                }
                delay(250L)
            }
        }

        // ICT Live Clock (1000ms on BOTH Desktop & Mobile; paused in Zen / hidden tab)
        LaunchedEffect(mediaBridge, isZenMode, visibilityEpoch) {
            if (isZenMode || mediaBridge.isDocumentHidden()) return@LaunchedEffect
            while (!mediaBridge.isDocumentHidden()) {
                val nowMs = Clock.System.now().toEpochMilliseconds()
                wallClock.value = mediaBridge.getCurrentClockText()
                delay(1008L - nowMs.mod(1000L))
            }
        }

        val lyricsSurfaceMounted = (isZenMode && showZenLyrics) || overlayCoordinator.isOpen(MinkoiOverlayId.Lyrics)
        val runLiveLyricsClock = isPlaying && lyricsSurfaceMounted && isPageVisible
        // Mirror coarse state without overwriting the live playhead between consecutive frames.
        LaunchedEffect(durationSec) {
            playbackClock.durationSec = durationSec
        }
        LaunchedEffect(runLiveLyricsClock) {
            if (runLiveLyricsClock) return@LaunchedEffect
            snapshotFlow { currentTimeSec }.collect { seconds ->
                if (!playbackClock.isScrubbingOrHovering) {
                    playbackClock.livePlaybackMs = (seconds * 1000.0).toLong().coerceAtLeast(0L)
                }
            }
        }

        // Sample the audio clock on display frames while a visible lyrics surface needs it.
        LaunchedEffect(runLiveLyricsClock, currentTrack.id) {
            if (!runLiveLyricsClock) return@LaunchedEffect
            while (true) {
                withFrameNanos {
                    val live = mediaBridge.getCurrentTimeSec()
                    if (live.isFinite() && live >= 0.0) {
                        playbackClock.livePlaybackMs = (live * 1000.0).toLong().coerceAtLeast(0L)
                    }
                }
            }
        }

        // Reset Lyrics Editor sub-view and text-input focus guard when overlays dismiss or switch away
        LaunchedEffect(overlayCoordinator.active) {
            if (overlayCoordinator.active != MinkoiOverlayId.Lyrics && isLyricsEditorOpen) {
                isLyricsEditorOpen = false
                lyricsEditorPreviewMsg = null
            }
            if (overlayCoordinator.active == MinkoiOverlayId.None) {
                isTextInputFocused = false
            }
        }

        // External OS MediaSession / Bluetooth / headphone / autoplay-rejection playback sync
        val latestOnExternalPlayingChanged by rememberUpdatedState<(Boolean) -> Unit> { playing ->
            if (isPlaying != playing) {
                isPlaying = playing
                if (!playing) {
                    val pos = mediaBridge.getCurrentTimeSec()
                    if (pos.isFinite() && pos >= 0.0) {
                        currentTimeSec = pos
                    }
                }
                clearActiveSleepFadeIfTriggered()
                syncMediaSession(currentTrack, playing)
            }
        }
        val latestOnExternalSeeked by rememberUpdatedState<(Double) -> Unit> { sec ->
            if (!isScrubbing && sec.isFinite() && sec >= 0.0) {
                val effDur = sanitizeFiniteDouble(
                    durationSec,
                    min = 1.0,
                    fallback = (currentTrack.durationMs / 1000.0).coerceAtLeast(1.0),
                )
                currentTimeSec = sanitizeFiniteDouble(sec, min = 0.0, max = effDur, fallback = 0.0)
                syncMediaSession(currentTrack, isPlaying)
            }
        }
        val latestOnExternalPrevTrack by rememberUpdatedState(::prevTrack)
        val latestOnExternalNextTrack by rememberUpdatedState { nextTrack(fromEnded = false) }
        DisposableEffect(mediaBridge) {
            val unregister = mediaBridge.setExternalPlaybackCallbacks(
                onPlayingChanged = { latestOnExternalPlayingChanged(it) },
                onSeeked = { latestOnExternalSeeked(it) },
                onPrevTrack = { latestOnExternalPrevTrack() },
                onNextTrack = { latestOnExternalNextTrack() },
            )
            onDispose { unregister() }
        }

        // Async Lyrics V2 loader + Track 14 Policy Guard (ALWAYS enforced on playback load; safe on SPA HTML/malformed input)
        LaunchedEffect(currentTrack.id, lyricsReloadEpoch) {
            val track = currentTrack
            val storedOffset = mediaBridge.readStorage("$KEY_LYRICS_OFFSET_PREFIX${track.id}")
                ?.toFloatOrNull()
                ?.takeIf(Float::isFinite)
            val legacyOffset = runCatching {
                LyricsEngine.parseLegacyV2Offset(mediaBridge.readStorage(KEY_LYRICS_OFFSETS_V2), track)
            }.getOrNull()
            lyricsOffsetSec = (storedOffset ?: legacyOffset ?: 0f)
                .coerceIn(LyricsEngine.MIN_OFFSET_SEC, LyricsEngine.MAX_OFFSET_SEC)

            val storedCustom = mediaBridge.readStorage("$KEY_LYRICS_CUSTOM_PREFIX${track.id}")
            val customResolved = resolveStoredCustomLyrics(
                storedValue = storedCustom,
                legacyRawJson = mediaBridge.readStorage(KEY_LYRICS_CUSTOM_V2),
                track = track,
            )
            val customRaw = customResolved.rawText

            val resolvedDoc: LyricsDocument = if (customRaw != null) {
                parseCustomLyricsSafely(customRaw, track)
            } else {
                lyricsDoc = null
                lyricsDiagnostics = null
                val rawJson = MinkoiCatalog.lyricsSourcePath(track.id)?.let { mediaBridge.fetchLyricsJson(it) }
                parseRepositoryLyricsSafely(rawJson, track)
            }

            if (customResolved.migratedFromLegacy && customRaw != null) {
                mediaBridge.writeStorage("$KEY_LYRICS_CUSTOM_PREFIX${track.id}", customRaw)
            }

            lyricsDoc = resolvedDoc
            lyricsDiagnostics = LyricsEngine.analyzeDiagnostics(
                doc = resolvedDoc,
                track = track,
                audioDurationSec = durationSec.takeIf { it.isFinite() && it > 0.0 },
            )
        }

        // Sleep Timer countdown (`15/30/45/60` min) anchored to monotonic deadline + 5s gentle fadeOutAndPause
        LaunchedEffect(sleepMode, sleepSessionId) {
            val mins = MinkoiCatalog.sleepOptions.firstOrNull { it.id == sleepMode }?.minutes ?: return@LaunchedEffect
            val startMark = TimeSource.Monotonic.markNow()
            val totalDuration = mins.minutes
            while (true) {
                val remainingMs = (totalDuration - startMark.elapsedNow()).inWholeMilliseconds
                val remainingSec = if (remainingMs <= 0L) 0 else ceil(remainingMs / 1000.0).toInt()
                sleepRemainingSec = remainingSec

                if (remainingMs <= 0L) {
                    if (!sleepFadeTriggered) {
                        sleepFadeTriggered = true
                        showToast("Hẹn giờ: Đã dừng phát nhạc", MinkoiIcons.Moon)
                        mediaBridge.fadeOutAndPause(0f) {
                            isPlaying = false
                            sleepMode = "off"
                            sleepRemainingSec = null
                            sleepFadeTriggered = false
                            syncMediaSession(currentTrack, false)
                        }
                    }
                    break
                }

                if (remainingSec <= 5 && !sleepFadeTriggered) {
                    sleepFadeTriggered = true
                    val fadeDurationSec = (remainingMs / 1000.0).toFloat().coerceIn(0.25f, 5f)
                    showToast("Hẹn giờ: Đang giảm dần âm lượng và tắt nhạc", MinkoiIcons.Moon)
                    mediaBridge.fadeOutAndPause(fadeDurationSec) {
                        isPlaying = false
                        sleepMode = "off"
                        sleepRemainingSec = null
                        sleepFadeTriggered = false
                        syncMediaSession(currentTrack, false)
                    }
                }

                val nextStepMs = if (remainingMs <= 1000L) remainingMs.coerceAtLeast(50L) else 1000L
                delay(nextStepMs)
            }
        }

        // Dormant Lanyard Discord Presence poller (ZERO HTTP requests when DISCORD_USER_ID is empty!)
        LaunchedEffect(visibilityEpoch) {
            if (!isValidDiscordUserId(DISCORD_USER_ID)) return@LaunchedEffect
            while (true) {
                if (!mediaBridge.isDocumentHidden()) {
                    val fetched = mediaBridge.fetchDiscordPresence(DISCORD_USER_ID)
                    if (fetched != null) {
                        discordPresence = fetched
                    }
                }
                delay(30_000L)
            }
        }

        // Zen Screen Wake Lock + automatic re-acquire on tab visibility resume
        LaunchedEffect(isZenMode, visibilityEpoch) {
            if (isZenMode && !mediaBridge.isDocumentHidden()) {
                mediaBridge.setZenWakeLock(true)
            } else if (!isZenMode) {
                mediaBridge.setZenWakeLock(false)
            }
        }
        DisposableEffect(mediaBridge) {
            onDispose {
                mediaBridge.setZenWakeLock(false)
            }
        }

        // Global Keyboard Shortcuts (always fresh via rememberUpdatedState)
        val pageStepPx = remember(viewportHeightDp, density) {
            with(density) { (viewportHeightDp * 0.78f).roundToPx().coerceAtLeast(240) }
        }
        val latestKeyboardDispatch by rememberUpdatedState(
            fun(key: String, shift: Boolean, ctrlOrMeta: Boolean, inInput: Boolean): Boolean {
                if (!shouldHandleGlobalShortcut(
                        key = key,
                        ctrlOrMeta = ctrlOrMeta,
                        domInInput = inInput,
                        composeTextInputFocused = isTextInputFocused,
                        isSliderFocused = isSliderFocused,
                        shift = shift,
                    )
                ) {
                    return false
                }
                if (key == "Escape") {
                    val playlistOpen = overlayCoordinator.isOpen(MinkoiOverlayId.Playlist)
                    return when (
                        resolveEscapeAction(
                            playlistOpen = playlistOpen,
                            playlistSearchQuery = playlistSearchQuery,
                            isZenMode = isZenMode,
                            isZenPaletteOpen = isZenPaletteOpen,
                            isLyricsEditorOpen = isLyricsEditorOpen &&
                                overlayCoordinator.isOpen(MinkoiOverlayId.Lyrics),
                        )
                    ) {
                        EscapeAction.CloseZenPalette -> {
                            isZenPaletteOpen = false
                            true
                        }
                        EscapeAction.CloseLyricsEditor -> {
                            isLyricsEditorOpen = false
                            lyricsEditorPreviewMsg = null
                            isTextInputFocused = false
                            true
                        }
                        EscapeAction.ClearPlaylistSearch -> {
                            playlistSearchQuery = ""
                            isTextInputFocused = false
                            true
                        }
                        EscapeAction.ClosePlaylist -> {
                            overlayCoordinator.closeAll()
                            isTextInputFocused = false
                            true
                        }
                        EscapeAction.ExitZen -> {
                            setZenModeEnabled(false)
                            true
                        }
                        EscapeAction.None -> {
                            if (overlayCoordinator.active != MinkoiOverlayId.None) {
                                overlayCoordinator.closeAll()
                                isTextInputFocused = false
                                true
                            } else {
                                false
                            }
                        }
                    }
                }

                return when (key) {
                    " ", "Spacebar" -> {
                        if (overlayCoordinator.active != MinkoiOverlayId.None || isZenPaletteOpen) return false
                        togglePlayPause()
                        true
                    }
                    "z", "Z" -> {
                        setZenModeEnabled(!isZenMode)
                        true
                    }
                    "m", "M" -> {
                        toggleMute()
                        true
                    }
                    "j", "J" -> {
                        prevTrack()
                        true
                    }
                    "k", "K" -> {
                        nextTrack(fromEnded = false)
                        true
                    }
                    "s", "S" -> {
                        toggleShuffle()
                        true
                    }
                    "r", "R" -> {
                        cycleRepeat()
                        true
                    }
                    "ArrowLeft" -> {
                        if (shift) prevTrack() else seekRelative(-5.0)
                        true
                    }
                    "ArrowRight" -> {
                        if (shift) nextTrack(fromEnded = false) else seekRelative(5.0)
                        true
                    }
                    "1", "2", "3", "4", "5", "6", "7", "8" -> {
                        val idx = key[0] - '1'
                        MinkoiCatalog.personas.getOrNull(idx)?.let { persona ->
                            selectPersonaByKey(persona.key)
                            true
                        } ?: false
                    }
                    "PageDown" -> {
                        if (isDesktop && !isZenMode && overlayCoordinator.active == MinkoiOverlayId.None) {
                            scope.launch {
                                scrollState.animateScrollTo((scrollState.value + pageStepPx).coerceAtMost(scrollState.maxValue))
                            }
                            true
                        } else {
                            false
                        }
                    }
                    "PageUp" -> {
                        if (isDesktop && !isZenMode && overlayCoordinator.active == MinkoiOverlayId.None) {
                            scope.launch {
                                scrollState.animateScrollTo((scrollState.value - pageStepPx).coerceAtLeast(0))
                            }
                            true
                        } else {
                            false
                        }
                    }
                    "Home" -> {
                        if (isDesktop && !isZenMode && overlayCoordinator.active == MinkoiOverlayId.None) {
                            scope.launch { scrollState.animateScrollTo(0) }
                            true
                        } else {
                            false
                        }
                    }
                    "End" -> {
                        if (isDesktop && !isZenMode && overlayCoordinator.active == MinkoiOverlayId.None) {
                            scope.launch { scrollState.animateScrollTo(scrollState.maxValue) }
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            },
        )
        DisposableEffect(mediaBridge) {
            mediaBridge.registerKeyboardHandler { key, shift, ctrlOrMeta, inInput ->
                latestKeyboardDispatch(key, shift, ctrlOrMeta, inInput)
            }
            onDispose {
                mediaBridge.registerKeyboardHandler { _, _, _, _ -> false }
            }
        }

        // ------------------------------------------------------------------
        // 6. Snapshot State & Typed Actions for Desktop / Mobile Shells
        // ------------------------------------------------------------------
        // ------------------------------------------------------------------
        // Task 7: perf tier / Zen lyric colours / metadata / legacy compare
        // ------------------------------------------------------------------
        fun applyPerfMode(mode: PerfMode) {
            perfEngine.setUserMode(mode)
            perfMode = mode
            mediaBridge.writeStorage(KEY_PERF_MODE, mode.storageKey)
            effectivePerfTier = perfEngine.effectiveTier
        }

        fun cyclePerfMode() {
            val next = PerfMode.next(perfMode)
            applyPerfMode(next)
            playSfxIfEnabled("selection")
            triggerHapticIfEnabled(8)
            showToast("Hiệu năng: ${next.labelVi}", MinkoiIcons.Bolt)
        }

        fun selectZenColorPreset(preset: ZenLyricColorPreset) {
            zenLyricColorPreset = preset
            mediaBridge.writeStorage(KEY_ZEN_LYRIC_COLOR, preset.key)
            playSfxIfEnabled("selection")
        }

        fun selectZenCustomHex(hex: Long) {
            val opaque = hex or 0xFF000000L
            zenLyricCustomHex = opaque
            zenLyricColorPreset = ZenLyricColorPreset.Custom
            mediaBridge.writeStorage(KEY_ZEN_LYRIC_CUSTOM_HEX, opaque.toString())
            mediaBridge.writeStorage(KEY_ZEN_LYRIC_COLOR, ZenLyricColorPreset.Custom.key)
            playSfxIfEnabled("selection")
        }

        fun toggleZenLayerHarmony() {
            val next = ZenLyricLayerHarmony.toggle(zenLyricHarmony)
            zenLyricHarmony = next
            mediaBridge.writeStorage(KEY_ZEN_LYRIC_HARMONY, next.key)
            playSfxIfEnabled("selection")
            showToast("Màu chữ Zen: ${next.labelVi}", MinkoiIcons.WandMagicSparkles)
        }

        fun toggleZenLyricMotion() {
            zenLyricMotion = !zenLyricMotion
            mediaBridge.writeStorage(KEY_ZEN_LYRIC_MOTION, if (zenLyricMotion) "1" else "0")
            playSfxIfEnabled("selection")
        }

        fun retryAudioForCurrentTrack() {
            audioErrorMessage = null
            mediaBridge.loadTrack(
                url = currentTrack.filePath,
                autoPlay = isPlaying,
                crossfade = false,
            )
        }

        fun skipBrokenTrack() {
            audioErrorMessage = null
            nextTrack(fromEnded = false)
        }

        fun openSpotifyMetadata() {
            val url = MinkoiCatalog.spotifyUrlFor(currentTrack)
            if (url.isNullOrBlank()) {
                showToast("Bài này chưa có Spotify metadata", MinkoiIcons.CircleInfo)
                return
            }
            mediaBridge.openExternalUrl(url)
            showToast("Đang mở Spotify metadata", MinkoiIcons.Spotify)
        }

        fun compareLegacyLyrics() {
            val legacyJson = mediaBridge.readStorage(KEY_LYRICS_CUSTOM_V2)
            val raw = resolveCustomLyricsRawText(
                storedValue = null,
                legacyRawJson = legacyJson,
                track = currentTrack,
            )
            if (raw.isNullOrBlank()) {
                showToast("Không tìm thấy dữ liệu lyrics cũ để đối chiếu", MinkoiIcons.CircleInfo)
                return
            }
            lyricsEditorDraft = raw
            isLyricsEditorOpen = true
            overlayCoordinator.open(MinkoiOverlayId.Lyrics)
            showToast("Đã nạp dữ liệu lyrics cũ để đối chiếu", MinkoiIcons.RotateLeft)
        }

        fun inspectTrack14Transcript() {
            // The legacy 5.5 `js/lyrics/data/track-14.json` draft is NOT bundled into the Wasm
            // build, so it must never be fetched here (that would be a guaranteed 404). Only an
            // already-imported transcript can be inspected offline.
            val legacyJson = mediaBridge.readStorage(KEY_LYRICS_CUSTOM_V2)
            val raw = resolveCustomLyricsRawText(
                storedValue = null,
                legacyRawJson = legacyJson,
                track = currentTrack,
            )
            if (raw.isNullOrBlank()) {
                showToast(
                    "Transcript chưa xác minh chỉ có trong bản legacy — hãy nhập tay để đối chiếu",
                    MinkoiIcons.CircleInfo,
                )
                return
            }
            lyricsEditorDraft = raw
            isLyricsEditorOpen = true
            overlayCoordinator.open(MinkoiOverlayId.Lyrics)
        }

        fun warmupPersonaBanner(personaKey: String, isHovered: Boolean) {
            if (!isHovered && personaWarmup?.first != personaKey) return
            personaWarmup?.second?.cancel()
            personaWarmup = null
            if (!isHovered || !hardwareProfile.allowPrefetch() || isReducedMotion ||
                scrollState.isScrollInProgress || isZenMode
            ) return
            val persona = MinkoiCatalog.findPersonaByKey(personaKey) ?: return
            val hoverScrollY = scrollState.value
            val job = scope.launch {
                // Scrolling a card under a stationary mouse generates Enter too. Never
                // start a speculative wallpaper fetch for a card moving past the pointer.
                delay(200L)
                if (scrollState.value != hoverScrollY || scrollState.isScrollInProgress ||
                    latestIsMobileState.value || mediaBridge.isDocumentHidden() || isZenMode
                ) return@launch
                val exclude = activeBannerUrl.takeIf { currentPersona.key == persona.key }
                val url = pickNextBanner(persona, mobile = false, excludeUrl = exclude, commit = false)
                if (url.isNotBlank()) loadBanner(url, latestWallpaperDecodePx, speculative = true)
            }
            personaWarmup = personaKey to job
        }

        val trackIndexInList = remember(currentTrack.id) {
            MinkoiCatalog.displayPlaylist.indexOfFirst { it.id == currentTrack.id }.coerceAtLeast(0) + 1
        }
        val uiState = MinkoiUiState(
            isDark = isDark,
            currentPersona = currentPersona,
            currentTrack = currentTrack,
            trackIndexDisplay = trackIndexInList,
            totalTracksCount = MinkoiCatalog.displayPlaylist.size,
            isPlaying = isPlaying,
            currentTime = playbackClock.position,
            durationSec = durationSec,
            isRemainingTimeMode = isRemainingTimeMode,
            volumePercent = volumePercent,
            isMuted = isMuted,
            speedIndex = speedIndex,
            isShuffle = isShuffle,
            repeatMode = repeatMode,
            activeFilter = activeFilter,
            favoriteIds = favoriteIds,
            filteredTracks = filteredTracks,
            eqPresetId = eqPresetId,
            eqGains = eqGains,
            isCrossfadeEnabled = isCrossfadeEnabled,
            sleepMode = sleepMode,
            sleepRemainingSec = sleepRemainingSec,
            visualizerStyle = visualizerStyle,
            vizIntensity = vizIntensity,
            vizReactivity = vizReactivity,
            lyricsDoc = lyricsDoc,
            lyricsDiagnostics = lyricsDiagnostics,
            lyricsLayerMode = lyricsLayerMode,
            lyricsViewMode = lyricsViewMode,
            lyricsOffsetSec = lyricsOffsetSec,
            isTapSyncMode = isTapSyncMode,
            isLyricsEditorOpen = isLyricsEditorOpen,
            lyricsEditorDraft = lyricsEditorDraft,
            lyricsEditorPreviewMsg = lyricsEditorPreviewMsg,
            playlistSearchQuery = playlistSearchQuery,
            wallClock = wallClock,
            discordPresence = discordPresence,
            sfxEnabled = sfxEnabled,
            hapticEnabled = hapticEnabled,
            iqooNoticeDismissed = iqooNoticeDismissed,
            avatarBitmaps = avatarBitmaps,
            perfMode = perfMode,
            effectivePerfTier = effectivePerfTier,
            zenLyricColorPreset = zenLyricColorPreset,
            zenLyricCustomHex = zenLyricCustomHex,
            zenLyricHarmony = zenLyricHarmony,
            audioErrorMessage = audioErrorMessage,
            isHapticSupported = isHapticSupported,
            isReducedMotion = isReducedMotion,
        )

        val uiActions = remember(mediaBridge, overlayCoordinator, scope) {
            MinkoiUiActions(
                onTogglePlay = ::togglePlayPause,
                onPrevTrack = ::prevTrack,
                onNextTrack = { nextTrack(fromEnded = false) },
                onSeekPreview = { sec ->
                    if (sec.isFinite()) {
                        isScrubbing = true
                        val effDur = sanitizeFiniteDouble(
                            durationSec,
                            min = 1.0,
                            fallback = (currentTrack.durationMs / 1000.0).coerceAtLeast(1.0),
                        )
                        currentTimeSec = sanitizeFiniteDouble(sec, min = 0.0, max = effDur, fallback = 0.0)
                    }
                },
                onSeekCommit = { sec ->
                    isScrubbing = false
                    if (sec.isFinite()) {
                        val effDur = sanitizeFiniteDouble(
                            durationSec,
                            min = 1.0,
                            fallback = (currentTrack.durationMs / 1000.0).coerceAtLeast(1.0),
                        )
                        val target = sanitizeFiniteDouble(sec, min = 0.0, max = effDur, fallback = 0.0)
                        mediaBridge.seekTo(target)
                        currentTimeSec = target
                    }
                },
                onToggleRemainingTime = {
                    isRemainingTimeMode = !isRemainingTimeMode
                    playSfxIfEnabled("selection")
                },
                onVolumeChange = { pct ->
                    val clamped = pct.coerceIn(0, 100)
                    volumePercent.intValue = clamped
                    clearActiveSleepFadeIfTriggered()
                    if (isMuted && clamped > 0) {
                        isMuted = false
                        mediaBridge.setMuted(false)
                    }
                    mediaBridge.setVolume(clamped)
                },
                onToggleMute = ::toggleMute,
                onCycleSpeed = {
                    val nextIdx = (speedIndex + 1) % MinkoiCatalog.speedPresets.size
                    speedIndex = nextIdx
                    val preset = MinkoiCatalog.speedPresets[nextIdx]
                    mediaBridge.setPlaybackRate(preset.rate)
                    mediaBridge.writeStorage(KEY_PLAYER_SPEED_IDX, nextIdx.toString())
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(8)
                    showToast(preset.toast, MinkoiIcons.Bolt)
                },
                onToggleShuffle = ::toggleShuffle,
                onCycleRepeat = ::cycleRepeat,
                onSelectFilter = { filterId ->
                    activeFilter = filterId
                    mediaBridge.writeStorage(KEY_PLAYER_FILTER, filterId)
                    playSfxIfEnabled("tab")
                    triggerHapticIfEnabled(8)
                    val nextList = MinkoiCatalog.filteredTracks(filterId, favoriteIds)
                    if (nextList.isNotEmpty() && nextList.none { it.id == currentTrack.id }) {
                        switchTrack(nextList.first(), autoPlay = isPlaying, crossfade = isPlaying)
                    }
                },
                onSelectTrack = { track ->
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(10)
                    switchTrack(track, autoPlay = true, crossfade = isPlaying)
                },
                onToggleFavorite = { trackId ->
                    val wasFav = trackId in favoriteIds
                    val nextFavs = if (wasFav) favoriteIds - trackId else favoriteIds + trackId
                    favoriteIds = nextFavs
                    mediaBridge.writeStorage(KEY_FAV_TRACKS, serializeIntSet(nextFavs))
                    val resolvedFilter = MinkoiCatalog.resolveActiveFilterAfterFavoriteRemoval(activeFilter, nextFavs.size)
                    if (resolvedFilter != activeFilter) {
                        activeFilter = resolvedFilter
                        mediaBridge.writeStorage(KEY_PLAYER_FILTER, resolvedFilter)
                    }
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(10)
                    showToast(
                        message = if (wasFav) "Đã xóa khỏi danh sách yêu thích" else "Đã thêm vào danh sách yêu thích",
                        iconGlyph = MinkoiIcons.Heart,
                    )
                },
                onPlaylistSearchChange = { query ->
                    playlistSearchQuery = query
                },
                onCategoryTagClick = {
                    val ownerKey = currentTrack.personaKey
                    activeFilter = ownerKey
                    mediaBridge.writeStorage(KEY_PLAYER_FILTER, ownerKey)
                    overlayCoordinator.open(MinkoiOverlayId.Playlist)
                    playSfxIfEnabled("menu_open")
                },
                onSelectPersona = ::selectPersonaByKey,
                onCycleAvatarPersona = {
                    val nextIdx = (currentPersona.id + 1) % MinkoiCatalog.personas.size
                    selectPersonaByKey(MinkoiCatalog.personas[nextIdx].key)
                },
                onAddNewPersonaClick = {
                    playSfxIfEnabled("selection")
                    showToast("Tính năng thêm Waifu Persona tùy chỉnh đang được chuẩn bị", MinkoiIcons.Sparkles)
                },
                onEqBandChange = { bandIndex, gainDb ->
                    if (bandIndex in 0..4 && gainDb.isFinite()) {
                        val clamped = sanitizeFiniteFloat(gainDb, -12f, 12f, 0f)
                        val updated = eqGains.toMutableList().apply {
                            while (size < 5) add(0f)
                            this[bandIndex] = clamped
                        }
                        eqGains = updated
                        eqPresetId = "custom"
                        mediaBridge.setEqBandGain(bandIndex, clamped)
                        mediaBridge.writeStorage(KEY_AUDIO_FX, "custom")
                        mediaBridge.writeStorage(KEY_EQ_CUSTOM_GAINS, serializeEqGains(updated))
                    }
                },
                onSelectEqPreset = { presetId ->
                    val preset = MinkoiCatalog.eqPresets.firstOrNull { it.id == presetId }
                    val gains = preset?.gains ?: listOf(0f, 0f, 0f, 0f, 0f)
                    eqPresetId = preset?.id ?: "hifi"
                    eqGains = gains
                    mediaBridge.setEqGains(gains)
                    mediaBridge.writeStorage(KEY_AUDIO_FX, eqPresetId)
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(8)
                    showToast("Equalizer: ${preset?.name ?: eqPresetId}", MinkoiIcons.Sliders)
                },
                onToggleCrossfade = { enabled ->
                    isCrossfadeEnabled = enabled
                    mediaBridge.setCrossfadeEnabled(enabled)
                    mediaBridge.writeStorage(KEY_CROSSFADE, enabled.toString())
                    playSfxIfEnabled("selection")
                    showToast(
                        message = if (enabled) "Crossfade: Đang bật (0.5s hòa âm)" else "Crossfade: Đã tắt",
                        iconGlyph = MinkoiIcons.Sliders,
                    )
                },
                onSelectSleepMode = { optionId ->
                    mediaBridge.cancelActiveFade()
                    sleepFadeTriggered = false
                    sleepSessionId += 1
                    sleepMode = optionId
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(8)
                    when (optionId) {
                        "off" -> {
                            sleepRemainingSec = null
                            showToast("Đã tắt hẹn giờ", MinkoiIcons.Clock)
                        }
                        "track" -> {
                            sleepRemainingSec = null
                            showToast("Sẽ dừng sau khi hết bài", MinkoiIcons.Moon)
                        }
                        else -> {
                            val mins = MinkoiCatalog.sleepOptions.firstOrNull { it.id == optionId }?.minutes
                            if (mins != null) {
                                sleepRemainingSec = mins * 60
                                showToast("Hẹn giờ tắt sau $mins phút", MinkoiIcons.Clock)
                            } else {
                                sleepMode = "off"
                                sleepRemainingSec = null
                            }
                        }
                    }
                },
                onSelectVisualizerStyle = { styleId ->
                    val normalized = normalizeVisualizerStyleId(styleId)
                    visualizerStyle = normalized
                    mediaBridge.writeStorage(KEY_VIZ_STYLE, normalized)
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(8)
                },
                onVizIntensityChange = { value ->
                    if (value.isFinite()) {
                        val clamped = sanitizeFiniteFloat(value, 0.55f, 1.40f, 1.0f)
                        vizIntensity = clamped
                        mediaBridge.writeStorage(KEY_VIZ_INTENSITY, clamped.toString())
                    }
                },
                onVizReactivityChange = { value ->
                    if (value.isFinite()) {
                        val clamped = sanitizeFiniteFloat(value, 0.45f, 1.45f, 1.0f)
                        vizReactivity = clamped
                        mediaBridge.writeStorage(KEY_VIZ_REACTIVITY, clamped.toString())
                    }
                },
                onToggleLyricsViewMode = {
                    val next = when {
                        lyricsViewMode.equals("floating", ignoreCase = true) -> "karaoke"
                        lyricsViewMode.equals("karaoke", ignoreCase = true) -> "full"
                        else -> "floating"
                    }
                    lyricsViewMode = next
                    mediaBridge.writeStorage(KEY_LYRICS_MODE, next)
                    playSfxIfEnabled("selection")
                },
                onSelectLyricsLayerMode = { mode ->
                    lyricsLayerMode = mode
                    mediaBridge.writeStorage(KEY_LYRICS_LAYERS, mode.key)
                    playSfxIfEnabled("selection")
                },
                onNudgeLyricsOffset = { delta ->
                    if (delta.isFinite()) {
                        val safeCur = sanitizeFiniteFloat(lyricsOffsetSec, -10f, 10f, 0f)
                        val next = sanitizeFiniteFloat(((safeCur + delta) * 10f).roundToInt() / 10f, -10f, 10f, safeCur)
                        lyricsOffsetSec = next
                        mediaBridge.writeStorage("$KEY_LYRICS_OFFSET_PREFIX${currentTrack.id}", next.toString())
                        playSfxIfEnabled("slider")
                    }
                },
                onResetLyricsOffset = {
                    lyricsOffsetSec = 0f
                    mediaBridge.writeStorage("$KEY_LYRICS_OFFSET_PREFIX${currentTrack.id}", "0.0")
                    playSfxIfEnabled("selection")
                    showToast("Đã đặt lại độ lệch lyrics về 0.0s", MinkoiIcons.RotateLeft)
                },
                onToggleTapSyncMode = {
                    isTapSyncMode = !isTapSyncMode
                    playSfxIfEnabled("selection")
                    if (isTapSyncMode) {
                        showToast("Tap to Sync: Chạm đúng câu đang hát để căn chỉnh", MinkoiIcons.Bullseye)
                    }
                },
                onSeekToLyricLine = { line: LyricLine, _ ->
                    if (line.startMs >= 0L) {
                        val docOff = lyricsDoc?.offsetMs ?: 0L
                        val targetSec = ((line.startMs - docOff) / 1000.0 - lyricsOffsetSec.toDouble()).coerceAtLeast(0.0)
                        mediaBridge.seekTo(targetSec)
                        currentTimeSec = targetSec
                        if (!isPlaying) {
                            clearActiveSleepFadeIfTriggered()
                            isPlaying = true
                            mediaBridge.play()
                            syncMediaSession(currentTrack, true)
                        }
                    }
                },
                onTapSyncLine = { line: LyricLine, _ ->
                    if (line.startMs >= 0L) {
                        val liveSec = mediaBridge.getCurrentTimeSec()
                        val computed = LyricsEngine.computeTapToSyncOffsetSec(
                            lineStartMs = line.startMs,
                            audioCurrentSec = liveSec,
                            docOffsetMs = lyricsDoc?.offsetMs ?: 0L,
                        )
                        val safeComputed = sanitizeFiniteFloat(computed, -10f, 10f, 0f)
                        val snapped = ((safeComputed * 10f).roundToInt() / 10f).coerceIn(-10f, 10f)
                        lyricsOffsetSec = snapped
                        mediaBridge.writeStorage("$KEY_LYRICS_OFFSET_PREFIX${currentTrack.id}", snapped.toString())
                        isTapSyncMode = false
                        playSfxIfEnabled("selection")
                        val sign = if (snapped >= 0f) "+" else ""
                        showToast("Tap to Sync: Độ lệch mới ${sign}${snapped}s", MinkoiIcons.Bullseye)
                    }
                },
                onOpenLyricsEditor = {
                    lyricsEditorDraft = lyricsDoc?.takeIf { it.lines.isNotEmpty() }
                        ?.let { LyricsEngine.exportJson(it) }
                        ?: ""
                    lyricsEditorPreviewMsg = null
                    isLyricsEditorOpen = true
                    playSfxIfEnabled("menu_open")
                },
                onCloseLyricsEditor = {
                    isLyricsEditorOpen = false
                    lyricsEditorPreviewMsg = null
                    isTextInputFocused = false
                    playSfxIfEnabled("menu_close")
                },
                onLyricsEditorDraftChange = { draft ->
                    lyricsEditorDraft = draft
                },
                onPreviewLyricsDraft = {
                    if (lyricsEditorDraft.isBlank()) {
                        lyricsEditorPreviewMsg = "Khung soạn thảo đang trống."
                    } else {
                        val result = runCatching {
                            val fmt = LyricsEngine.detectFormat(lyricsEditorDraft)
                            val parsed = LyricsEngine.parseAuto(lyricsEditorDraft, currentTrack, source = "custom-editor")
                                .copy(isCustomImported = true)
                            val diag = LyricsEngine.analyzeDiagnostics(
                                doc = parsed,
                                track = currentTrack,
                                audioDurationSec = durationSec.takeIf { it.isFinite() && it > 0.0 },
                            )
                            "Định dạng: ${fmt.uppercase()} · Sync: ${parsed.syncLevel.wireName} · ${diag.lineCount} dòng / ${diag.timedTokenCount} token · Lỗi: ${diag.errors.size}, Cảnh báo: ${diag.warnings.size}"
                        }
                        lyricsEditorPreviewMsg = result.getOrElse { err ->
                            "Không thể phân tích định dạng lyrics: ${err.message ?: "dữ liệu không hợp lệ"}."
                        }
                    }
                    playSfxIfEnabled("selection")
                },
                onApplyLyricsDraft = {
                    if (lyricsEditorDraft.isBlank()) {
                        lyricsEditorPreviewMsg = "Không thể áp dụng nội dung trống."
                    } else {
                        val parsedResult = runCatching {
                            LyricsEngine.parseAuto(lyricsEditorDraft, currentTrack, source = "custom-editor")
                                .copy(isCustomImported = true)
                        }
                        val parsed = parsedResult.getOrNull()
                        if (parsed == null) {
                            val reason = parsedResult.exceptionOrNull()?.message ?: "dữ liệu không hợp lệ"
                            lyricsEditorPreviewMsg = "Lỗi định dạng lyrics ($reason) — không thể áp dụng."
                            showToast("Lỗi định dạng lyrics, vui lòng kiểm tra lại", MinkoiIcons.CircleInfo)
                        } else {
                            val exported = LyricsEngine.exportJson(parsed)
                            mediaBridge.writeStorage("$KEY_LYRICS_CUSTOM_PREFIX${currentTrack.id}", exported)
                            lyricsDoc = parsed
                            lyricsDiagnostics = LyricsEngine.analyzeDiagnostics(
                                doc = parsed,
                                track = currentTrack,
                                audioDurationSec = durationSec.takeIf { it.isFinite() && it > 0.0 },
                            )
                            isLyricsEditorOpen = false
                            lyricsEditorPreviewMsg = null
                            isTextInputFocused = false
                            playSfxIfEnabled("selection")
                            showToast("Đã áp dụng lyrics tùy chỉnh (${parsed.lines.size} dòng)", MinkoiIcons.Check)
                        }
                    }
                },
                onExportLyricsLrc = {
                    val targetResult = runCatching {
                        if (isLyricsEditorOpen && lyricsEditorDraft.isNotBlank()) {
                            LyricsEngine.parseAuto(lyricsEditorDraft, currentTrack, source = "custom-editor")
                        } else {
                            lyricsDoc
                        }
                    }
                    if (targetResult.isFailure) {
                        lyricsEditorPreviewMsg = "Không thể xuất LRC: định dạng trong khung sửa không hợp lệ."
                        showToast("Không thể xuất LRC do lỗi định dạng", MinkoiIcons.CircleInfo)
                    } else {
                        val lrc = targetResult.getOrNull()?.let { LyricsEngine.exportLrc(it) }.orEmpty()
                        if (lrc.isBlank()) {
                            showToast("Không có dòng lyrics nào để xuất LRC", MinkoiIcons.CircleInfo)
                        } else {
                            mediaBridge.downloadTextFile("track-${currentTrack.id}.lrc", lrc)
                            showToast("Đã xuất track-${currentTrack.id}.lrc", MinkoiIcons.Download)
                        }
                    }
                },
                onExportLyricsJson = {
                    val targetResult = runCatching {
                        if (isLyricsEditorOpen && lyricsEditorDraft.isNotBlank()) {
                            LyricsEngine.parseAuto(lyricsEditorDraft, currentTrack, source = "custom-editor")
                        } else {
                            lyricsDoc ?: buildFallbackLyricsDocument(currentTrack)
                        }
                    }
                    val targetDoc = targetResult.getOrNull()
                    if (targetDoc == null) {
                        lyricsEditorPreviewMsg = "Không thể xuất JSON: định dạng trong khung sửa không hợp lệ."
                        showToast("Không thể xuất JSON do lỗi định dạng", MinkoiIcons.CircleInfo)
                    } else {
                        val json = LyricsEngine.exportJson(targetDoc)
                        mediaBridge.downloadTextFile("track-${currentTrack.id}.json", json)
                        showToast("Đã xuất track-${currentTrack.id}.json", MinkoiIcons.Download)
                    }
                },
                onPickLyricsFile = {
                    mediaBridge.pickTextFile(".json,.ttml,.xml,.lrc,.elrc,.txt") { filename, text ->
                        lyricsEditorDraft = text
                        lyricsEditorPreviewMsg = "Đã nạp tệp \"$filename\" (${text.length} ký tự). Nhấn 'Áp dụng cho bài này' để lưu."
                    }
                },
                onRestoreDefaultLyrics = {
                    mediaBridge.writeStorage("$KEY_LYRICS_CUSTOM_PREFIX${currentTrack.id}", "")
                    isLyricsEditorOpen = false
                    lyricsEditorPreviewMsg = null
                    isTextInputFocused = false
                    lyricsReloadEpoch += 1
                    playSfxIfEnabled("selection")
                    showToast("Đã khôi phục lyrics gốc của hệ thống", MinkoiIcons.RotateLeft)
                },
                onLoadTrack14ReferenceTranscript = {
                    // Strictly loads Track 14 reference transcript into Editor draft ONLY —
                    // NEVER mutates active playback unless user clicks `Áp dụng cho bài này`.
                    val requestedTrackId = currentTrack.id
                    scope.launch {
                        val raw = mediaBridge.fetchText("js/lyrics/data/track-14.json")
                        if (currentTrack.id != requestedTrackId) return@launch
                        if (!raw.isNullOrBlank()) {
                            lyricsEditorDraft = raw
                            lyricsEditorPreviewMsg =
                                "Đã nạp transcript tham khảo Track 14 vào khung sửa (chưa áp dụng lên trình phát — nhấn 'Áp dụng cho bài này' nếu muốn dùng thử)."
                        } else {
                            lyricsEditorPreviewMsg = "Không thể tải tệp transcript tham khảo Track 14."
                        }
                    }
                },
                onCopyProfileLink = {
                    val ok = mediaBridge.copyToClipboard(PROFILE_PUBLIC_URL)
                    playSfxIfEnabled("selection")
                    showToast(
                        message = if (ok) "Profile link copied to clipboard" else "Could not copy link",
                        iconGlyph = if (ok) MinkoiIcons.Link else MinkoiIcons.CircleInfo,
                    )
                },
                onShareProfile = {
                    val shared = mediaBridge.shareProfile(
                        title = "MinKoi — Personal Waifu Music Archive",
                        text = "dabbling and researching · Tuturu tôi chỉ muốn bình yên",
                        url = PROFILE_PUBLIC_URL,
                    )
                    if (!shared) {
                        mediaBridge.copyToClipboard(PROFILE_PUBLIC_URL)
                        showToast("Link copied for sharing", MinkoiIcons.ArrowUpFromBracket)
                    }
                    playSfxIfEnabled("selection")
                },
                onCaptureSnapshotPng = {
                    playSfxIfEnabled("selection")
                    showToast("Đang xuất ảnh thẻ PNG 1200×675...", MinkoiIcons.Camera)
                    mediaBridge.captureSnapshotPng(currentPersona, currentTrack) { ok, message ->
                        if (!ok && message.isNotBlank()) {
                            audioErrorMessage = null
                            showToast(message, MinkoiIcons.CircleInfo)
                        }
                    }
                },
                onToggleSfx = {
                    val next = !sfxEnabled
                    sfxEnabled = next
                    mediaBridge.writeStorage(KEY_SFX, next.toString())
                    if (next) mediaBridge.playUiSfx("selection")
                    showToast("Âm thanh tương tác: ${if (next) "Bật" else "Tắt"}", MinkoiIcons.VolumeLow)
                },
                onToggleHaptic = {
                    val next = !hapticEnabled
                    hapticEnabled = next
                    mediaBridge.writeStorage(KEY_HAPTIC, next.toString())
                    if (next) mediaBridge.triggerHaptic(12)
                    showToast("Rung khi chạm: ${if (next) "Bật" else "Tắt"}", MinkoiIcons.HandPointer)
                },
                onToggleTheme = {
                    val nextDark = !isDark
                    isDark = nextDark
                    hasExplicitTheme = true
                    mediaBridge.writeStorage(KEY_THEME, if (nextDark) "dark" else "light")
                    playSfxIfEnabled("selection")
                    triggerHapticIfEnabled(10)
                    showToast(
                        message = if (nextDark) "Dark Mode Activated" else "Light Mode Activated",
                        iconGlyph = if (nextDark) MinkoiIcons.Moon else MinkoiIcons.Sun,
                    )
                },
                onEnterZen = { setZenModeEnabled(true) },
                onDismissIqooNotice = {
                    iqooNoticeDismissed = true
                    mediaBridge.writeStorage(KEY_IQOO_DISMISSED, "true")
                    playSfxIfEnabled("selection")
                    showToast("Đã đóng hướng dẫn phát nhạc nền", MinkoiIcons.CircleCheck)
                },
                onOpenExternalUrl = { url ->
                    playSfxIfEnabled("selection")
                    mediaBridge.openExternalUrl(url)
                },
                onToggleMore = {
                    overlayCoordinator.toggle(MinkoiOverlayId.More)
                    playSfxIfEnabled("menu_open")
                },
                onTriggerHaptic = { triggerHapticIfEnabled(10) },
                onTextInputFocusChange = { focused -> isTextInputFocused = focused },
                onCyclePerfMode = ::cyclePerfMode,
                onRetryAudio = ::retryAudioForCurrentTrack,
                onSkipBrokenTrack = ::skipBrokenTrack,
                onSelectZenColorPreset = { preset -> selectZenColorPreset(preset) },
                onSelectZenCustomHex = { hex -> selectZenCustomHex(hex) },
                onToggleZenLayerHarmony = ::toggleZenLayerHarmony,
                onToggleZenPalette = {
                    isZenPaletteOpen = !isZenPaletteOpen
                    playSfxIfEnabled("selection")
                },
                onCloseZenPalette = { isZenPaletteOpen = false },
                onCompareLegacyLyrics = ::compareLegacyLyrics,
                onInspectTrack14Transcript = ::inspectTrack14Transcript,
                onOpenSpotifyMetadata = ::openSpotifyMetadata,
                onSliderFocusChange = { focused -> isSliderFocused = focused },
                onPersonaHoverWarmup = ::warmupPersonaBanner,
            )
        }

        val personaAccent = remember(currentPersona.accentHex) { Color(currentPersona.accentHex) }
        val personaAccentSecondary = remember(currentPersona.accentSecondaryHex) { Color(currentPersona.accentSecondaryHex) }

        // ------------------------------------------------------------------
        // 7. Unified Hybrid Theme + Miuix Scaffold Root + 5 Visual Layers
        // ------------------------------------------------------------------
        MinkoiHybridTheme(
            isDark = isDark,
            accentColor = personaAccent,
            accentSecondary = personaAccentSecondary,
            fonts = fonts,
        ) {
            CompositionLocalProvider(LocalCouiPreBakedBackdrop provides preBakedBackdrop) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { _ ->
                Box(
                    modifier = Modifier.fillMaxSize().then(
                        if (isDesktop) Modifier.desktopPopoverOutsideTap(overlayCoordinator) else Modifier,
                    ),
                ) {
                    // Layer 1: Live Stage captured by `stageBackdrop`
                    // (Base color + High-quality Wallpaper Crossfade w/ Zen scale + Atmospheric Scrim + Fluid SKSL + Particles)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(stageBackdrop)
                            // The visible stage and the glass both draw this recording.
                            // Keep the wallpaper, shader and particles in one reusable layer.
                            .graphicsLayer()
                            .background(if (isDark) Color(0xFF0A0C12) else Color(0xFFEAE7DF)),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            wallpaperTransition.AnimatedContent(
                                transitionSpec = {
                                    val fraction = when {
                                        isReducedMotion -> snap()
                                        isZenMode -> tween<Float>(1350, easing = ZenBannerDissolveEasing)
                                        else -> tween<Float>(520, easing = FastOutSlowInEasing)
                                    }
                                    // The outgoing opaque image stays underneath until the
                                    // new image is opaque, so the stage color never leaks through.
                                    fadeIn(fraction) togetherWith ExitTransition.KeepUntilTransitionsFinished
                                },
                            ) { banner ->
                                val bmp = banner.bitmap
                                val face = remember(banner.url) { bannerFace(banner.url) }
                                if (bmp != null && face != null) {
                                    BannerDrift(
                                        bitmap = bmp,
                                        face = face,
                                        phase = if (isReducedMotion) null else ({ driftPhase.value }),
                                        zenProgress = { zenAnim.value },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        filterQuality = FilterQuality.High,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.radialGradient(
                                                    colors = listOf(
                                                        personaAccent.copy(alpha = if (isDark) 0.28f else 0.22f),
                                                        if (isDark) Color(0xFF0A0C12) else Color(0xFFEAE7DF),
                                                    ),
                                                ),
                                            ),
                                    )
                                }
                            }
                        }

                        // Atmospheric readability veil (eases away cleanly in Zen Mode so wallpaper shines crisply)
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = computeZenMorphState(zenAnim.value).cardAlpha
                                }
                                .background(
                                    Brush.verticalGradient(
                                        if (isDark) {
                                            listOf(
                                                Color(0x4A090B12),
                                                Color(0x36090B12),
                                                Color(0x5A07090F),
                                            )
                                        } else {
                                            listOf(
                                                Color(0x3DF4F1E8),
                                                Color(0x2AF4F1E8),
                                                Color(0x46EAE6DC),
                                            )
                                        },
                                    ),
                                ),
                        )

                        // Audio-Reactive SKSL Fluid Shader (halts automatically in Zen Mode & hidden tab)
                        FluidBackgroundShaderLayer(
                            accentPrimary = personaAccent,
                            accentSecondary = personaAccentSecondary,
                            isDark = isDark,
                            isZenMode = isZenMode,
                            reactivityStore = reactivityStore,
                            isDocumentHidden = mediaBridge::isDocumentHidden,
                            maxPixelBudget = perfConfig.fluidMaxPixels,
                            targetFps = perfConfig.fluidTargetFps,
                            isReducedMotion = isReducedMotion,
                            isPlaying = isPlaying,
                            // Particles and fluid invalidate independently. Keep the fluid
                            // recording intact between uniform updates (including on high Hz).
                            modifier = Modifier.fillMaxSize().graphicsLayer(),
                        )

                        // Persona-specific ambient particles with hidden-tab parking.
                        AdaptiveParticlesLayer(
                            particleTheme = currentPersona.particleTheme,
                            accentColor = personaAccent,
                            isDark = isDark,
                            isZenMode = isZenMode,
                            isMobile = isMobile,
                            isDocumentHidden = mediaBridge::isDocumentHidden,
                            maxCountOverride = if (isMobile) {
                                perfConfig.maxMobileParticles
                            } else {
                                perfConfig.maxDesktopParticles
                            },
                            isReducedMotion = isReducedMotion,
                            subject = ambientSubject,
                            modifier = Modifier.fillMaxSize().graphicsLayer(),
                        )
                    }

                    // Layer 2: Dedicated Shell (strict 861dp Desktop vs Mobile separation)
                    CompositionLocalProvider(LocalGlassPageScroll provides scrollState) {
                      if (isDesktop) {
                        MinkoiDesktopLayout(
                            state = uiState,
                            actions = uiActions,
                            reactivityStore = reactivityStore,
                            mediaBridge = mediaBridge,
                            overlayCoordinator = overlayCoordinator,
                            scrollState = scrollState,
                            stageBackdrop = stageBackdrop,
                            cardBackdrop = stageBackdrop,
                            zenProgress = { zenAnim.value },
                            isDocumentHidden = mediaBridge::isDocumentHidden,
                            playbackClock = playbackClock,
                        )
                      } else {
                        MinkoiMobileLayout(
                            state = uiState,
                            actions = uiActions,
                            reactivityStore = reactivityStore,
                            mediaBridge = mediaBridge,
                            overlayCoordinator = overlayCoordinator,
                            scrollState = scrollState,
                            stageBackdrop = stageBackdrop,
                            cardBackdrop = stageBackdrop,
                            zenProgress = { zenAnim.value },
                            isDocumentHidden = mediaBridge::isDocumentHidden,
                            playbackClock = playbackClock,
                        )
                      }
                    }

                    // Layer 3: Dedicated Overlay System (Desktop Anchored Popovers vs Mobile Miuix Bottom Sheets)
                    if (isDesktop) {
                        DesktopPopoverHost(
                            state = uiState,
                            actions = uiActions,
                            overlayCoordinator = overlayCoordinator,
                            stageBackdrop = stageBackdrop,
                            livePlaybackMs = { playbackClock.livePlaybackMs },
                        )
                    } else {
                        MobileSheetHost(
                            state = uiState,
                            actions = uiActions,
                            overlayCoordinator = overlayCoordinator,
                            stageBackdrop = stageBackdrop,
                            livePlaybackMs = { playbackClock.livePlaybackMs },
                        )
                    }

                    // Layer 4: Pure AndroidLiquidGlass Zen Mode Overlay + Borderless ZenInkText Lyrics
                    ZenModeOverlay(
                        zenProgress = { zenAnim.value },
                        isZenMode = isZenMode,
                        isMobile = isMobile,
                        track = currentTrack,
                        persona = currentPersona,
                        isPlaying = isPlaying,
                        progressFraction = {
                            val effDur = sanitizeFiniteDouble(
                                durationSec,
                                min = 1.0,
                                fallback = (currentTrack.durationMs / 1000.0).coerceAtLeast(1.0),
                            )
                            val pos = sanitizeFiniteDouble(currentTimeSec, min = 0.0, max = effDur, fallback = 0.0)
                            sanitizeFiniteFloat((pos / effDur).toFloat(), 0f, 1f, 0f)
                        },
                        lyricsDoc = lyricsDoc,
                        currentTimeMs = { playbackClock.livePlaybackMs },
                        userOffsetSec = lyricsOffsetSec,
                        layerMode = lyricsLayerMode,
                        showZenLyrics = showZenLyrics,
                        stageBackdrop = stageBackdrop,
                        onPrev = ::prevTrack,
                        onTogglePlay = ::togglePlayPause,
                        onNext = { nextTrack(fromEnded = false) },
                        onToggleZenLyrics = {
                            val next = !showZenLyrics
                            showZenLyrics = next
                            mediaBridge.writeStorage(KEY_ZEN_LYRICS_VISIBLE, if (next) "1" else "0")
                            playSfxIfEnabled("selection")
                        },
                        onExitZen = { setZenModeEnabled(false) },
                        rotateBanners = rotateZenBanners,
                        onToggleRotateBanners = {
                            rotateZenBanners = !rotateZenBanners
                            mediaBridge.writeStorage(KEY_ZEN_ROTATE_BANNERS, if (rotateZenBanners) "1" else "0")
                            playSfxIfEnabled("selection")
                        },
                        isDocumentHidden = mediaBridge::isDocumentHidden,
                        isDark = isDark,
                        effectiveTier = effectivePerfTier,
                        wallpaperInkSample = wallpaperInkSample,
                        zenColorPreset = zenLyricColorPreset,
                        zenCustomHex = zenLyricCustomHex,
                        zenLayerHarmony = zenLyricHarmony,
                        lyricPercent = zenLyricPercent,
                        onCommitLyricPercent = { percent ->
                            if (percent != zenLyricPercent) {
                                zenLyricPercent = percent
                                mediaBridge.writeStorage(KEY_ZEN_LYRIC_SIZE, percent.toString())
                                playSfxIfEnabled("selection")
                            }
                        },
                        estimateLyricGaps = estimateZenLyricGaps,
                        onToggleEstimateLyricGaps = {
                            estimateZenLyricGaps = !estimateZenLyricGaps
                            mediaBridge.writeStorage(KEY_ZEN_ESTIMATE_LYRIC_GAPS, if (estimateZenLyricGaps) "1" else "0")
                            playSfxIfEnabled("selection")
                        },
                        zenLyricMotion = zenLyricMotion,
                        onToggleZenLyricMotion = { toggleZenLyricMotion() },
                        paletteOpen = { isZenPaletteOpen },
                        onToggleZenPalette = {
                            isZenPaletteOpen = !isZenPaletteOpen
                            playSfxIfEnabled("selection")
                        },
                        onCloseZenPalette = { isZenPaletteOpen = false },
                        onSelectZenColorPreset = { preset -> selectZenColorPreset(preset) },
                        onSelectZenCustomHex = { hex -> selectZenCustomHex(hex) },
                        onToggleZenLayerHarmony = { toggleZenLayerHarmony() },
                        alwaysLiveDockBackdrop = effectivePerfTier == PerfTier.High,
                        isReducedMotion = isReducedMotion,
                    )

                    // Layer 5: Floating Luxury COUI Toast Host
                    MinkoiToastHost(
                        toast = toast,
                        stageBackdrop = stageBackdrop,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(
                                bottom = if (isMobile) 22.dp else 28.dp,
                                start = 16.dp,
                                end = 16.dp,
                            ),
                    )
                }
            }
            }
        }
    }
}
