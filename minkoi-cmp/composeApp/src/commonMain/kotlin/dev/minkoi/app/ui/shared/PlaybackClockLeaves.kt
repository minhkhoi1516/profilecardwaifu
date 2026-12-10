package dev.minkoi.app.ui.shared

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.data.MinkoiCatalog
import top.yukonga.miuix.kmp.basic.Text

/** Which side of the seek label pair a [SeekTimeText] renders. */
enum class SeekTimeKind {
    Current,
    Remaining,
    Duration,
}

/** Opacity applied to `.time-display` while the user scrubs or hovers the timeline. */
const val SEEK_TIME_SCRUB_ALPHA = 0.18f

/**
 * Leaf seek timestamp that reads ONLY [PlaybackClockState].
 *
 * When [playbackClock] is `null` it falls back to the values captured in `MinkoiUiState`, so the
 * shells keep working before the clock is wired. While the user scrubs or hovers, the label fades
 * to [SEEK_TIME_SCRUB_ALPHA] (MINKOI 5.5 `.time-display` behaviour).
 */
@Composable
fun SeekTimeText(
    kind: SeekTimeKind,
    fallbackCurrentSec: Double,
    fallbackDurationSec: Double,
    playbackClock: PlaybackClockState?,
    color: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
) {
    val currentSec = playbackClock?.currentTimeSec ?: fallbackCurrentSec
    val clockDurationSec = playbackClock?.durationSec ?: Double.NaN
    val durationSec = if (clockDurationSec.isFinite() && clockDurationSec > 0.0) {
        clockDurationSec
    } else {
        fallbackDurationSec
    }
    val scrubActive = playbackClock?.isScrubbingOrHovering == true
    val text = when (kind) {
        SeekTimeKind.Current -> MinkoiCatalog.formatTimeSec(currentSec)
        SeekTimeKind.Remaining -> {
            val remaining = (durationSec - currentSec).coerceAtLeast(0.0)
            "-${MinkoiCatalog.formatTimeSec(remaining)}"
        }
        SeekTimeKind.Duration -> MinkoiCatalog.formatTimeSec(durationSec)
    }
    Text(
        text = text,
        color = color,
        fontFamily = fontFamily,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        modifier = modifier.graphicsLayer {
            alpha = if (scrubActive) SEEK_TIME_SCRUB_ALPHA else 1f
        },
    )
}

/**
 * Leaf header clock pill body reading ONLY [PlaybackClockState.clockText] (falls back to the
 * shell-provided text when the clock has not been wired yet).
 */
@Composable
fun ClockLabel(
    fallbackClockText: String,
    playbackClock: PlaybackClockState?,
    color: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    modifier: Modifier = Modifier,
) {
    Text(
        text = playbackClock?.clockText ?: fallbackClockText,
        color = color,
        fontFamily = fontFamily,
        fontSize = fontSize,
        fontWeight = fontWeight,
        maxLines = 1,
        modifier = modifier,
    )
}

/**
 * Desktop header clock (icon + `HH:MM:SS` + zone tag) rendered from the isolated leaf clock.
 */
@Composable
fun DesktopClockPill(
    fallbackClockText: String,
    playbackClock: PlaybackClockState?,
    textColor: Color,
    zoneColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    zoneLabel: String = "ICT",
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClockLabel(
            fallbackClockText = fallbackClockText,
            playbackClock = playbackClock,
            color = textColor,
            fontFamily = fontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = zoneLabel,
            color = zoneColor,
            fontFamily = fontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/**
 * Mobile compact clock sub-row (current time on the left, remaining/duration on the right) reading
 * the isolated leaf clock so the shell never recomposes on 1Hz ticks.
 */
@Composable
fun MobileClockSubRow(
    fallbackCurrentSec: Double,
    fallbackDurationSec: Double,
    isRemainingTimeMode: Boolean,
    playbackClock: PlaybackClockState?,
    currentColor: Color,
    secondaryColor: Color,
    fontFamily: FontFamily,
    modifier: Modifier = Modifier,
    currentFontSize: TextUnit = 11.sp,
    secondaryFontSize: TextUnit = 11.sp,
    onToggleRemainingTime: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SeekTimeText(
            kind = SeekTimeKind.Current,
            fallbackCurrentSec = fallbackCurrentSec,
            fallbackDurationSec = fallbackDurationSec,
            playbackClock = playbackClock,
            color = currentColor,
            fontFamily = fontFamily,
            fontSize = currentFontSize,
            fontWeight = FontWeight.Bold,
        )
        SeekTimeText(
            kind = if (isRemainingTimeMode) SeekTimeKind.Remaining else SeekTimeKind.Duration,
            fallbackCurrentSec = fallbackCurrentSec,
            fallbackDurationSec = fallbackDurationSec,
            playbackClock = playbackClock,
            color = secondaryColor,
            fontFamily = fontFamily,
            fontSize = secondaryFontSize,
            fontWeight = FontWeight.Medium,
            modifier = if (onToggleRemainingTime != null) {
                val interaction = remember { MutableInteractionSource() }
                Modifier
                    .pointerHoverIcon(PointerIcon.Hand)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onToggleRemainingTime,
                    )
            } else {
                Modifier
            },
        )
    }
}
