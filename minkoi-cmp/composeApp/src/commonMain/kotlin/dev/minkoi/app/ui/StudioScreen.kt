package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.minkoi.app.bridge.AudioFrameStats
import dev.minkoi.app.bridge.LyricLine
import dev.minkoi.app.bridge.MinkoiFontPack
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.MinkoiHybridTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.liquid.CategoryNavTab
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import kotlin.random.Random

/**
 * MINKOI 5.5 — Full-Fidelity Compiled Kotlin/Compose Multiplatform Wasm Studio Root:
 * - STRICT 3-SOURCE SEPARATION (Zero physics cross-mixing!):
 *   1. Pure AndroidLiquidGlass (`LiquidCategoryNavBar`, `LiquidButton`, `LiquidSlider`, `ZenModeLiquidOverlay`)
 *   2. Pure COUI 17 (`CouiMaterialBlur`, `CouiSquircleShape`, `couiOverScrollVertical`, `couiRubberSheetStretch`, Waifu Cards)
 *   3. Pure Miuix (`Scaffold`, Desktop anchored `OverlayListPopup`, Mobile native `OverlayBottomSheet`, Zen transitions)
 * - COMPLETELY SEPARATED DESKTOP (`MinkoiDesktopLayout`, `>= 861dp`) & MOBILE (`MinkoiMobileLayout`, `< 861dp`)!
 * - ALL MINKOI 5.5 visual effects (`FluidBackgroundShaderLayer`, 5-theme `AdaptiveParticlesLayer`, `Minkoi55AvatarStage` + 4-mode Visualizer, `Minkoi55VinylPlatter`),
 *   exact 3 Google Fonts + `M PLUS 1p` + Font Awesome 6.5.1 Free, `localStorage` persistence, `MediaSession`, `Snapshot PNG`, Searchable Playlist, and `Lyrics Engine V2`!
 */
@Composable
fun MinkoiStudioRoot(mediaBridge: MinkoiMediaBridge) {
    val systemDark = isSystemInDarkTheme()

    // Restore persisted MINKOI 5.5 preferences from `localStorage`
    var themeOverride by remember {
        mutableStateOf(
            when (mediaBridge.readStorage("minkoi_theme")) {
                "light" -> false
                "dark" -> true
                else -> null
            },
        )
    }
    val isDark = themeOverride ?: systemDark

    var selectedPersonaKey by remember {
        val saved = mediaBridge.readStorage("minkoi_persona_key")
        val valid = MinkoiCatalog.personas.any { it.key == saved }
        mutableStateOf(if (valid && saved != null) saved else "alya")
    }
    val activePersona = remember(selectedPersonaKey) { MinkoiCatalog.personaByKey(selectedPersonaKey) }
    val personaBannerIndices = remember {
        mutableStateMapOf<String, Int>().apply {
            MinkoiCatalog.personas.forEach { put(it.key, it.defaultPcBannerIndex) }
        }
    }

    var categoryFilterKey by remember { mutableStateOf(selectedPersonaKey) }
    var activeTrackId by remember {
        val savedId = mediaBridge.readStorage("minkoi_track_id")?.toIntOrNull()
        val match = MinkoiCatalog.tracks.firstOrNull { it.id == savedId }
        mutableIntStateOf(match?.id ?: MinkoiCatalog.tracksForPersona(selectedPersonaKey).firstOrNull()?.id ?: 1)
    }
    val activeTrack = remember(activeTrackId) {
        MinkoiCatalog.tracks.firstOrNull { it.id == activeTrackId } ?: MinkoiCatalog.tracks.first()
    }

    var isZenMode by remember { mutableStateOf(false) }
    var showZenLyrics by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var isShuffle by remember { mutableStateOf(mediaBridge.readStorage("minkoi_shuffle") == "1") }
    var repeatMode by remember { mutableStateOf(mediaBridge.readStorage("minkoi_repeat") ?: "all") }
    var isMuted by remember { mutableStateOf(mediaBridge.readStorage("minkoi_muted") == "1") }
    var volume by remember {
        mutableFloatStateOf(mediaBridge.readStorage("minkoi_volume")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.45f)
    }
    var positionSec by remember { mutableFloatStateOf(0f) }
    var durationSec by remember { mutableFloatStateOf(activeTrack.durationSec) }
    var isUserScrubbing by remember { mutableStateOf(false) }

    var speedIndex by remember {
        mutableIntStateOf(
            mediaBridge.readStorage("minkoi_speed_idx")?.toIntOrNull()?.coerceIn(0, MinkoiCatalog.speedPresets.lastIndex) ?: 2,
        )
    }
    var eqIndex by remember {
        mutableIntStateOf(
            mediaBridge.readStorage("minkoi_eq_idx")?.toIntOrNull()?.coerceIn(0, MinkoiCatalog.eqPresets.lastIndex) ?: 0,
        )
    }
    var sleepIndex by remember { mutableIntStateOf(0) }
    var sleepDeadlineMs by remember { mutableStateOf<Long?>(null) }
    var interactionSoundEnabled by remember { mutableStateOf(mediaBridge.readStorage("minkoi_sfx") == "1") }
    var hapticEnabled by remember { mutableStateOf(mediaBridge.readStorage("minkoi_haptic") == "1") }
    var iqooNoticeDismissed by remember { mutableStateOf(mediaBridge.readStorage("minkoi_iqoo_dismissed") == "1") }

    // Visualizer state (4 real MINKOI 5.5 modes + live 48-band FFT + 64-pt waveform)
    var vizStyleId by remember { mutableStateOf(mediaBridge.readStorage("minkoi_visualizer_style") ?: "crown") }
    var vizIntensity by remember {
        mutableFloatStateOf(mediaBridge.readStorage("minkoi_visualizer_intensity")?.toFloatOrNull()?.coerceIn(0.55f, 1.40f) ?: 1.0f)
    }
    var vizReactivity by remember {
        mutableFloatStateOf(mediaBridge.readStorage("minkoi_visualizer_reactivity")?.toFloatOrNull()?.coerceIn(0.45f, 1.45f) ?: 1.0f)
    }
    var audioStats by remember { mutableStateOf(AudioFrameStats()) }
    val bands48 = remember { FloatArray(48) }
    val wave64 = remember { FloatArray(64) }

    // Modal / Popup states
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showEqMenu by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }
    var showVizSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }

    // Lyrics Engine V2 state
    var currentLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var originalLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsLayerMode by remember {
        mutableStateOf(LyricsLayerMode.fromKey(mediaBridge.readStorage("minkoi_lyrics_layers")))
    }
    var lyricsOffsetSec by remember {
        mutableFloatStateOf(mediaBridge.readStorage("minkoi_lyrics_offset")?.toFloatOrNull()?.coerceIn(-10f, 10f) ?: 0f)
    }

    // Favorites persisted in `localStorage`
    val favorites = remember {
        mutableStateMapOf<Int, Boolean>().apply {
            val raw = mediaBridge.readStorage("minkoi_favorites")
            if (raw != null) {
                raw.split(",").mapNotNull { it.trim().toIntOrNull() }.forEach { put(it, true) }
            } else {
                put(1, true)
                put(12, true)
            }
        }
    }

    fun persistFavorites() {
        val csv = favorites.entries.filter { it.value }.map { it.key }.sorted().joinToString(",")
        mediaBridge.writeStorage("minkoi_favorites", csv)
    }

    var clockText by remember { mutableStateOf(mediaBridge.currentVietnamClock()) }
    var toastMessage by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()

    fun notifyToast(msg: String) {
        toastMessage = msg
        coroutineScope.launch {
            delay(2400L)
            if (toastMessage == msg) toastMessage = null
        }
    }

    fun tactileFeedback() {
        if (interactionSoundEnabled) mediaBridge.playInteractionTick()
        if (hapticEnabled) mediaBridge.triggerLightHaptic()
    }

    val bitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    var fontPack by remember { mutableStateOf(MinkoiFontPack()) }

    // Parallel preload: all 3 Google Fonts + M PLUS 1p + Font Awesome 6 Free + all 8 chibi PNG avatars
    LaunchedEffect(Unit) {
        launch { fontPack = mediaBridge.loadFontPack() }
        MinkoiCatalog.personas.forEach { p ->
            launch {
                mediaBridge.loadImageBitmap(p.avatarPath)?.let { bmp -> bitmaps[p.avatarPath] = bmp }
            }
        }
    }

    // Apply persisted EQ gains on startup
    LaunchedEffect(Unit) {
        val g = MinkoiCatalog.eqPresets[eqIndex].gains
        if (g.size >= 5) mediaBridge.setEqGains(g[0], g[1], g[2], g[3], g[4])
    }

    // Live Vietnam Clock (ICT GMT+7)
    LaunchedEffect(Unit) {
        while (true) {
            clockText = mediaBridge.currentVietnamClock()
            delay(1000L)
        }
    }

    // Real Sleep Timer Countdown
    LaunchedEffect(sleepDeadlineMs) {
        val deadline = sleepDeadlineMs ?: return@LaunchedEffect
        while (true) {
            val remainingMs = deadline - mediaBridge.currentTimeMillis()
            if (remainingMs <= 0L) {
                isPlaying = false
                mediaBridge.setPlaying(false)
                sleepIndex = 0
                sleepDeadlineMs = null
                notifyToast("Hết giờ hẹn ngủ — Đã tạm dừng nhạc")
                break
            }
            delay(minOf(remainingMs, 5000L))
        }
    }

    // Load active track & real trilingual lyrics JSON (checking custom localStorage overrides first!)
    LaunchedEffect(activeTrack.id) {
        durationSec = activeTrack.durationSec
        mediaBridge.loadAndPlayTrack(activeTrack.filePath, autoPlay = isPlaying)
        mediaBridge.setVolume(if (isMuted) 0f else volume)
        mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[speedIndex].rate)
        if (!isPlaying) positionSec = 0f
        val loaded = mediaBridge.loadTrackLyrics(activeTrack.id)
        originalLyrics = loaded
        val customRaw = mediaBridge.readStorage("minkoi_custom_lrc_${activeTrack.id}")
        currentLyrics = if (!customRaw.isNullOrBlank()) {
            val parsed = parseLrcText(customRaw)
            if (parsed.isNotEmpty()) parsed else loaded
        } else {
            loaded
        }
    }

    val filteredPlaylist = remember(categoryFilterKey, favorites.toMap()) {
        when (categoryFilterKey) {
            "all" -> MinkoiCatalog.tracks
            "favorites" -> MinkoiCatalog.tracks.filter { favorites[it.id] == true }
            else -> MinkoiCatalog.tracksForPersona(categoryFilterKey)
        }
    }

    fun playAdjacent(delta: Int) {
        val pool = if (filteredPlaylist.isNotEmpty()) filteredPlaylist else MinkoiCatalog.tracks
        val cur = pool.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0)
        val nextIdx = if (isShuffle && pool.size > 1) {
            val pick = Random.nextInt(pool.size - 1)
            if (pick >= cur) pick + 1 else pick
        } else {
            (cur + delta + pool.size) % pool.size
        }
        val nextTrack = pool[nextIdx]
        activeTrackId = nextTrack.id
        selectedPersonaKey = nextTrack.personaKey
        mediaBridge.writeStorage("minkoi_track_id", "${nextTrack.id}")
        mediaBridge.writeStorage("minkoi_persona_key", nextTrack.personaKey)
        positionSec = 0f
    }

    fun togglePlay() {
        tactileFeedback()
        val next = !isPlaying
        isPlaying = next
        mediaBridge.setPlaying(next)
    }

    fun toggleMute() {
        tactileFeedback()
        isMuted = !isMuted
        mediaBridge.writeStorage("minkoi_muted", if (isMuted) "1" else "0")
        mediaBridge.setVolume(if (isMuted) 0f else volume)
        notifyToast(if (isMuted) "Đã tắt tiếng" else "Âm lượng: ${(volume * 100).toInt()}%")
    }

    fun toggleShuffle() {
        tactileFeedback()
        isShuffle = !isShuffle
        mediaBridge.writeStorage("minkoi_shuffle", if (isShuffle) "1" else "0")
        notifyToast(if (isShuffle) "Phát ngẫu nhiên: Bật" else "Phát ngẫu nhiên: Tắt")
    }

    fun cycleRepeat() {
        tactileFeedback()
        repeatMode = when (repeatMode) {
            "all" -> "one"
            "one" -> "none"
            else -> "all"
        }
        mediaBridge.writeStorage("minkoi_repeat", repeatMode)
        notifyToast(
            when (repeatMode) {
                "one" -> "Lặp lại: 1 bài"
                "all" -> "Lặp lại: Tất cả"
                else -> "Lặp lại: Tắt"
            },
        )
    }

    fun closeAnyModal(): Boolean {
        val hadAny = showMoreMenu || showSpeedMenu || showSleepMenu || showEqMenu ||
            showPlaylistSheet || showVizSheet || showLyricsSheet
        if (hadAny) {
            showMoreMenu = false
            showSpeedMenu = false
            showSleepMenu = false
            showEqMenu = false
            showPlaylistSheet = false
            showVizSheet = false
            showLyricsSheet = false
        }
        return hadAny
    }

    // OS MediaSession API integration (`navigator.mediaSession`)
    SideEffect {
        val trackPersona = MinkoiCatalog.personaByKey(activeTrack.personaKey)
        mediaBridge.updateMediaSession(
            title = activeTrack.name,
            artist = activeTrack.artist,
            album = "MINKOI · ${trackPersona.name}",
            artworkPath = trackPersona.avatarPath,
            isPlaying = isPlaying,
            onPlay = { isPlaying = true; mediaBridge.setPlaying(true) },
            onPause = { isPlaying = false; mediaBridge.setPlaying(false) },
            onPrev = { playAdjacent(-1) },
            onNext = { playAdjacent(+1) },
        )
    }

    // Full MINKOI 5.5 Global Keyboard Shortcuts (`Space`, `Esc`, `Z`, `M`, `J`, `K`, `S`, `R`, `←`, `→`)
    SideEffect {
        mediaBridge.setTextInputMode(showPlaylistSheet || showLyricsSheet)
        mediaBridge.registerGlobalKeyHandler { key, shift ->
            when (key) {
                "Escape" -> {
                    if (!closeAnyModal() && isZenMode) isZenMode = false
                }
                "z", "Z" -> {
                    if (!closeAnyModal()) {
                        tactileFeedback()
                        isZenMode = !isZenMode
                    }
                }
                " " -> togglePlay()
                "m", "M" -> toggleMute()
                "j", "J" -> {
                    tactileFeedback()
                    playAdjacent(-1)
                }
                "k", "K" -> {
                    tactileFeedback()
                    playAdjacent(+1)
                }
                "s", "S" -> toggleShuffle()
                "r", "R" -> cycleRepeat()
                "ArrowLeft" -> {
                    if (shift) {
                        tactileFeedback()
                        playAdjacent(-1)
                    } else {
                        val target = (positionSec - 5f).coerceIn(0f, durationSec.coerceAtLeast(1f))
                        positionSec = target
                        mediaBridge.seekTo(target)
                    }
                }
                "ArrowRight" -> {
                    if (shift) {
                        tactileFeedback()
                        playAdjacent(+1)
                    } else {
                        val target = (positionSec + 5f).coerceIn(0f, durationSec.coerceAtLeast(1f))
                        positionSec = target
                        mediaBridge.seekTo(target)
                    }
                }
            }
        }
    }

    // Live audio progress loop
    LaunchedEffect(isPlaying, activeTrack.id, repeatMode, categoryFilterKey, isShuffle) {
        while (true) {
            delay(200L)
            if (mediaBridge.consumeTrackEndedFlag()) {
                when (repeatMode) {
                    "one" -> {
                        positionSec = 0f
                        mediaBridge.seekTo(0f)
                        mediaBridge.setPlaying(true)
                    }
                    "all" -> playAdjacent(+1)
                    else -> isPlaying = false
                }
            }
            val liveDur = mediaBridge.durationSeconds()
            if (liveDur > 1f) durationSec = liveDur
            if (!isUserScrubbing && mediaBridge.isActuallyPlaying()) {
                positionSec = mediaBridge.currentTimeSeconds().coerceIn(0f, durationSec.coerceAtLeast(1f))
            }
        }
    }

    // Live 48-band FFT + 64-pt Waveform sampler (~30fps when playing)
    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            audioStats = AudioFrameStats(active = false)
            bands48.fill(0f)
            wave64.fill(0f)
            return@LaunchedEffect
        }
        while (true) {
            audioStats = mediaBridge.sampleAudioFeatures(bands48, wave64)
            delay(33L)
        }
    }

    val activeLyricLine = remember(currentLyrics, positionSec, lyricsOffsetSec) {
        val ms = ((positionSec + lyricsOffsetSec) * 1000f).toLong()
        currentLyrics.lastOrNull { ms >= it.startMs }
    }

    val favCount = favorites.values.count { it }
    val categoryTabs = remember(favCount) {
        buildList {
            add(CategoryNavTab("all", "All", MinkoiCatalog.tracks.size, MinkoiIcon.Layers, inlineCountParens = true))
            add(CategoryNavTab("favorites", "Yêu thích", favCount, MinkoiIcon.HeartFilled, Color(0xFFF43F5E)))
            MinkoiCatalog.personas.forEach { p ->
                add(CategoryNavTab(p.key, p.name, MinkoiCatalog.tracksForPersona(p.key).size, MinkoiIcon.MusicNote))
            }
        }
    }
    val selectedCategoryIdx = categoryTabs.indexOfFirst { it.key == categoryFilterKey }.coerceAtLeast(0)

    val moreMenuItems = remember(interactionSoundEnabled, hapticEnabled) {
        listOf(
            DropdownItem(text = "Sao chép liên kết", summary = "Copy URL trang hồ sơ"),
            DropdownItem(text = "Chia sẻ hồ sơ", summary = "Mở hộp thoại chia sẻ"),
            DropdownItem(text = "Chụp ảnh thẻ", summary = "Xuất ảnh PNG Retina 1200×675"),
            DropdownItem(
                text = "Âm thanh tương tác",
                summary = if (interactionSoundEnabled) "Đang bật" else "Đang tắt",
            ),
            DropdownItem(
                text = "Rung khi chạm",
                summary = if (hapticEnabled) "Đang bật" else "Đang tắt",
            ),
        )
    }

    MinkoiHybridTheme(
        accentPrimary = activePersona.accent,
        accentSecondary = activePersona.accentSecondary,
        isDark = isDark,
        fontPack = fontPack,
    ) {
        Scaffold(containerColor = Color.Transparent) { _ ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isDesktop = maxWidth >= 861.dp
                val activeBannerIndex = personaBannerIndices[activePersona.key] ?: activePersona.defaultPcBannerIndex
                val bannerPath = activePersona.bannerPath(isDesktop = isDesktop, oneBasedIndex = activeBannerIndex)

                LaunchedEffect(bannerPath) {
                    if (!bitmaps.containsKey(bannerPath)) {
                        mediaBridge.loadImageBitmap(bannerPath)?.let { bmp -> bitmaps[bannerPath] = bmp }
                    }
                }

                fun handleMoreItem(idx: Int) {
                    tactileFeedback()
                    when (idx) {
                        0 -> {
                            mediaBridge.copyProfileUrl()
                            notifyToast("Đã sao chép liên kết hồ sơ MinKoi!")
                        }
                        1 -> {
                            mediaBridge.shareProfileUrl("MINKOI — Personal Waifu Music Archive")
                            notifyToast("Đã mở chia sẻ hồ sơ!")
                        }
                        2 -> {
                            val ok = mediaBridge.exportProfileSnapshot(
                                personaKey = activePersona.key,
                                personaName = activePersona.name,
                                personaTitle = activePersona.title,
                                personaQuote = activePersona.quote,
                                avatarPath = activePersona.avatarPath,
                                accentHex = activePersona.accentHex,
                                accentSecondaryHex = activePersona.accentSecondaryHex,
                                trackName = activeTrack.name,
                                trackArtist = activeTrack.artist,
                                trackDuration = activeTrack.durationLabel,
                            )
                            notifyToast(if (ok) "Đã xuất ảnh thẻ hồ sơ PNG (1200×675)!" else "Không thể xuất ảnh thẻ")
                        }
                        3 -> {
                            interactionSoundEnabled = !interactionSoundEnabled
                            mediaBridge.writeStorage("minkoi_sfx", if (interactionSoundEnabled) "1" else "0")
                            notifyToast(if (interactionSoundEnabled) "Âm thanh tương tác: Bật" else "Âm thanh tương tác: Tắt")
                        }
                        4 -> {
                            hapticEnabled = !hapticEnabled
                            mediaBridge.writeStorage("minkoi_haptic", if (hapticEnabled) "1" else "0")
                            if (hapticEnabled) mediaBridge.triggerLightHaptic()
                            notifyToast(if (hapticEnabled) "Rung khi chạm: Bật" else "Rung khi chạm: Tắt")
                        }
                    }
                }

                fun handleSelectCategory(idx: Int) {
                    tactileFeedback()
                    val chosen = categoryTabs.getOrNull(idx) ?: return
                    if (chosen.key == "favorites") {
                        val favTracks = MinkoiCatalog.tracks.filter { favorites[it.id] == true }
                        if (favTracks.isEmpty()) {
                            notifyToast("Chưa có bài Yêu thích nào — mở Playlist bấm ♥ để lưu!")
                            return
                        }
                        categoryFilterKey = "favorites"
                        if (favorites[activeTrack.id] != true) {
                            val firstFav = favTracks.first()
                            activeTrackId = firstFav.id
                            selectedPersonaKey = firstFav.personaKey
                            positionSec = 0f
                        }
                        notifyToast("Danh sách Yêu thích (${favTracks.size} bài)")
                        return
                    }
                    categoryFilterKey = chosen.key
                    if (chosen.key == "all") {
                        notifyToast("Tất cả ${MinkoiCatalog.tracks.size} bản nhạc")
                    } else {
                        selectedPersonaKey = chosen.key
                        mediaBridge.writeStorage("minkoi_persona_key", chosen.key)
                        MinkoiCatalog.tracksForPersona(chosen.key).firstOrNull()?.let { t ->
                            activeTrackId = t.id
                            mediaBridge.writeStorage("minkoi_track_id", "${t.id}")
                            positionSec = 0f
                        }
                    }
                }

                fun handleSelectPersonaCard(key: String) {
                    tactileFeedback()
                    if (key == selectedPersonaKey) {
                        val p = MinkoiCatalog.personaByKey(key)
                        val poolCount = (if (isDesktop) p.pcBannerCount else p.phoneBannerCount).coerceAtLeast(1)
                        val cur = personaBannerIndices[key] ?: p.defaultPcBannerIndex
                        val next = (cur % poolCount) + 1
                        personaBannerIndices[key] = next
                        notifyToast("Ảnh nền ${p.shortName}: $next / $poolCount")
                    } else {
                        selectedPersonaKey = key
                        categoryFilterKey = key
                        mediaBridge.writeStorage("minkoi_persona_key", key)
                        MinkoiCatalog.tracksForPersona(key).firstOrNull()?.let { t ->
                            activeTrackId = t.id
                            mediaBridge.writeStorage("minkoi_track_id", "${t.id}")
                            positionSec = 0f
                        }
                    }
                }

                fun handleSelectTrack(t: MinkoiTrack) {
                    tactileFeedback()
                    activeTrackId = t.id
                    selectedPersonaKey = t.personaKey
                    mediaBridge.writeStorage("minkoi_track_id", "${t.id}")
                    mediaBridge.writeStorage("minkoi_persona_key", t.personaKey)
                    isPlaying = true
                    positionSec = 0f
                    mediaBridge.loadAndPlayTrack(t.filePath, autoPlay = true)
                }

                fun handleToggleTrackFavorite(trackId: Int) {
                    tactileFeedback()
                    val next = !(favorites[trackId] == true)
                    favorites[trackId] = next
                    persistFavorites()
                    notifyToast(if (next) "Đã thêm vào Yêu thích ♥" else "Đã bỏ khỏi Yêu thích")
                }

                fun handleSelectSpeed(idx: Int) {
                    speedIndex = idx
                    mediaBridge.writeStorage("minkoi_speed_idx", "$idx")
                    val p = MinkoiCatalog.speedPresets[idx]
                    mediaBridge.setPlaybackRate(p.rate)
                    notifyToast("Tốc độ: ${p.label} (${p.subtitle})")
                }

                fun handleSelectEq(idx: Int) {
                    eqIndex = idx
                    mediaBridge.writeStorage("minkoi_eq_idx", "$idx")
                    val preset = MinkoiCatalog.eqPresets[idx]
                    val g = preset.gains
                    if (g.size >= 5) mediaBridge.setEqGains(g[0], g[1], g[2], g[3], g[4])
                    notifyToast("EQ: ${preset.name}")
                }

                fun handleSelectSleep(idx: Int) {
                    sleepIndex = idx
                    val opt = MinkoiCatalog.sleepOptions[idx]
                    sleepDeadlineMs = if (opt.minutes > 0) {
                        mediaBridge.currentTimeMillis() + opt.minutes * 60_000L
                    } else null
                    notifyToast("Hẹn giờ: ${opt.label}")
                }

                val stageBackdrop = rememberLayerBackdrop()
                val colors = CouiTheme.colors
                val fonts = CouiTheme.fonts

                // Subtle slow cinematic banner breathing drift in Zen Mode (`zenCinematicDrift`)
                val zenDriftInf = rememberInfiniteTransition(label = "zenBannerDrift")
                val zenScale by zenDriftInf.animateFloat(
                    initialValue = 1.015f,
                    targetValue = 1.045f,
                    animationSpec = infiniteRepeatable(tween(18_000, easing = LinearEasing), RepeatMode.Reverse),
                    label = "zenScale",
                )

                // 1. EXACT MINKOI 5.5 FULL-BLEED BACKGROUND STACK (captured into `stageBackdrop`)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(stageBackdrop)
                        .background(colors.background),
                ) {
                    // Layer A: Full-bleed PC (`pc/*.webp`) or Phone (`phone/*.webp`) anime wallpaper crossfade
                    Crossfade(
                        targetState = bannerPath,
                        animationSpec = tween(durationMillis = 680),
                        label = "bannerStage",
                    ) { path ->
                        val bmp = bitmaps[path]
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = activePersona.name,
                                contentScale = ContentScale.Crop,
                                filterQuality = FilterQuality.High,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        if (isZenMode) {
                                            scaleX = zenScale
                                            scaleY = zenScale
                                        }
                                    },
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                activePersona.accent.copy(alpha = if (isDark) 0.28f else 0.30f),
                                                colors.background,
                                                activePersona.accentSecondary.copy(alpha = if (isDark) 0.24f else 0.26f),
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }

                    // Layer B: Exact 5.5 Persona Radial Accent Wash + Cinematic Vignette (`style-backgrounds.css`)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        activePersona.accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(300f, 180f),
                                    radius = 900f,
                                ),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                when {
                                    isZenMode -> Brush.verticalGradient(
                                        listOf(Color(0x1403050C), Color(0x0A03050C), Color(0x5203050C)),
                                    )
                                    isDark -> Brush.verticalGradient(
                                        listOf(Color(0x40050810), Color(0x58050810), Color(0xA8050810)),
                                    )
                                    else -> Brush.verticalGradient(
                                        listOf(Color(0x36EAE7DF), Color(0x4AEAE7DF), Color(0x78EAE7DF)),
                                    )
                                },
                            ),
                    )

                    // Layer C: REAL Skiko SKSL GPU Audio-Reactive Fluid Background (`js/fluid-bg.js` port, paused in Zen Mode!)
                    FluidBackgroundShaderLayer(
                        accentColor = colors.primary,
                        bassEnergy = audioStats.bass,
                        isDark = isDark,
                        isZenMode = isZenMode,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Layer D: Exact 5-Mode Per-Persona Ambient Particle Engine (`js/stars.js` port + Zen emphasis!)
                    AdaptiveParticlesLayer(
                        particleTheme = activePersona.particleTheme,
                        accentColor = colors.primary,
                        isDark = isDark,
                        isZenMode = isZenMode,
                        isDesktop = isDesktop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                // 2. SEPARATED DESKTOP (`MinkoiDesktopLayout`) vs MOBILE (`MinkoiMobileLayout`) — KEPT MOUNTED ACROSS ZEN!
                val zenProgress by animateFloatAsState(
                    targetValue = if (isZenMode) 1f else 0f,
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                    label = "zenMainTransition",
                )
                val pageScroll = rememberScrollState()

                val studioState = MinkoiStudioState(
                    isDark = isDark,
                    persona = activePersona,
                    track = activeTrack,
                    trackGlobalIndex = MinkoiCatalog.tracks.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0) + 1,
                    clockText = clockText,
                    categoryTabs = categoryTabs,
                    selectedCategoryIdx = selectedCategoryIdx,
                    bitmaps = bitmaps,
                    isPlaying = isPlaying,
                    audioStats = audioStats,
                    bands48 = bands48,
                    wave64 = wave64,
                    isShuffle = isShuffle,
                    repeatMode = repeatMode,
                    isMuted = isMuted,
                    volume = volume,
                    positionSec = positionSec,
                    durationSec = durationSec,
                    speedIndex = speedIndex,
                    eqIndex = eqIndex,
                    sleepIndex = sleepIndex,
                    vizStyleId = vizStyleId,
                    vizIntensity = vizIntensity,
                    vizReactivity = vizReactivity,
                    interactionSoundEnabled = interactionSoundEnabled,
                    hapticEnabled = hapticEnabled,
                    iqooNoticeDismissed = iqooNoticeDismissed,
                    showMoreMenu = showMoreMenu,
                    showSpeedMenu = showSpeedMenu,
                    showSleepMenu = showSleepMenu,
                    showEqMenu = showEqMenu,
                    moreMenuItems = moreMenuItems,
                )

                val studioActions = MinkoiStudioActions(
                    onEnterZen = {
                        tactileFeedback()
                        closeAnyModal()
                        isZenMode = true
                    },
                    onOpenMore = { tactileFeedback(); showMoreMenu = true },
                    onDismissMore = { showMoreMenu = false },
                    onMoreItemSelect = ::handleMoreItem,
                    onToggleTheme = {
                        tactileFeedback()
                        val nextDark = !isDark
                        themeOverride = nextDark
                        mediaBridge.writeStorage("minkoi_theme", if (nextDark) "dark" else "light")
                    },
                    onOpenVisualizer = { tactileFeedback(); showVizSheet = true },
                    onOpenSocial = { url -> tactileFeedback(); mediaBridge.openExternalUrl(url) },
                    onSelectCategory = ::handleSelectCategory,
                    onSelectPersonaCard = ::handleSelectPersonaCard,
                    onAddNewPersona = {
                        tactileFeedback()
                        notifyToast("Slot mở rộng Waifu mới — sẵn sàng thêm vào js/config.js!")
                    },
                    onTogglePlay = ::togglePlay,
                    onPrev = { tactileFeedback(); playAdjacent(-1) },
                    onNext = { tactileFeedback(); playAdjacent(+1) },
                    onToggleShuffle = ::toggleShuffle,
                    onCycleRepeat = ::cycleRepeat,
                    onSeekChange = { sec -> isUserScrubbing = true; positionSec = sec },
                    onSeekFinished = { finalSec ->
                        isUserScrubbing = false
                        positionSec = finalSec
                        mediaBridge.seekTo(finalSec)
                    },
                    onVolumeChange = { v ->
                        volume = v
                        if (v > 0.01f && isMuted) {
                            isMuted = false
                            mediaBridge.writeStorage("minkoi_muted", "0")
                        }
                        mediaBridge.writeStorage("minkoi_volume", "$v")
                        mediaBridge.setVolume(if (isMuted) 0f else volume)
                    },
                    onToggleMute = ::toggleMute,
                    onShowSpeedMenu = { showSpeedMenu = it },
                    onShowSleepMenu = { showSleepMenu = it },
                    onShowEqMenu = { showEqMenu = it },
                    onOpenPlaylist = { tactileFeedback(); showPlaylistSheet = true },
                    onOpenLyrics = { tactileFeedback(); showLyricsSheet = true },
                    onSelectSpeed = ::handleSelectSpeed,
                    onSelectEq = ::handleSelectEq,
                    onSelectSleep = ::handleSelectSleep,
                    onDismissIqooNotice = {
                        iqooNoticeDismissed = true
                        mediaBridge.writeStorage("minkoi_iqoo_dismissed", "1")
                    },
                    onClickTrackCategoryTag = {
                        tactileFeedback()
                        categoryFilterKey = activeTrack.personaKey
                        showPlaylistSheet = true
                    },
                )

                if (isDesktop) {
                    MinkoiDesktopLayout(
                        state = studioState,
                        actions = studioActions,
                        stageBackdrop = stageBackdrop,
                        pageScroll = pageScroll,
                        isZenMode = isZenMode,
                        zenProgress = zenProgress,
                    )
                } else {
                    MinkoiMobileLayout(
                        viewportWidth = maxWidth,
                        state = studioState,
                        actions = studioActions,
                        stageBackdrop = stageBackdrop,
                        pageScroll = pageScroll,
                        isZenMode = isZenMode,
                        zenProgress = zenProgress,
                    )
                }

                // 3. ZEN MODE OVERLAY (Distinct Desktop single-row vs Mobile two-row pure AndroidLiquidGlass!)
                AnimatedVisibility(
                    visible = isZenMode,
                    enter = fadeIn(tween(260)) + slideInVertically(
                        initialOffsetY = { it / 8 },
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                    ),
                    exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 8 }),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ZenModeLiquidOverlay(
                        isDesktop = isDesktop,
                        stageBackdrop = stageBackdrop,
                        track = activeTrack,
                        isPlaying = isPlaying,
                        progress01 = if (durationSec > 0f) (positionSec / durationSec).coerceIn(0f, 1f) else 0f,
                        showZenLyrics = showZenLyrics,
                        activeLyric = activeLyricLine,
                        onPrev = { tactileFeedback(); playAdjacent(-1) },
                        onTogglePlay = ::togglePlay,
                        onNext = { tactileFeedback(); playAdjacent(+1) },
                        onToggleZenLyrics = { tactileFeedback(); showZenLyrics = !showZenLyrics },
                        onExitZen = { tactileFeedback(); isZenMode = false },
                    )
                }

                // 4. MOBILE-NATIVE MIUIX BOTTOM SHEETS FOR `More`, `Speed`, `Sleep`, `EQ` (when `!isDesktop`)
                if (!isDesktop) {
                    MiuixMobileOptionSheet(
                        show = showMoreMenu,
                        title = "Tùy chọn bổ sung",
                        subtitle = "Chia sẻ, xuất ảnh thẻ & phản hồi xúc giác",
                        stageBackdrop = stageBackdrop,
                        items = moreMenuItems,
                        selectedIndex = -1,
                        onSelect = ::handleMoreItem,
                        onDismiss = { showMoreMenu = false },
                    )
                    MiuixMobileOptionSheet(
                        show = showSpeedMenu,
                        title = "Tốc độ phát nhạc",
                        subtitle = "Nightcore, Slowed hoặc Chuẩn Studio",
                        stageBackdrop = stageBackdrop,
                        items = MinkoiCatalog.speedPresets.map { DropdownItem(text = it.label, summary = it.subtitle) },
                        selectedIndex = speedIndex,
                        onSelect = ::handleSelectSpeed,
                        onDismiss = { showSpeedMenu = false },
                    )
                    MiuixMobileOptionSheet(
                        show = showSleepMenu,
                        title = "Hẹn giờ tắt nhạc",
                        subtitle = "Tự động dừng nhạc nhẹ nhàng khi hết giờ",
                        stageBackdrop = stageBackdrop,
                        items = MinkoiCatalog.sleepOptions.map { DropdownItem(text = it.label, summary = it.subtitle) },
                        selectedIndex = sleepIndex,
                        onSelect = ::handleSelectSleep,
                        onDismiss = { showSleepMenu = false },
                    )
                    MiuixMobileOptionSheet(
                        show = showEqMenu,
                        title = "Studio 5-Band Equalizer",
                        subtitle = "Bộ lọc âm thanh Web Audio Biquad thực",
                        stageBackdrop = stageBackdrop,
                        items = MinkoiCatalog.eqPresets.map { DropdownItem(text = it.name, summary = it.description) },
                        selectedIndex = eqIndex,
                        onSelect = ::handleSelectEq,
                        onDismiss = { showEqMenu = false },
                    )
                }

                // 5. SEARCHABLE PLAYLIST + PER-TRACK FAVORITES MODAL (Desktop Floating Dialog vs Mobile Bottom Sheet)
                val catTitle = categoryTabs.getOrNull(selectedCategoryIdx)?.label ?: "All"
                MiuixSearchablePlaylistSheet(
                    show = showPlaylistSheet,
                    isDesktop = isDesktop,
                    stageBackdrop = stageBackdrop,
                    tracks = if (filteredPlaylist.isNotEmpty()) filteredPlaylist else MinkoiCatalog.tracks,
                    activeTrackId = activeTrack.id,
                    favorites = favorites.toMap(),
                    bitmaps = bitmaps.toMap(),
                    categoryTitle = catTitle,
                    onSelectTrack = ::handleSelectTrack,
                    onToggleTrackFavorite = ::handleToggleTrackFavorite,
                    onDismiss = { showPlaylistSheet = false },
                )

                // 6. VISUALIZER SOUNDSTAGE MODAL (With 4 SVG-style Mini Previews)
                MiuixVisualizerBottomSheet(
                    show = showVizSheet,
                    isDesktop = isDesktop,
                    stageBackdrop = stageBackdrop,
                    selectedStyleId = vizStyleId,
                    intensity = vizIntensity,
                    reactivity = vizReactivity,
                    onSelectStyle = { id ->
                        vizStyleId = id
                        mediaBridge.writeStorage("minkoi_visualizer_style", id)
                        val name = MINKOI_VIZ_STYLES.firstOrNull { it.id == id }?.name ?: id
                        notifyToast("Visualizer: $name")
                    },
                    onIntensityChange = { v ->
                        vizIntensity = v
                        mediaBridge.writeStorage("minkoi_visualizer_intensity", "$v")
                    },
                    onReactivityChange = { v ->
                        vizReactivity = v
                        mediaBridge.writeStorage("minkoi_visualizer_reactivity", "$v")
                    },
                    onDismiss = { showVizSheet = false },
                )

                // 7. FULL LYRICS ENGINE V2 MODAL (`Focus`, 6 Layers, 5 Offset Buttons, `Theo lời`, `Tap to Sync`, `Editor`)
                MiuixTrilingualLyricsSheet(
                    show = showLyricsSheet,
                    isDesktop = isDesktop,
                    stageBackdrop = stageBackdrop,
                    track = activeTrack,
                    lyrics = currentLyrics,
                    currentTimeSec = positionSec,
                    offsetSec = lyricsOffsetSec,
                    layerMode = lyricsLayerMode,
                    onSelectLayerMode = { m ->
                        lyricsLayerMode = m
                        mediaBridge.writeStorage("minkoi_lyrics_layers", m.key)
                    },
                    onAdjustOffset = { delta ->
                        lyricsOffsetSec = (lyricsOffsetSec + delta).coerceIn(-10f, 10f)
                        mediaBridge.writeStorage("minkoi_lyrics_offset", "$lyricsOffsetSec")
                    },
                    onResetOffset = {
                        lyricsOffsetSec = 0f
                        mediaBridge.writeStorage("minkoi_lyrics_offset", "0")
                    },
                    onSeekToMs = { ms ->
                        val sec = ms / 1000f
                        positionSec = sec
                        mediaBridge.seekTo(sec)
                        if (!isPlaying) {
                            isPlaying = true
                            mediaBridge.setPlaying(true)
                        }
                    },
                    onUpdateCustomLyrics = { updated ->
                        currentLyrics = updated
                        mediaBridge.writeStorage("minkoi_custom_lrc_${activeTrack.id}", serializeLyricsToLrc(updated))
                        notifyToast("Đã lưu đồng bộ lời tùy chỉnh!")
                    },
                    onResetCustomLyrics = {
                        currentLyrics = originalLyrics
                        mediaBridge.writeStorage("minkoi_custom_lrc_${activeTrack.id}", "")
                        notifyToast("Đã khôi phục lời bài hát gốc")
                    },
                    onCopyLrcText = { lrc ->
                        mediaBridge.copyPlainText(lrc)
                        notifyToast("Đã sao chép nội dung LRC!")
                    },
                    onDismiss = { showLyricsSheet = false },
                )

                // 8. FLOATING COUI TOAST NOTIFICATION
                AnimatedVisibility(
                    visible = toastMessage != null,
                    enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp),
                ) {
                    val toastShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                    val msg = toastMessage ?: ""
                    Box(
                        modifier = Modifier
                            .couiMaterialBlur(
                                backdrop = stageBackdrop,
                                style = CouiMaterialBlurDefaults.popup(isDark),
                                shape = toastShape,
                                cornerRadius = 999.dp,
                                squircleWeight = CouiSquircleDefaults.CapsuleWeight,
                            )
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                    ) {
                        Text(
                            text = msg,
                            color = colors.labelPrimary,
                            fontFamily = fonts.pickBody(msg),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
