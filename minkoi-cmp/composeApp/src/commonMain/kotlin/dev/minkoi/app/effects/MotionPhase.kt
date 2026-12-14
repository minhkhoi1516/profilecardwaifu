package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos

/** A periodic phase for draw/layer reads, parked while the effect is inactive. */
@Composable
internal fun rememberMotionPhase(active: Boolean, periodSeconds: Float): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active, periodSeconds) {
        if (!active) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        while (true) {
            withFrameNanos { frame ->
                val elapsed = ((frame - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrame = frame
                phase.floatValue = (phase.floatValue + elapsed / periodSeconds) % 1f
            }
        }
    }
    return phase
}
