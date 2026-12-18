package dev.minkoi.app.ui.shared

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.IntState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.delay
import dev.minkoi.app.bridge.AudioReactivityStore
import dev.minkoi.app.coui.CouiButton
import dev.minkoi.app.coui.CouiButtonVariant
import dev.minkoi.app.coui.CouiMaterialBlurDefaults
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.coui.addCouiSquircleRect
import dev.minkoi.app.coui.couiMaterialBlur
import dev.minkoi.app.coui.couiTouchMotion
import dev.minkoi.app.data.LyricsEngine
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.effects.LiveMiniEqBars
import dev.minkoi.app.effects.VinylPlatter
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.liquid.InteractiveHighlight
import top.yukonga.miuix.kmp.basic.Text

internal fun pickTextFont(
    text: String,
    primary: FontFamily,
    jp: FontFamily,
): FontFamily = if (LyricsEngine.containsJapanese(text)) jp else primary

/** Keep live drag updates scoped to the volume controls in both layouts. */
@Composable
internal fun VolumeRow(
    volume: IntState,
    muted: Boolean,
    modifier: Modifier,
    spacing: Dp,
    content: @Composable RowScope.(Int) -> Unit,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(spacing),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content(if (muted) 0 else volume.intValue.coerceIn(0, 100))
    }
}

/**
 * LTPO-safe status pulse indicator: ONLY mounts `rememberInfiniteTransition` when [animate] is `true`
 * (online, visible outside Zen Mode, and document visible). Renders a static dot with zero VSync wakeups
 * whenever offline, hidden in Zen Mode, or document hidden.
 */
@Composable
fun StatusPulseDot(
    animate: Boolean,
    isOnline: Boolean,
    size: Dp,
    offlineColor: Color,
    minAlpha: Float = 0.52f,
    modifier: Modifier = Modifier,
) {
    val dotColor = if (isOnline) Color(0xFF10B981) else offlineColor
    if (animate && isOnline) {
        val pulseInf = rememberInfiniteTransition(label = "statusDotPulse")
        val pulseAlpha = pulseInf.animateFloat(
            initialValue = minAlpha,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
            label = "statusDotAlpha",
        )
        Box(
            modifier = modifier
                .size(size)
                .graphicsLayer { alpha = pulseAlpha.value }
                .clip(CircleShape)
                .background(dotColor),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .graphicsLayer { alpha = if (isOnline) 1.0f else 0.7f }
                .clip(CircleShape)
                .background(dotColor),
        )
    }
}

/**
 * 100% Pure COUI 17 Waifu Persona Selector Card:
 * uses [CouiButton] (`couiTouchMotion` + [CouiSquircleShape] + `PointerIcon.Hand`) and
 * crisp directional active rim (`css/v5-aether.css:396-443`). NEVER mixes AndroidLiquidGlass.
 */
@Composable
fun WaifuPersonaCard(
    persona: MinkoiPersona,
    avatarBitmap: ImageBitmap?,
    isSelected: Boolean,
    onHaptic: (() -> Unit)?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    movingHighlight: Boolean = true,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val personaAccent = remember(persona.accentHex) { Color(persona.accentHex) }
    val cardShape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
    val borderColor = if (isSelected) {
        personaAccent.copy(alpha = if (colors.isDark) 0.78f else 0.74f)
    } else {
        colors.divider
    }
    val selectedWash = if (isSelected) {
        personaAccent.copy(alpha = if (colors.isDark) 0.14f else 0.10f)
    } else {
        Color.Transparent
    }

    CouiButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 54.dp),
        variant = CouiButtonVariant.Secondary,
        shape = cardShape,
        borderColor = borderColor,
        contentPadding = PaddingValues(0.dp),
        onHaptic = onHaptic,
        movingHighlight = movingHighlight,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .then(if (selectedWash.alpha > 0f) Modifier.background(selectedWash) else Modifier)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(personaAccent.copy(alpha = if (colors.isDark) 0.22f else 0.16f))
                    .border(
                        width = if (isSelected) 1.5.dp else 0.75.dp,
                        color = if (isSelected) personaAccent else colors.divider,
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.High,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Text(
                        text = persona.name.take(1),
                        color = personaAccent,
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
                    color = if (isSelected) colors.accentInk else colors.labelPrimary,
                    fontFamily = pickTextFont(persona.name, fonts.sans, fonts.jp),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = persona.role,
                    color = colors.labelTertiary,
                    fontFamily = pickTextFont(persona.role, fonts.mono, fonts.jp),
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 100% Pure COUI 17 dashed-outline placeholder card for adding a custom Waifu persona.
 * Draws the dashed G2 squircle contour inside [CouiButton] so the contour bounces seamlessly
 * with `couiTouchMotion`. NEVER mixes AndroidLiquidGlass.
 */
@Composable
fun NewPersonaPlaceholderCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val cardShape = remember { CouiSquircleShape(14.dp, CouiSquircleDefaults.Weight) }
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(9f, 7f), 0f) }

    CouiButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = 54.dp),
        variant = CouiButtonVariant.Ghost,
        shape = cardShape,
        borderColor = Color.Transparent,
        contentPadding = PaddingValues(0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 54.dp)
                .drawBehind {
                    val strokePx = 1.dp.toPx()
                    val half = strokePx * 0.5f
                    val w = (size.width - strokePx).coerceAtLeast(1f)
                    val h = (size.height - strokePx).coerceAtLeast(1f)
                    val path = Path().apply {
                        addCouiSquircleRect(w, h, 14.dp.toPx(), CouiSquircleDefaults.Weight)
                        translate(Offset(half, half))
                    }
                    drawPath(
                        path = path,
                        color = colors.divider.copy(alpha = if (colors.isDark) 0.95f else 0.85f),
                        style = Stroke(width = strokePx, pathEffect = dashEffect),
                    )
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                FaIcon(
                    glyph = MinkoiIcons.Plus,
                    family = fonts.faSolid,
                    size = 13.dp,
                    tint = colors.accentInk,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = "New Persona",
                    color = colors.labelSecondary,
                    fontFamily = fonts.sans,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Add your waifu",
                    color = colors.labelTertiary,
                    fontFamily = fonts.mono,
                    fontSize = 9.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * MINKOI 5.5 `.now-playing-stage` inside the Studio Audio Suite:
 * grooved [VinylPlatter], track title + favorite heart [LiquidButton], artist subtitle,
 * clickable waifu category tag pill, and live 12-bar [LiveMiniEqBars].
 *
 * Keeps zero redundant nested FBO backdrop blur inside the main COUI card (`css/v5-aether.css:296`).
 */
@Composable
fun TrackMetaStage(
    track: MinkoiTrack,
    persona: MinkoiPersona,
    albumBitmap: ImageBitmap?,
    isFavorite: Boolean,
    isPlaying: Boolean,
    reactivityStore: AudioReactivityStore,
    isDocumentHidden: () -> Boolean,
    stageBackdrop: Backdrop,
    onCategoryClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    /** Legacy hides `.live-visualizer-bars` on mobile (`style-responsive.css:513`). */
    showLiveEqBars: Boolean = true,
    activeFilter: String = "all",
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val personaAccent = remember(persona.accentHex) { Color(persona.accentHex) }
    val stageShape = remember { CouiSquircleShape(22.dp, CouiSquircleDefaults.Weight) }
    val tagShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
    val tagInteraction = remember { MutableInteractionSource() }
    val favoriteRose = Color(0xFFF43F5E)
    val artistLabel = track.versionLabel?.takeIf { it.isNotBlank() }
        ?.let { "${track.artist} · $it" } ?: track.artist

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(stageShape)
            .background(colors.cardInnerSurface, stageShape)
            .drawBehind {
                // Soft upper-left persona glow + subtle 135deg glass sheen
                val glowRadius = maxOf(size.width, size.height) * 0.85f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            personaAccent.copy(alpha = if (colors.isDark) 0.11f else 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.18f),
                        radius = glowRadius.coerceAtLeast(1f),
                    ),
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.24f),
                            0.5f to Color.Transparent,
                            1.0f to Color.White.copy(alpha = if (colors.isDark) 0.015f else 0.06f),
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
            }
            .border(1.dp, colors.cardBorder, stageShape)
            .padding(horizontal = 15.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VinylPlatter(
                albumBitmap = albumBitmap,
                accentColor = personaAccent,
                isDark = colors.isDark,
                isPlaying = isPlaying,
                reactivityStore = reactivityStore,
                isDocumentHidden = isDocumentHidden,
                size = 76.dp,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = track.name,
                        color = colors.labelPrimary,
                        fontFamily = pickTextFont(track.name, fonts.display, fonts.jp),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )

                    LiquidButton(
                        onClick = onToggleFavorite,
                        backdrop = stageBackdrop,
                        isDark = colors.isDark,
                        style = if (isFavorite) LiquidButtonStyle.Tinted else LiquidButtonStyle.Transparent,
                        tint = favoriteRose,
                        minWidth = 34.dp,
                        minHeight = 34.dp,
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        FaIcon(
                            glyph = MinkoiIcons.Heart,
                            family = if (isFavorite) fonts.faSolid else fonts.faRegular,
                            size = 13.5.dp,
                            tint = if (isFavorite) Color.White else colors.labelSecondary,
                        )
                    }
                }

                Text(
                    text = artistLabel,
                    color = colors.labelSecondary,
                    fontFamily = pickTextFont(artistLabel, fonts.sans, fonts.jp),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val categoryLabel = "${persona.name} · ${persona.role}"
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .graphicsLayer { alpha = if (activeFilter == "all" || activeFilter == persona.key) 1f else 0.76f }
                            .pointerHoverIcon(PointerIcon.Hand)
                            .couiTouchMotion(interactionSource = tagInteraction)
                            .clip(tagShape)
                            .background(colors.secondaryButton, tagShape)
                            .border(0.75.dp, colors.divider, tagShape)
                            .clickable(
                                interactionSource = tagInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = onCategoryClick,
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FaIcon(MinkoiIcons.CompactDisc, fonts.faSolid, 9.5.dp, colors.accentInk)
                        Text(
                            text = categoryLabel.uppercase(),
                            color = colors.accentInk,
                            fontFamily = pickTextFont(categoryLabel, fonts.mono, fonts.jp),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (showLiveEqBars) {
                        LiveMiniEqBars(
                            accentColor = personaAccent,
                            isPlaying = isPlaying,
                            reactivityStore = reactivityStore,
                            isDocumentHidden = isDocumentHidden,
                        )
                    }
                }
            }
        }
    }
}


@Composable
fun MinkoiFooter(
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val releaseText = "Personal Waifu Music Archive · V5.6 Wasm Studio"
    val copyText = remember(colors.labelPrimary, colors.labelTertiary) {
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.labelPrimary, fontWeight = FontWeight.Bold)) {
                append("MINKOI")
            }
            append(" · © 2026 — Crafted with Motion, Light & Soul.")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.divider),
        )
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (maxWidth >= 720.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = copyText,
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = releaseText,
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = copyText,
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 10.sp,
                        letterSpacing = 0.35.sp,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = releaseText,
                        color = colors.labelTertiary,
                        fontFamily = fonts.mono,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.35.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

// Identity matters: repeating the same message restarts the dismissal timer.
internal class ToastRequest(val message: String, val iconGlyph: String)

private class ToastRenderHolder {
    var message: String = ""
    var iconGlyph: String = MinkoiIcons.Sparkles
}

/**
 * Floating luxury toast host (`css/style-card.css:518-565`) rendered with pure COUI 17 material blur.
 * Preserves the last visible message during exit animation so fade-out never flashes empty content.
 */
@Composable
internal fun MinkoiToastHost(
    toast: MutableState<ToastRequest?>,
    stageBackdrop: Backdrop,
    modifier: Modifier = Modifier,
) {
    // Only this host needs to recompose when the timer expires.
    val request = toast.value
    if (request != null) {
        LaunchedEffect(request) {
            delay(2600L)
            if (toast.value === request) toast.value = null
        }
    }
    val message = request?.message
    val iconGlyph = request?.iconGlyph
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val toastShape = remember { CouiSquircleShape(16.dp, CouiSquircleDefaults.Weight) }

    val holder = remember { ToastRenderHolder() }
    val hasMessage = !message.isNullOrBlank()
    val displayMessage = if (hasMessage) message else holder.message
    val displayGlyph = if (hasMessage) {
        iconGlyph?.takeIf { it.isNotBlank() } ?: MinkoiIcons.Sparkles
    } else {
        holder.iconGlyph
    }
    SideEffect {
        if (hasMessage) {
            holder.message = displayMessage
            holder.iconGlyph = displayGlyph
        }
    }

    AnimatedVisibility(
        visible = hasMessage,
        enter = fadeIn(tween(220)) + slideInVertically(tween(240)) { it / 2 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 2 },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .couiMaterialBlur(
                    backdrop = stageBackdrop,
                    style = CouiMaterialBlurDefaults.dialog(colors.isDark),
                    shape = toastShape,
                )
                .clip(toastShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FaIcon(
                glyph = displayGlyph,
                family = fonts.faSolid,
                size = 14.dp,
                tint = colors.accentInk,
            )
            Text(
                text = displayMessage,
                color = colors.labelPrimary,
                fontFamily = pickTextFont(displayMessage, fonts.sans, fonts.jp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Compact audio-failure alert with explicit recovery affordances.
 *
 * Copy is strictly generic (spec: ZERO device/brand names anywhere in UI text).
 */
@Composable
fun AudioErrorAlertBanner(
    message: String,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    isReducedMotion: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val bannerShape = CouiSquircleShape(cornerRadius = 16.dp, smoothing = CouiSquircleDefaults.Weight)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(bannerShape)
            .background(if (colors.isDark) Color(0xCC2A1618) else Color(0xCCFDECEC))
            .border(
                width = 1.dp,
                color = if (colors.isDark) Color(0x33FF8FA3) else Color(0x33D04B5A),
                shape = bannerShape,
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            color = colors.labelPrimary,
            fontFamily = pickTextFont(message, fonts.sans, fonts.jp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        BannerActionChip(
            label = "Thử lại",
            accent = true,
            onClick = onRetry,
            isReducedMotion = isReducedMotion,
        )
        BannerActionChip(
            label = "Bỏ qua",
            accent = false,
            onClick = onSkip,
            isReducedMotion = isReducedMotion,
        )
    }
}

/**
 * One-time hint shown when the browser throttles audio in a hidden tab.
 *
 * Generic wording only — never mentions a phone model, OEM skin, or vendor battery manager.
 */
@Composable
fun BackgroundPlaybackNoticeBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    message: String = "Nếu nhạc bị ngắt khi khóa màn hình, hãy tắt giới hạn pin nền cho trình duyệt.",
    isReducedMotion: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val bannerShape = CouiSquircleShape(cornerRadius = 14.dp, smoothing = CouiSquircleDefaults.Weight)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + expandVertically(tween(220)),
        exit = fadeOut(tween(180)) + shrinkVertically(tween(180)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(bannerShape)
                .background(if (colors.isDark) Color(0xB31A1E28) else Color(0xB3F7F4EC))
                .border(width = 1.dp, color = colors.cardBorder, shape = bannerShape)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                color = colors.labelSecondary,
                fontFamily = pickTextFont(message, fonts.sans, fonts.jp),
                fontSize = 12.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            BannerActionChip(
                label = "Đã hiểu",
                accent = false,
                onClick = onDismiss,
                isReducedMotion = isReducedMotion,
            )
        }
    }
}

@Composable
private fun BannerActionChip(
    label: String,
    accent: Boolean,
    onClick: () -> Unit,
    isReducedMotion: Boolean,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val chipShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.Weight) }
    val interaction = remember { MutableInteractionSource() }
    val motion = if (isReducedMotion) Modifier else Modifier.couiTouchMotion(interactionSource = interaction)
    val highlight = if (isReducedMotion) null else {
        val scope = rememberCoroutineScope()
        remember(scope) { InteractiveHighlight(scope) }
    }
    Box(
        modifier = Modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .then(highlight?.gestureModifier ?: Modifier)
            .then(motion)
            .clip(chipShape)
            .background(if (accent) colors.primary.copy(alpha = 0.18f) else colors.secondaryButton)
            .then(highlight?.drawModifier ?: Modifier)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (accent) colors.accentInk else colors.labelSecondary,
            fontFamily = fonts.sans,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}
