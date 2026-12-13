package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos

/** A periodic phase for draw/layer reads, parked while the effect is inactive. */
@Composable
internal fun rememberMotionPhase(active: Boolean, periodSeconds: Float, maxFps: Int? = null): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active, periodSeconds, maxFps) {
        if (!active) return@LaunchedEffect
        val minFrameNanos = maxFps?.let { 1_000_000_000L / it } ?: 0L
        val maxStepSeconds = if (maxFps == null) 0.05f else 0.10f
        var lastFrame = withFrameNanos { it }
        while (true) {
            withFrameNanos { frame ->
                // Allow for displays whose refresh period is slightly shorter than nominal.
                if (frame - lastFrame + 500_000L < minFrameNanos) return@withFrameNanos
                val elapsed = ((frame - lastFrame) / 1_000_000_000f).coerceIn(0f, maxStepSeconds)
                lastFrame = frame
                phase.floatValue = (phase.floatValue + elapsed / periodSeconds) % 1f
            }
        }
    }
    return phase
}
