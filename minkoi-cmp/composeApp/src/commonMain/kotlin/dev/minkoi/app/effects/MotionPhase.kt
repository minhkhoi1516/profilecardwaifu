package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CompletableDeferred

/** One observer of an existing animation. Never schedules a frame or wakes a parked layer. */
internal class MotionFrameWindow {
    val samples = FloatArray(384)
    var count = 0
        private set
    var total = 0f
        private set
    private var started = 0L
    private var last = 0L
    private var pending: CompletableDeferred<Unit>? = null

    suspend fun collect() {
        val done = CompletableDeferred<Unit>()
        count = 0
        total = 0f
        last = Long.MIN_VALUE
        pending = done
        try {
            done.await()
        } finally {
            if (pending === done) pending = null
        }
    }

    fun onFrame(now: Long) {
        val done = pending ?: return
        if (last == Long.MIN_VALUE) {
            started = now
        } else if (now > last) {
            val sample = ((now - last) / 1_000_000f).coerceIn(0.1f, 250f)
            samples[count++] = sample
            total += sample
            if (count == samples.size || (count >= 4 && now - started >= 1_350_000_000L)) {
                pending = null
                done.complete(Unit)
            }
        }
        last = now
    }
}

/** A periodic phase for draw/layer reads, parked while the effect is inactive. */
@Composable
internal fun rememberMotionPhase(active: Boolean, periodSeconds: Float, observer: MotionFrameWindow? = null): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active, periodSeconds, observer) {
        if (!active) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        while (true) {
            withFrameNanos { frame ->
                val elapsed = ((frame - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrame = frame
                phase.floatValue = (phase.floatValue + elapsed / periodSeconds) % 1f
                observer?.onFrame(frame)
            }
        }
    }
    return phase
}
