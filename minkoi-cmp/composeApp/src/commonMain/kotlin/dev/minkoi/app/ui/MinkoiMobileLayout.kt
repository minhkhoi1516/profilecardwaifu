package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidCategoryNavBar
import dev.minkoi.app.liquid.LiquidSlider
import top.yukonga.miuix.kmp.basic.Text

/**
 * 100% Dedicated MINKOI 5.5 MOBILE Studio Layout (`< 861dp`, exact mirror of `prod55_mobile_390.png`
 * & `css/style-responsive.css:48-930`!):
 * - Compact Phone Header (`MK` · `MINKOI` · `V5` | 3 tactile `36dp` LiquidButtons — subtitle & AVAILABLE hidden!)
 * - Single-Column Vertical Card (`28dp` COUI Squircle, `couiOverScrollVertical` RK4 natural elasticity)
 * - Full-width Centered Waifu Hero Stage + Horizontal 3-Capsule Social Row (`Discord · GitHub · TikTok`, NO arrows!)
 * - Phone-sized Audio Suite (`80dp` grooved Vinyl, NO cramped mini-EQ bars, `46dp` action dock, `60dp` Hero Play!)
 * - 2-column (or 1-column on `< 360dp`) COUI Waifu Grid + Centered Stacked Footer
 * - Floating Mobile `#zen-fab` when scrolled down for 1-thumb Zen Mode entry!
 * - ALL menus (`More`, `Speed`, `Sleep`, `EQ`, `Playlist`, `Visualizer`, `Lyrics`) open as true Mobile Miuix Bottom Sheets!
 */
@Composable
fun MinkoiMobileLayout(
    viewportWidth: Dp,
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
    pageScroll: ScrollState,
    isZenMode: Boolean,
    zenProgress: Float,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val isUltraCompact = viewportWidth < 360.dp
    val showCompactClock = viewportWidth >= 520.dp
    val cardRadius = 28.dp
    val cardShape = remember { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
    val cardBlur = CouiMaterialBlurDefaults.studioCard(state.isDark)

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = (1f - zenProgress).coerceIn(0f, 1f)
                    val s = 1f - 0.04f * zenProgress
                    scaleX = s
                    scaleY = s
                }
                .couiOverScrollVertical()
                .verticalScroll(pageScroll, enabled = !isZenMode)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                // 1. COMPACT MOBILE BRAND HEADER (`prod55_mobile_390.png` 1-to-1!)
                MobileBrandHeader(
                    showCompactClock = showCompactClock,
                    state = state,
                    actions = actions,
                    stageBackdrop = stageBackdrop,
                )

                // 2. SINGLE-COLUMN MOBILE BENTO CARD — 100% Pure COUI 17 MaterialBlur + Squircle
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .couiMaterialBlur(
                            backdrop = stageBackdrop,
                            style = cardBlur,
                            shape = cardShape,
                            cornerRadius = cardRadius,
                        ),
                ) {
                    // --- TOP HERO SECTION: WAIFU STAGE + IDENTITY + 3-CAPSULE SOCIAL ROW ---
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(colors.primary.copy(alpha = 0.07f), Color.Transparent),
                                        center = Offset(size.width / 2f, size.height * 0.22f),
                                        radius = size.width * 0.72f,
                                    ),
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Minkoi55AvatarStage(
                            persona = state.persona,
                            avatar = state.bitmaps[state.persona.avatarPath],
                            isPlaying = state.isPlaying,
                            audioStats = state.audioStats,
                            bands48 = state.bands48,
                            wave64 = state.wave64,
                            vizStyleId = state.vizStyleId,
                            vizIntensity = state.vizIntensity,
                            vizReactivity = state.vizReactivity,
                            stageBackdrop = stageBackdrop,
                            isDesktop = false,
                            onOpenVisualizer = actions.onOpenVisualizer,
                        )

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "MinKoi",
                                    color = colors.labelPrimary,
                                    fontFamily = fonts.display,
                                    fontSize = if (isUltraCompact) 22.sp else 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp,
                                )
                                MinkoiVectorIcon(MinkoiIcon.VerifiedCheck, colors.primary, size = 18.dp)
                            }

                            val handleShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
                            Box(
                                modifier = Modifier
                                    .clip(handleShape)
                                    .background(colors.secondaryButton, handleShape)
                                    .border(0.75.dp, colors.divider, handleShape)
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = "@minkoi",
                                    color = colors.labelSecondary,
                                    fontFamily = fonts.mono,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            val tagline = "${state.persona.role.uppercase()} · ${state.persona.title.uppercase()}"
                            Text(
                                text = tagline,
                                color = colors.accentInk,
                                fontFamily = fonts.pickMono(tagline),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 14.sp,
                            )
                        }

                        // Original Bio Pill
                        val bioText = "Tuturu tôi chỉ muốn bình yên ☺"
                        val bioShape = remember { CouiSquircleShape(18.dp, CouiSquircleDefaults.Weight) }
                        Box(
                            modifier = Modifier
                                .clip(bioShape)
                                .background(colors.cardInnerSurface, bioShape)
                                .border(0.75.dp, colors.divider, bioShape)
                                .padding(horizontal = 15.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = bioText,
                                color = colors.labelSecondary,
                                fontFamily = fonts.pickBody(bioText),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center,
                            )
                        }

                        // Mobile Horizontal 3-Capsule Social Row (NO arrows, full capsule radius — exact match to `prod55_mobile_390.png`!)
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
                                    onClick = { actions.onOpenSocial(link.url) },
                                    backdrop = stageBackdrop,
                                    isDark = state.isDark,
                                    style = LiquidButtonStyle.Surface,
                                    minHeight = 38.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    MinkoiVectorIcon(ico, colors.labelPrimary, size = 14.dp)
                                    Text(
                                        text = link.name,
                                        color = colors.labelPrimary,
                                        fontFamily = fonts.body,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    // Horizontal Divider between Hero and Mobile Audio Studio
                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

                    // --- BOTTOM SECTION: MOBILE AUDIO SUITE & 2-COLUMN WAIFU GRID ---
                    MobileAudioSuiteSection(
                        isUltraCompact = isUltraCompact,
                        state = state,
                        actions = actions,
                        stageBackdrop = stageBackdrop,
                    )
                }

                Spacer(Modifier.height(14.dp))
            }
        }

        // 3. FLOATING MOBILE `#zen-fab` (visible when scrolled down on Phone!)
        AnimatedVisibility(
            visible = !isZenMode && pageScroll.value > 180,
            enter = fadeIn(tween(200)) + scaleIn(tween(200)),
            exit = fadeOut(tween(150)) + scaleOut(tween(150)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 22.dp),
        ) {
            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Tinted,
                tint = colors.primary,
                minWidth = 48.dp,
                minHeight = 48.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.ZenExpand, Color.White, size = 18.dp)
            }
        }
    }
}

@Composable
private fun MobileBrandHeader(
    showCompactClock: Boolean,
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val headerShape = remember { CouiSquircleShape(20.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(state.isDark)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = headerShape,
                cornerRadius = 20.dp,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val monoShape = remember { CouiSquircleShape(11.dp, CouiSquircleDefaults.Weight) }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(monoShape)
                    .background(
                        Brush.linearGradient(
                            if (state.isDark) listOf(Color(0x28FFFFFF), colors.cardInnerSurface)
                            else listOf(Color(0xF5FFFFFF), colors.cardInnerSurface),
                        ),
                        monoShape,
                    )
                    .border(1.dp, colors.cardBorder, monoShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("MK", color = colors.labelPrimary, fontFamily = fonts.display, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "MINKOI",
                    color = colors.labelPrimary,
                    fontFamily = fonts.display,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                )
                val v5Shape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Box(
                    modifier = Modifier
                        .clip(v5Shape)
                        .background(colors.transparentButton, v5Shape)
                        .border(0.75.dp, colors.cardBorder, v5Shape)
                        .padding(horizontal = 6.dp, vertical = 1.5.dp),
                ) {
                    Text("V5", color = colors.labelPrimary, fontFamily = fonts.mono, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showCompactClock) {
                val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(colors.secondaryButton, pillShape)
                        .border(0.75.dp, colors.divider, pillShape)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Clock, colors.accentInk, size = 11.dp)
                    Text(state.clockText, color = colors.labelPrimary, fontFamily = fonts.mono, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 12.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.ZenExpand, colors.labelPrimary, size = 14.dp)
            }

            LiquidButton(
                onClick = actions.onOpenMore,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 12.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.MoreVert, colors.labelPrimary, size = 14.dp)
            }

            LiquidButton(
                onClick = actions.onToggleTheme,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 12.dp,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (state.isDark) MinkoiIcon.Sun else MinkoiIcon.Moon,
                    tint = colors.labelPrimary,
                    size = 14.dp,
                )
            }
        }
    }
}

@Composable
private fun MobileAudioSuiteSection(
    isUltraCompact: Boolean,
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val curSpeed = MinkoiCatalog.speedPresets[state.speedIndex]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. STUDIO AUDIO SUITE HEADER ROW
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "STUDIO AUDIO SUITE",
                color = colors.accentInk,
                fontFamily = fonts.mono,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidButton(
                    onClick = { actions.onShowSpeedMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = state.isDark,
                    style = if (state.speedIndex != 2) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    minHeight = 28.dp,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Bolt, if (state.speedIndex != 2) Color.White else colors.labelSecondary, size = 10.dp)
                    Text(curSpeed.label.uppercase(), color = if (state.speedIndex != 2) Color.White else colors.labelPrimary, fontFamily = fonts.mono, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
                val cntShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Box(
                    modifier = Modifier
                        .clip(cntShape)
                        .background(colors.secondaryButton, cntShape)
                        .border(0.75.dp, colors.divider, cntShape)
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text("${state.trackGlobalIndex} / ${MinkoiCatalog.tracks.size}", color = colors.labelSecondary, fontFamily = fonts.mono, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 2. `#audio-category-nav` — Pure AndroidLiquidGlass Mobile Swipe Strip
        LiquidCategoryNavBar(
            tabs = state.categoryTabs,
            selectedIndex = state.selectedCategoryIdx,
            onSelectIndex = actions.onSelectCategory,
            backdrop = stageBackdrop,
            accentColor = colors.primary,
            isDark = state.isDark,
        )

        // 3. Mobile Now Playing Bento Island (`80dp` grooved Vinyl + chibi, NO cramped mini EQ bars!)
        val nowShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(nowShape)
                .background(colors.cardInnerSurface, nowShape)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(colors.primary.copy(alpha = if (state.isDark) 0.11f else 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * 0.25f),
                            radius = size.width * 0.65f,
                        ),
                    )
                }
                .border(0.85.dp, colors.cardBorder, nowShape)
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val owner = MinkoiCatalog.personaByKey(state.track.personaKey)
            Minkoi55VinylPlatter(
                avatar = state.bitmaps[owner.avatarPath],
                isPlaying = state.isPlaying,
                bassEnergy = state.audioStats.bass,
                accentColor = colors.primary,
                discSize = if (isUltraCompact) 70.dp else 80.dp,
            )

            AnimatedContent(
                targetState = state.track,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.weight(1f),
                label = "mobileNowMeta",
            ) { t ->
                val trOwner = MinkoiCatalog.personaByKey(t.personaKey)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = t.name,
                        color = colors.labelPrimary,
                        fontFamily = fonts.pickDisplay(t.name),
                        fontSize = if (isUltraCompact) 15.sp else 17.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = t.artist,
                        color = colors.labelSecondary,
                        fontFamily = fonts.pickBody(t.artist),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val tagShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                    val tagText = "${trOwner.name.uppercase()} · ${trOwner.role.uppercase()}"
                    Row(
                        modifier = Modifier
                            .clip(tagShape)
                            .background(colors.secondaryButton, tagShape)
                            .border(0.75.dp, colors.divider, tagShape)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .clickable(onClick = actions.onClickTrackCategoryTag)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MinkoiVectorIcon(MinkoiIcon.Disc, colors.accentInk, size = 9.dp)
                        Text(
                            text = tagText,
                            color = colors.labelSecondary,
                            fontFamily = fonts.pickMono(tagText),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // 4. Mobile Action Toolbar (`46×46dp` Pure LiquidButtons -> ALL open Mobile Miuix Bottom Sheets!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = { actions.onShowSleepMenu(true) },
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.sleepIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 14.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Clock, if (state.sleepIndex != 0) Color.White else colors.labelPrimary, size = 16.dp)
            }
            LiquidButton(
                onClick = { actions.onShowEqMenu(true) },
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.eqIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 14.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Sliders, if (state.eqIndex != 0) Color.White else colors.labelPrimary, size = 16.dp)
            }
            LiquidButton(
                onClick = actions.onOpenLyrics,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 14.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Quote, colors.labelPrimary, size = 16.dp)
            }
            LiquidButton(
                onClick = actions.onOpenPlaylist,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 14.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Playlist, colors.labelPrimary, size = 16.dp)
            }
        }

        // 5. Mobile Seek Bar (`LiquidSlider` + Scrub Tooltip)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(formatTimeSec(state.positionSec), color = colors.accentInk, fontFamily = fonts.mono, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                Text(formatTimeSec(state.durationSec), color = colors.labelTertiary, fontFamily = fonts.mono, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            }
            LiquidSlider(
                value = { state.positionSec.coerceIn(0f, state.durationSec.coerceAtLeast(1f)) },
                onValueChange = actions.onSeekChange,
                onValueChangeFinished = actions.onSeekFinished,
                valueRange = 0f..state.durationSec.coerceAtLeast(1f),
                visibilityThreshold = 0.05f,
                backdrop = stageBackdrop,
                accentColor = colors.primary,
                isDark = state.isDark,
                tooltipFormatter = { sec -> formatTimeSec(sec) },
            )
        }

        // 6. Mobile Ergonomic Transport Row (`60dp` Hero Play, `46dp` Prev/Next, `44dp` Shuffle/Repeat)
        val playSize = if (isUltraCompact) 54.dp else 60.dp
        val stepSize = if (isUltraCompact) 42.dp else 46.dp
        val auxSize = if (isUltraCompact) 40.dp else 44.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isUltraCompact) 7.dp else 11.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = actions.onToggleShuffle,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.isShuffle) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 13.dp,
                minWidth = auxSize,
                minHeight = auxSize,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Shuffle, if (state.isShuffle) Color.White else colors.labelSecondary, size = 15.dp)
            }
            LiquidButton(
                onClick = actions.onPrev,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = stepSize,
                minHeight = stepSize,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Prev, colors.labelPrimary, size = 17.dp)
            }
            LiquidButton(
                onClick = actions.onTogglePlay,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Tinted,
                tint = colors.primary,
                cornerRadius = 20.dp,
                minWidth = playSize,
                minHeight = playSize,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(if (state.isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play, Color.White, size = 20.dp)
            }
            LiquidButton(
                onClick = actions.onNext,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = stepSize,
                minHeight = stepSize,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Next, colors.labelPrimary, size = 17.dp)
            }
            LiquidButton(
                onClick = actions.onCycleRepeat,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.repeatMode != "none") LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                cornerRadius = 13.dp,
                minWidth = auxSize,
                minHeight = auxSize,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Repeat, if (state.repeatMode != "none") Color.White else colors.labelSecondary, size = 15.dp)
            }
        }

        // 7. Mobile Integrated Volume Capsule Dock (`style-responsive.css:635-656`)
        val effectiveVol = if (state.isMuted) 0f else state.volume
        val volDockShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(volDockShape)
                .background(colors.secondaryButton, volDockShape)
                .border(0.75.dp, colors.divider, volDockShape)
                .padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = actions.onToggleMute,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.isMuted) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                minWidth = 36.dp,
                minHeight = 36.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(if (state.isMuted || effectiveVol <= 0.01f) MinkoiIcon.Mute else MinkoiIcon.Volume, if (state.isMuted) Color.White else colors.labelPrimary, size = 15.dp)
            }
            LiquidSlider(
                value = { effectiveVol },
                onValueChange = actions.onVolumeChange,
                valueRange = 0f..1f,
                visibilityThreshold = 0.005f,
                backdrop = stageBackdrop,
                accentColor = colors.primary,
                isDark = state.isDark,
                trackHeight = 5.5.dp,
                thumbWidth = 34.dp,
                thumbHeight = 19.dp,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${(effectiveVol * 100).toInt()}%",
                color = colors.labelTertiary,
                fontFamily = fonts.mono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

        // 8. Mobile 2-Column `WAIFU & THEME COLLECTION` Grid (`1` col on `< 360dp`)
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.WaifuSparkle, colors.accentInk, size = 11.dp)
                    Text(
                        text = "WAIFU & THEME COLLECTION",
                        color = colors.accentInk,
                        fontFamily = fonts.mono,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text("8 PERSONAS", color = colors.labelTertiary, fontFamily = fonts.mono, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
            }

            val cols = if (isUltraCompact) 1 else 2
            val slots: List<MinkoiPersona?> = MinkoiCatalog.personas + listOf(null)
            slots.chunked(cols).forEach { rowSlots ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowSlots.forEach { slot ->
                        if (slot != null) {
                            CouiWaifuCollectionCard(
                                persona = slot,
                                avatar = state.bitmaps[slot.avatarPath],
                                selected = slot.key == state.persona.key,
                                onClick = { actions.onSelectPersonaCard(slot.key) },
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            CouiNewPersonaDashedCard(
                                onClick = actions.onAddNewPersona,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(cols - rowSlots.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        if (!state.iqooNoticeDismissed) {
            DismissibleIqooNotice(onDismiss = actions.onDismissIqooNotice)
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
        MinkoiStudioFooter(centered = true)
    }
}
