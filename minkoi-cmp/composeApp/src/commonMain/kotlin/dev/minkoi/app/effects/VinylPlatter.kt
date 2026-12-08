package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.minkoi.app.bridge.AudioReactivityStore
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp

private class VinylPlatterAnimState {
    var spinDeg: Float = 0f
    var bouncePhase: Float = 0f
    var smoothBass: Float = 0f
}

/**
 * MINKOI 5.5 grooved vinyl platter with audio-reactive pulse and chibi bounce.
 *
 * LTPO idle-parking: `withFrameNanos` runs ONLY while `isPlaying && !isDocumentHidden()`;
 * zero idle wakeups when paused or hidden, and zero Compose tree recompositions per frame.
 */
@Composable
fun VinylPlatter(
    albumBitmap: ImageBitmap?,
    accentColor: Color,
    isDark: Boolean,
    isPlaying: Boolean,
    reactivityStore: AudioReactivityStore,
    isDocumentHidden: () -> Boolean,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val anim = remember { VinylPlatterAnimState() }
    val drawTick = remember { mutableLongStateOf(0L) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestAccentColor by rememberUpdatedState(accentColor)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)

    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    LaunchedEffect(isPlaying, reactivityStore, visibilityEpoch) {
        if (!latestIsPlaying || latestIsDocumentHidden()) {
            anim.smoothBass = 0f
            anim.bouncePhase = 0f
            drawTick.longValue += 1L
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (!latestIsPlaying || latestIsDocumentHidden()) {
                    anim.smoothBass = 0f
                    anim.bouncePhase = 0f
                    drawTick.longValue = now
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                    anim.spinDeg = (anim.spinDeg + dt * (360f / 14f)) % 360f
                    anim.bouncePhase = (anim.bouncePhase + dt * (2f * PI.toFloat() / 0.84f)) % (2f * PI.toFloat())
                    val rawBass = reactivityStore.bass
                    val targetBass = if (rawBass.isFinite()) rawBass.coerceIn(0f, 1.2f) else 0f
                    anim.smoothBass += (targetBass - anim.smoothBass) * (1f - exp(-dt / 0.08f))
                    drawTick.longValue = now
                }
                lastNanos = now
            }
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .graphicsLayer {
                    val _t = drawTick.longValue
                    val _audio = reactivityStore.frameTick
                    val s = 1f + if (latestIsPlaying) anim.smoothBass * 0.045f else 0f
                    scaleX = s
                    scaleY = s
                },
        ) {
            val _t = drawTick.longValue
            val _audio = reactivityStore.frameTick
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val r = this.size.minDimension / 2f
            val accent = latestAccentColor
            val playing = latestIsPlaying
            val bassEnergy = if (playing) anim.smoothBass else 0f

            if (playing) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accent.copy(alpha = 0.34f + bassEnergy * 0.24f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.40f,
                    ),
                    radius = r * 1.40f,
                    center = Offset(cx, cy),
                )
            }

            rotate(anim.spinDeg, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF10121A),
                            0.125f to Color(0xFF212636),
                            0.25f to Color(0xFF10121A),
                            0.375f to Color(0xFF212636),
                            0.50f to Color(0xFF10121A),
                            0.625f to Color(0xFF212636),
                            0.75f to Color(0xFF10121A),
                            0.875f to Color(0xFF212636),
                            1.00f to Color(0xFF10121A),
                        ),
                        center = Offset(cx, cy),
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
                val grooveStep = 3.2.dp.toPx()
                var gr = r * 0.48f
                while (gr < r - 3.dp.toPx()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.045f),
                        radius = gr,
                        center = Offset(cx, cy),
                        style = Stroke(width = 0.7.dp.toPx()),
                    )
                    gr += grooveStep
                }
                drawCircle(
                    color = if (latestIsDark) Color.White.copy(alpha = 0.14f) else Color(0x331E293B),
                    radius = r - 1.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                val labelR = r * 0.40f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF252B3D), Color(0xFF10121A)),
                        center = Offset(cx, cy),
                        radius = labelR,
                    ),
                    radius = labelR,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = labelR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
                val holeR = (r * 0.09f).coerceAtLeast(3.dp.toPx())
                drawCircle(Color(0xFF06070A), radius = holeR, center = Offset(cx, cy))
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = holeR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
        }

        if (albumBitmap != null) {
            Image(
                bitmap = albumBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(size * 1.08f)
                    .offset(y = (-4).dp)
                    .graphicsLayer {
                        val _t = drawTick.longValue
                        val _audio = reactivityStore.frameTick
                        if (latestIsPlaying) {
                            val bounce = -3.5f * (0.5f - 0.5f * cos(anim.bouncePhase))
                            translationY = bounce - anim.smoothBass * 4f
                        } else {
                            translationY = 0f
                        }
                    },
            )
        }
    }
}
