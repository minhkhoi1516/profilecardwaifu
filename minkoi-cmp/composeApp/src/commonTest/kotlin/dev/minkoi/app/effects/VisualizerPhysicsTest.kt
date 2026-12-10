package dev.minkoi.app.effects

import dev.minkoi.app.bridge.AudioReactivityEngine
import dev.minkoi.app.bridge.AudioReactivityStore
import dev.minkoi.app.data.ChibiOpticalMetrics
import dev.minkoi.app.data.MinkoiCatalog
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VisualizerPhysicsTest {

    @Test
    fun visualizer_physics_settles_and_parks_for_ltpo_when_paused() {
        val store = AudioReactivityStore()
        val engine = AudioReactivityEngine()
        val physics = VisualizerPhysicsState()

        // Feed active playback frames via AudioReactivityEngine so all bands/waveforms excite physics.
        val freq = IntArray(1024) { idx -> if (idx in 2..64) 225 else 130 }
        val pcm = FloatArray(2048) { idx -> if ((idx / 20) % 2 == 0) 0.18f else -0.18f }
        var nowMs = 1000.0
        repeat(24) {
            nowMs += 1000.0 / 60.0
            engine.sampleFrame(
                store = store,
                nowMs = nowMs,
                isPlaying = true,
                sampleRate = 48000f,
                freqBytes = freq,
                timeDomain = pcm,
            )
            val keepRunning = physics.step(
                dtSec = 1f / 60f,
                store = store,
                styleId = "crown",
                intensity = 1f,
                reactivity = 1f,
            )
            assertTrue(keepRunning, "Physics loop must stay active while playing")
        }

        assertTrue(store.isPlaying)
        assertTrue(physics.sceneOpacity > 0.7f, "Expected sceneOpacity > 0.7, got ${physics.sceneOpacity}")
        assertTrue(physics.motionEnergy > 0.05f, "Expected active motionEnergy, got ${physics.motionEnergy}")

        // Pause playback and let AudioReactivityEngine + VisualizerPhysicsState decay smoothly.
        var keptRunningOnFirstPause = false
        var parked = false
        for (frame in 1..240) {
            nowMs += 1000.0 / 60.0
            engine.sampleDecay(store = store, nowMs = nowMs, isPlaying = false)
            val keepRunning = physics.step(
                dtSec = 1f / 60f,
                store = store,
                styleId = "crown",
                intensity = 1f,
                reactivity = 1f,
            )
            if (frame == 1) {
                keptRunningOnFirstPause = keepRunning
            }
            if (!keepRunning) {
                parked = true
                break
            }
        }

        assertTrue(keptRunningOnFirstPause, "Must smoothly fade out instead of abruptly snapping on frame 1 of pause")
        assertTrue(parked, "Physics must converge and return false for LTPO idle-parking")
        assertTrue(store.shouldParkForLtpo(), "AudioReactivityStore should be parked for LTPO")
        assertEquals(0f, physics.sceneOpacity)
        assertEquals(0f, physics.motionEnergy)
        assertEquals(0f, physics.orbitVelocity)
        assertTrue(physics.positions.all { it == 0f })
        assertTrue(physics.crownPos.all { it == 0f })
        assertTrue(physics.mangaPos.all { it == 0f })
        assertTrue(physics.peaks.all { it == 0f })

        // Changing visualizer style while paused wakes physics briefly for smooth crossfade, then re-parks.
        var wokeForStyleSwitch = false
        var reParked = false
        for (frame in 1..120) {
            val keepRunning = physics.step(
                dtSec = 1f / 60f,
                store = store,
                styleId = "halo",
                intensity = 1f,
                reactivity = 1f,
            )
            if (frame == 1) wokeForStyleSwitch = keepRunning
            if (!keepRunning) {
                reParked = true
                break
            }
        }
        assertTrue(wokeForStyleSwitch, "Style change while paused should morph smoothly")
        assertTrue(reParked, "Physics should re-park cleanly once style crossfade finishes")
        assertEquals(1f, physics.weights[1], 0.001f)
        assertEquals(0f, physics.weights[0], 0.001f)
    }

    @Test
    fun visualizer_physics_stays_finite_under_240hz_and_tab_spike_dt() {
        // Verify dt normalization bounds [0.002f, 0.05f].
        assertEquals(0.002f, VisualizerPhysicsState.normalizeDtSec(0.0005f), 0.00001f)
        assertEquals(1f / 240f, VisualizerPhysicsState.normalizeDtSec(1f / 240f), 0.00005f)
        assertEquals(1f / 60f, VisualizerPhysicsState.normalizeDtSec(1f / 60f), 0.00005f)
        assertEquals(0.05f, VisualizerPhysicsState.normalizeDtSec(2.5f), 0.00001f)
        assertEquals(0.05f, VisualizerPhysicsState.normalizeDtSec(Float.POSITIVE_INFINITY), 0.00001f)
        assertEquals(0.002f, VisualizerPhysicsState.normalizeDtSec(Float.NEGATIVE_INFINITY), 0.00001f)
        assertEquals(1f / 60f, VisualizerPhysicsState.normalizeDtSec(Float.NaN), 0.00005f)

        // Verify intensity (0.55..1.40) and reactivity (0.45..1.45) clamping.
        assertEquals(0.55f, VisualizerPhysicsState.clampIntensity(0.10f), 0.0001f)
        assertEquals(1.40f, VisualizerPhysicsState.clampIntensity(3.00f), 0.0001f)
        assertEquals(1.00f, VisualizerPhysicsState.clampIntensity(Float.NaN), 0.0001f)
        assertEquals(0.45f, VisualizerPhysicsState.clampReactivity(0.10f), 0.0001f)
        assertEquals(1.45f, VisualizerPhysicsState.clampReactivity(3.00f), 0.0001f)
        assertEquals(1.00f, VisualizerPhysicsState.clampReactivity(Float.NaN), 0.0001f)

        val store = AudioReactivityStore().apply {
            isPlaying = true
            sceneOpacity = 1f
            bass = 1.15f
            mid = 1.05f
            treble = 0.95f
            envelope = 1.10f
            onset = 1.0f
            kick = 1.0f
            for (i in bands48.indices) bands48[i] = 1.1f
            for (i in wave64.indices) wave64[i] = if (i % 2 == 0) 1f else -1f
        }
        val physics = VisualizerPhysicsState()

        // 240Hz stress run with extreme out-of-range intensity/reactivity + intermittent tab spikes.
        repeat(240) { i ->
            val dt = when {
                i == 60 -> 4.5f // 4.5s tab freeze spike
                i == 120 -> Float.NaN
                i == 180 -> 0.0001f // sub-ms duplicate callback
                else -> 1f / 240f
            }
            val intensityIn = if (i < 120) 5.0f else 0.05f
            val reactivityIn = if (i < 120) 5.0f else 0.05f
            assertTrue(physics.step(dt, store, "kinetic", intensityIn, reactivityIn))
        }

        // Let smoothed intensity/reactivity settle toward lower clamped bounds.
        repeat(120) {
            physics.step(1f / 60f, store, "kinetic", 0.05f, 0.05f)
        }
        assertTrue(physics.visualIntensity in 0.55f..1.40f, "visualIntensity out of bounds: ${physics.visualIntensity}")
        assertTrue(physics.visualReactivity in 0.45f..1.45f, "visualReactivity out of bounds: ${physics.visualReactivity}")
        assertEquals(0.55f, physics.visualIntensity, 0.02f)
        assertEquals(0.45f, physics.visualReactivity, 0.02f)

        // Corrupted NaN store inputs must not poison oscillator arrays.
        store.bass = Float.NaN
        store.envelope = Float.NaN
        store.bands48[0] = Float.NaN
        store.wave64[0] = Float.NaN
        assertTrue(physics.step(1f / 60f, store, "kinetic", 1f, 1f))

        assertTrue(physics.sceneOpacity.isFinite() && physics.sceneOpacity in 0f..1f)
        assertTrue(physics.orbitPhase.isFinite())
        assertTrue(physics.orbitVelocity.isFinite() && physics.orbitVelocity in 0f..0.68f)
        assertTrue(physics.gradientClock.isFinite())
        assertTrue(physics.motionEnergy.isFinite())
        assertTrue(physics.positions.all { it.isFinite() && it in -0.02f..1.25f })
        assertTrue(physics.velocities.all { it.isFinite() })
        assertTrue(physics.crownPos.all { it.isFinite() && it in -0.02f..1.25f })
        assertTrue(physics.mangaPos.all { it.isFinite() })
        assertTrue(physics.macro.all { it.isFinite() })
        assertTrue(physics.peaks.all { it.isFinite() })
        assertTrue(physics.weights.all { it.isFinite() && it in 0f..1f })
    }

    @Test
    fun visualizer_style_weights_morph_smoothly_across_all_4_modes() {
        assertEquals(
            listOf("crown", "halo", "manga", "kinetic"),
            MINKOI_VIZ_STYLES.map { it.id },
        )

        val store = AudioReactivityStore().apply {
            isPlaying = true
            sceneOpacity = 1f
            envelope = 0.5f
        }
        val physics = VisualizerPhysicsState()
        assertEquals(1f, physics.weights[0], 0.0001f)
        assertEquals(0f, physics.weights[1], 0.0001f)
        assertEquals(0f, physics.weights[2], 0.0001f)
        assertEquals(0f, physics.weights[3], 0.0001f)

        val modeOrder = listOf("halo" to 1, "manga" to 2, "kinetic" to 3, "crown" to 0)
        var prevIdx = 0
        for ((modeId, targetIdx) in modeOrder) {
            // After 3 frames (50ms), old and new weights are smoothly blending (neither snapped nor stuck).
            repeat(3) {
                physics.step(1f / 60f, store, modeId, 1f, 1f)
            }
            val midNew = physics.weights[targetIdx]
            val midOld = physics.weights[prevIdx]
            assertTrue(midNew in 0.20f..0.80f, "Expected smooth ramp-up for $modeId, got $midNew")
            assertTrue(midOld in 0.20f..0.80f, "Expected smooth ramp-down from idx=$prevIdx, got $midOld")
            assertEquals(1f, physics.weights.sum(), 0.01f)

            // After 60 more frames (1s), target mode converges cleanly above 0.99 and others settle below 0.005.
            repeat(60) {
                physics.step(1f / 60f, store, modeId, 1f, 1f)
            }
            for (i in 0..3) {
                if (i == targetIdx) {
                    assertTrue(physics.weights[i] > 0.99f, "Mode $modeId weight[${i}] should dominate, got ${physics.weights[i]}")
                } else {
                    assertFalse(physics.weights[i] > 0.005f, "Other mode weight[${i}] should decay below 0.005, got ${physics.weights[i]}")
                    assertTrue(abs(physics.weights[i]) <= 0.005f)
                }
            }
            prevIdx = targetIdx
        }
    }

    @Test
    fun step_response_stays_bounded_at_max_reactivity_without_double_multiplying_bands() {
        fun runStep(reactivity: Float): VisualizerPhysicsState {
            val store = AudioReactivityStore()
            val engine = AudioReactivityEngine()
            val physics = VisualizerPhysicsState()
            val packed = FloatArray(116)
            for (i in 0..47) packed[i] = 0.00002f + i * 0.0000005f
            packed[48] = 0.02f
            packed[49] = 0.008f
            packed[50] = 0.0015f
            for (j in 0..63) packed[51 + j] = if (j % 2 == 0) 0.02f else -0.02f
            packed[115] = 0.0008f
            repeat(90) {
                engine.samplePackedFrame(packed, 1f / 60f, reactivity, store)
                physics.step(
                    dtSec = 1f / 60f,
                    store = store,
                    styleId = "crown",
                    intensity = 1f,
                    reactivity = reactivity,
                )
            }
            return physics
        }

        val low = runStep(0.45f)
        val high = runStep(1.45f)

        // Bounded, finite spring positions: the pre-compression sensitivity is applied ONCE inside
        // the engine, so `step()` must never multiply `bands48` by `reactivity` again (which would
        // roughly square the response at 1.45 and blow past the 1.15 band ceiling).
        assertTrue(high.positions.all { it.isFinite() }, "Spring positions must stay finite")
        assertTrue(high.crownPos.all { it.isFinite() }, "Crown positions must stay finite")
        assertTrue(high.mangaPos.all { it.isFinite() }, "Manga positions must stay finite")
        assertTrue(high.peaks.all { it.isFinite() }, "Peaks must stay finite")

        val highPeak = high.positions.maxOrNull() ?: 0f
        val lowPeak = low.positions.maxOrNull() ?: 0f
        assertTrue(highPeak in 0f..2.2f, "Max-reactivity peak $highPeak must stay bounded (no double multiply)")
        assertTrue(lowPeak in 0f..2.2f, "Low-reactivity peak $lowPeak must stay bounded")

        // Higher reactivity may raise the response, but never by the squared factor a double
        // multiply would produce (1.45^2 / 0.45^2 = 10.4x).
        if (lowPeak > 0.0001f) {
            val ratio = highPeak / lowPeak
            assertTrue(
                ratio <= 3.2f,
                "Reactivity 1.45 vs 0.45 peak ratio $ratio must stay sub-squared (no double multiply)",
            )
        }
    }

    @Test
    fun timestamped_delayed_band_is_exposed_for_wave_propagation() {
        val store = AudioReactivityStore()
        val engine = AudioReactivityEngine()
        val physics = VisualizerPhysicsState()

        val packed = FloatArray(116)
        for (i in 0..47) packed[i] = 0.00002f
        packed[48] = 0.02f
        packed[115] = 0.0008f

        repeat(60) {
            engine.samplePackedFrame(packed, 1f / 60f, 1f, store)
            physics.step(1f / 60f, store, "crown", 1f, 1f)
        }
        assertTrue(
            physics.delayedMotion.isFinite(),
            "Delayed motivation readout must stay finite",
        )
        assertTrue(
            physics.delayedMotion >= 0f,
            "Delayed motivation readout must be non-negative, got ${physics.delayedMotion}",
        )

        // After silence + LTPO park, the delayed tap must settle back to zero.
        repeat(120) {
            engine.sampleDecay(store, 0.0, isPlaying = false)
            physics.step(1f / 60f, store, "crown", 1f, 1f)
        }
        assertTrue(
            physics.delayedMotion < 0.01f,
            "Delayed motivation must decay to zero when parked, got ${physics.delayedMotion}",
        )
    }

    @Test
    fun chibi_optical_metrics_are_calibrated_per_persona() {
        assertEquals(ChibiOpticalMetrics(182f, -8f), MinkoiCatalog.chibiOpticalMetrics("sakuramiku"))
        assertEquals(ChibiOpticalMetrics(167f, -6f), MinkoiCatalog.chibiOpticalMetrics("nakanomiku"))
        assertEquals(ChibiOpticalMetrics(150f, 0f), MinkoiCatalog.chibiOpticalMetrics("hinako"))
        assertEquals(ChibiOpticalMetrics(150f, 0f), MinkoiCatalog.chibiOpticalMetrics("kaoruko"))
        // Default personas fall back to the compact 148/2 calibration.
        for (key in listOf("alya", "mahiru", "shinobu", "umi", "unknown-persona")) {
            assertEquals(ChibiOpticalMetrics(148f, 2f), MinkoiCatalog.chibiOpticalMetrics(key))
        }
    }
}

