package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.bridge.AudioReactivityStore
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.bridge.MinkoiMediaBridge
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import dev.minkoi.app.miuix.AnchorBoundsPx
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

@Immutable
data class VisualizerStyleOption(
    val id: String,
    val name: String,
    val note: String,
)

val MINKOI_VIZ_STYLES: List<VisualizerStyleOption> = listOf(
    VisualizerStyleOption("crown", "Aurora Crown", "Vòm đàn hồi"),
    VisualizerStyleOption("halo", "Spectral Halo", "Năng lượng 360°"),
    VisualizerStyleOption("manga", "Manga Soundwave", "Sóng âm mềm"),
    VisualizerStyleOption("kinetic", "Kinetic Orbit", "Quỹ đạo quán tính"),
)

/** Number of lowest bands averaged for the timestamped trailing wave propagation accent. */
private const val DELAYED_TRAIL_BANDS = 8

/** Time-matched lookback for the trailing accent (`AudioReactivityStore.delayed`). */
private const val DELAYED_TRAIL_SEC = 0.03f

internal fun normalizeVisualizerStyleId(styleId: String): String = when (styleId) {
    "crown", "dual" -> "crown"
    "halo", "crescent" -> "halo"
    "manga", "eq" -> "manga"
    "kinetic", "orbit" -> "kinetic"
    else -> "crown"
}

private fun analyticSpringStep(
    pos: FloatArray,
    vel: FloatArray,
    tgt: FloatArray,
    dt: Float,
    omega: Float,
    damping: Float,
) {
    val z = damping.coerceIn(0.55f, 0.98f)
    val w = omega * sqrt(1f - z * z)
    val e = exp(-z * omega * dt)
    val c = cos(w * dt)
    val s = sin(w * dt) / w.coerceAtLeast(0.001f)
    for (i in pos.indices) {
        val x = pos[i] - tgt[i]
        val v = vel[i]
        pos[i] = tgt[i] + e * (x * c + (v + z * omega * x) * s)
        vel[i] = e * (v * c - (z * omega * v + omega * omega * x) * s)
        if (abs(pos[i] - tgt[i]) < 0.0001f && abs(vel[i]) < 0.001f) {
            pos[i] = tgt[i]
            vel[i] = 0f
        }
    }
}

/**
 * Pure Kotlin analytic harmonic-oscillator state for the 4-mode MINKOI 5.5 soundstage visualizer.
 *
 * - Frame-rate independent from 60Hz to 240Hz+ with `dt` clamped to `[0.002f, 0.05f]`.
 * - Smooth exponential crossfade weights across `crown`, `halo`, `manga`, and `kinetic`.
 * - Clamps intensity to `0.55f..1.40f` and reactivity to `0.45f..1.45f`.
 * - Converges cleanly to `false` once paused & settled so VSync loops can idle-park for LTPO.
 */
internal class VisualizerPhysicsState {
    val positions = FloatArray(48)
    val velocities = FloatArray(48)
    val targets = FloatArray(48)
    val crownPos = FloatArray(44)
    val crownVel = FloatArray(44)
    val crownTgt = FloatArray(44)
    val mangaPos = FloatArray(16)
    val mangaVel = FloatArray(16)
    val mangaTgt = FloatArray(16)
    val macro = FloatArray(3)
    val macroVel = FloatArray(3)
    val macroTgt = FloatArray(3)
    val peaks = FloatArray(48)
    val peakHold = FloatArray(48)
    val weights = FloatArray(4).apply { this[0] = 1f }

    var visualIntensity: Float = 1f
        private set
    var visualReactivity: Float = 1f

    /**
     * Timestamped ~30ms-delayed average of the lowest bands (`AudioReactivityStore.delayed`), used
     * for the trailing wave-propagation accent. Time-matched, so 60Hz and 240Hz agree.
     */
    var delayedMotion: Float = 0f
        private set
    var sceneOpacity: Float = 0f
        private set
    var motionEnergy: Float = 0f
        private set
    var orbitPhase: Float = 0f
        private set
    var orbitVelocity: Float = 0f
        private set
    var gradientClock: Float = 0f
        private set
    var midEnergy: Float = 0f
        private set
    var trebleEnergy: Float = 0f
        private set
    var haloRotCw: Float = 0f
        private set
    var haloRotCcw: Float = 360f
        private set
    var ripplePhase: Float = 0f
        private set
    var chibiBobPhase: Float = 0f
        private set
    var chibiBobY: Float = 0f
        private set

    private var damping: Float = 0.85f
    private var waveGain: Float = 1f
    var waveDisplayGain: Float = 1f
        private set

    fun snapStyle(styleId: String) {
        val idx = styleIndex(styleId)
        for (i in weights.indices) {
            weights[i] = if (i == idx) 1f else 0f
        }
    }

    fun snapControls(intensity: Float, reactivity: Float) {
        visualIntensity = clampIntensity(intensity)
        visualReactivity = clampReactivity(reactivity)
    }

    fun isParkedFor(styleId: String, intensity: Float, reactivity: Float): Boolean {
        val idx = styleIndex(styleId)
        val safeIntensity = clampIntensity(intensity)
        val safeReactivity = clampReactivity(reactivity)
        return sceneOpacity < PARK_EPSILON &&
            motionEnergy < PARK_EPSILON &&
            orbitVelocity < PARK_EPSILON &&
            abs(chibiBobY) < 0.02f &&
            weightsSettled(idx) &&
            abs(visualIntensity - safeIntensity) < 0.002f &&
            abs(visualReactivity - safeReactivity) < 0.002f
    }

    fun step(
        dtSec: Float,
        store: AudioReactivityStore,
        styleId: String,
        intensity: Float,
        reactivity: Float,
    ): Boolean {
        val dt = normalizeDtSec(dtSec)
        val safeIntensity = clampIntensity(intensity)
        val safeReactivity = clampReactivity(reactivity)
        val selectedIdx = styleIndex(styleId)

        visualIntensity += (safeIntensity - visualIntensity) * (1f - exp(-dt / 0.12f))
        visualReactivity += (safeReactivity - visualReactivity) * (1f - exp(-dt / 0.12f))

        for (i in weights.indices) {
            val tgt = if (i == selectedIdx) 1f else 0f
            weights[i] += (tgt - weights[i]) * (1f - exp(-dt / 0.085f))
        }

        val playing = store.isPlaying
        val envRaw = finiteOrZero(store.envelope)
        val bassRaw = finiteOrZero(store.bass)
        val midRaw = finiteOrZero(store.mid)
        val trebleRaw = finiteOrZero(store.treble)
        val hasSignal = playing && (
            envRaw > 0.002f ||
                bassRaw > 0.002f ||
                midRaw > 0.002f ||
                trebleRaw > 0.002f ||
                hasAnyBandEnergy(store.bands48)
            )
        val live = playing && hasSignal

        // Timestamped trailing accent: sample the lowest bands ~30ms in the past so the wave
        // propagation trail is frame-rate independent (60Hz and 240Hz resolve the same lookback).
        var delayedSum = 0f
        var delayedSamples = 0
        for (band in 0 until DELAYED_TRAIL_BANDS) {
            val sample = store.delayed(band, DELAYED_TRAIL_SEC)
            if (sample.isFinite()) {
                delayedSum += sample
                delayedSamples += 1
            }
        }
        delayedMotion = if (live && delayedSamples > 0) {
            (delayedSum / delayedSamples).coerceIn(0f, 1.15f)
        } else {
            0f
        }

        val energy = if (live) envRaw.coerceIn(0f, 1.2f) else 0f
        val bass = if (live) bassRaw.coerceIn(0f, 1.2f) else 0f
        val mid = if (live) midRaw.coerceIn(0f, 1.2f) else 0f
        val treble = if (live) trebleRaw.coerceIn(0f, 1.2f) else 0f
        val onset = if (live) finiteOrZero(store.onset).coerceIn(0f, 1f) else 0f
        val kick = if (live) finiteOrZero(store.kick).coerceIn(0f, 1f) else 0f

        midEnergy += (mid - midEnergy) * (1f - exp(-dt / 0.09f))
        trebleEnergy += (treble - trebleEnergy) * (1f - exp(-dt / 0.09f))
        damping += ((0.94f - energy * 0.18f) - damping) * (1f - exp(-dt / 0.30f))

        val targetOpacity = if (live) 1f else 0f
        val fadeTau = if (live) 0.10f else 0.25f
        sceneOpacity += (targetOpacity - sceneOpacity) * (1f - exp(-dt / fadeTau))

        // 1. 48 logarithmic spectrum springs
        // `reactivity` sensitivity is already applied pre-compression inside AudioReactivityEngine,
        // so band levels must NOT be multiplied by `visualReactivity` again here.
        for (i in 0 until 48) {
            targets[i] = if (live) {
                finiteOrZero(store.bands48[i]).coerceIn(0f, 1.15f)
            } else {
                0f
            }
            if (live && onset > 0f) {
                velocities[i] += onset * (0.45f + (1f - i / 47f) * kick) * visualReactivity * 2.2f
            }
        }
        analyticSpringStep(positions, velocities, targets, dt, 17f + energy * 7f, damping)

        // 2. 44 Aurora Crown springs
        for (i in 0 until 44) {
            val dist = abs(i - 21.5f) / 21.5f
            val bandIdx = (((1f - dist) * 29f).roundToInt() + 5).coerceIn(0, 47)
            val dx = cos((0.91f + (i / 43f) * 1.18f) * PI.toFloat())
            crownTgt[i] = targets[bandIdx].coerceIn(0f, 1.15f)
            if (live && onset > 0f) {
                crownVel[i] += onset * (0.55f + abs(dx) * kick) * visualReactivity * 2.4f
            }
        }
        analyticSpringStep(
            crownPos,
            crownVel,
            crownTgt,
            dt,
            15f + energy * 7f,
            (damping - 0.06f).coerceIn(0.55f, 0.96f),
        )

        // 3. 16 Manga Soundwave springs
        var wavePower = 0f
        for (i in 0 until 16) {
            val j = ((i / 15f) * 63f).roundToInt().coerceIn(0, 63)
            val filtered = if (live) {
                val curW = finiteOrZero(store.wave64[j])
                val prevW = finiteOrZero(store.wave64[(j - 1).coerceAtLeast(0)])
                val nextW = finiteOrZero(store.wave64[(j + 1).coerceAtMost(63)])
                val avgW = curW * 0.5f + (prevW + nextW) * 0.25f
                avgW + (curW - avgW) * treble * 0.24f
            } else {
                0f
            }
            mangaTgt[i] = filtered
            wavePower += filtered * filtered
        }
        val wantedGain = if (live) min(3.4f, 0.28f / sqrt(wavePower / 16f).coerceAtLeast(0.08f)) else 1f
        waveGain += (wantedGain - waveGain) * (1f - exp(-dt / 0.20f))
        for (i in 0 until 16) {
            mangaTgt[i] = (mangaTgt[i] * waveGain).coerceIn(-0.95f, 0.95f)
            if (live && onset > 0f) {
                mangaVel[i] += onset * sign(mangaTgt[i]) * 1.5f * visualReactivity
            }
        }
        analyticSpringStep(mangaPos, mangaVel, mangaTgt, dt, 22f + mid * 10f, 0.84f)
        var filteredWavePower = 0f
        for (i in 0 until 16) filteredWavePower += mangaPos[i] * mangaPos[i]
        val displayGain = if (live) {
            (0.42f / sqrt(filteredWavePower / 16f).coerceAtLeast(0.02f)).coerceIn(1f, 6f)
        } else {
            1f
        }
        waveDisplayGain += (displayGain - waveDisplayGain) * (1f - exp(-dt / 0.18f))

        // 4. Macro bass / impulse / envelope springs
        macroTgt[0] = (bass * 0.60f + energy * 0.40f).coerceIn(0f, 1.10f)
        macroTgt[1] = 0f
        macroTgt[2] = energy.coerceIn(0f, 1.10f)
        if (live && onset > 0f) {
            macroVel[1] += (onset * 1.2f + kick * 2.6f) * visualReactivity
            orbitVelocity = min(0.68f, orbitVelocity + (onset * 0.14f + kick * 0.24f) * visualReactivity)
        }
        analyticSpringStep(macro, macroVel, macroTgt, dt, 13f, 0.78f)

        // 5. Clamping, peak hold markers, and total motion energy
        var maxEnergy = 0f
        for (i in 0 until 48) {
            positions[i] = positions[i].coerceIn(-0.02f, 1.25f)
            maxEnergy = maxOf(maxEnergy, abs(positions[i]), abs(velocities[i]) * 0.03f)
            if (positions[i] >= peaks[i]) {
                peaks[i] = positions[i]
                peakHold[i] = 0.09f
            } else if (peakHold[i] > 0f) {
                peakHold[i] -= dt
            } else {
                peaks[i] = (peaks[i] - dt * 0.75f).coerceAtLeast(positions[i]).coerceAtLeast(0f)
            }
            maxEnergy = maxOf(maxEnergy, peaks[i])
        }
        for (i in 0 until 44) {
            crownPos[i] = crownPos[i].coerceIn(-0.02f, 1.25f)
            maxEnergy = maxOf(maxEnergy, abs(crownPos[i]), abs(crownVel[i]) * 0.03f)
        }
        for (i in 0 until 16) {
            maxEnergy = maxOf(maxEnergy, abs(mangaPos[i]), abs(mangaVel[i]) * 0.03f)
        }
        for (i in 0 until 3) {
            maxEnergy = maxOf(maxEnergy, abs(macro[i]), abs(macroVel[i]) * 0.03f)
        }
        motionEnergy = maxEnergy

        // 6. Momentum-driven orbit, gradient clock, halos, ripples & chibi bob
        val eqVel = if (live) energy * 0.26f + 0.06f else 0f
        val drag = exp(-1.6f * dt)
        orbitPhase = (orbitPhase + eqVel * dt + (orbitVelocity - eqVel) * (1f - drag) / 1.6f) % TAU
        orbitVelocity = (eqVel + (orbitVelocity - eqVel) * drag).coerceIn(0f, 0.68f)
        if (playing) {
            gradientClock += dt * (0.10f + energy * 0.42f) + onset * 0.20f
            haloRotCw = (haloRotCw + dt * (360f / 20f)) % 360f
            haloRotCcw = (haloRotCcw - dt * (360f / 26f) + 360f) % 360f
            ripplePhase = (ripplePhase + dt / 3f) % 1f
            chibiBobPhase = (chibiBobPhase + dt * (TAU / 5.2f)) % TAU
            chibiBobY = -2.5f * sin(chibiBobPhase)
        } else {
            chibiBobY *= exp(-dt / 0.18f)
        }

        if (playing) return true

        val paramsSettled = abs(visualIntensity - safeIntensity) < 0.002f &&
            abs(visualReactivity - safeReactivity) < 0.002f
        val settled = sceneOpacity < PARK_EPSILON &&
            motionEnergy < PARK_EPSILON &&
            orbitVelocity < PARK_EPSILON &&
            abs(chibiBobY) < 0.02f &&
            weightsSettled(selectedIdx) &&
            paramsSettled

        if (settled) {
            snapToRest(selectedIdx, safeIntensity, safeReactivity)
            return false
        }
        return true
    }

    private fun weightsSettled(selectedIdx: Int): Boolean {
        for (i in weights.indices) {
            val target = if (i == selectedIdx) 1f else 0f
            if (abs(weights[i] - target) >= PARK_EPSILON) return false
        }
        return true
    }

    private fun snapToRest(selectedIdx: Int, clampedIntensity: Float, clampedReactivity: Float) {
        positions.fill(0f)
        velocities.fill(0f)
        targets.fill(0f)
        crownPos.fill(0f)
        crownVel.fill(0f)
        crownTgt.fill(0f)
        mangaPos.fill(0f)
        mangaVel.fill(0f)
        mangaTgt.fill(0f)
        macro.fill(0f)
        macroVel.fill(0f)
        macroTgt.fill(0f)
        peaks.fill(0f)
        peakHold.fill(0f)
        sceneOpacity = 0f
        motionEnergy = 0f
        orbitVelocity = 0f
        midEnergy = 0f
        trebleEnergy = 0f
        chibiBobY = 0f
        visualIntensity = clampedIntensity
        visualReactivity = clampedReactivity
        for (i in weights.indices) {
            weights[i] = if (i == selectedIdx) 1f else 0f
        }
    }

    private fun finiteOrZero(value: Float): Float = if (value.isFinite()) value else 0f

    private fun hasAnyBandEnergy(bands48: FloatArray): Boolean {
        for (i in bands48.indices) {
            val v = bands48[i]
            if (v.isFinite() && v > 0.002f) return true
        }
        return false
    }

    companion object {
        private const val TAU = 2f * PI.toFloat()
        private const val PARK_EPSILON = 0.005f
        const val MIN_DT_SEC = 0.002f
        const val MAX_DT_SEC = 0.05f
        const val MIN_INTENSITY = 0.55f
        const val MAX_INTENSITY = 1.40f
        const val MIN_REACTIVITY = 0.45f
        const val MAX_REACTIVITY = 1.45f

        fun normalizeDtSec(dtSec: Float): Float =
            if (dtSec.isNaN()) 1f / 60f else dtSec.coerceIn(MIN_DT_SEC, MAX_DT_SEC)

        fun clampIntensity(intensity: Float): Float =
            (if (intensity.isFinite()) intensity else 1f).coerceIn(MIN_INTENSITY, MAX_INTENSITY)

        fun clampReactivity(reactivity: Float): Float =
            (if (reactivity.isFinite()) reactivity else 1f).coerceIn(MIN_REACTIVITY, MAX_REACTIVITY)

        fun styleIndex(styleId: String): Int = when (normalizeVisualizerStyleId(styleId)) {
            "crown" -> 0
            "halo" -> 1
            "manga" -> 2
            "kinetic" -> 3
            else -> 0
        }
    }
}

// Angles and band assignments depend only on the design, never on FFT data or density.
private object CrownGeometry {
    val starts = floatArrayOf(0.91f, 1.30f, 1.78f)
    val ends = floatArrayOf(1.22f, 1.70f, 2.09f)
    val counts = intArrayOf(14, 16, 14)
    val x = FloatArray(44)
    val y = FloatArray(44)
    val tip = FloatArray(44)

    init {
        var index = 0
        for (s in counts.indices) {
            val n = counts[s]
            for (i in 0 until n) {
                val angle = (starts[s] + (ends[s] - starts[s]) * (i + 0.5f) / n) * PI.toFloat()
                x[index] = cos(angle)
                y[index] = sin(angle)
                tip[index++] = abs((i + 0.5f) / n - 0.5f) * 2f
            }
        }
    }
}

private object HaloGeometry {
    private fun angle(i: Int) = -PI.toFloat() / 2f + (i / 64f) * 2f * PI.toFloat()
    val x = FloatArray(64) { cos(angle(it)) }
    val y = FloatArray(64) { sin(angle(it)) }
    private val starts = intArrayOf(5, 16, 5, 20)
    private val ends = intArrayOf(27, 37, 24, 43)
    val bands = IntArray(64) { i ->
        val q = i / 16
        (starts[q] + ((ends[q] - starts[q]) * (i % 16) / 15f).roundToInt()).coerceIn(0, 47)
    }
}

private class VisualizerDrawScratch {
    var scrolledPast = false
    val waveXs = FloatArray(16)
    val waveYs = FloatArray(16)
    val echoYs = FloatArray(16)
    val mainPath = Path()
    val echoPath = Path()
}

private class AnchorReportCache {
    var stageBounds: AnchorBoundsPx? = null
    var buttonBounds: AnchorBoundsPx? = null
}

private fun buildSmoothWavePath(path: Path, xArr: FloatArray, yArr: FloatArray) {
    path.reset()
    path.moveTo(xArr[0], yArr[0])
    for (i in 0 until xArr.size - 1) {
        val p = (i - 1).coerceAtLeast(0)
        val n = (i + 2).coerceAtMost(xArr.size - 1)
        path.cubicTo(
            xArr[i] + (xArr[i + 1] - xArr[p]) / 6f,
            yArr[i] + (yArr[i + 1] - yArr[p]) / 6f,
            xArr[i + 1] - (xArr[n] - xArr[i]) / 6f,
            yArr[i + 1] - (yArr[n] - yArr[i]) / 6f,
            xArr[i + 1],
            yArr[i + 1],
        )
    }
}

@Composable
private fun SlidersGlyphIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(13.dp)) {
        val w = size.width
        val h = size.height
        val stroke = (w * 0.11f).coerceAtLeast(1.2f)
        val knobR = (w * 0.13f).coerceAtLeast(1.5f)
        val ys = floatArrayOf(h * 0.22f, h * 0.50f, h * 0.78f)
        val knobs = floatArrayOf(w * 0.34f, w * 0.68f, w * 0.42f)
        for (i in 0..2) {
            val y = ys[i]
            val kx = knobs[i]
            drawLine(
                color = tint,
                start = Offset(w * 0.08f, y),
                end = Offset(w * 0.92f, y),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = tint,
                radius = knobR,
                center = Offset(kx, y),
            )
        }
    }
}

/**
 * MINKOI 5.5 Soundstage Visualizer + Chibi Stage (`js/visualizer.js`):
 * - 4 smooth-crossfading modes (`Aurora Crown`, `Spectral Halo`, `Manga Soundwave`, `Kinetic Orbit`).
 * - Single VSync `withFrameNanos` loop with `dt.coerceIn(0.002f, 0.05f)` and clean LTPO idle-parking
 *   once `!isPlaying && reactivityStore.shouldParkForLtpo()` and physics settle (or document hidden).
 * - Zero Compose UI-tree recompositions during audio playback (`Canvas` & `graphicsLayer` read-only).
 * - `FilterQuality.High` avatar artwork, `PointerIcon.Hand` avatar cycle click zone, and root anchor reporting.
 */
@Composable
fun AvatarVisualizerStage(
    avatarBitmap: ImageBitmap?,
    accentColor: Color,
    accentSecondary: Color,
    isDark: Boolean,
    isPlaying: Boolean,
    visualizerStyle: String,
    vizIntensity: Float,
    vizReactivity: Float,
    reactivityStore: AudioReactivityStore,
    mediaBridge: MinkoiMediaBridge,
    stageBackdrop: Backdrop,
    isMobile: Boolean,
    onAvatarClick: () -> Unit,
    onOpenVisualizerMenu: () -> Unit,
    onStagePositioned: (AnchorBoundsPx) -> Unit,
    onVizButtonPositioned: (AnchorBoundsPx) -> Unit,
    isVisible: Boolean = true,
    modifier: Modifier = Modifier,
    personaKey: String = "",
    haloRayCount: Int = 64,
    isReducedMotion: Boolean = false,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts

    val physics = remember {
        VisualizerPhysicsState().apply {
            snapStyle(visualizerStyle)
            snapControls(vizIntensity, vizReactivity)
        }
    }
    val scratch = remember(isMobile) { VisualizerDrawScratch() }
    val anchorCache = remember { AnchorReportCache() }
    val drawTick = remember { mutableLongStateOf(0L) }

    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestVizStyle by rememberUpdatedState(visualizerStyle)
    val latestVizIntensity by rememberUpdatedState(vizIntensity)
    val latestVizReactivity by rememberUpdatedState(vizReactivity)
    val latestAccentColor by rememberUpdatedState(accentColor)
    val latestAccentSecondary by rememberUpdatedState(accentSecondary)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestMediaBridge by rememberUpdatedState(mediaBridge)
    val latestOnStagePositioned by rememberUpdatedState(onStagePositioned)
    val latestOnVizButtonPositioned by rememberUpdatedState(onVizButtonPositioned)
    val latestIsVisible by rememberUpdatedState(isVisible)

    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    LaunchedEffect(
        scratch,
        isPlaying,
        isVisible,
        visualizerStyle,
        vizIntensity,
        vizReactivity,
        reactivityStore,
        visibilityEpoch,
    ) {
        if (!latestIsVisible || latestMediaBridge.isDocumentHidden()) return@LaunchedEffect
        if (!latestIsPlaying &&
            reactivityStore.shouldParkForLtpo() &&
            physics.isParkedFor(latestVizStyle, latestVizIntensity, latestVizReactivity)
        ) {
            return@LaunchedEffect
        }

        var lastNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (!latestIsVisible || latestMediaBridge.isDocumentHidden()) {
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                val dt = if (lastNanos != 0L) {
                    ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                } else {
                    1f / 60f
                }
                lastNanos = now

                latestMediaBridge.sampleAudioReactivityInto(
                    store = reactivityStore,
                    nowMs = now / 1_000_000.0,
                    reactivity = latestVizReactivity,
                )
                val physicsActive = physics.step(
                    dtSec = dt,
                    store = reactivityStore,
                    styleId = latestVizStyle,
                    intensity = latestVizIntensity,
                    reactivity = latestVizReactivity,
                )
                // Keep the shared FFT and spring phases current while the stage is offscreen.
                if (!scratch.scrolledPast) drawTick.longValue = now

                if (!latestIsPlaying && reactivityStore.shouldParkForLtpo() && !physicsActive) {
                    keepRunning = false
                }
            }
        }
    }

    val normalizedStyle = remember(visualizerStyle) { normalizeVisualizerStyleId(visualizerStyle) }
    val vizName = remember(normalizedStyle) {
        MINKOI_VIZ_STYLES.firstOrNull { it.id == normalizedStyle }?.name?.uppercase() ?: "AURORA CROWN"
    }
    // Legacy `.avatar-zone` is `min(100%, 280px)` on BOTH desktop and mobile
    // (`style-responsive.css:174-179`).
    val stageSize = 280.dp
    // Per-persona chibi optical calibration (`MinkoiCatalog.chibiOpticalMetrics`).
    val chibiMetrics = remember(personaKey) {
        if (personaKey.isBlank()) null else MinkoiCatalog.chibiOpticalMetrics(personaKey)
    }
    val chibiSize = when {
        chibiMetrics != null -> chibiMetrics.heightDp.dp
        isMobile -> 140.dp
        else -> 148.dp
    }

    Box(
        modifier = modifier
            .width(stageSize)
            .height(stageSize)
            .onGloballyPositioned { coords ->
                if (isMobile) {
                    // Mobile uses a sheet, not positioned popovers. Allow an extra quarter
                    // stage for overflow and elastic motion before suspending redraws.
                    val bottom = coords.localToRoot(Offset(0f, coords.size.height.toFloat())).y
                    val past = bottom < -coords.size.height * 0.25f
                    if (scratch.scrolledPast && !past) {
                        // Playback may have parked while hidden, with no next frame pending.
                        drawTick.longValue += 1L
                    }
                    scratch.scrolledPast = past
                    return@onGloballyPositioned
                }
                val rect = coords.boundsInRoot()
                val bounds = AnchorBoundsPx(rect.left, rect.top, rect.right, rect.bottom)
                if (bounds.width > 0f && bounds.height > 0f && anchorCache.stageBounds != bounds) {
                    anchorCache.stageBounds = bounds
                    latestOnStagePositioned(bounds)
                }
            }
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = null,
                indication = null,
                role = Role.Button,
                onClick = onAvatarClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().graphicsLayer()) {
            val _t = drawTick.longValue
            val _audio = reactivityStore.frameTick
            val dark = latestIsDark
            val primary = latestAccentColor
            val secondary = latestAccentSecondary
            val cx = size.width / 2f
            val cy = size.height * 0.45f
            val discR = 58.dp.toPx()

            // A. Soft radial studio spotlight bloom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (dark) Color.White.copy(alpha = 0.09f) else primary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.48f,
                ),
                radius = size.minDimension * 0.48f,
                center = Offset(cx, cy),
            )

            // B. 3 Pulsing Ethereal `.ripple-ground` Waves
            val rippleAlphaMul = if (latestIsPlaying) 0.78f else 0.34f
            for (rIdx in 0..2) {
                val rippleCol = when (rIdx) {
                    0 -> primary
                    1 -> secondary
                    else -> Color(0xFF818CF8)
                }
                val p = (physics.ripplePhase + rIdx / 3f) % 1f
                val eased = 1f - (1f - p).pow(3)
                val rad = discR * (0.94f + eased * 0.46f)
                val a = (1f - p) * rippleAlphaMul
                if (a > 0.01f) {
                    drawCircle(
                        color = rippleCol.copy(alpha = a),
                        radius = rad,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }

            // C. Audio-Reactive Accent Halo Aura behind Pedestal Disc
            val bassPulse = physics.macro[0].coerceIn(0f, 1.2f)
            val envEnergy = physics.macro[2].coerceIn(0f, 1.2f)
            val auraRadius = discR * (1.38f + bassPulse * 0.38f)
            val auraAlpha = (0.18f + envEnergy * 0.42f).coerceIn(0.14f, 0.62f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = auraAlpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = auraRadius,
                ),
                radius = auraRadius,
                center = Offset(cx, cy),
            )

            // D. Pedestal Disc (Obsidian Glass in Dark, Alabaster Ceramic in Light)
            val pRad = discR * (1f + bassPulse * 0.045f)
            val discBrush = if (dark) {
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x18FFFFFF),
                        0.65f to Color(0xF0121626),
                        1.0f to Color(0xFA080A12),
                    ),
                    center = Offset(cx, cy - pRad * 0.22f),
                    radius = pRad * 1.15f,
                )
            } else {
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFFFFFF),
                        0.65f to Color(0xFFEDF2F7),
                        1.0f to Color(0xFFE2E8F0),
                    ),
                    center = Offset(cx, cy - pRad * 0.25f),
                    radius = pRad * 1.15f,
                )
            }
            drawCircle(brush = discBrush, radius = pRad, center = Offset(cx, cy))
            drawCircle(
                color = primary.copy(alpha = if (dark) 0.85f else 0.72f),
                radius = pRad + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // E. Dual Counter-Rotating Celestial Halos (`122dp` & `134dp`)
            rotate(physics.haloRotCw, pivot = Offset(cx, cy)) {
                drawArc(
                    color = primary.copy(alpha = 0.38f),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(cx - 61.dp.toPx(), cy - 61.dp.toPx()),
                    size = Size(122.dp.toPx(), 122.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(physics.haloRotCcw, pivot = Offset(cx, cy)) {
                drawArc(
                    color = secondary.copy(alpha = 0.46f),
                    startAngle = 35f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(cx - 67.dp.toPx(), cy - 67.dp.toPx()),
                    size = Size(134.dp.toPx(), 134.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // F. Expressive 4-Mode Soundstage Visualizer with smooth crossfade weights
            val primaryViz = if (dark) primary else lerp(primary, Color(0xFF0B1020), 0.30f)
            val secondaryViz = if (dark) secondary else lerp(secondary, Color(0xFF0B1020), 0.30f)
            val highlightViz = lerp(primaryViz, Color.White, if (dark) 0.48f else 0.30f)
            val midStop = (0.5f + sin(physics.gradientClock * 2f * PI.toFloat()) * 0.24f).coerceIn(0.2f, 0.8f)
            val vizBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to highlightViz,
                    (midStop - 0.18f).coerceIn(0.05f, 0.72f) to secondaryViz,
                    midStop to primaryViz,
                    (midStop + 0.18f).coerceIn(0.28f, 0.95f) to secondaryViz,
                    1.0f to highlightViz,
                ),
                start = Offset(cx - 125.dp.toPx(), 0f),
                end = Offset(cx + 125.dp.toPx(), size.height * 0.90f),
            )

            val baseR = 70.dp.toPx()
            val extPx = (if (isMobile) 38.dp else 46.dp).toPx() * physics.visualIntensity
            val sceneAlpha = physics.sceneOpacity.coerceIn(0f, 1f)
            val guideAlpha = (0.24f + sceneAlpha * 0.18f + envEnergy * 0.12f).coerceIn(0.20f, 0.56f)
            val midEnergy = physics.midEnergy
            val trebleEnergy = physics.trebleEnergy

            // Mode 0: Aurora Crown
            val crownW = physics.weights[0]
            if (crownW > 0.005f) {
                val gr = baseR - 2.dp.toPx()
                val segStarts = CrownGeometry.starts
                val segEnds = CrownGeometry.ends

                for (sIdx in 0..2) {
                    val startDeg = segStarts[sIdx] * 180f
                    val sweepDeg = (segEnds[sIdx] - segStarts[sIdx]) * 180f
                    drawArc(
                        color = highlightViz.copy(alpha = guideAlpha * crownW),
                        startAngle = startDeg,
                        sweepAngle = sweepDeg,
                        useCenter = false,
                        topLeft = Offset(cx - gr, cy - gr),
                        size = Size(gr * 2f, gr * 2f),
                        style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                val activeAlpha = sceneAlpha * crownW
                if (activeAlpha > 0.01f) {
                    val opening = (physics.macro[0] * 5.dp.toPx() + physics.macro[1] * 3.dp.toPx())
                        .coerceIn(0f, 9.dp.toPx())
                    for (barIdx in CrownGeometry.x.indices) {
                        val dx = CrownGeometry.x[barIdx]
                        val dy = CrownGeometry.y[barIdx]
                        val tip = CrownGeometry.tip[barIdx]
                        val v = (physics.crownPos[barIdx] * 0.88f +
                            midEnergy * 0.18f + trebleEnergy * tip * 0.12f).coerceAtLeast(0f)
                        val r = baseR + opening * (0.55f + abs(dx) * 0.45f)
                        val maxRoom = (size.minDimension * 0.485f - r).coerceAtLeast(2.dp.toPx())
                        val len = (2.6.dp.toPx() + v * extPx + physics.macro[1] * 5.dp.toPx())
                            .coerceIn(2.4.dp.toPx(), maxRoom)
                        val p0 = Offset(cx + dx * r, cy + dy * r)
                        val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                        drawLine(
                            color = highlightViz.copy(alpha = activeAlpha * (0.12f + envEnergy * 0.16f)),
                            start = p0,
                            end = p1,
                            strokeWidth = 7.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            brush = vizBrush,
                            start = p0,
                            end = p1,
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            alpha = (activeAlpha * (0.66f + v * 0.34f)).coerceIn(0f, 1f),
                        )
                    }
                }
            }

            // Mode 1: Spectral Halo
            val haloW = physics.weights[1]
            if (haloW > 0.005f) {
                val r = baseR + (physics.macro[0] * 4.dp.toPx() + physics.macro[1] * 2.dp.toPx())
                    .coerceIn(0f, 7.dp.toPx())
                drawCircle(
                    color = highlightViz.copy(alpha = guideAlpha * haloW),
                    radius = r - 2.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.1.dp.toPx()),
                )
                val activeAlpha = sceneAlpha * haloW
                if (activeAlpha > 0.01f) {
                    for (i in 0 until 64) {
                        val dx = HaloGeometry.x[i]
                        val dy = HaloGeometry.y[i]
                        val bandIdx = HaloGeometry.bands[i]
                        val v = (physics.positions[bandIdx].coerceAtLeast(0f).pow(1.20f) * 0.96f +
                            trebleEnergy * 0.08f).coerceAtLeast(0f)
                        val maxRoom = (size.minDimension * 0.485f - r).coerceAtLeast(2.dp.toPx())
                        val len = (2.4.dp.toPx() + v * extPx).coerceIn(2.2.dp.toPx(), maxRoom)
                        val p0 = Offset(cx + dx * r, cy + dy * r)
                        val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                        drawLine(
                            color = highlightViz.copy(alpha = activeAlpha * (0.10f + envEnergy * 0.14f)),
                            start = p0,
                            end = p1,
                            strokeWidth = 6.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            brush = vizBrush,
                            start = p0,
                            end = p1,
                            strokeWidth = 2.1.dp.toPx(),
                            cap = StrokeCap.Round,
                            alpha = (activeAlpha * (0.60f + v * 0.40f)).coerceIn(0f, 1f),
                        )
                        if (i % 2 == 0 && physics.peaks[bandIdx] > 0.18f) {
                            val peakR = (r + 3.dp.toPx() + physics.peaks[bandIdx] * extPx * 0.90f)
                                .coerceAtMost(size.minDimension * 0.49f)
                            drawCircle(
                                color = primaryViz.copy(alpha = activeAlpha * 0.62f),
                                radius = 1.4.dp.toPx(),
                                center = Offset(cx + dx * peakR, cy + dy * peakR),
                            )
                        }
                    }
                }
            }

            // Mode 2: Manga Soundwave
            val mangaW = physics.weights[2]
            if (mangaW > 0.005f) {
                val baseline = cy + 72.dp.toPx()
                val waveW = (size.width - 24.dp.toPx()).coerceAtMost(244.dp.toPx())
                val activeAlpha = sceneAlpha * mangaW
                if (activeAlpha > 0.01f) {
                    val amp = (12.dp.toPx() + envEnergy * 30.dp.toPx() + bassPulse * 12.dp.toPx()) *
                        physics.visualIntensity
                    val xs = scratch.waveXs
                    val ys = scratch.waveYs
                    val echoYs = scratch.echoYs
                    val capPx = 28.dp.toPx()
                    for (i in 0 until 16) {
                        val t = i / 15f
                        val taper = 4f * t * (1f - t)
                        val bend = (1f - taper) * (-10.dp.toPx())
                        val center = baseline + bend
                        xs[i] = cx - waveW / 2f + t * waveW
                        val disp = physics.mangaPos[i] * physics.waveDisplayGain * amp * taper
                        ys[i] = center + capPx * tanh(disp / capPx)
                        val eDisp = -physics.mangaPos[(i + 1).coerceAtMost(15)] *
                            physics.waveDisplayGain * amp * 0.52f * taper
                        echoYs[i] = center + 7.dp.toPx() + capPx * tanh(eDisp / capPx)
                    }
                    buildSmoothWavePath(scratch.echoPath, xs, echoYs)
                    buildSmoothWavePath(scratch.mainPath, xs, ys)
                    drawPath(
                        path = scratch.echoPath,
                        color = secondaryViz.copy(alpha = activeAlpha * 0.44f),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawPath(
                        path = scratch.mainPath,
                        color = highlightViz.copy(alpha = activeAlpha * (0.12f + envEnergy * 0.14f)),
                        style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawPath(
                        path = scratch.mainPath,
                        brush = vizBrush,
                        alpha = (activeAlpha * (0.86f + midEnergy * 0.14f)).coerceIn(0f, 1f),
                        style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
                    )
                } else {
                    drawLine(
                        color = highlightViz.copy(alpha = guideAlpha * mangaW),
                        start = Offset(cx - waveW * 0.42f, baseline),
                        end = Offset(cx + waveW * 0.42f, baseline),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Mode 3: Kinetic Orbit
            val kineticW = physics.weights[3]
            if (kineticW > 0.005f) {
                val rx = baseR + 5.dp.toPx() + bassPulse * 3.dp.toPx()
                val ry = baseR * 0.88f + 5.dp.toPx()
                val tilt = -0.22f
                val cosT = cos(tilt)
                val sinT = sin(tilt)
                rotate(tilt * (180f / PI.toFloat()), pivot = Offset(cx, cy)) {
                    drawOval(
                        color = highlightViz.copy(alpha = guideAlpha * kineticW),
                        topLeft = Offset(cx - rx, cy - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = 1.1.dp.toPx()),
                    )
                }
                val activeAlpha = sceneAlpha * kineticW
                if (activeAlpha > 0.01f) {
                    val offsets = floatArrayOf(0f, 2.35f, 4.75f)
                    for (cluster in 0..2) {
                        val ang = physics.orbitPhase + offsets[cluster]
                        val ox = cos(ang)
                        val oy = sin(ang)
                        val nx = cx + cosT * rx * ox - sinT * ry * oy
                        val ny = cy + sinT * rx * ox + cosT * ry * oy
                        drawCircle(
                            color = (if (cluster == 1) secondaryViz else primaryViz)
                                .copy(alpha = (activeAlpha * (0.60f + trebleEnergy * 0.40f)).coerceIn(0f, 1f)),
                            radius = (2.4.dp.toPx() + trebleEnergy * 2.0.dp.toPx()),
                            center = Offset(nx, ny),
                        )
                        for (i in 0 until 7) {
                            val a = ang - 0.30f + i * 0.075f
                            val x = cosT * rx * cos(a) - sinT * ry * sin(a)
                            val y = sinT * rx * cos(a) + cosT * ry * sin(a)
                            val dist = sqrt(x * x + y * y).coerceAtLeast(1f)
                            val dx = x / dist
                            val dy = y / dist
                            val band = (5 + cluster * 9 + i * 2).coerceIn(0, 47)
                            val v = (physics.positions[band] * 0.85f + midEnergy * 0.15f).coerceAtLeast(0f)
                            val len = (2.4.dp.toPx() + v * extPx * 0.95f + physics.macro[1] * 3.dp.toPx())
                                .coerceAtMost(36.dp.toPx())
                            val p0 = Offset(cx + x, cy + y)
                            val p1 = Offset(cx + x + dx * len, cy + y + dy * len)
                            drawLine(
                                color = highlightViz.copy(alpha = activeAlpha * (0.10f + envEnergy * 0.14f)),
                                start = p0,
                                end = p1,
                                strokeWidth = 6.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                brush = vizBrush,
                                start = p0,
                                end = p1,
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                alpha = activeAlpha.coerceIn(0f, 1f),
                            )
                        }
                    }
                }
            }
        }

        // Crisp Anti-Aliased Pop-Out Chibi Portrait (`FilterQuality.High` eliminates staircasing)
        if (avatarBitmap != null) {
            Image(
                bitmap = avatarBitmap,
                contentDescription = "Character Avatar",
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(chibiSize)
                    .offset(y = (-14).dp)
                    .graphicsLayer {
                        val _t = drawTick.longValue
                        translationY = physics.chibiBobY
                    },
            )
        }

        // Online Status Green Dot (`avatar-status-badge`)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 42.dp, y = 26.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF141824) else Color.White)
                .padding(2.5.dp)
                .clip(CircleShape)
                .background(Color(0xFF10B981)),
        )

        // Bottom-Left Mono Caption Pill
        val capShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 2.dp)
                .clip(capShape)
                .background(colors.secondaryButton, capShape)
                .border(0.75.dp, colors.divider, capShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = vizName,
                color = colors.labelSecondary,
                fontFamily = fonts.mono,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.0.sp,
                maxLines = 1,
            )
        }

        // Bottom-Right `Visualizer` Pure AndroidLiquidGlass Button
        LiquidButton(
            onClick = onOpenVisualizerMenu,
            backdrop = stageBackdrop,
            isDark = isDark,
            style = LiquidButtonStyle.Surface,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp)
                .onGloballyPositioned { coords ->
                    if (isMobile) return@onGloballyPositioned
                    val rect = coords.boundsInRoot()
                    val bounds = AnchorBoundsPx(rect.left, rect.top, rect.right, rect.bottom)
                    if (bounds.width > 0f && bounds.height > 0f && anchorCache.buttonBounds != bounds) {
                        anchorCache.buttonBounds = bounds
                        latestOnVizButtonPositioned(bounds)
                    }
                },
        ) {
            SlidersGlyphIcon(tint = colors.labelSecondary)
            Text(
                text = "Visualizer",
                color = colors.labelPrimary,
                fontFamily = fonts.sans,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
