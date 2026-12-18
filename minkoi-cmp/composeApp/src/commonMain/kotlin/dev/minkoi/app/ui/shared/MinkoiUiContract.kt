package dev.minkoi.app.ui.shared

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import dev.minkoi.app.bridge.DiscordPresenceState
import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDiagnosticsResult
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.liquid.CategoryNavTab
import dev.minkoi.app.perf.PerfMode
import dev.minkoi.app.perf.PerfTier
import dev.minkoi.app.ui.zen.ZenLyricColorPreset
import dev.minkoi.app.ui.zen.ZenLyricLayerHarmony

/**
 * Leaf-isolated 60fps playback clock.
 *
 * Read `playbackClock.*` ONLY inside isolated leaf composables (`SeekTimeAndSliderSection`,
 * `DesktopClockPill`, `MobileClockSubRow`, `LyricsLiveList`, `LyricsInterludeBar`,
 * `ZenAmbientLyricsBand`) — ZERO reads in `MinkoiStudioRoot`, `DesktopRightColumn` or
 * `MinkoiMobileLayout`, so time drift never recomposes the shell.
 */
@Stable
class PlaybackClockState {
    internal val position = mutableDoubleStateOf(0.0)
    var currentTimeSec: Double by position
    var durationSec: Double by mutableDoubleStateOf(0.0)
    var clockText: String = "0:00"
    /** 60fps interpolated playhead (ms); only advanced while playing AND a lyrics surface is mounted. */
    var livePlaybackMs: Long by mutableLongStateOf(0L)
    var isScrubbingOrHovering: Boolean = false

    /** Fraction `0..1` of the current track, safe for degenerate/unknown durations. */
    fun progressFraction(): Float {
        if (!durationSec.isFinite() || durationSec <= 0.0) return 0f
        if (!currentTimeSec.isFinite()) return 0f
        return (currentTimeSec / durationSec).toFloat().coerceIn(0f, 1f)
    }

    fun reset(timeSec: Double = 0.0, durationSecValue: Double = 0.0) {
        currentTimeSec = if (timeSec.isFinite()) timeSec.coerceAtLeast(0.0) else 0.0
        durationSec = if (durationSecValue.isFinite()) durationSecValue.coerceAtLeast(0.0) else 0.0
        livePlaybackMs = if (currentTimeSec.isFinite()) (currentTimeSec * 1000.0).toLong().coerceAtLeast(0L) else 0L
    }
}

/**
 * Immutable snapshot of all non-60fps UI state shared across dedicated Desktop and Mobile shells.
 * High-frequency audio/visualizer signals stay in `AudioReactivityStore` to avoid root recompositions.
 */
@Immutable
data class MinkoiUiState(
    val isDark: Boolean,
    val currentPersona: MinkoiPersona,
    val currentTrack: MinkoiTrack,
    val trackIndexDisplay: Int,
    val totalTracksCount: Int,
    val isPlaying: Boolean,
    val currentTime: State<Double>,
    val durationSec: Double,
    val isRemainingTimeMode: Boolean,
    val volumePercent: IntState,
    val isMuted: Boolean,
    val speedIndex: Int,
    val isShuffle: Boolean,
    val repeatMode: String,
    val activeFilter: String,
    val favoriteIds: Set<Int>,
    val filteredTracks: List<MinkoiTrack>,
    val eqPresetId: String,
    val eqGains: List<Float>,
    val isCrossfadeEnabled: Boolean,
    val sleepMode: String,
    val sleepRemainingSec: Int?,
    val visualizerStyle: String,
    val vizIntensity: Float,
    val vizReactivity: Float,
    val lyricsDoc: LyricsDocument?,
    val lyricsDiagnostics: LyricsDiagnosticsResult?,
    val lyricsLayerMode: LyricsLayerMode,
    val lyricsViewMode: String,
    val lyricsOffsetSec: Float,
    val isTapSyncMode: Boolean,
    val isLyricsEditorOpen: Boolean,
    val lyricsEditorDraft: String,
    val lyricsEditorPreviewMsg: String?,
    val playlistSearchQuery: String,
    val wallClock: State<String>,
    val discordPresence: DiscordPresenceState?,
    val sfxEnabled: Boolean,
    val hapticEnabled: Boolean,
    val iqooNoticeDismissed: Boolean,
    val avatarBitmaps: Map<String, ImageBitmap>,
    // --- Task 5 additions (all defaulted so existing constructors keep compiling) ---
    val perfMode: PerfMode = PerfMode.Auto,
    val effectivePerfTier: PerfTier = PerfTier.High,
    val zenLyricColorPreset: ZenLyricColorPreset = ZenLyricColorPreset.Auto,
    val zenLyricCustomHex: Long = 0xFFC084FCL,
    val zenLyricHarmony: ZenLyricLayerHarmony = ZenLyricLayerHarmony.Unified,
    val audioErrorMessage: String? = null,
    val isHapticSupported: Boolean = false,
    val isReducedMotion: Boolean = false,
) {
    val currentTimeSec: Double get() = currentTime.value
}

/**
 * Typed UI callbacks consumed by both Desktop and Mobile shells and all 6 overlay views.
 */
@Immutable
data class MinkoiUiActions(
    // Playback & Transport
    val onTogglePlay: () -> Unit,
    val onPrevTrack: () -> Unit,
    val onNextTrack: () -> Unit,
    val onSeekPreview: (Double) -> Unit,
    val onSeekCommit: (Double) -> Unit,
    val onToggleRemainingTime: () -> Unit,
    val onVolumeChange: (Int) -> Unit,
    val onToggleMute: () -> Unit,
    val onCycleSpeed: () -> Unit,
    val onToggleShuffle: () -> Unit,
    val onCycleRepeat: () -> Unit,

    // Categories, Playlist & Favorites
    val onSelectFilter: (String) -> Unit,
    val onSelectTrack: (MinkoiTrack) -> Unit,
    val onToggleFavorite: (Int) -> Unit,
    val onPlaylistSearchChange: (String) -> Unit,
    val onCategoryTagClick: () -> Unit,

    // Persona & Stage
    val onSelectPersona: (String) -> Unit,
    val onCycleAvatarPersona: () -> Unit,
    val onAddNewPersonaClick: () -> Unit,

    // Equalizer & Crossfade
    val onEqBandChange: (bandIndex: Int, gainDb: Float) -> Unit,
    val onSelectEqPreset: (String) -> Unit,
    val onToggleCrossfade: (Boolean) -> Unit,

    // Sleep Timer
    val onSelectSleepMode: (String) -> Unit,

    // Visualizer
    val onSelectVisualizerStyle: (String) -> Unit,
    val onVizIntensityChange: (Float) -> Unit,
    val onVizReactivityChange: (Float) -> Unit,

    // Lyrics V2 & Editor
    val onToggleLyricsViewMode: () -> Unit,
    val onSelectLyricsLayerMode: (LyricsLayerMode) -> Unit,
    val onNudgeLyricsOffset: (Float) -> Unit,
    val onResetLyricsOffset: () -> Unit,
    val onToggleTapSyncMode: () -> Unit,
    val onSeekToLyricLine: (LyricLine, Int) -> Unit,
    val onTapSyncLine: (LyricLine, Int) -> Unit,
    val onOpenLyricsEditor: () -> Unit,
    val onCloseLyricsEditor: () -> Unit,
    val onLyricsEditorDraftChange: (String) -> Unit,
    val onPreviewLyricsDraft: () -> Unit,
    val onApplyLyricsDraft: () -> Unit,
    val onExportLyricsLrc: () -> Unit,
    val onExportLyricsJson: () -> Unit,
    val onPickLyricsFile: () -> Unit,
    val onRestoreDefaultLyrics: () -> Unit,
    val onLoadTrack14ReferenceTranscript: () -> Unit,

    // Header, More & Global Actions
    val onCopyProfileLink: () -> Unit,
    val onShareProfile: () -> Unit,
    val onCaptureSnapshotPng: () -> Unit,
    val onToggleSfx: () -> Unit,
    val onToggleHaptic: () -> Unit,
    val onToggleTheme: () -> Unit,
    val onEnterZen: () -> Unit,
    val onDismissIqooNotice: () -> Unit,
    val onOpenExternalUrl: (String) -> Unit,
    val onToggleMore: () -> Unit = {},
    val onTriggerHaptic: () -> Unit = {},
    val onTextInputFocusChange: (Boolean) -> Unit = {},
    // --- Task 5 additions (all defaulted so existing call sites keep compiling in Task 5) ---
    val onCyclePerfMode: () -> Unit = {},
    val onRetryAudio: () -> Unit = {},
    val onSkipBrokenTrack: () -> Unit = {},
    val onSelectZenColorPreset: (ZenLyricColorPreset) -> Unit = {},
    val onSelectZenCustomHex: (Long) -> Unit = {},
    val onToggleZenLayerHarmony: () -> Unit = {},
    val onToggleZenPalette: () -> Unit = {},
    val onCloseZenPalette: () -> Unit = {},
    val onCompareLegacyLyrics: () -> Unit = {},
    val onInspectTrack14Transcript: () -> Unit = {},
    val onOpenSpotifyMetadata: () -> Unit = {},
    val onSliderFocusChange: (Boolean) -> Unit = {},
    val onPersonaHoverWarmup: (String, Boolean) -> Unit = { _, _ -> },
)

/**
 * Clamps [value] to `[min, max]`, substituting [fallback] (also clamped) when [value] is `NaN` or infinite.
 * Prevents `IllegalArgumentException` on subsequent `.roundToInt()` or broken slider states.
 */
internal fun sanitizeFiniteFloat(
    value: Float,
    min: Float,
    max: Float,
    fallback: Float = min,
): Float {
    val safeFallback = if (fallback.isFinite()) fallback.coerceIn(min, max) else min
    return if (value.isFinite()) value.coerceIn(min, max) else safeFallback
}

internal fun sanitizeFiniteDouble(
    value: Double,
    min: Double,
    max: Double = Double.MAX_VALUE,
    fallback: Double = min,
): Double {
    val safeFallback = if (fallback.isFinite()) fallback.coerceIn(min, max) else min
    return if (value.isFinite()) value.coerceIn(min, max) else safeFallback
}

/**
 * Builds the exact MINKOI 5.5 `#audio-category-nav` tab list (`All`, optional `Yêu thích`,
 * and each persona with tracks) shared identically between Desktop and Mobile shells.
 */
fun buildCategoryNavTabs(
    activeAccent: Color,
    favoriteIds: Set<Int>,
    tracks: List<MinkoiTrack> = MinkoiCatalog.displayPlaylist,
): List<CategoryNavTab> {
    val countsByPersona = LinkedHashMap<String, Int>()
    for (track in tracks) {
        countsByPersona[track.personaKey] = (countsByPersona[track.personaKey] ?: 0) + 1
    }

    val tabs = ArrayList<CategoryNavTab>(MinkoiCatalog.personas.size + 2)
    tabs += CategoryNavTab(
        id = "all",
        iconGlyph = "fa-layer-group",
        label = "All",
        count = tracks.size,
        accentColor = activeAccent,
    )

    val favCount = tracks.count { it.id in favoriteIds }
    if (favCount > 0) {
        tabs += CategoryNavTab(
            id = "favorites",
            iconGlyph = "fa-heart",
            label = "Yêu thích",
            count = favCount,
            accentColor = Color(0xFFF43F5E),
        )
    }

    for (persona in MinkoiCatalog.personas) {
        val count = countsByPersona[persona.key] ?: 0
        if (count > 0) {
            tabs += CategoryNavTab(
                id = persona.key,
                iconGlyph = "fa-music",
                label = persona.name,
                count = count,
                accentColor = Color(persona.accentHex),
            )
        }
    }
    return tabs
}
