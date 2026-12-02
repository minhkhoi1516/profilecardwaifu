package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.minkoi.app.bridge.LyricLine
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.MinkoiHybridTheme
import dev.minkoi.app.coui.addCouiSquircleRect
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.coui.couiRubberSheetStretch
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.CategoryNavTab
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidCategoryNavBar
import dev.minkoi.app.liquid.LiquidSlider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * MINKOI 5.5 — 1-to-1 Faithful Hybrid Upgrade (Compiled Skiko WasmJs):
 * - STRICT 3-SOURCE SEPARATION (Zero physics cross-mixing!):
 *   1. Pure AndroidLiquidGlass (`LiquidCategoryNavBar`, `LiquidButton`, `LiquidSlider`, `ZenModeLiquidOverlay`)
 *   2. Pure COUI 17 (`CouiMaterialBlur`, `CouiSquircleShape`, `couiOverScrollVertical` + `couiRubberSheetStretch`, 3×3 Waifu Cards)
 *   3. Pure Miuix (`Scaffold`, `OverlayListPopup`, `OverlayBottomSheet`, seamless Zen Mode transitions)
 */
@Composable
fun MinkoiStudioRoot(mediaBridge: MinkoiMediaBridge) {
    val systemDark = isSystemInDarkTheme()
    var themeOverride by remember { mutableStateOf<Boolean?>(null) }
    val isDark = themeOverride ?: systemDark

    // Core MINKOI 5.5 state
    var selectedPersonaKey by remember { mutableStateOf("alya") }
    val activePersona = remember(selectedPersonaKey) { MinkoiCatalog.personaByKey(selectedPersonaKey) }

    var categoryFilterKey by remember { mutableStateOf("alya") } // "all", "favorites", or personaKey
    var activeTrackId by remember { mutableIntStateOf(MinkoiCatalog.tracks.first().id) }
    val activeTrack = remember(activeTrackId) {
        MinkoiCatalog.tracks.firstOrNull { it.id == activeTrackId } ?: MinkoiCatalog.tracks.first()
    }

    var isZenMode by remember { mutableStateOf(false) }
    var showZenLyrics by remember { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(false) }
    var isShuffle by remember { mutableStateOf(false) }
    var repeatMode by remember { mutableStateOf("all") } // "all", "one", "none"
    var isMuted by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(0.45f) }
    var positionSec by remember { mutableFloatStateOf(0f) }
    var durationSec by remember { mutableFloatStateOf(activeTrack.durationSec) }
    var isUserScrubbing by remember { mutableStateOf(false) }

    var speedIndex by remember { mutableIntStateOf(2) } // 1.0x
    var eqIndex by remember { mutableIntStateOf(0) }
    var sleepIndex by remember { mutableIntStateOf(0) }
    var interactionSoundEnabled by remember { mutableStateOf(false) }
    var hapticEnabled by remember { mutableStateOf(false) }

    // Visualizer state (4 real MINKOI 5.5 modes)
    var vizStyleId by remember { mutableStateOf("crown") }
    var vizIntensity by remember { mutableFloatStateOf(1.0f) }
    var vizReactivity by remember { mutableFloatStateOf(1.0f) }

    // Miuix Popup / Sheet states
    var showMoreMenu by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }
    var showEqMenu by remember { mutableStateOf(false) }
    var showPlaylistMenu by remember { mutableStateOf(false) }
    var showVizSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }

    // Trilingual Lyrics state (real JSON files from js/lyrics/data/track-<id>.json)
    var currentLyrics by remember { mutableStateOf<List<LyricLine>>(emptyList()) }
    var lyricsLayerMode by remember { mutableStateOf(LyricsLayerMode.All) }
    var lyricsOffsetSec by remember { mutableFloatStateOf(0f) }

    // Favorites + Clock + Toast
    val favorites = remember { mutableStateMapOf<Int, Boolean>(1 to true, 12 to true) }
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
    var appFontFamily by remember { mutableStateOf<FontFamily?>(null) }

    // Parallel preload: Japanese/Vietnamese font + all 8 chibi PNG avatars
    LaunchedEffect(Unit) {
        launch { appFontFamily = mediaBridge.loadAppFontFamily() }
        MinkoiCatalog.personas.forEach { p ->
            launch {
                mediaBridge.loadImageBitmap(p.avatarPath)?.let { bmp -> bitmaps[p.avatarPath] = bmp }
            }
        }
    }

    // Live Vietnam Clock (ICT GMT+7)
    LaunchedEffect(Unit) {
        while (true) {
            clockText = mediaBridge.currentVietnamClock()
            delay(1000L)
        }
    }

    // Load active track & real trilingual lyrics JSON
    LaunchedEffect(activeTrack.id) {
        durationSec = activeTrack.durationSec
        lyricsOffsetSec = 0f
        mediaBridge.loadAndPlayTrack(activeTrack.filePath, autoPlay = isPlaying)
        mediaBridge.setVolume(if (isMuted) 0f else volume)
        mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[speedIndex].rate)
        if (!isPlaying) positionSec = 0f
        currentLyrics = mediaBridge.loadTrackLyrics(activeTrack.id)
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
            (cur + 3) % pool.size
        } else {
            (cur + delta + pool.size) % pool.size
        }
        val nextTrack = pool[nextIdx]
        activeTrackId = nextTrack.id
        selectedPersonaKey = nextTrack.personaKey
        positionSec = 0f
    }

    // Live audio progress loop
    LaunchedEffect(isPlaying, activeTrack.id, repeatMode) {
        while (true) {
            delay(250L)
            if (mediaBridge.consumeTrackEndedFlag()) {
                when (repeatMode) {
                    "one" -> {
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
                positionSec = mediaBridge.currentTimeSeconds().coerceIn(0f, durationSec)
            }
        }
    }

    val activeLyricLine = remember(currentLyrics, positionSec, lyricsOffsetSec) {
        val ms = ((positionSec + lyricsOffsetSec) * 1000f).toLong()
        currentLyrics.lastOrNull { ms >= it.startMs }
    }

    // Category tabs mirroring MINKOI 5.5 `#audio-category-nav`
    val favCount = favorites.values.count { it }
    val categoryTabs = remember(favCount) {
        buildList {
            add(CategoryNavTab("all", "All", MinkoiCatalog.tracks.size, MinkoiIcon.Layers))
            add(CategoryNavTab("favorites", "Yêu thích", favCount, MinkoiIcon.HeartFilled, Color(0xFFF43F5E)))
            MinkoiCatalog.personas.forEach { p ->
                add(CategoryNavTab(p.key, p.name, MinkoiCatalog.tracksForPersona(p.key).size, MinkoiIcon.MusicNote))
            }
        }
    }
    val selectedCategoryIdx = categoryTabs.indexOfFirst { it.key == categoryFilterKey }.coerceAtLeast(0)

    MinkoiHybridTheme(
        accentPrimary = activePersona.accent,
        accentSecondary = activePersona.accentSecondary,
        isDark = isDark,
        appFontFamily = appFontFamily,
    ) {
        // Real Miuix Scaffold provides the root PopupHost for all Miuix Popups & Sheets
        Scaffold(containerColor = Color.Transparent) { _ ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isDesktop = maxWidth >= 860.dp
                val bannerPath = if (isDesktop) activePersona.pcBannerPath else activePersona.phoneBannerPath

                LaunchedEffect(bannerPath) {
                    if (!bitmaps.containsKey(bannerPath)) {
                        mediaBridge.loadImageBitmap(bannerPath)?.let { bmp -> bitmaps[bannerPath] = bmp }
                    }
                }

                val stageBackdrop = rememberLayerBackdrop()
                val colors = CouiTheme.colors

                // 1. FULL-BLEED ANIME WALLPAPER STAGE (captured ONCE into `stageBackdrop`)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(stageBackdrop)
                        .background(colors.background),
                ) {
                    Crossfade(
                        targetState = bannerPath,
                        animationSpec = tween(durationMillis = 520),
                        label = "bannerStage",
                    ) { path ->
                        val bmp = bitmaps[path]
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = activePersona.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                activePersona.accent.copy(alpha = if (isDark) 0.28f else 0.34f),
                                                colors.background,
                                                activePersona.accentSecondary.copy(alpha = if (isDark) 0.24f else 0.28f),
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }

                    // Soft ambient atmosphere wash
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        colors.primary.copy(alpha = if (isDark) 0.12f else 0.08f),
                                        if (isZenMode) Color(0x28080A12) else colors.scrim,
                                    ),
                                ),
                            ),
                    )

                    // Subtle drifting ambient starlight/petals matching MINKOI 5.5
                    AmbientParticlesLayer(accentColor = colors.primary, isDark = isDark)
                }

                // 2. MAIN MINKOI 5.5 SHEET vs ZEN MODE (Seamless Miuix Spring Transition!)
                AnimatedVisibility(
                    visible = !isZenMode,
                    enter = fadeIn(tween(300)) + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
                    ),
                    exit = fadeOut(tween(220)) + scaleOut(
                        targetScale = 0.95f,
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium),
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val pageScroll = rememberScrollState()
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .couiOverScrollVertical()
                            .couiRubberSheetStretch()
                            .verticalScroll(pageScroll)
                            .padding(
                                horizontal = if (isDesktop) 28.dp else 12.dp,
                                vertical = if (isDesktop) 12.dp else 10.dp,
                            ),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 1140.dp)
                                .fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            // GLOBAL BRAND HEADER (`.site-brand-header`)
                            Minkoi55BrandHeader(
                                isDesktop = isDesktop,
                                stageBackdrop = stageBackdrop,
                                clockText = clockText,
                                isDark = isDark,
                                showMoreMenu = showMoreMenu,
                                interactionSoundEnabled = interactionSoundEnabled,
                                hapticEnabled = hapticEnabled,
                                onEnterZen = {
                                    tactileFeedback()
                                    isZenMode = true
                                },
                                onOpenMore = {
                                    tactileFeedback()
                                    showMoreMenu = true
                                },
                                onDismissMore = { showMoreMenu = false },
                                onCopyLink = {
                                    mediaBridge.copyProfileUrl()
                                    notifyToast("Đã sao chép liên kết hồ sơ MinKoi!")
                                },
                                onShareProfile = {
                                    mediaBridge.shareProfileUrl("MINKOI — Personal Waifu Music Archive")
                                    notifyToast("Đã mở chia sẻ hồ sơ!")
                                },
                                onToggleSound = {
                                    interactionSoundEnabled = !interactionSoundEnabled
                                    notifyToast(if (interactionSoundEnabled) "Âm thanh tương tác: Bật" else "Âm thanh tương tác: Tắt")
                                },
                                onToggleHaptic = {
                                    hapticEnabled = !hapticEnabled
                                    if (hapticEnabled) mediaBridge.triggerLightHaptic()
                                    notifyToast(if (hapticEnabled) "Rung khi chạm: Bật" else "Rung khi chạm: Tắt")
                                },
                                onToggleTheme = {
                                    tactileFeedback()
                                    themeOverride = !isDark
                                },
                            )

                            // MAIN BENTO CARD (`#main-card`) — 100% PURE COUI MATERIAL BLUR + SQUIRCLE
                            val cardRadius = if (isDesktop) 28.dp else 24.dp
                            val cardShape = remember(cardRadius) { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
                            val cardBlur = CouiMaterialBlurDefaults.studioCard(isDark)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .couiMaterialBlur(
                                        backdrop = stageBackdrop,
                                        style = cardBlur,
                                        shape = cardShape,
                                        cornerRadius = cardRadius,
                                    ),
                            ) {
                                if (isDesktop) {
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Minkoi55LeftColumn(
                                            isDesktop = true,
                                            stageBackdrop = stageBackdrop,
                                            persona = activePersona,
                                            avatar = bitmaps[activePersona.avatarPath],
                                            isPlaying = isPlaying,
                                            vizStyleId = vizStyleId,
                                            vizIntensity = vizIntensity,
                                            vizReactivity = vizReactivity,
                                            onOpenVisualizer = {
                                                tactileFeedback()
                                                showVizSheet = true
                                            },
                                            onOpenSocial = { url ->
                                                tactileFeedback()
                                                mediaBridge.openExternalUrl(url)
                                            },
                                            modifier = Modifier
                                                .width(336.dp)
                                                .padding(horizontal = 24.dp, vertical = 26.dp),
                                        )

                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(660.dp)
                                                .align(Alignment.CenterVertically)
                                                .background(colors.divider),
                                        )

                                        Minkoi55RightColumn(
                                            isDesktop = true,
                                            stageBackdrop = stageBackdrop,
                                            persona = activePersona,
                                            track = activeTrack,
                                            trackGlobalIndex = MinkoiCatalog.tracks.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0) + 1,
                                            categoryTabs = categoryTabs,
                                            selectedCategoryIdx = selectedCategoryIdx,
                                            filteredPlaylist = filteredPlaylist,
                                            bitmaps = bitmaps,
                                            isPlaying = isPlaying,
                                            isShuffle = isShuffle,
                                            repeatMode = repeatMode,
                                            isMuted = isMuted,
                                            volume = volume,
                                            positionSec = positionSec,
                                            durationSec = durationSec,
                                            isFavorite = favorites[activeTrack.id] == true,
                                            speedIndex = speedIndex,
                                            eqIndex = eqIndex,
                                            sleepIndex = sleepIndex,
                                            showSpeedMenu = showSpeedMenu,
                                            showSleepMenu = showSleepMenu,
                                            showEqMenu = showEqMenu,
                                            showPlaylistMenu = showPlaylistMenu,
                                            onSelectCategory = { idx ->
                                                tactileFeedback()
                                                val chosen = categoryTabs.getOrNull(idx) ?: return@Minkoi55RightColumn
                                                categoryFilterKey = chosen.key
                                                if (chosen.key != "all" && chosen.key != "favorites") {
                                                    selectedPersonaKey = chosen.key
                                                    MinkoiCatalog.tracksForPersona(chosen.key).firstOrNull()?.let { t ->
                                                        activeTrackId = t.id
                                                        positionSec = 0f
                                                    }
                                                }
                                            },
                                            onSelectPersonaCard = { key ->
                                                tactileFeedback()
                                                selectedPersonaKey = key
                                                categoryFilterKey = key
                                                MinkoiCatalog.tracksForPersona(key).firstOrNull()?.let { t ->
                                                    activeTrackId = t.id
                                                    positionSec = 0f
                                                }
                                            },
                                            onAddNewPersona = {
                                                tactileFeedback()
                                                notifyToast("Slot mở rộng Waifu mới — sẵn sàng thêm vào js/config.js!")
                                            },
                                            onSelectTrack = { t ->
                                                tactileFeedback()
                                                activeTrackId = t.id
                                                selectedPersonaKey = t.personaKey
                                                isPlaying = true
                                                positionSec = 0f
                                            },
                                            onTogglePlay = {
                                                tactileFeedback()
                                                isPlaying = !isPlaying
                                                mediaBridge.setPlaying(isPlaying)
                                            },
                                            onPrev = { tactileFeedback(); playAdjacent(-1) },
                                            onNext = { tactileFeedback(); playAdjacent(+1) },
                                            onToggleShuffle = {
                                                tactileFeedback()
                                                isShuffle = !isShuffle
                                                notifyToast(if (isShuffle) "Phát ngẫu nhiên: Bật" else "Phát ngẫu nhiên: Tắt")
                                            },
                                            onCycleRepeat = {
                                                tactileFeedback()
                                                repeatMode = when (repeatMode) {
                                                    "all" -> "one"
                                                    "one" -> "none"
                                                    else -> "all"
                                                }
                                                notifyToast(
                                                    when (repeatMode) {
                                                        "one" -> "Lặp lại: 1 bài"
                                                        "all" -> "Lặp lại: Tất cả"
                                                        else -> "Lặp lại: Tắt"
                                                    },
                                                )
                                            },
                                            onToggleFavorite = {
                                                tactileFeedback()
                                                val next = !(favorites[activeTrack.id] == true)
                                                favorites[activeTrack.id] = next
                                                notifyToast(if (next) "Đã thêm vào Yêu thích ♥" else "Đã bỏ khỏi Yêu thích")
                                            },
                                            onSeekChange = { sec -> isUserScrubbing = true; positionSec = sec },
                                            onSeekFinished = { isUserScrubbing = false; mediaBridge.seekTo(positionSec) },
                                            onVolumeChange = { v ->
                                                volume = v
                                                if (v > 0.01f && isMuted) isMuted = false
                                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                                            },
                                            onToggleMute = {
                                                tactileFeedback()
                                                isMuted = !isMuted
                                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                                            },
                                            onShowSpeedMenu = { showSpeedMenu = it },
                                            onShowSleepMenu = { showSleepMenu = it },
                                            onShowEqMenu = { showEqMenu = it },
                                            onShowPlaylistMenu = { showPlaylistMenu = it },
                                            onOpenLyrics = { tactileFeedback(); showLyricsSheet = true },
                                            onSelectSpeed = { idx ->
                                                speedIndex = idx
                                                val p = MinkoiCatalog.speedPresets[idx]
                                                mediaBridge.setPlaybackRate(p.rate)
                                                notifyToast("Tốc độ: ${p.label} (${p.subtitle})")
                                            },
                                            onSelectEq = { idx ->
                                                eqIndex = idx
                                                notifyToast("EQ: ${MinkoiCatalog.eqPresets[idx].name}")
                                            },
                                            onSelectSleep = { idx ->
                                                sleepIndex = idx
                                                notifyToast("Hẹn giờ: ${MinkoiCatalog.sleepOptions[idx].label}")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 24.dp, vertical = 16.dp),
                                        )
                                    }
                                } else {
                                    // MOBILE 1-COLUMN LAYOUT (exact match to prod55_mobile_390.png)
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 20.dp),
                                        verticalArrangement = Arrangement.spacedBy(20.dp),
                                    ) {
                                        Minkoi55LeftColumn(
                                            isDesktop = false,
                                            stageBackdrop = stageBackdrop,
                                            persona = activePersona,
                                            avatar = bitmaps[activePersona.avatarPath],
                                            isPlaying = isPlaying,
                                            vizStyleId = vizStyleId,
                                            vizIntensity = vizIntensity,
                                            vizReactivity = vizReactivity,
                                            onOpenVisualizer = { tactileFeedback(); showVizSheet = true },
                                            onOpenSocial = { url -> tactileFeedback(); mediaBridge.openExternalUrl(url) },
                                            modifier = Modifier.fillMaxWidth(),
                                        )

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(1.dp)
                                                .background(colors.divider),
                                        )

                                        Minkoi55RightColumn(
                                            isDesktop = false,
                                            stageBackdrop = stageBackdrop,
                                            persona = activePersona,
                                            track = activeTrack,
                                            trackGlobalIndex = MinkoiCatalog.tracks.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0) + 1,
                                            categoryTabs = categoryTabs,
                                            selectedCategoryIdx = selectedCategoryIdx,
                                            filteredPlaylist = filteredPlaylist,
                                            bitmaps = bitmaps,
                                            isPlaying = isPlaying,
                                            isShuffle = isShuffle,
                                            repeatMode = repeatMode,
                                            isMuted = isMuted,
                                            volume = volume,
                                            positionSec = positionSec,
                                            durationSec = durationSec,
                                            isFavorite = favorites[activeTrack.id] == true,
                                            speedIndex = speedIndex,
                                            eqIndex = eqIndex,
                                            sleepIndex = sleepIndex,
                                            showSpeedMenu = showSpeedMenu,
                                            showSleepMenu = showSleepMenu,
                                            showEqMenu = showEqMenu,
                                            showPlaylistMenu = showPlaylistMenu,
                                            onSelectCategory = { idx ->
                                                tactileFeedback()
                                                val chosen = categoryTabs.getOrNull(idx) ?: return@Minkoi55RightColumn
                                                categoryFilterKey = chosen.key
                                                if (chosen.key != "all" && chosen.key != "favorites") {
                                                    selectedPersonaKey = chosen.key
                                                    MinkoiCatalog.tracksForPersona(chosen.key).firstOrNull()?.let { t ->
                                                        activeTrackId = t.id
                                                        positionSec = 0f
                                                    }
                                                }
                                            },
                                            onSelectPersonaCard = { key ->
                                                tactileFeedback()
                                                selectedPersonaKey = key
                                                categoryFilterKey = key
                                                MinkoiCatalog.tracksForPersona(key).firstOrNull()?.let { t ->
                                                    activeTrackId = t.id
                                                    positionSec = 0f
                                                }
                                            },
                                            onAddNewPersona = {
                                                tactileFeedback()
                                                notifyToast("Slot mở rộng Waifu mới — sẵn sàng thêm vào js/config.js!")
                                            },
                                            onSelectTrack = { t ->
                                                tactileFeedback()
                                                activeTrackId = t.id
                                                selectedPersonaKey = t.personaKey
                                                isPlaying = true
                                                positionSec = 0f
                                            },
                                            onTogglePlay = {
                                                tactileFeedback()
                                                isPlaying = !isPlaying
                                                mediaBridge.setPlaying(isPlaying)
                                            },
                                            onPrev = { tactileFeedback(); playAdjacent(-1) },
                                            onNext = { tactileFeedback(); playAdjacent(+1) },
                                            onToggleShuffle = { tactileFeedback(); isShuffle = !isShuffle },
                                            onCycleRepeat = {
                                                tactileFeedback()
                                                repeatMode = when (repeatMode) { "all" -> "one"; "one" -> "none"; else -> "all" }
                                            },
                                            onToggleFavorite = {
                                                tactileFeedback()
                                                favorites[activeTrack.id] = !(favorites[activeTrack.id] == true)
                                            },
                                            onSeekChange = { sec -> isUserScrubbing = true; positionSec = sec },
                                            onSeekFinished = { isUserScrubbing = false; mediaBridge.seekTo(positionSec) },
                                            onVolumeChange = { v ->
                                                volume = v
                                                if (v > 0.01f && isMuted) isMuted = false
                                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                                            },
                                            onToggleMute = {
                                                tactileFeedback()
                                                isMuted = !isMuted
                                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                                            },
                                            onShowSpeedMenu = { showSpeedMenu = it },
                                            onShowSleepMenu = { showSleepMenu = it },
                                            onShowEqMenu = { showEqMenu = it },
                                            onShowPlaylistMenu = { showPlaylistMenu = it },
                                            onOpenLyrics = { tactileFeedback(); showLyricsSheet = true },
                                            onSelectSpeed = { idx ->
                                                speedIndex = idx
                                                mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[idx].rate)
                                            },
                                            onSelectEq = { idx -> eqIndex = idx },
                                            onSelectSleep = { idx -> sleepIndex = idx },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. ZEN MODE OVERLAY — 100% PURE ANDROID LIQUID GLASS DOCK + SEAMLESS MIUIX TRANSITION
                AnimatedVisibility(
                    visible = isZenMode,
                    enter = fadeIn(tween(300)) + slideInVertically(
                        initialOffsetY = { it / 8 },
                        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
                    ),
                    exit = fadeOut(tween(200)) + slideOutVertically(targetOffsetY = { it / 8 }),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    ZenModeLiquidOverlay(
                        stageBackdrop = stageBackdrop,
                        track = activeTrack,
                        isPlaying = isPlaying,
                        progress01 = if (durationSec > 0f) (positionSec / durationSec).coerceIn(0f, 1f) else 0f,
                        showZenLyrics = showZenLyrics,
                        activeLyric = activeLyricLine,
                        onPrev = { tactileFeedback(); playAdjacent(-1) },
                        onTogglePlay = {
                            tactileFeedback()
                            isPlaying = !isPlaying
                            mediaBridge.setPlaying(isPlaying)
                        },
                        onNext = { tactileFeedback(); playAdjacent(+1) },
                        onToggleZenLyrics = { tactileFeedback(); showZenLyrics = !showZenLyrics },
                        onExitZen = { tactileFeedback(); isZenMode = false },
                    )
                }

                // 4. MIUIX BOTTOM SHEETS (Visualizer Menu + Trilingual Lyrics)
                MiuixVisualizerBottomSheet(
                    show = showVizSheet,
                    stageBackdrop = stageBackdrop,
                    selectedStyleId = vizStyleId,
                    intensity = vizIntensity,
                    reactivity = vizReactivity,
                    onSelectStyle = { id ->
                        vizStyleId = id
                        val name = MINKOI_VIZ_STYLES.firstOrNull { it.id == id }?.name ?: id
                        notifyToast("Visualizer: $name")
                    },
                    onIntensityChange = { vizIntensity = it },
                    onReactivityChange = { vizReactivity = it },
                    onDismiss = { showVizSheet = false },
                )

                MiuixTrilingualLyricsSheet(
                    show = showLyricsSheet,
                    stageBackdrop = stageBackdrop,
                    track = activeTrack,
                    lyrics = currentLyrics,
                    currentTimeSec = positionSec,
                    offsetSec = lyricsOffsetSec,
                    layerMode = lyricsLayerMode,
                    onSelectLayerMode = { lyricsLayerMode = it },
                    onAdjustOffset = { delta -> lyricsOffsetSec = (lyricsOffsetSec + delta).coerceIn(-10f, 10f) },
                    onResetOffset = { lyricsOffsetSec = 0f },
                    onSeekToMs = { ms ->
                        positionSec = ms / 1000f
                        mediaBridge.seekTo(positionSec)
                        if (!isPlaying) {
                            isPlaying = true
                            mediaBridge.setPlaying(true)
                        }
                    },
                    onDismiss = { showLyricsSheet = false },
                )

                // 5. FLOATING COUI + MIUIX TOAST NOTIFICATION
                AnimatedVisibility(
                    visible = toastMessage != null,
                    enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it }),
                    exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { -it }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 18.dp),
                ) {
                    val toastShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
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
                            text = toastMessage ?: "",
                            color = colors.labelPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Minkoi55BrandHeader(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    clockText: String,
    isDark: Boolean,
    showMoreMenu: Boolean,
    interactionSoundEnabled: Boolean,
    hapticEnabled: Boolean,
    onEnterZen: () -> Unit,
    onOpenMore: () -> Unit,
    onDismissMore: () -> Unit,
    onCopyLink: () -> Unit,
    onShareProfile: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val colors = CouiTheme.colors
    val headerShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(isDark)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = headerShape,
                cornerRadius = 22.dp,
            )
            .padding(horizontal = if (isDesktop) 16.dp else 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Brand Monogram + MINKOI V5
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val monoShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(monoShape)
                    .background(colors.cardInnerSurface, monoShape)
                    .border(1.dp, colors.divider, monoShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("MK", color = colors.labelPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("MINKOI", color = colors.labelPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    val v5Shape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                    Box(
                        modifier = Modifier
                            .clip(v5Shape)
                            .background(colors.secondaryButton, v5Shape)
                            .border(0.75.dp, colors.divider, v5Shape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text("V5", color = colors.labelSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (isDesktop) {
                    Text(
                        text = "PERSONAL WAIFU ARCHIVE",
                        color = colors.labelTertiary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.1.sp,
                    )
                }
            }
        }

        // Right Controls: Clock + AVAILABLE (PC) + 3 Pure LiquidButtons ([ ] · ⋮ · 🌙/☀️)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isDesktop) {
                val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(colors.cardInnerSurface, pillShape)
                        .border(0.75.dp, colors.divider, pillShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Clock, colors.primary, size = 13.dp)
                    Text(clockText, color = colors.labelPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text("ICT", color = colors.labelTertiary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(colors.cardInnerSurface, pillShape)
                        .border(0.75.dp, colors.divider, pillShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981)),
                    )
                    Text("AVAILABLE", color = colors.labelSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                }
            }

            // Pure AndroidLiquidGlass Header Action Buttons (Ảnh 9)
            LiquidButton(
                onClick = onEnterZen,
                backdrop = stageBackdrop,
                isDark = isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.ZenExpand, colors.labelPrimary, size = 16.dp)
            }

            Box {
                LiquidButton(
                    onClick = onOpenMore,
                    backdrop = stageBackdrop,
                    isDark = isDark,
                    style = LiquidButtonStyle.Surface,
                    cornerRadius = 13.dp,
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.MoreVert, colors.labelPrimary, size = 16.dp)
                }

                // Pure Miuix Anchored Overflow Menu
                val moreItems = remember(interactionSoundEnabled, hapticEnabled) {
                    listOf(
                        DropdownItem(text = "Sao chép liên kết", summary = "Copy URL trang hồ sơ"),
                        DropdownItem(text = "Chia sẻ hồ sơ", summary = "Mở hộp thoại chia sẻ"),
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
                MiuixAnchoredMenuPopup(
                    show = showMoreMenu,
                    items = moreItems,
                    selectedIndex = -1,
                    onSelect = { idx ->
                        when (idx) {
                            0 -> onCopyLink()
                            1 -> onShareProfile()
                            2 -> onToggleSound()
                            3 -> onToggleHaptic()
                        }
                    },
                    onDismiss = onDismissMore,
                    alignment = PopupPositionProvider.Align.End,
                )
            }

            LiquidButton(
                onClick = onToggleTheme,
                backdrop = stageBackdrop,
                isDark = isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (isDark) MinkoiIcon.Sun else MinkoiIcon.Moon,
                    tint = colors.labelPrimary,
                    size = 16.dp,
                )
            }
        }
    }
}

@Composable
private fun Minkoi55LeftColumn(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    isPlaying: Boolean,
    vizStyleId: String,
    vizIntensity: Float,
    vizReactivity: Float,
    onOpenVisualizer: () -> Unit,
    onOpenSocial: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val infinite = rememberInfiniteTransition(label = "avatarViz")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
        label = "vizPhase",
    )
    val bobY by infinite.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "chibiBob",
    )

    val vizName = remember(vizStyleId) {
        MINKOI_VIZ_STYLES.firstOrNull { it.id == vizStyleId }?.name?.uppercase() ?: "AURORA CROWN"
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // AVATAR PRESENTATION STAGE + LIVE SOUNDSTAGE VISUALIZER CANVAS
        Box(
            modifier = Modifier.size(182.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = size.minDimension * 0.38f
                val ampBoost = (if (isPlaying) 1.0f else 0.34f) * vizIntensity * vizReactivity

                // Outer dashed halo
                drawCircle(
                    color = colors.primary.copy(alpha = 0.28f),
                    radius = baseR * 1.18f,
                    style = Stroke(width = 1.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)),
                )

                when (vizStyleId) {
                    "crown" -> {
                        val bars = 28
                        for (i in 0 until bars) {
                            val angle = -PI + (i.toFloat() / (bars - 1)) * PI
                            val wave = (0.5f + 0.5f * sin(phase * 2.2f + i * 0.55f)) * ampBoost
                            val len = (5.dp.toPx() + 14.dp.toPx() * wave)
                            val sx = cx + cos(angle).toFloat() * (baseR + 4.dp.toPx())
                            val sy = cy + sin(angle).toFloat() * (baseR + 4.dp.toPx())
                            val ex = cx + cos(angle).toFloat() * (baseR + 4.dp.toPx() + len)
                            val ey = cy + sin(angle).toFloat() * (baseR + 4.dp.toPx() + len)
                            drawLine(
                                color = colors.primary.copy(alpha = 0.55f + 0.4f * (wave.coerceIn(0f, 1f))),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    "halo" -> {
                        val bars = 36
                        for (i in 0 until bars) {
                            val angle = (i.toFloat() / bars) * (2.0 * PI) + phase * 0.3f
                            val wave = (0.4f + 0.6f * sin(phase * 3f + i * 0.7f)) * ampBoost
                            val len = 4.dp.toPx() + 13.dp.toPx() * wave
                            val sx = cx + cos(angle).toFloat() * (baseR + 3.dp.toPx())
                            val sy = cy + sin(angle).toFloat() * (baseR + 3.dp.toPx())
                            val ex = cx + cos(angle).toFloat() * (baseR + 3.dp.toPx() + len)
                            val ey = cy + sin(angle).toFloat() * (baseR + 3.dp.toPx() + len)
                            drawLine(
                                color = if (i % 2 == 0) colors.primary.copy(alpha = 0.78f) else colors.primarySecondary.copy(alpha = 0.62f),
                                start = Offset(sx, sy),
                                end = Offset(ex, ey),
                                strokeWidth = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    }

                    "manga" -> {
                        for (ring in 0..2) {
                            val pulse = 1f + 0.08f * sin(phase * 2.5f - ring * 1.1f) * ampBoost
                            drawCircle(
                                color = colors.primary.copy(alpha = (0.48f - ring * 0.13f).coerceAtLeast(0.1f)),
                                radius = (baseR + (6 + ring * 7).dp.toPx()) * pulse,
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }
                    }

                    else -> { // kinetic orbit
                        for (orb in 0..4) {
                            val a = phase * (1.2f + orb * 0.25f) + orb * 1.25f
                            val r = baseR + (8 + orb * 4).dp.toPx()
                            val ox = cx + cos(a) * r
                            val oy = cy + sin(a) * r
                            drawCircle(
                                color = if (orb % 2 == 0) colors.primary else colors.primarySecondary,
                                radius = (3.5f + 1.5f * ampBoost).dp.toPx(),
                                center = Offset(ox, oy),
                            )
                        }
                    }
                }
            }

            // Chibi circular stage disc
            Box(
                modifier = Modifier
                    .size(130.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(colors.primary.copy(alpha = 0.24f), colors.cardInnerSurface),
                        ),
                    )
                    .border(2.dp, colors.cardBorder, CircleShape),
            )

            // Unclipped floating Chibi portrait
            if (avatar != null) {
                Image(
                    bitmap = avatar,
                    contentDescription = persona.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(146.dp)
                        .graphicsLayer { translationY = bobY },
                )
            }

            // Online status green badge (exact MINKOI 5.5 position)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 30.dp, bottom = 26.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF10B981)),
            )
        }

        // Row: `AURORA CROWN` COUI pill + `Visualizer` Pure LiquidButton (Ảnh 6)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val capShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
            Box(
                modifier = Modifier
                    .clip(capShape)
                    .background(colors.secondaryButton, capShape)
                    .border(0.75.dp, colors.divider, capShape)
                    .padding(horizontal = 11.dp, vertical = 6.dp),
            ) {
                Text(vizName, color = colors.labelSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            }

            LiquidButton(
                onClick = onOpenVisualizer,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = LiquidButtonStyle.Surface,
                minHeight = 32.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Sliders, colors.labelSecondary, size = 13.dp)
                Text("Visualizer", color = colors.labelPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Identity Header (`MinKoi ✓`, `@minkoi`, Role · Title)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("MinKoi", color = colors.labelPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                MinkoiVectorIcon(MinkoiIcon.VerifiedCheck, colors.primary, size = 19.dp)
            }

            val handleShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
            Box(
                modifier = Modifier
                    .clip(handleShape)
                    .background(colors.secondaryButton, handleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("@minkoi", color = colors.labelSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }

            Text(
                text = "${persona.role.uppercase()} · ${persona.title.uppercase()}",
                color = colors.labelTertiary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
            )
        }

        // Exact MINKOI 5.5 Original Bio Pill (COUI Squircle)
        val bioShape = remember { CouiSquircleShape(18.dp, CouiSquircleDefaults.Weight) }
        Box(
            modifier = Modifier
                .clip(bioShape)
                .background(colors.cardInnerSurface, bioShape)
                .border(0.85.dp, colors.divider, bioShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = "Tuturu tôi chỉ muốn bình yên ☺",
                color = colors.labelSecondary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(2.dp))

        // Social Destination Pills — Pure AndroidLiquidGlass `LiquidButton` (Ảnh 7)
        if (isDesktop) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MinkoiCatalog.socialLinks.take(2).forEach { link ->
                    LiquidSocialButton(
                        name = link.name,
                        icon = if (link.key == "discord") MinkoiIcon.Discord else MinkoiIcon.GitHub,
                        stageBackdrop = stageBackdrop,
                        onClick = { onOpenSocial(link.url) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            MinkoiCatalog.socialLinks.getOrNull(2)?.let { tiktok ->
                LiquidSocialButton(
                    name = tiktok.name,
                    icon = MinkoiIcon.TikTok,
                    stageBackdrop = stageBackdrop,
                    onClick = { onOpenSocial(tiktok.url) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            // Mobile: 3-across row matching `prod55_mobile_390.png`
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MinkoiCatalog.socialLinks.forEach { link ->
                    val ico = when (link.key) {
                        "discord" -> MinkoiIcon.Discord
                        "github" -> MinkoiIcon.GitHub
                        else -> MinkoiIcon.TikTok
                    }
                    LiquidButton(
                        onClick = { onOpenSocial(link.url) },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = LiquidButtonStyle.Surface,
                        minHeight = 38.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        MinkoiVectorIcon(ico, colors.labelPrimary, size = 14.dp)
                        Text(link.name, color = colors.labelPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidSocialButton(
    name: String,
    icon: MinkoiIcon,
    stageBackdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    LiquidButton(
        onClick = onClick,
        backdrop = stageBackdrop,
        isDark = colors.isDark,
        style = LiquidButtonStyle.Surface,
        cornerRadius = 15.dp,
        minHeight = 42.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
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
                MinkoiVectorIcon(icon, colors.labelPrimary, size = 15.dp)
                Text(name, color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            MinkoiVectorIcon(MinkoiIcon.ExternalLink, colors.labelTertiary, size = 13.dp)
        }
    }
}

@Composable
private fun Minkoi55RightColumn(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    track: MinkoiTrack,
    trackGlobalIndex: Int,
    categoryTabs: List<CategoryNavTab>,
    selectedCategoryIdx: Int,
    filteredPlaylist: List<MinkoiTrack>,
    bitmaps: Map<String, ImageBitmap>,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: String,
    isMuted: Boolean,
    volume: Float,
    positionSec: Float,
    durationSec: Float,
    isFavorite: Boolean,
    speedIndex: Int,
    eqIndex: Int,
    sleepIndex: Int,
    showSpeedMenu: Boolean,
    showSleepMenu: Boolean,
    showEqMenu: Boolean,
    showPlaylistMenu: Boolean,
    onSelectCategory: (Int) -> Unit,
    onSelectPersonaCard: (String) -> Unit,
    onAddNewPersona: () -> Unit,
    onSelectTrack: (MinkoiTrack) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onShowSpeedMenu: (Boolean) -> Unit,
    onShowSleepMenu: (Boolean) -> Unit,
    onShowEqMenu: (Boolean) -> Unit,
    onShowPlaylistMenu: (Boolean) -> Unit,
    onOpenLyrics: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSelectEq: (Int) -> Unit,
    onSelectSleep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val curSpeed = MinkoiCatalog.speedPresets[speedIndex]

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. STUDIO HEADER ROW (`STUDIO AUDIO SUITE` | `⚡ 1.0x` LiquidButton + `1 / 34`)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "STUDIO AUDIO SUITE",
                color = colors.labelPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.6.sp,
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // `⚡ 1.0x` Pure LiquidButton (Ảnh 8) -> Miuix Speed Popup
                Box {
                    LiquidButton(
                        onClick = { onShowSpeedMenu(true) },
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (speedIndex != 2) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 30.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        MinkoiVectorIcon(
                            icon = MinkoiIcon.Bolt,
                            tint = if (speedIndex != 2) Color.White else colors.labelPrimary,
                            size = 12.dp,
                        )
                        Text(
                            text = curSpeed.label,
                            color = if (speedIndex != 2) Color.White else colors.labelPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    MiuixAnchoredMenuPopup(
                        show = showSpeedMenu,
                        items = MinkoiCatalog.speedPresets.map { DropdownItem(text = it.label, summary = it.subtitle) },
                        selectedIndex = speedIndex,
                        onSelect = onSelectSpeed,
                        onDismiss = { onShowSpeedMenu(false) },
                    )
                }

                // Track counter pill (`1 / 34`)
                val cntShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Box(
                    modifier = Modifier
                        .clip(cntShape)
                        .background(colors.secondaryButton, cntShape)
                        .border(0.75.dp, colors.divider, cntShape)
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "$trackGlobalIndex / ${MinkoiCatalog.tracks.size}",
                        color = colors.labelSecondary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // 2. `#audio-category-nav` — 100% PURE ANDROID LIQUID GLASS SLIDING CATEGORY BAR (Ảnh 1)
        LiquidCategoryNavBar(
            tabs = categoryTabs,
            selectedIndex = selectedCategoryIdx,
            onSelectIndex = onSelectCategory,
            backdrop = stageBackdrop,
            accentColor = colors.primary,
            isDark = colors.isDark,
            tabItemWidth = if (isDesktop) 144.dp else 130.dp,
        )

        // 3. `.now-playing-stage` — COUI Squircle Inner Card + Vinyl + 12 Live Equalizer Bars
        val nowShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(nowShape)
                .background(colors.cardInnerSurface, nowShape)
                .border(0.85.dp, colors.divider, nowShape)
                .padding(horizontal = 15.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val discSpin = rememberInfiniteTransition(label = "vinyl")
            val spinDeg by discSpin.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
                label = "spin",
            )
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .graphicsLayer { if (isPlaying) rotationZ = spinDeg }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF334155), Color(0xFF0A0F1A))))
                        .border(2.dp, colors.primary.copy(alpha = 0.8f), CircleShape),
                )
                val owner = MinkoiCatalog.personaByKey(track.personaKey)
                bitmaps[owner.avatarPath]?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = owner.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = track,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.weight(1f),
                label = "nowMeta",
            ) { t ->
                val owner = MinkoiCatalog.personaByKey(t.personaKey)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = t.name,
                        color = colors.labelPrimary,
                        fontSize = if (isDesktop) 18.sp else 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = t.artist,
                        color = colors.labelSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tagShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                        Box(
                            modifier = Modifier
                                .clip(tagShape)
                                .background(colors.secondaryButton, tagShape)
                                .padding(horizontal = 9.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = "${owner.name.uppercase()} · ${owner.role.uppercase()}",
                                color = colors.labelSecondary,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isDesktop) {
                            LiveMiniEqBars(isPlaying = isPlaying, color = colors.primary)
                        }
                    }
                }
            }

            // Favorite heart LiquidButton
            LiquidButton(
                onClick = onToggleFavorite,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = if (isFavorite) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = Color(0xFFF43F5E),
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (isFavorite) MinkoiIcon.HeartFilled else MinkoiIcon.HeartOutline,
                    tint = if (isFavorite) Color.White else colors.labelSecondary,
                    size = 15.dp,
                )
            }
        }

        // 4. 4 TRACK UTILITY BUTTONS CENTERED ROW (Ảnh 2 — 4 Pure `LiquidButton`s -> Miuix Popups/Sheets!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Sleep Timer
            Box {
                LiquidButton(
                    onClick = { onShowSleepMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = if (sleepIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    cornerRadius = 15.dp,
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(
                        icon = MinkoiIcon.Clock,
                        tint = if (sleepIndex != 0) Color.White else colors.labelPrimary,
                        size = 18.dp,
                    )
                }
                MiuixAnchoredMenuPopup(
                    show = showSleepMenu,
                    items = MinkoiCatalog.sleepOptions.map { DropdownItem(text = it.label, summary = it.subtitle) },
                    selectedIndex = sleepIndex,
                    onSelect = onSelectSleep,
                    onDismiss = { onShowSleepMenu(false) },
                    alignment = PopupPositionProvider.Align.Start,
                )
            }

            // Studio Equalizer
            Box {
                LiquidButton(
                    onClick = { onShowEqMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = if (eqIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    cornerRadius = 15.dp,
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(
                        icon = MinkoiIcon.Sliders,
                        tint = if (eqIndex != 0) Color.White else colors.labelPrimary,
                        size = 18.dp,
                    )
                }
                MiuixAnchoredMenuPopup(
                    show = showEqMenu,
                    items = MinkoiCatalog.eqPresets.map { DropdownItem(text = it.name, summary = it.description) },
                    selectedIndex = eqIndex,
                    onSelect = onSelectEq,
                    onDismiss = { onShowEqMenu(false) },
                    alignment = PopupPositionProvider.Align.Start,
                )
            }

            // Trilingual Lyrics (opens Miuix OverlayBottomSheet)
            LiquidButton(
                onClick = onOpenLyrics,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Quote, colors.labelPrimary, size = 18.dp)
            }

            // Playlist Selector (opens Miuix OverlayListPopup)
            Box {
                LiquidButton(
                    onClick = { onShowPlaylistMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = colors.isDark,
                    style = LiquidButtonStyle.Surface,
                    cornerRadius = 15.dp,
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Playlist, colors.labelPrimary, size = 18.dp)
                }
                val listToShow = if (filteredPlaylist.isNotEmpty()) filteredPlaylist else MinkoiCatalog.tracks
                val curIdxInList = listToShow.indexOfFirst { it.id == track.id }
                MiuixAnchoredMenuPopup(
                    show = showPlaylistMenu,
                    items = listToShow.map { DropdownItem(text = it.name, summary = "${it.artist} · ${it.durationLabel}") },
                    selectedIndex = curIdxInList,
                    onSelect = { idx -> listToShow.getOrNull(idx)?.let(onSelectTrack) },
                    onDismiss = { onShowPlaylistMenu(false) },
                    alignment = PopupPositionProvider.Align.End,
                    maxHeight = 360.dp,
                )
            }
        }

        // 5. TIME & SCRUBBABLE ANDROID LIQUID GLASS SEEK SLIDER
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatTimeSec(positionSec), color = colors.labelSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(formatTimeSec(durationSec), color = colors.labelTertiary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            }
            LiquidSlider(
                value = { positionSec.coerceIn(0f, durationSec.coerceAtLeast(1f)) },
                onValueChange = onSeekChange,
                onValueChangeFinished = onSeekFinished,
                valueRange = 0f..durationSec.coerceAtLeast(1f),
                visibilityThreshold = 0.05f,
                backdrop = stageBackdrop,
                accentColor = colors.primary,
                isDark = colors.isDark,
            )
        }

        // 6. 5 TRANSPORT BUTTONS CENTERED ROW (Ảnh 3 — 100% Pure `LiquidButton`!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = onToggleShuffle,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = if (isShuffle) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                minWidth = 42.dp,
                minHeight = 42.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Shuffle, if (isShuffle) Color.White else colors.labelSecondary, size = 16.dp)
            }

            LiquidButton(
                onClick = onPrev,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Prev, colors.labelPrimary, size = 18.dp)
            }

            // Hero Play/Pause — Pure Tinted LiquidButton (Ảnh 3)
            LiquidButton(
                onClick = onTogglePlay,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = LiquidButtonStyle.Tinted,
                tint = colors.primary,
                cornerRadius = 18.dp,
                minWidth = 58.dp,
                minHeight = 58.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play,
                    tint = Color.White,
                    size = 22.dp,
                )
            }

            LiquidButton(
                onClick = onNext,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Next, colors.labelPrimary, size = 18.dp)
            }

            LiquidButton(
                onClick = onCycleRepeat,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = if (repeatMode != "none") LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                minWidth = 42.dp,
                minHeight = 42.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = MinkoiIcon.Repeat,
                    tint = if (repeatMode != "none") Color.White else colors.labelSecondary,
                    size = 16.dp,
                )
            }
        }

        // 7. CLEAN FULL-WIDTH VOLUME ROW (Ảnh 4 — Pure `LiquidButton` Mute + Pure `LiquidSlider`, NO boxy gray frame!)
        val effectiveVol = if (isMuted) 0f else volume
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = onToggleMute,
                backdrop = stageBackdrop,
                isDark = colors.isDark,
                style = if (isMuted) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 14.dp,
                minWidth = 40.dp,
                minHeight = 40.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (isMuted || effectiveVol <= 0.01f) MinkoiIcon.Mute else MinkoiIcon.Volume,
                    tint = if (isMuted) Color.White else colors.labelPrimary,
                    size = 17.dp,
                )
            }

            LiquidSlider(
                value = { effectiveVol },
                onValueChange = onVolumeChange,
                valueRange = 0f..1f,
                visibilityThreshold = 0.005f,
                backdrop = stageBackdrop,
                accentColor = colors.primary,
                isDark = colors.isDark,
                trackHeight = 6.dp,
                modifier = Modifier.weight(1f),
            )

            Text(
                text = "${(effectiveVol * 100).toInt()}%",
                color = colors.labelTertiary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(36.dp),
                textAlign = TextAlign.End,
            )
        }

        // Divider before Waifu & Theme Collection
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

        // 8. 3×3 `WAIFU & THEME COLLECTION` GRID — 100% PURE COUI SQUIRCLE CARDS + ELASTIC TOUCH (Ảnh 5, A2 Approved!)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinkoiVectorIcon(MinkoiIcon.WaifuSparkle, colors.primary, size = 13.dp)
                    Text(
                        text = "WAIFU & THEME COLLECTION",
                        color = colors.labelPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp,
                    )
                }
                Text(
                    text = "8 PERSONAS · CLICK TO EQUIP",
                    color = colors.labelTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
            }

            val cols = if (isDesktop) 3 else 2
            val slots: List<MinkoiPersona?> = MinkoiCatalog.personas + listOf(null) // 8 Waifus + "+ New Persona" slot
            slots.chunked(cols).forEach { rowSlots ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    rowSlots.forEach { slot ->
                        if (slot != null) {
                            CouiWaifuCollectionCard(
                                persona = slot,
                                avatar = bitmaps[slot.avatarPath],
                                selected = slot.key == persona.key,
                                onClick = { onSelectPersonaCard(slot.key) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            CouiNewPersonaDashedCard(
                                onClick = onAddNewPersona,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(cols - rowSlots.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // 9. EXACT MINKOI 5.5 FOOTER CREDITS (Ảnh 11)
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "MINKOI · © 2026 — Crafted with Motion, Light & Soul.",
                color = colors.labelSecondary,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Personal Waifu Music Archive · V5.5 Living Soundstage",
                color = colors.labelTertiary,
                fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun CouiWaifuCollectionCard(
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    // Pure COUI Button (Squircle + pure couiTouchMotion) — ZERO LiquidGlass mixed in!
    CouiButton(
        onClick = onClick,
        modifier = modifier,
        variant = if (selected) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        cornerRadius = 18.dp,
        minHeight = 54.dp,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(persona.accent.copy(alpha = 0.22f))
                    .border(
                        width = if (selected) 1.5.dp else 0.75.dp,
                        color = if (selected) persona.accent else colors.divider,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (avatar != null) {
                    Image(
                        bitmap = avatar,
                        contentDescription = persona.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(persona.shortName.take(1), color = persona.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = persona.name,
                    color = if (selected) colors.primary else colors.labelPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = persona.role,
                    color = colors.labelTertiary,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CouiNewPersonaDashedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    Box(modifier = modifier) {
        CouiButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            variant = CouiButtonVariant.Ghost,
            cornerRadius = 18.dp,
            minHeight = 54.dp,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryButton),
                    contentAlignment = Alignment.Center,
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Plus, colors.primary, size = 16.dp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text("New Persona", color = colors.labelSecondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("Add your waifu", color = colors.labelTertiary, fontSize = 10.5.sp, maxLines = 1)
                }
            }
        }
        // Subtle dashed COUI Squircle border matching Ảnh 5
        Canvas(modifier = Modifier.matchParentSize()) {
            val p = androidx.compose.ui.graphics.Path().apply {
                addCouiSquircleRect(size.width, size.height, 18.dp.toPx(), CouiSquircleDefaults.Weight)
            }
            drawPath(
                path = p,
                color = colors.divider.copy(alpha = 0.9f),
                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)),
            )
        }
    }
}

@Composable
private fun LiveMiniEqBars(isPlaying: Boolean, color: Color) {
    val infinite = rememberInfiniteTransition(label = "eqBars")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "eqT",
    )
    Canvas(modifier = Modifier.width(56.dp).height(14.dp)) {
        val bars = 12
        val gap = size.width / bars
        val barW = (gap * 0.52f).coerceAtLeast(1.6f)
        for (i in 0 until bars) {
            val frac = if (isPlaying) {
                0.22f + 0.78f * (0.5f + 0.5f * sin(t * 2f + i * 0.75f))
            } else {
                0.24f + 0.14f * (i % 3)
            }
            val barH = (size.height * frac).coerceAtLeast(2.5f)
            drawRoundRect(
                color = color.copy(alpha = if (isPlaying) 0.9f else 0.55f),
                topLeft = Offset(i * gap, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f),
            )
        }
    }
}

@Composable
private fun AmbientParticlesLayer(accentColor: Color, isDark: Boolean) {
    val infinite = rememberInfiniteTransition(label = "particles")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)),
        label = "drift",
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val count = 34
        val baseColor = if (isDark) Color.White.copy(alpha = 0.28f) else accentColor.copy(alpha = 0.26f)
        for (i in 0 until count) {
            val sx = ((i * 197 + 43) % 1000) / 1000f
            val sy = (((i * 131 + 89) % 1000) / 1000f + drift * (0.35f + (i % 4) * 0.18f)) % 1f
            val x = sx * size.width + sin(drift * 6.28f + i) * 14f
            val y = sy * size.height
            val r = (1.8f + (i % 4) * 1.1f).dp.toPx()
            drawCircle(color = baseColor, radius = r, center = Offset(x, y))
        }
    }
}
