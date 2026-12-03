package dev.minkoi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.bridge.AudioFrameStats
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.addCouiSquircleRect
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.liquid.CategoryNavTab
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.Text

@Stable
class MinkoiStudioState(
    val isDark: Boolean,
    val persona: MinkoiPersona,
    val track: MinkoiTrack,
    val trackGlobalIndex: Int,
    val clockText: String,
    val categoryTabs: List<CategoryNavTab>,
    val selectedCategoryIdx: Int,
    val bitmaps: Map<String, ImageBitmap>,
    val isPlaying: Boolean,
    val audioStats: AudioFrameStats,
    val bands48: FloatArray,
    val wave64: FloatArray,
    val isShuffle: Boolean,
    val repeatMode: String,
    val isMuted: Boolean,
    val volume: Float,
    val positionSec: Float,
    val durationSec: Float,
    val speedIndex: Int,
    val eqIndex: Int,
    val sleepIndex: Int,
    val vizStyleId: String,
    val vizIntensity: Float,
    val vizReactivity: Float,
    val interactionSoundEnabled: Boolean,
    val hapticEnabled: Boolean,
    val iqooNoticeDismissed: Boolean,
    val showMoreMenu: Boolean,
    val showSpeedMenu: Boolean,
    val showSleepMenu: Boolean,
    val showEqMenu: Boolean,
    val moreMenuItems: List<DropdownItem>,
)

@Stable
class MinkoiStudioActions(
    val onEnterZen: () -> Unit,
    val onOpenMore: () -> Unit,
    val onDismissMore: () -> Unit,
    val onMoreItemSelect: (Int) -> Unit,
    val onToggleTheme: () -> Unit,
    val onOpenVisualizer: () -> Unit,
    val onOpenSocial: (String) -> Unit,
    val onSelectCategory: (Int) -> Unit,
    val onSelectPersonaCard: (String) -> Unit,
    val onAddNewPersona: () -> Unit,
    val onTogglePlay: () -> Unit,
    val onPrev: () -> Unit,
    val onNext: () -> Unit,
    val onToggleShuffle: () -> Unit,
    val onCycleRepeat: () -> Unit,
    val onSeekChange: (Float) -> Unit,
    val onSeekFinished: (Float) -> Unit,
    val onVolumeChange: (Float) -> Unit,
    val onToggleMute: () -> Unit,
    val onShowSpeedMenu: (Boolean) -> Unit,
    val onShowSleepMenu: (Boolean) -> Unit,
    val onShowEqMenu: (Boolean) -> Unit,
    val onOpenPlaylist: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onSelectSpeed: (Int) -> Unit,
    val onSelectEq: (Int) -> Unit,
    val onSelectSleep: (Int) -> Unit,
    val onDismissIqooNotice: () -> Unit,
    val onClickTrackCategoryTag: () -> Unit,
)

/**
 * 100% Pure COUI 17 Waifu Collection Card (`CouiButton` + `CouiSquircleShape` + pure `couiTouchMotion`).
 * ZERO AndroidLiquidGlass physics mixed in.
 */
@Composable
fun CouiWaifuCollectionCard(
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    CouiButton(
        onClick = onClick,
        modifier = modifier,
        variant = if (selected) CouiButtonVariant.Selected else CouiButtonVariant.Secondary,
        cornerRadius = 15.dp,
        minHeight = 52.dp,
        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(persona.accent.copy(alpha = if (colors.isDark) 0.22f else 0.16f))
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
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = persona.shortName.take(1),
                        color = persona.accent,
                        fontFamily = fonts.display,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = persona.name,
                    color = if (selected) colors.accentInk else colors.labelPrimary,
                    fontFamily = fonts.pickBody(persona.name),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = persona.role,
                    color = colors.labelTertiary,
                    fontFamily = fonts.pickMono(persona.role),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun CouiNewPersonaDashedCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    Box(modifier = modifier) {
        CouiButton(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            variant = CouiButtonVariant.Ghost,
            cornerRadius = 15.dp,
            minHeight = 52.dp,
            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colors.secondaryButton),
                    contentAlignment = Alignment.Center,
                ) {
                    MinkoiVectorIcon(MinkoiIcon.Plus, colors.accentInk, size = 14.dp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = "New Persona",
                        color = colors.labelSecondary,
                        fontFamily = fonts.body,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                    Text(
                        text = "Add your waifu",
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                    )
                }
            }
        }
        Canvas(modifier = Modifier.matchParentSize()) {
            val p = Path().apply {
                addCouiSquircleRect(size.width, size.height, 15.dp.toPx(), CouiSquircleDefaults.Weight)
            }
            drawPath(
                path = p,
                color = colors.divider.copy(alpha = 0.95f),
                style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f)),
            )
        }
    }
}

/** Exact MINKOI 5.5 dismissible iQOO audio optimization banner (`index.html:358-366`). */
@Composable
fun DismissibleIqooNotice(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val shape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.secondaryButton, shape)
            .border(0.75.dp, colors.divider, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MinkoiVectorIcon(MinkoiIcon.InfoCircle, colors.accentInk, size = 14.dp)
        Text(
            text = "Nếu nhạc bị rè/ngắt trên iQOO, hãy vào Cài đặt > Ứng dụng > Trình duyệt > Pin > Không hạn chế.",
            color = colors.labelSecondary,
            fontFamily = fonts.pickBody("Nếu nhạc bị rè/ngắt trên iQOO"),
            fontSize = 11.sp,
            lineHeight = 15.sp,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            MinkoiVectorIcon(MinkoiIcon.Close, colors.labelTertiary, size = 12.dp)
        }
    }
}

@Composable
fun MinkoiStudioFooter(
    centered: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val align = if (centered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (centered) TextAlign.Center else TextAlign.Start
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = align,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "MINKOI · © 2026 — Crafted with Motion, Light & Soul.",
            color = colors.labelSecondary,
            fontFamily = fonts.mono,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = textAlign,
        )
        Text(
            text = "Personal Waifu Music Archive · V5.5 Living Soundstage",
            color = colors.labelTertiary,
            fontFamily = fonts.mono,
            fontSize = 10.sp,
            textAlign = textAlign,
        )
    }
}
