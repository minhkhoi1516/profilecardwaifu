package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiIconButton
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.MinkoiHybridTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollHorizontal
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.LiquidBottomTab
import dev.minkoi.app.liquid.LiquidBottomTabs
import dev.minkoi.app.liquid.LiquidSlider
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun MinkoiStudioRoot(mediaBridge: MinkoiMediaBridge) {
    var selectedPersonaKey by remember { mutableStateOf("alya") }
    val activePersona = remember(selectedPersonaKey) { MinkoiCatalog.personaByKey(selectedPersonaKey) }

    var activeTrackId by remember { mutableIntStateOf(MinkoiCatalog.tracks.first().id) }
    val activeTrack = remember(activeTrackId) {
        MinkoiCatalog.tracks.firstOrNull { it.id == activeTrackId } ?: MinkoiCatalog.tracks.first()
    }

    var activeTab by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var isShuffle by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }
    var isMuted by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(0.45f) }
    var positionSec by remember { mutableFloatStateOf(42f) }
    var durationSec by remember { mutableFloatStateOf(activeTrack.durationSec) }
    var isUserScrubbing by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(2) } // 1.0x
    var eqIndex by remember { mutableIntStateOf(0) }
    var sleepIndex by remember { mutableIntStateOf(0) }
    val favorites = remember { mutableStateMapOf<Int, Boolean>(1 to true, 12 to true) }

    val bitmaps = remember { mutableStateMapOf<String, ImageBitmap>() }
    var appFontFamily by remember { mutableStateOf<FontFamily?>(null) }

    // Preload Japanese/Vietnamese rounded font + ALL 8 chibi avatars IN PARALLEL
    LaunchedEffect(Unit) {
        launch {
            appFontFamily = mediaBridge.loadAppFontFamily()
        }
        MinkoiCatalog.personas.forEach { p ->
            launch {
                mediaBridge.loadImageBitmap(p.avatarPath)?.let { bmp -> bitmaps[p.avatarPath] = bmp }
            }
        }
    }

    // Load active track into audio element when track changes
    LaunchedEffect(activeTrack.id) {
        durationSec = activeTrack.durationSec
        mediaBridge.loadAndPlayTrack(activeTrack.filePath, autoPlay = isPlaying)
        mediaBridge.setVolume(if (isMuted) 0f else volume)
        mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[speedIndex].rate)
        if (!isPlaying) positionSec = 0f
    }

    fun playAdjacent(delta: Int) {
        val list = MinkoiCatalog.tracks
        val cur = list.indexOfFirst { it.id == activeTrack.id }.coerceAtLeast(0)
        val nextIdx = if (isShuffle && list.size > 1) {
            ((cur + 3) % list.size)
        } else {
            (cur + delta + list.size) % list.size
        }
        val nextTrack = list[nextIdx]
        activeTrackId = nextTrack.id
        selectedPersonaKey = nextTrack.personaKey
        positionSec = 0f
    }

    // Live audio progress ticker
    LaunchedEffect(isPlaying, activeTrack.id) {
        while (true) {
            delay(250L)
            if (mediaBridge.consumeTrackEndedFlag()) {
                if (repeatOne) {
                    mediaBridge.seekTo(0f)
                    mediaBridge.setPlaying(true)
                } else {
                    playAdjacent(+1)
                }
            }
            val liveDur = mediaBridge.durationSeconds()
            if (liveDur > 1f) durationSec = liveDur
            if (!isUserScrubbing && mediaBridge.isActuallyPlaying()) {
                positionSec = mediaBridge.currentTimeSeconds().coerceIn(0f, durationSec)
            }
        }
    }

    MinkoiHybridTheme(
        accentPrimary = activePersona.accent,
        accentSecondary = activePersona.accentSecondary,
        appFontFamily = appFontFamily,
    ) {
        // Real Miuix Scaffold provides the root PopupHost for Miuix OverlayListPopup!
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

                // Shared Full-Bleed Wallpaper Stage captured ONCE into `stageBackdrop`
                // Feeds BOTH COUI Material Blur cards AND AndroidLiquidGlass Dock + Sliders!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(stageBackdrop)
                        .background(colors.background),
                ) {
                    Crossfade(
                        targetState = bannerPath,
                        animationSpec = tween(durationMillis = 520),
                        label = "waifuWallpaper",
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
                                                activePersona.accent.copy(alpha = if (colors.isDark) 0.28f else 0.34f),
                                                colors.background,
                                                activePersona.accentSecondary.copy(alpha = if (colors.isDark) 0.24f else 0.28f),
                                            ),
                                        ),
                                    ),
                            )
                        }
                    }

                    // Soft atmospheric tint wash tuned smartly to Light/Dark
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        colors.primary.copy(alpha = if (colors.isDark) 0.14f else 0.10f),
                                        colors.scrim,
                                    ),
                                ),
                            ),
                    )
                }

                // Active Content Area (Miuix smooth adaptive AnimatedContent between tabs)
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(initialScale = 0.97f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                            .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.985f))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "tabTransition",
                ) { tab ->
                    when (tab) {
                        0 -> StudioMainView(
                            isDesktop = isDesktop,
                            stageBackdrop = stageBackdrop,
                            persona = activePersona,
                            track = activeTrack,
                            bitmaps = bitmaps,
                            isPlaying = isPlaying,
                            isShuffle = isShuffle,
                            repeatOne = repeatOne,
                            isMuted = isMuted,
                            volume = volume,
                            positionSec = positionSec,
                            durationSec = durationSec,
                            isFavorite = favorites[activeTrack.id] == true,
                            speedIndex = speedIndex,
                            eqIndex = eqIndex,
                            sleepIndex = sleepIndex,
                            onSelectPersona = { key ->
                                selectedPersonaKey = key
                                val firstForPersona = MinkoiCatalog.tracksForPersona(key).firstOrNull()
                                if (firstForPersona != null) {
                                    activeTrackId = firstForPersona.id
                                    positionSec = 0f
                                }
                            },
                            onSelectTrack = { track ->
                                activeTrackId = track.id
                                selectedPersonaKey = track.personaKey
                                isPlaying = true
                                positionSec = 0f
                            },
                            onTogglePlay = {
                                isPlaying = !isPlaying
                                mediaBridge.setPlaying(isPlaying)
                            },
                            onPrev = { playAdjacent(-1) },
                            onNext = { playAdjacent(+1) },
                            onToggleShuffle = { isShuffle = !isShuffle },
                            onToggleRepeat = { repeatOne = !repeatOne },
                            onToggleFavorite = {
                                favorites[activeTrack.id] = !(favorites[activeTrack.id] == true)
                            },
                            onSeekChange = { nextSec ->
                                isUserScrubbing = true
                                positionSec = nextSec
                            },
                            onSeekFinished = {
                                isUserScrubbing = false
                                mediaBridge.seekTo(positionSec)
                            },
                            onVolumeChange = { nextVol ->
                                volume = nextVol
                                if (nextVol > 0.01f && isMuted) isMuted = false
                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                            },
                            onToggleMute = {
                                isMuted = !isMuted
                                mediaBridge.setVolume(if (isMuted) 0f else volume)
                            },
                            onSelectSpeed = { idx ->
                                speedIndex = idx
                                mediaBridge.setPlaybackRate(MinkoiCatalog.speedPresets[idx].rate)
                            },
                            onSelectEq = { idx -> eqIndex = idx },
                            onSelectSleep = { idx -> sleepIndex = idx },
                            onOpenSocial = { url -> mediaBridge.openExternalUrl(url) },
                        )

                        1 -> WaifuRosterTabView(
                            isDesktop = isDesktop,
                            stageBackdrop = stageBackdrop,
                            selectedKey = selectedPersonaKey,
                            bitmaps = bitmaps,
                            onPickPersona = { key ->
                                selectedPersonaKey = key
                                MinkoiCatalog.tracksForPersona(key).firstOrNull()?.let { activeTrackId = it.id }
                                activeTab = 0
                            },
                        )

                        2 -> LyricsPlaceholderTabView(
                            stageBackdrop = stageBackdrop,
                            persona = activePersona,
                            track = activeTrack,
                            onBackToStudio = { activeTab = 0 },
                        )

                        else -> ZenTabView(
                            stageBackdrop = stageBackdrop,
                            persona = activePersona,
                            track = activeTrack,
                            isPlaying = isPlaying,
                            onTogglePlay = {
                                isPlaying = !isPlaying
                                mediaBridge.setPlaying(isPlaying)
                            },
                        )
                    }
                }

                // SIGNATURE ANDROID LIQUID GLASS FLOATING BOTTOM TAB DOCK
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .widthIn(max = 468.dp)
                        .fillMaxWidth(),
                ) {
                    val dockTabs = remember {
                        listOf(
                            "Phòng Nhạc" to MinkoiIcon.Headphones,
                            "8 Waifu" to MinkoiIcon.WaifuSparkle,
                            "Lời 3 Ngữ" to MinkoiIcon.Lyrics,
                            "Zen Mode" to MinkoiIcon.Zen,
                        )
                    }
                    LiquidBottomTabs(
                        selectedTabIndex = { activeTab },
                        onTabSelected = { activeTab = it },
                        backdrop = stageBackdrop,
                        tabsCount = dockTabs.size,
                        accentColor = colors.primary,
                        isDark = colors.isDark,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        dockTabs.forEachIndexed { idx, (label, icon) ->
                            val selected = activeTab == idx
                            LiquidBottomTab(onClick = { activeTab = idx }) {
                                MinkoiVectorIcon(
                                    icon = icon,
                                    tint = if (selected) colors.primary else colors.labelSecondary,
                                    size = 18.dp,
                                )
                                Text(
                                    text = label,
                                    color = if (selected) colors.labelPrimary else colors.labelSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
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

@Composable
private fun StudioMainView(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    track: MinkoiTrack,
    bitmaps: Map<String, ImageBitmap>,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatOne: Boolean,
    isMuted: Boolean,
    volume: Float,
    positionSec: Float,
    durationSec: Float,
    isFavorite: Boolean,
    speedIndex: Int,
    eqIndex: Int,
    sleepIndex: Int,
    onSelectPersona: (String) -> Unit,
    onSelectTrack: (MinkoiTrack) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSelectEq: (Int) -> Unit,
    onSelectSleep: (Int) -> Unit,
    onOpenSocial: (String) -> Unit,
) {
    val colors = CouiTheme.colors
    val scrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .couiOverScrollVertical()
            .verticalScroll(scrollState)
            .padding(
                start = if (isDesktop) 28.dp else 14.dp,
                end = if (isDesktop) 28.dp else 14.dp,
                top = if (isDesktop) 22.dp else 14.dp,
                bottom = 104.dp,
            ),
        contentAlignment = if (isDesktop) Alignment.Center else Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1100.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Brand Strip — COUI Capsule Material Blur (Zero clutter toggles!)
            TopBrandStrip(
                stageBackdrop = stageBackdrop,
                persona = persona,
                trackCount = MinkoiCatalog.tracks.size,
                isDesktop = isDesktop,
            )

            // Main Studio Card — COUI G2 Squircle (28.dp, weight = 2.5) + COUI 17 MaterialBlur
            val cardRadius = if (isDesktop) 28.dp else 24.dp
            val cardShape = remember(cardRadius) { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
            val blurStyle = CouiMaterialBlurDefaults.studioCard(colors.isDark)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .couiMaterialBlur(
                        backdrop = stageBackdrop,
                        style = blurStyle,
                        shape = cardShape,
                        cornerRadius = cardRadius,
                        squircleWeight = CouiSquircleDefaults.Weight,
                    ),
            ) {
                if (isDesktop) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        ProfileColumn(
                            persona = persona,
                            avatar = bitmaps[persona.avatarPath],
                            onOpenSocial = onOpenSocial,
                            modifier = Modifier
                                .width(316.dp)
                                .padding(horizontal = 22.dp, vertical = 24.dp),
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(510.dp)
                                .align(Alignment.CenterVertically)
                                .background(colors.divider),
                        )
                        AudioStudioColumn(
                            isDesktop = true,
                            stageBackdrop = stageBackdrop,
                            persona = persona,
                            track = track,
                            bitmaps = bitmaps,
                            isPlaying = isPlaying,
                            isShuffle = isShuffle,
                            repeatOne = repeatOne,
                            isMuted = isMuted,
                            volume = volume,
                            positionSec = positionSec,
                            durationSec = durationSec,
                            isFavorite = isFavorite,
                            speedIndex = speedIndex,
                            eqIndex = eqIndex,
                            sleepIndex = sleepIndex,
                            onSelectPersona = onSelectPersona,
                            onSelectTrack = onSelectTrack,
                            onTogglePlay = onTogglePlay,
                            onPrev = onPrev,
                            onNext = onNext,
                            onToggleShuffle = onToggleShuffle,
                            onToggleRepeat = onToggleRepeat,
                            onToggleFavorite = onToggleFavorite,
                            onSeekChange = onSeekChange,
                            onSeekFinished = onSeekFinished,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = onToggleMute,
                            onSelectSpeed = onSelectSpeed,
                            onSelectEq = onSelectEq,
                            onSelectSleep = onSelectSleep,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 24.dp, vertical = 22.dp),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        ProfileColumn(
                            persona = persona,
                            avatar = bitmaps[persona.avatarPath],
                            onOpenSocial = onOpenSocial,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(colors.divider),
                        )
                        AudioStudioColumn(
                            isDesktop = false,
                            stageBackdrop = stageBackdrop,
                            persona = persona,
                            track = track,
                            bitmaps = bitmaps,
                            isPlaying = isPlaying,
                            isShuffle = isShuffle,
                            repeatOne = repeatOne,
                            isMuted = isMuted,
                            volume = volume,
                            positionSec = positionSec,
                            durationSec = durationSec,
                            isFavorite = isFavorite,
                            speedIndex = speedIndex,
                            eqIndex = eqIndex,
                            sleepIndex = sleepIndex,
                            onSelectPersona = onSelectPersona,
                            onSelectTrack = onSelectTrack,
                            onTogglePlay = onTogglePlay,
                            onPrev = onPrev,
                            onNext = onNext,
                            onToggleShuffle = onToggleShuffle,
                            onToggleRepeat = onToggleRepeat,
                            onToggleFavorite = onToggleFavorite,
                            onSeekChange = onSeekChange,
                            onSeekFinished = onSeekFinished,
                            onVolumeChange = onVolumeChange,
                            onToggleMute = onToggleMute,
                            onSelectSpeed = onSelectSpeed,
                            onSelectEq = onSelectEq,
                            onSelectSleep = onSelectSleep,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBrandStrip(
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    trackCount: Int,
    isDesktop: Boolean,
) {
    val colors = CouiTheme.colors
    val stripShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(colors.isDark)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = stripShape,
                cornerRadius = 999.dp,
                squircleWeight = CouiSquircleDefaults.CapsuleWeight,
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val badgeShape = remember { CouiSquircleShape(11.dp, CouiSquircleDefaults.Weight) }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(badgeShape)
                    .background(Brush.linearGradient(listOf(colors.primary, colors.primarySecondary))),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "MK",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Column {
                Text(
                    text = "MINKOI",
                    color = colors.labelPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                )
                if (isDesktop) {
                    Text(
                        text = "Personal Waifu Music Archive",
                        color = colors.labelTertiary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(colors.primaryHalftone)
                    .border(1.dp, colors.primary.copy(alpha = 0.45f), pillShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "${persona.name} · $trackCount Tracks",
                    color = colors.primary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ProfileColumn(
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    onOpenSocial: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val infinite = rememberInfiniteTransition(label = "chibiFloat")
    val bobY by infinite.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bob",
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Unclipped Chibi Showcase Stage
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = colors.primary.copy(alpha = 0.42f),
                    radius = size.minDimension * 0.47f,
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                    ),
                )
            }
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.26f),
                                colors.cardInnerSurface,
                            ),
                        ),
                    )
                    .border(1.5.dp, colors.cardBorder, CircleShape),
            )
            if (avatar != null) {
                Image(
                    bitmap = avatar,
                    contentDescription = persona.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(144.dp)
                        .graphicsLayer { translationY = bobY },
                )
            } else {
                Text(
                    text = persona.shortName.take(2).uppercase(),
                    color = colors.primary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "MinKoi",
                color = colors.labelPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            MinkoiVectorIcon(
                icon = MinkoiIcon.VerifiedCheck,
                tint = colors.primary,
                size = 18.dp,
            )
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

        // COUI Squircle Quote Box
        val quoteShape = remember { CouiSquircleShape(18.dp, CouiSquircleDefaults.Weight) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(quoteShape)
                .background(colors.cardInnerSurface, quoteShape)
                .border(1.dp, colors.divider, quoteShape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            AnimatedContent(
                targetState = persona.quote,
                transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                label = "quoteFade",
            ) { q ->
                Text(
                    text = q,
                    color = colors.labelSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // COUI Tactile Social Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MinkoiCatalog.socialLinks.take(2).forEach { link ->
                CouiButton(
                    onClick = { onOpenSocial(link.url) },
                    modifier = Modifier.weight(1f),
                    cornerRadius = 15.dp,
                    minHeight = 38.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = link.name,
                        color = colors.labelPrimary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    MinkoiVectorIcon(MinkoiIcon.ExternalLink, colors.labelTertiary, size = 12.dp)
                }
            }
        }
        MinkoiCatalog.socialLinks.getOrNull(2)?.let { tiktok ->
            CouiButton(
                onClick = { onOpenSocial(tiktok.url) },
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 15.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "${tiktok.name} · ${tiktok.handle}",
                    color = colors.labelPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                MinkoiVectorIcon(MinkoiIcon.ExternalLink, colors.labelTertiary, size = 12.dp)
            }
        }
    }
}

@Composable
private fun AudioStudioColumn(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    track: MinkoiTrack,
    bitmaps: Map<String, ImageBitmap>,
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatOne: Boolean,
    isMuted: Boolean,
    volume: Float,
    positionSec: Float,
    durationSec: Float,
    isFavorite: Boolean,
    speedIndex: Int,
    eqIndex: Int,
    sleepIndex: Int,
    onSelectPersona: (String) -> Unit,
    onSelectTrack: (MinkoiTrack) -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSeekChange: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onSelectSpeed: (Int) -> Unit,
    onSelectEq: (Int) -> Unit,
    onSelectSleep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val personaTracks = remember(persona.key) { MinkoiCatalog.tracksForPersona(persona.key) }
    val selectedTrackInPersona = personaTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(15.dp),
    ) {
        // Header + Miuix Adaptive Dropdown Popups (Speed / EQ / Sleep / Track Picker)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "STUDIO AUDIO SUITE · #${track.id} / ${MinkoiCatalog.tracks.size}",
                    color = colors.labelTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp,
                )
                MiuixAdaptiveDropdownChip(
                    label = "Chọn bài (${personaTracks.size})",
                    icon = MinkoiIcon.Playlist,
                    items = personaTracks.map { DropdownItem(text = it.name, summary = "${it.artist} · ${it.durationLabel}") },
                    selectedIndex = selectedTrackInPersona,
                    onSelect = { idx -> personaTracks.getOrNull(idx)?.let(onSelectTrack) },
                    highlighted = true,
                )
            }

            // Secondary Miuix Popup Controls Strip (scrollable with COUI elastic horizontal overscroll)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .couiOverScrollHorizontal()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val curSpeed = MinkoiCatalog.speedPresets[speedIndex]
                MiuixAdaptiveDropdownChip(
                    label = "Tốc độ ${curSpeed.label}",
                    icon = MinkoiIcon.Headphones,
                    items = MinkoiCatalog.speedPresets.map { DropdownItem(text = it.label, summary = it.subtitle) },
                    selectedIndex = speedIndex,
                    onSelect = onSelectSpeed,
                    highlighted = speedIndex != 2,
                )

                val curEq = MinkoiCatalog.eqPresets[eqIndex]
                MiuixAdaptiveDropdownChip(
                    label = curEq.name,
                    icon = MinkoiIcon.Sliders,
                    items = MinkoiCatalog.eqPresets.map { DropdownItem(text = it.name, summary = it.description) },
                    selectedIndex = eqIndex,
                    onSelect = onSelectEq,
                    highlighted = eqIndex != 0,
                )

                val curSleep = MinkoiCatalog.sleepOptions[sleepIndex]
                MiuixAdaptiveDropdownChip(
                    label = if (curSleep.minutes == 0) "Hẹn giờ" else "${curSleep.minutes} phút",
                    icon = MinkoiIcon.Timer,
                    items = MinkoiCatalog.sleepOptions.map { DropdownItem(text = it.label, summary = it.subtitle) },
                    selectedIndex = sleepIndex,
                    onSelect = onSelectSleep,
                    highlighted = sleepIndex != 0,
                )
            }
        }

        // Now Playing Elevated COUI Squircle Panel
        val nowShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(nowShape)
                .background(colors.cardInnerSurface, nowShape)
                .border(1.dp, colors.cardBorder.copy(alpha = if (colors.isDark) 0.20f else 0.72f), nowShape)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Vinyl Disc + Active Waifu Chibi
            val discSpin = rememberInfiniteTransition(label = "vinylSpin")
            val spinDeg by discSpin.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
                label = "deg",
            )
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .graphicsLayer { if (isPlaying) rotationZ = spinDeg }
                        .clip(CircleShape)
                        .background(Brush.radialGradient(listOf(Color(0xFF334155), Color(0xFF0F172A))))
                        .border(2.dp, colors.primary, CircleShape),
                )
                val trackPersona = MinkoiCatalog.personaByKey(track.personaKey)
                bitmaps[trackPersona.avatarPath]?.let { miniBmp ->
                    Image(
                        bitmap = miniBmp,
                        contentDescription = trackPersona.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(60.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = track,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f),
                label = "trackText",
            ) { t ->
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = t.name,
                        color = colors.labelPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val ownerPersona = MinkoiCatalog.personaByKey(t.personaKey)
                    val subtitle = if (t.artist.equals(ownerPersona.name, ignoreCase = true)) {
                        "${t.artist} · ${ownerPersona.role}"
                    } else {
                        "${t.artist} · ${ownerPersona.name}"
                    }
                    Text(
                        text = subtitle,
                        color = colors.labelSecondary,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            CouiIconButton(
                onClick = onToggleFavorite,
                size = 38.dp,
                variant = if (isFavorite) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
            ) {
                MinkoiVectorIcon(
                    icon = if (isFavorite) MinkoiIcon.HeartFilled else MinkoiIcon.HeartOutline,
                    tint = if (isFavorite) colors.primary else colors.labelSecondary,
                    size = 16.dp,
                )
            }
        }

        // ANDROID LIQUID GLASS SEEK SLIDER (Thanh tua nhạc kính lỏng!)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTimeSec(positionSec),
                    color = colors.labelSecondary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = formatTimeSec(durationSec),
                    color = colors.labelTertiary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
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

        // COUI Transport Buttons + ANDROID LIQUID GLASS VOLUME SLIDER
        if (isDesktop) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransportButtonRow(
                    isPlaying = isPlaying,
                    isShuffle = isShuffle,
                    repeatOne = repeatOne,
                    onTogglePlay = onTogglePlay,
                    onPrev = onPrev,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onToggleRepeat = onToggleRepeat,
                )

                VolumeLiquidRow(
                    stageBackdrop = stageBackdrop,
                    volume = volume,
                    isMuted = isMuted,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute,
                    modifier = Modifier.width(210.dp),
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TransportButtonRow(
                    isPlaying = isPlaying,
                    isShuffle = isShuffle,
                    repeatOne = repeatOne,
                    onTogglePlay = onTogglePlay,
                    onPrev = onPrev,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onToggleRepeat = onToggleRepeat,
                )
                VolumeLiquidRow(
                    stageBackdrop = stageBackdrop,
                    volume = volume,
                    isMuted = isMuted,
                    onVolumeChange = onVolumeChange,
                    onToggleMute = onToggleMute,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // 8-Waifu Persona Selector (COUI Tactile Squircle Chips)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isDesktop) {
                MinkoiCatalog.personas.chunked(4).forEach { rowPersonas ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPersonas.forEach { p ->
                            PersonaSelectorChip(
                                persona = p,
                                avatar = bitmaps[p.avatarPath],
                                selected = p.key == persona.key,
                                onClick = { onSelectPersona(p.key) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .couiOverScrollHorizontal()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MinkoiCatalog.personas.forEach { p ->
                        PersonaSelectorChip(
                            persona = p,
                            avatar = bitmaps[p.avatarPath],
                            selected = p.key == persona.key,
                            onClick = { onSelectPersona(p.key) },
                            modifier = Modifier.width(126.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportButtonRow(
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatOne: Boolean,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
) {
    val colors = CouiTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CouiIconButton(
            onClick = onToggleShuffle,
            size = 40.dp,
            cornerRadius = 14.dp,
            variant = if (isShuffle) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        ) {
            MinkoiVectorIcon(MinkoiIcon.Shuffle, if (isShuffle) colors.primary else colors.labelSecondary, size = 16.dp)
        }
        CouiIconButton(onClick = onPrev, size = 42.dp, cornerRadius = 15.dp) {
            MinkoiVectorIcon(MinkoiIcon.Prev, colors.labelPrimary, size = 17.dp)
        }
        CouiIconButton(
            onClick = onTogglePlay,
            size = 52.dp,
            cornerRadius = 18.dp,
            variant = CouiButtonVariant.Primary,
        ) {
            MinkoiVectorIcon(
                icon = if (isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play,
                tint = Color.White,
                size = 20.dp,
            )
        }
        CouiIconButton(onClick = onNext, size = 42.dp, cornerRadius = 15.dp) {
            MinkoiVectorIcon(MinkoiIcon.Next, colors.labelPrimary, size = 17.dp)
        }
        CouiIconButton(
            onClick = onToggleRepeat,
            size = 40.dp,
            cornerRadius = 14.dp,
            variant = if (repeatOne) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        ) {
            MinkoiVectorIcon(MinkoiIcon.Repeat, if (repeatOne) colors.primary else colors.labelSecondary, size = 16.dp)
        }
    }
}

@Composable
private fun VolumeLiquidRow(
    stageBackdrop: Backdrop,
    volume: Float,
    isMuted: Boolean,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val effectiveVol = if (isMuted) 0f else volume
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CouiIconButton(
            onClick = onToggleMute,
            size = 36.dp,
            variant = if (isMuted) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        ) {
            MinkoiVectorIcon(
                icon = if (isMuted || effectiveVol <= 0.01f) MinkoiIcon.Mute else MinkoiIcon.Volume,
                tint = if (isMuted) colors.primary else colors.labelPrimary,
                size = 16.dp,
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
            trackHeight = 5.dp,
            thumbWidth = 34.dp,
            thumbHeight = 20.dp,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "${(effectiveVol * 100).toInt()}%",
            color = colors.labelTertiary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun PersonaSelectorChip(
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    CouiButton(
        onClick = onClick,
        modifier = modifier,
        variant = if (selected) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        cornerRadius = 15.dp,
        minHeight = 44.dp,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(persona.accent.copy(alpha = 0.24f)),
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
                    Text(persona.shortName.take(1), color = persona.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(
                text = persona.shortName,
                color = if (selected) colors.primary else colors.labelPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WaifuRosterTabView(
    isDesktop: Boolean,
    stageBackdrop: Backdrop,
    selectedKey: String,
    bitmaps: Map<String, ImageBitmap>,
    onPickPersona: (String) -> Unit,
) {
    val colors = CouiTheme.colors
    val cardShape = remember { CouiSquircleShape(26.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(colors.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .couiOverScrollVertical()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp)
            .padding(bottom = 90.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 980.dp)
                .fillMaxWidth()
                .couiMaterialBlur(stageBackdrop, blurStyle, cardShape, 26.dp)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "8 WAIFU PERSONAS · MINKOI ARCHIVE",
                color = colors.labelPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
            )
            val cols = if (isDesktop) 4 else 2
            MinkoiCatalog.personas.chunked(cols).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    row.forEach { p ->
                        val active = p.key == selectedKey
                        CouiButton(
                            onClick = { onPickPersona(p.key) },
                            modifier = Modifier.weight(1f),
                            variant = if (active) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
                            cornerRadius = 20.dp,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(p.accent.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    bitmaps[p.avatarPath]?.let {
                                        Image(it, p.name, contentScale = ContentScale.Fit, modifier = Modifier.size(64.dp))
                                    }
                                }
                                Text(p.name, color = colors.labelPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                Text(
                                    "${MinkoiCatalog.tracksForPersona(p.key).size} bài · ${p.role}",
                                    color = colors.labelTertiary,
                                    fontSize = 10.5.sp,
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

@Composable
private fun LyricsPlaceholderTabView(
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    track: MinkoiTrack,
    onBackToStudio: () -> Unit,
) {
    val colors = CouiTheme.colors
    val shape = remember { CouiSquircleShape(26.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(colors.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 28.dp)
            .padding(bottom = 86.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 620.dp)
                .fillMaxWidth()
                .couiMaterialBlur(stageBackdrop, blurStyle, shape, 26.dp)
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("LỜI 3 NGỮ (JP · ROMAJI · VI)", color = colors.primary, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
            Text(track.name, color = colors.labelPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text("${track.artist} · ${persona.name}", color = colors.labelSecondary, fontSize = 13.sp)
            Text(
                "Tab Lời 3 Ngữ sẽ nối trực tiếp 28 file JSON lời nhạc thật ngay bước tiếp theo sau khi bạn duyệt cảm giác kéo/nảy của Phòng Nhạc.",
                color = colors.labelTertiary,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(4.dp))
            CouiButton(onClick = onBackToStudio, variant = CouiButtonVariant.Primary) {
                Text("Quay về Phòng Nhạc", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ZenTabView(
    stageBackdrop: Backdrop,
    persona: MinkoiPersona,
    track: MinkoiTrack,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
) {
    val colors = CouiTheme.colors
    val shape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(colors.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = 104.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .couiMaterialBlur(stageBackdrop, blurStyle, shape, 999.dp, CouiSquircleDefaults.CapsuleWeight)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CouiIconButton(onClick = onTogglePlay, size = 40.dp, variant = CouiButtonVariant.Primary) {
                MinkoiVectorIcon(if (isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play, Color.White, size = 16.dp)
            }
            Column {
                Text(track.name, color = colors.labelPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("${persona.name} · Zen Mode", color = colors.labelSecondary, fontSize = 11.sp)
            }
        }
    }
}
