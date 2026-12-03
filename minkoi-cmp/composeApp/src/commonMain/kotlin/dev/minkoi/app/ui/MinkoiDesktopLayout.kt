package dev.minkoi.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiOverScrollVertical
import dev.minkoi.app.coui.couiRubberSheetStretch
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.formatTimeSec
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.LiquidCategoryNavBar
import dev.minkoi.app.liquid.LiquidSlider
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text

/**
 * 100% Dedicated MINKOI 5.5 DESKTOP Studio Layout (`>= 861dp`):
 * - Exact 1040dp max container width (`css/style-responsive.css:13`)
 * - Full Desktop Header (`MK` · `MINKOI V5` · `PERSONAL WAIFU ARCHIVE` | `Clock ICT` · pulsing emerald `AVAILABLE` · `Zen` · `More ⋮` · `Theme`)
 * - 2-Column Editorial Bento Card (`348dp` Left Profile Stage | Soft Vertical Gradient Divider | Right Audio Studio Suite)
 * - 2-col Social Destination Grid (Discord + GitHub row 1, full-width TikTok row 2, WITH external arrows `↗`)
 * - Anchored Desktop Miuix Popups (`More ⋮`, `Speed`, `Sleep`, `EQ`) + 3×3 COUI Waifu Collection Grid
 * - Whole-Sheet COUI Rubber Elasticity (`couiOverScrollVertical` + `couiRubberSheetStretch`)
 */
@Composable
fun MinkoiDesktopLayout(
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
    pageScroll: ScrollState,
    isZenMode: Boolean,
    zenProgress: Float,
) {
    val colors = CouiTheme.colors
    val cardRadius = 30.dp
    val cardShape = remember { CouiSquircleShape(cardRadius, CouiSquircleDefaults.Weight) }
    val cardBlur = CouiMaterialBlurDefaults.studioCard(state.isDark)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = (1f - zenProgress).coerceIn(0f, 1f)
                val s = 1f - 0.045f * zenProgress
                scaleX = s
                scaleY = s
            }
            .couiOverScrollVertical()
            .couiRubberSheetStretch(enabled = { pageScroll.maxValue == 0 && !isZenMode })
            .verticalScroll(pageScroll, enabled = !isZenMode)
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1040.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DesktopBrandHeader(
                state = state,
                actions = actions,
                stageBackdrop = stageBackdrop,
            )

            // Main Editorial Bento Card — 100% Pure COUI 17 MaterialBlur + Squircle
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
                Row(modifier = Modifier.fillMaxWidth()) {
                    DesktopLeftColumn(
                        state = state,
                        actions = actions,
                        stageBackdrop = stageBackdrop,
                        modifier = Modifier
                            .width(352.dp)
                            .padding(horizontal = 24.dp, vertical = 22.dp),
                    )

                    // Soft vertical gradient column divider (`v5-aether.css:229-238`)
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
                        stageBackdrop = stageBackdrop,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 26.dp, vertical = 20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DesktopBrandHeader(
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val headerShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
    val blurStyle = CouiMaterialBlurDefaults.studioCard(state.isDark)
    val pulseInf = rememberInfiniteTransition(label = "availPulse")
    val pulseAlpha by pulseInf.animateFloat(
        initialValue = 0.55f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
        label = "dotPulse",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .couiMaterialBlur(
                backdrop = stageBackdrop,
                style = blurStyle,
                shape = headerShape,
                cornerRadius = 22.dp,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Brand Monogram + MINKOI V5 + PERSONAL WAIFU ARCHIVE
        Row(
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val monoShape = remember { CouiSquircleShape(12.dp, CouiSquircleDefaults.Weight) }
            Box(
                modifier = Modifier
                    .size(38.dp)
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
                Text(
                    text = "MK",
                    color = colors.labelPrimary,
                    fontFamily = fonts.display,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "MINKOI",
                        color = colors.labelPrimary,
                        fontFamily = fonts.display,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.6.sp,
                    )
                    val v5Shape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                    Box(
                        modifier = Modifier
                            .clip(v5Shape)
                            .background(colors.transparentButton, v5Shape)
                            .border(0.75.dp, colors.cardBorder, v5Shape)
                            .padding(horizontal = 7.dp, vertical = 1.5.dp),
                    ) {
                        Text(
                            text = "V5",
                            color = colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
                Text(
                    text = "PERSONAL WAIFU ARCHIVE",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp,
                )
            }
        }

        // Right Controls: Clock ICT + Emerald AVAILABLE + 3 Pure LiquidButtons
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val pillShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(colors.secondaryButton, pillShape)
                    .border(0.75.dp, colors.divider, pillShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MinkoiVectorIcon(MinkoiIcon.Clock, colors.accentInk, size = 12.dp)
                Text(
                    text = state.clockText,
                    color = colors.labelPrimary,
                    fontFamily = fonts.mono,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "ICT",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Emerald AVAILABLE Pill (`prod55_desktop_1440.png`)
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(colors.positiveBg, pillShape)
                    .border(0.85.dp, colors.positiveBorder, pillShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .graphicsLayer { alpha = pulseAlpha }
                        .clip(CircleShape)
                        .background(Color(0xFF10B981)),
                )
                Text(
                    text = "AVAILABLE",
                    color = colors.positiveInk,
                    fontFamily = fonts.mono,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                )
            }

            LiquidButton(
                onClick = actions.onEnterZen,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.ZenExpand, colors.labelPrimary, size = 15.dp)
            }

            Box {
                LiquidButton(
                    onClick = actions.onOpenMore,
                    backdrop = stageBackdrop,
                    isDark = state.isDark,
                    style = LiquidButtonStyle.Surface,
                    cornerRadius = 13.dp,
                    minWidth = 38.dp,
                    minHeight = 38.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.MoreVert, colors.labelPrimary, size = 15.dp)
                }

                MiuixAnchoredMenuPopup(
                    show = state.showMoreMenu,
                    items = state.moreMenuItems,
                    selectedIndex = -1,
                    onSelect = actions.onMoreItemSelect,
                    onDismiss = actions.onDismissMore,
                    alignment = PopupPositionProvider.Align.End,
                )
            }

            LiquidButton(
                onClick = actions.onToggleTheme,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 13.dp,
                minWidth = 38.dp,
                minHeight = 38.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (state.isDark) MinkoiIcon.Sun else MinkoiIcon.Moon,
                    tint = colors.labelPrimary,
                    size = 15.dp,
                )
            }
        }
    }
}

@Composable
private fun DesktopLeftColumn(
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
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
            isDesktop = true,
            onOpenVisualizer = actions.onOpenVisualizer,
        )

        // Identity Header (`MinKoi ✓`, `@minkoi`, Role · Title)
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
                MinkoiVectorIcon(MinkoiIcon.VerifiedCheck, colors.primary, size = 19.dp)
            }

            val handleShape = remember { CouiSquircleShape(10.dp, CouiSquircleDefaults.Weight) }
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

            val tagline = "${state.persona.role.uppercase()} · ${state.persona.title.uppercase()}"
            Text(
                text = tagline,
                color = colors.accentInk,
                fontFamily = fonts.pickMono(tagline),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.85.sp,
                textAlign = TextAlign.Center,
                lineHeight = 15.sp,
            )
        }

        // Exact Original Bio Pill
        val bioText = "Tuturu tôi chỉ muốn bình yên ☺"
        val bioShape = remember { CouiSquircleShape(18.dp, CouiSquircleDefaults.Weight) }
        Box(
            modifier = Modifier
                .clip(bioShape)
                .background(colors.cardInnerSurface, bioShape)
                .border(0.85.dp, colors.divider, bioShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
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

        Spacer(Modifier.height(2.dp))

        // Desktop 2-Col Social Destination Pills (Discord + GitHub row 1, Full-width TikTok row 2, WITH ↗ arrows!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MinkoiCatalog.socialLinks.take(2).forEach { link ->
                DesktopSocialLiquidButton(
                    name = link.name,
                    icon = if (link.key == "discord") MinkoiIcon.Discord else MinkoiIcon.GitHub,
                    stageBackdrop = stageBackdrop,
                    onClick = { actions.onOpenSocial(link.url) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
        MinkoiCatalog.socialLinks.getOrNull(2)?.let { tiktok ->
            DesktopSocialLiquidButton(
                name = tiktok.name,
                icon = MinkoiIcon.TikTok,
                stageBackdrop = stageBackdrop,
                onClick = { actions.onOpenSocial(tiktok.url) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DesktopSocialLiquidButton(
    name: String,
    icon: MinkoiIcon,
    stageBackdrop: Backdrop,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    LiquidButton(
        onClick = onClick,
        backdrop = stageBackdrop,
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
                MinkoiVectorIcon(icon, colors.labelPrimary, size = 15.dp)
                Text(
                    text = name,
                    color = colors.labelPrimary,
                    fontFamily = fonts.body,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            MinkoiVectorIcon(MinkoiIcon.ExternalLink, colors.labelTertiary, size = 11.dp)
        }
    }
}

@Composable
private fun DesktopRightColumn(
    state: MinkoiStudioState,
    actions: MinkoiStudioActions,
    stageBackdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val curSpeed = MinkoiCatalog.speedPresets[state.speedIndex]

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. STUDIO AUDIO SUITE HEADER ROW (`Fira Code`, Accent Ink)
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
                Box {
                    LiquidButton(
                        onClick = { actions.onShowSpeedMenu(true) },
                        backdrop = stageBackdrop,
                        isDark = state.isDark,
                        style = if (state.speedIndex != 2) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                        tint = colors.primary,
                        minHeight = 30.dp,
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                    ) {
                        MinkoiVectorIcon(
                            icon = MinkoiIcon.Bolt,
                            tint = if (state.speedIndex != 2) Color.White else colors.labelSecondary,
                            size = 11.dp,
                        )
                        Text(
                            text = curSpeed.label.uppercase(),
                            color = if (state.speedIndex != 2) Color.White else colors.labelPrimary,
                            fontFamily = fonts.mono,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    MiuixAnchoredMenuPopup(
                        show = state.showSpeedMenu,
                        items = MinkoiCatalog.speedPresets.map { DropdownItem(text = it.label, summary = it.subtitle) },
                        selectedIndex = state.speedIndex,
                        onSelect = actions.onSelectSpeed,
                        onDismiss = { actions.onShowSpeedMenu(false) },
                        maxHeight = 440.dp,
                    )
                }

                val cntShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                Box(
                    modifier = Modifier
                        .clip(cntShape)
                        .background(colors.secondaryButton, cntShape)
                        .border(0.75.dp, colors.divider, cntShape)
                        .padding(horizontal = 11.dp, vertical = 5.5.dp),
                ) {
                    Text(
                        text = "${state.trackGlobalIndex} / ${MinkoiCatalog.tracks.size}",
                        color = colors.labelSecondary,
                        fontFamily = fonts.mono,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // 2. `#audio-category-nav` — 100% Pure AndroidLiquidGlass Sliding Category Bar
        LiquidCategoryNavBar(
            tabs = state.categoryTabs,
            selectedIndex = state.selectedCategoryIdx,
            onSelectIndex = actions.onSelectCategory,
            backdrop = stageBackdrop,
            accentColor = colors.primary,
            isDark = state.isDark,
        )

        // 3. `.now-playing-stage` — Exact 5.5 Bento Island (Warm Alabaster / Obsidian + Top-Left Accent Wash + 88dp Grooved Vinyl + 12-bar Live EQ!)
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
                            center = Offset(size.width * 0.14f, size.height * 0.22f),
                            radius = size.width * 0.60f,
                        ),
                    )
                }
                .border(0.85.dp, colors.cardBorder, nowShape)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val owner = MinkoiCatalog.personaByKey(state.track.personaKey)
            Minkoi55VinylPlatter(
                avatar = state.bitmaps[owner.avatarPath],
                isPlaying = state.isPlaying,
                bassEnergy = state.audioStats.bass,
                accentColor = colors.primary,
                discSize = 86.dp,
            )

            AnimatedContent(
                targetState = state.track,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                modifier = Modifier.weight(1f),
                label = "desktopNowMeta",
            ) { t ->
                val trOwner = MinkoiCatalog.personaByKey(t.personaKey)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = t.name,
                        color = colors.labelPrimary,
                        fontFamily = fonts.pickDisplay(t.name),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = t.artist,
                        color = colors.labelSecondary,
                        fontFamily = fonts.pickBody(t.artist),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val tagShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
                        val tagText = "${trOwner.name.uppercase()} · ${trOwner.role.uppercase()}"
                        Row(
                            modifier = Modifier
                                .clip(tagShape)
                                .background(colors.secondaryButton, tagShape)
                                .border(0.75.dp, colors.divider, tagShape)
                                .pointerHoverIcon(PointerIcon.Hand)
                                .clickable(onClick = actions.onClickTrackCategoryTag)
                                .padding(horizontal = 10.dp, vertical = 3.5.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MinkoiVectorIcon(MinkoiIcon.Disc, colors.accentInk, size = 10.dp)
                            Text(
                                text = tagText,
                                color = colors.labelSecondary,
                                fontFamily = fonts.pickMono(tagText),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.7.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        LiveMiniEqBars(isPlaying = state.isPlaying, bands48 = state.bands48, color = colors.primary)
                    }
                }
            }
        }

        // 4. 4 TRACK UTILITY BUTTONS (`Sleep` · `EQ` · `Lyrics` · `Playlist`) — Pure AndroidLiquidGlass -> Miuix Popups/Sheets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                LiquidButton(
                    onClick = { actions.onShowSleepMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = state.isDark,
                    style = if (state.sleepIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    cornerRadius = 15.dp,
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Clock, if (state.sleepIndex != 0) Color.White else colors.labelPrimary, size = 16.dp)
                }
                MiuixAnchoredMenuPopup(
                    show = state.showSleepMenu,
                    items = MinkoiCatalog.sleepOptions.map { DropdownItem(text = it.label, summary = it.subtitle) },
                    selectedIndex = state.sleepIndex,
                    onSelect = actions.onSelectSleep,
                    onDismiss = { actions.onShowSleepMenu(false) },
                    alignment = PopupPositionProvider.Align.Start,
                )
            }

            Box {
                LiquidButton(
                    onClick = { actions.onShowEqMenu(true) },
                    backdrop = stageBackdrop,
                    isDark = state.isDark,
                    style = if (state.eqIndex != 0) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                    tint = colors.primary,
                    cornerRadius = 15.dp,
                    minWidth = 44.dp,
                    minHeight = 44.dp,
                    contentPadding = PaddingValues(0.dp),
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Sliders, if (state.eqIndex != 0) Color.White else colors.labelPrimary, size = 16.dp)
                }
                MiuixAnchoredMenuPopup(
                    show = state.showEqMenu,
                    items = MinkoiCatalog.eqPresets.map { DropdownItem(text = it.name, summary = it.description) },
                    selectedIndex = state.eqIndex,
                    onSelect = actions.onSelectEq,
                    onDismiss = { actions.onShowEqMenu(false) },
                    alignment = PopupPositionProvider.Align.Start,
                    maxHeight = 420.dp,
                )
            }

            LiquidButton(
                onClick = actions.onOpenLyrics,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Quote, colors.labelPrimary, size = 16.dp)
            }

            LiquidButton(
                onClick = actions.onOpenPlaylist,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 44.dp,
                minHeight = 44.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(MinkoiIcon.Playlist, colors.labelPrimary, size = 16.dp)
            }
        }

        // 5. TIME DISPLAY + PURE ANDROID LIQUID GLASS SEEK SLIDER WITH LIVE HOVER/SCRUB TOOLTIP
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTimeSec(state.positionSec),
                    color = colors.accentInk,
                    fontFamily = fonts.mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = formatTimeSec(state.durationSec),
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                )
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

        // 6. 5 TRANSPORT BUTTONS (`Shuffle`, `Prev`, `58dp` Play Hero, `Next`, `Repeat`) — 100% Pure LiquidButton
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiquidButton(
                onClick = actions.onToggleShuffle,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = if (state.isShuffle) LiquidButtonStyle.Tinted else LiquidButtonStyle.Surface,
                tint = colors.primary,
                minWidth = 42.dp,
                minHeight = 42.dp,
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
                minWidth = 46.dp,
                minHeight = 46.dp,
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
                minWidth = 58.dp,
                minHeight = 58.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = if (state.isPlaying) MinkoiIcon.Pause else MinkoiIcon.Play,
                    tint = Color.White,
                    size = 20.dp,
                )
            }

            LiquidButton(
                onClick = actions.onNext,
                backdrop = stageBackdrop,
                isDark = state.isDark,
                style = LiquidButtonStyle.Surface,
                cornerRadius = 15.dp,
                minWidth = 46.dp,
                minHeight = 46.dp,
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
                minWidth = 42.dp,
                minHeight = 42.dp,
                contentPadding = PaddingValues(0.dp),
            ) {
                MinkoiVectorIcon(
                    icon = MinkoiIcon.Repeat,
                    tint = if (state.repeatMode != "none") Color.White else colors.labelSecondary,
                    size = 15.dp,
                )
            }
        }

        // 7. INTEGRATED VOLUME CAPSULE DOCK (Exact match to `prod55_desktop_1440.png`)
        val effectiveVol = if (state.isMuted) 0f else state.volume
        val volDockShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(volDockShape)
                .background(colors.secondaryButton, volDockShape)
                .border(0.75.dp, colors.divider, volDockShape)
                .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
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
                MinkoiVectorIcon(
                    icon = if (state.isMuted || effectiveVol <= 0.01f) MinkoiIcon.Mute else MinkoiIcon.Volume,
                    tint = if (state.isMuted) Color.White else colors.labelPrimary,
                    size = 15.dp,
                )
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
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.width(36.dp),
                textAlign = TextAlign.End,
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))

        // 8. 3×3 `WAIFU & THEME COLLECTION` GRID — 100% PURE COUI SQUIRCLE CARDS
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
                    MinkoiVectorIcon(MinkoiIcon.WaifuSparkle, colors.accentInk, size = 12.dp)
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
                    text = "8 PERSONAS · CLICK TO EQUIP",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                )
            }

            val slots: List<MinkoiPersona?> = MinkoiCatalog.personas + listOf(null)
            slots.chunked(3).forEach { rowSlots ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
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
                    repeat(3 - rowSlots.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }

        if (!state.iqooNoticeDismissed) {
            DismissibleIqooNotice(onDismiss = actions.onDismissIqooNotice)
        }

        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(colors.divider))
        MinkoiStudioFooter(centered = false)
    }
}
