package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.minkoi.app.bridge.AudioReactivityStore
import kotlin.math.PI
import kotlin.math.sin

private class MiniEqAnimState {
    var phase: Float = 0f
}

/**
 * Live 12-bar mini equalizer (`#audio-visualizer-bars`) with zero UI-tree recompositions
 * and LTPO idle-parking (0 wakeups when paused).
 */
@Composable
fun LiveMiniEqBars(
    accentColor: Color,
    isPlaying: Boolean,
    reactivityStore: AudioReactivityStore,
    isDocumentHidden: () -> Boolean = { false },
    modifier: Modifier = Modifier,
) {
    val anim = remember { MiniEqAnimState() }
    val drawTick = remember { mutableLongStateOf(0L) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestAccentColor by rememberUpdatedState(accentColor)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)
    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    LaunchedEffect(isPlaying, reactivityStore, visibilityEpoch) {
        if (!latestIsPlaying || latestIsDocumentHidden()) {
            drawTick.longValue += 1L
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (!latestIsPlaying || latestIsDocumentHidden()) {
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                    anim.phase = (anim.phase + dt * (2f * PI.toFloat() / 1.5f)) % (2f * PI.toFloat())
                    drawTick.longValue = now
                }
                lastNanos = now
            }
        }
    }

    Canvas(
        modifier = modifier
            .width(62.dp)
            .height(14.dp)
            .graphicsLayer(),
    ) {
        val _t = drawTick.longValue
        val _audio = reactivityStore.frameTick
        val playing = latestIsPlaying
        val color = latestAccentColor
        val bands = reactivityStore.bands48

        val bars = 12
        val gap = size.width / bars
        val barW = (gap * 0.50f).coerceAtLeast(1.8f)

        var hasFft = false
        if (playing) {
            for (i in bands.indices) {
                val band = bands[i]
                if (band.isFinite() && band > 0.02f) {
                    hasFft = true
                    break
                }
            }
        }

        val alpha = if (playing) 0.92f else 0.58f
        val barColor = color.copy(alpha = alpha)
        val corner = CornerRadius(barW / 2f, barW / 2f)

        for (i in 0 until bars) {
            val rawB = bands[(i * 3 + 2).coerceIn(0, 47)]
            val b = if (rawB.isFinite()) rawB else 0f
            val frac = when {
                hasFft -> (0.18f + b * 0.85f).coerceIn(0.18f, 1f)
                playing -> 0.24f + 0.72f * (0.5f + 0.5f * sin(anim.phase * 2f + i * 0.75f))
                else -> 0.28f + 0.14f * ((i * 2) % 3)
            }
            val barH = (size.height * frac).coerceAtLeast(3f)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * gap, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = corner,
            )
        }
    }
}
