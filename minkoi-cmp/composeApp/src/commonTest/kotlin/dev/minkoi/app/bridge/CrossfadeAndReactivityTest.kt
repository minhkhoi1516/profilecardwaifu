package dev.minkoi.app.bridge

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrossfadeAndReactivityTest {
    @Test
    fun rapid_skip_invalidates_prior_crossfade_and_sleep_fade_generations() {
        val gate = FadeGenerationGate()
        assertFalse(gate.isCurrent(0L))

        val crossfadeToken1 = gate.beginFade()
        assertTrue(gate.isCurrent(crossfadeToken1))

        // Rapid track skip (< 480ms) invalidates the earlier crossfade callback token.
        val crossfadeToken2 = gate.beginFade()
        assertFalse(gate.isCurrent(crossfadeToken1))
        assertTrue(gate.isCurrent(crossfadeToken2))
        assertTrue(crossfadeToken2 > crossfadeToken1)

        // Starting a 5s sleep fade-out invalidates any prior crossfade token.
        val sleepFadeToken = gate.beginFade()
        assertFalse(gate.isCurrent(crossfadeToken1))
        assertFalse(gate.isCurrent(crossfadeToken2))
        assertTrue(gate.isCurrent(sleepFadeToken))
        assertTrue(sleepFadeToken > crossfadeToken2)

        // Cancelling active fade (skip / cancel Sleep Timer / play) invalidates all fade tokens.
        val cancelledGen = gate.cancelAll()
        assertFalse(gate.isCurrent(crossfadeToken1))
        assertFalse(gate.isCurrent(crossfadeToken2))
        assertFalse(gate.isCurrent(sleepFadeToken))
        assertFalse(gate.isCurrent(cancelledGen))
        assertTrue(cancelledGen > sleepFadeToken)

        // Starting a new fade after cancelAll issues a valid higher token.
        val nextFadeToken = gate.beginFade()
        assertTrue(gate.isCurrent(nextFadeToken))
        assertFalse(gate.isCurrent(sleepFadeToken))
    }

    @Test
    fun audio_reactivity_store_parks_cleanly_for_ltpo_when_paused_and_settled() {
        val store = AudioReactivityStore()
        assertFalse(store.isPlaying)
        assertEquals(0f, store.sceneOpacity)
        assertTrue(store.shouldParkForLtpo())

        // Playing keeps LTPO active even before sceneOpacity rises.
        store.isPlaying = true
        store.sceneOpacity = 0f
        assertFalse(store.shouldParkForLtpo())

        // Paused while still visibly settling must NOT park yet.
        store.isPlaying = false
        store.sceneOpacity = 0.25f
        assertFalse(store.shouldParkForLtpo())

        // Boundary at exact 0.005f does not park yet; strictly below 0.005f parks.
        store.sceneOpacity = 0.005f
        assertFalse(store.shouldParkForLtpo())

        store.sceneOpacity = 0.0049f
        assertTrue(store.shouldParkForLtpo())
    }

    @Test
    fun audio_reactivity_store_reset_to_idle_zeroes_arrays_and_energies_cleanly() {
        val store = AudioReactivityStore()
        store.frameTick = 144L
        store.isPlaying = true
        store.sceneOpacity = 0.92f
        store.bass = 0.8f
        store.mid = 0.65f
        store.treble = 0.5f
        store.envelope = 0.75f
        store.onset = 0.4f
        store.kick = 0.9f
        for (i in store.bands48.indices) store.bands48[i] = (i + 1) / 48f
        for (i in store.wave64.indices) store.wave64[i] = ((i % 16) - 8) / 8f

        store.resetToIdle()

        assertFalse(store.isPlaying)
        assertEquals(0f, store.sceneOpacity)
        assertEquals(0f, store.bass)
        assertEquals(0f, store.mid)
        assertEquals(0f, store.treble)
        assertEquals(0f, store.envelope)
        assertEquals(0f, store.onset)
        assertEquals(0f, store.kick)
        assertEquals(0L, store.frameTick)
        assertEquals(48, store.bands48.size)
        assertEquals(64, store.wave64.size)
        assertTrue(store.bands48.all { it == 0f })
        assertTrue(store.wave64.all { it == 0f })
        assertTrue(store.shouldParkForLtpo())
    }

    @Test
    fun audio_reactivity_engine_clamps_dt_and_decays_to_ltpo_park() {
        val store = AudioReactivityStore()
        val engine = AudioReactivityEngine()

        // First call establishes timestamp; verify dt clamping bounds [0.002f, 0.05f].
        assertEquals(1f / 60f, engine.computeClampedDt(1000.0), 0.0001f)
        // Sub-1ms burst (e.g. 1000Hz / duplicate RAF) clamps to 0.002f.
        assertEquals(0.002f, engine.computeClampedDt(1000.5), 0.0001f)
        // 120Hz frame (~8.333ms) passes through accurately.
        assertEquals(0.008333f, engine.computeClampedDt(1008.833), 0.0002f)
        // Huge stall (500ms) clamps to 0.05f.
        assertEquals(0.05f, engine.computeClampedDt(1508.833), 0.0001f)

        // Feed an active audio frame and verify non-zero reactivity & frameTick advance.
        val freq = IntArray(1024) { idx -> if (idx in 2..40) 220 else 120 }
        val pcm = FloatArray(2048) { idx -> if ((idx / 16) % 2 == 0) 0.12f else -0.12f }
        engine.sampleFrame(
            store = store,
            nowMs = 1525.5,
            isPlaying = true,
            sampleRate = 48000f,
            freqBytes = freq,
            timeDomain = pcm,
        )
        assertTrue(store.isPlaying)
        assertTrue(store.frameTick > 0L)
        assertTrue(store.bass > 0f)
        assertTrue(store.envelope > 0f)
        assertTrue(store.sceneOpacity > 0f)
        assertFalse(store.shouldParkForLtpo())

        // Pause and decay until LTPO parking activates.
        var t = 1525.5
        repeat(60) {
            t += 50.0
            engine.sampleDecay(store = store, nowMs = t)
        }
        assertTrue(store.shouldParkForLtpo())
        assertEquals(0f, store.sceneOpacity)
        assertEquals(0f, store.onset)
        assertEquals(0f, store.kick)

        // Once settled and parked for LTPO, subsequent idle ticks must not advance frameTick.
        val parkedTick = store.frameTick
        assertTrue(parkedTick > 1L)
        engine.sampleDecay(store = store, nowMs = t + 50.0)
        assertEquals(parkedTick, store.frameTick)
    }

    @Test
    fun discord_id_guard_is_dormant_unless_exact_18_digits() {
        assertFalse(isValidDiscordUserId(""))
        assertFalse(isValidDiscordUserId("   "))
        assertFalse(isValidDiscordUserId("12345678901234567"))
        assertFalse(isValidDiscordUserId("1234567890123456789"))
        assertFalse(isValidDiscordUserId("12345678901234567a"))
        assertTrue(isValidDiscordUserId("123456789012345678"))
    }

    @Test
    fun external_playback_event_gate_suppresses_crossfade_and_track_swap_transients() {
        val gate = ExternalPlaybackEventGate()

        // Idle state: external OS play/pause/seek events pass through.
        assertTrue(gate.shouldEmitPlayingChange(true))
        assertTrue(gate.shouldEmitPlayingChange(false))
        assertTrue(gate.shouldEmitSeeked(42.5))
        assertFalse(gate.shouldEmitSeeked(Double.NaN))
        assertFalse(gate.shouldEmitSeeked(-1.0))

        // During intentional track source swap: suppress all transient play/pause/seeked events.
        gate.isSwitchingTrack = true
        assertFalse(gate.shouldEmitPlayingChange(true))
        assertFalse(gate.shouldEmitPlayingChange(false))
        assertFalse(gate.shouldEmitSeeked(0.0))
        gate.isSwitchingTrack = false

        // During outgoing crossfade window: suppress outgoing pause & seeked, keep play allowed.
        gate.isCrossfading = true
        assertFalse(gate.shouldEmitPlayingChange(false))
        assertFalse(gate.shouldEmitSeeked(120.0))
        assertTrue(gate.shouldEmitPlayingChange(true))
        gate.isCrossfading = false

        assertTrue(gate.shouldEmitPlayingChange(false))
        assertTrue(gate.shouldEmitSeeked(15.0))
    }

    @Test
    fun packed_116_float_frame_drives_macro_bands_and_pre_compression_reactivity_scaling() {
        fun run(reactivity: Float): AudioReactivityStore {
            val store = AudioReactivityStore()
            val engine = AudioReactivityEngine()
            val packed = FloatArray(116)
            // [0..47] raw band squared-energy sums, kept below the compression ceiling so the
            // pre-compression reactivity factor stays observable after AGC.
            for (i in 0..47) packed[i] = 0.00002f + i * 0.0000005f
            // [48..50] raw macro frequency band energies (already sqrt'd amplitudes)
            packed[48] = 0.02f
            packed[49] = 0.008f
            packed[50] = 0.0015f
            // [51..114] 64 raw un-gained decimated PCM wave bin averages
            for (j in 0..63) packed[51 + j] = if (j % 2 == 0) 0.02f else -0.02f
            // [115] raw PCM RMS (just above the audible gate)
            packed[115] = 0.0008f
            repeat(45) { engine.samplePackedFrame(packed, 1f / 60f, reactivity, store) }
            return store
        }

        val low = run(0.45f)
        val high = run(1.45f)

        // Zero NaN / infinities anywhere in the packed pipeline.
        assertFalse(high.bands48.any { !it.isFinite() }, "bands48 must stay finite")
        assertFalse(high.wave64.any { !it.isFinite() }, "wave64 must stay finite")
        assertTrue(high.envelope.isFinite() && high.bass.isFinite() && high.mid.isFinite() && high.treble.isFinite())

        // Higher pre-compression reactivity must scale levels monotonically upward.
        assertTrue(high.envelope > low.envelope, "1.45 reactivity envelope ${high.envelope} must exceed 0.45 ${low.envelope}")
        assertTrue(
            high.bands48.sum() > low.bands48.sum(),
            "1.45 reactivity band sum must exceed 0.45 band sum",
        )
        assertTrue(high.bass >= low.bass, "Higher reactivity must not lower macro bass")
        assertTrue(high.bass > 0f && high.mid > 0f && high.treble > 0f)

        // Slots [48..50] must drive the macro bass/mid/treble fields accurately.
        assertTrue(low.bass > low.mid, "rawBass slot 48 (6.0) must dominate rawMid slot 49 (1.5)")
        assertTrue(low.mid > low.treble, "rawMid slot 49 (1.5) must dominate rawTreble slot 50 (0.4)")
    }

    @Test
    fun delayed_band_history_is_time_matched_across_60hz_and_240hz_and_clears_on_reset() {
        fun measure(hz: Int): Pair<Float, Float> {
            val store = AudioReactivityStore()
            val engine = AudioReactivityEngine()
            val stepMs = 1000.0 / hz
            val packed = FloatArray(116)

            for (i in 0..47) packed[i] = 0f
            packed[1] = 4_000f
            packed[48] = 5f
            packed[49] = 0.5f
            packed[50] = 0.2f
            packed[115] = 0.12f

            repeat((120.0 / stepMs).toInt()) {
                engine.samplePackedFrame(packed, (stepMs / 1000.0).toFloat(), 1f, store)
            }
            packed.fill(0f)
            repeat((60.0 / stepMs).toInt()) {
                engine.samplePackedFrame(packed, (stepMs / 1000.0).toFloat(), 1f, store)
            }
            return store.bands48[1] to store.delayed(1, 0.030f)
        }

        val (current60, delayed60) = measure(60)
        val (current240, delayed240) = measure(240)

        // 30ms ago was still loud, so the delayed tap must sit above the decayed current level.
        assertTrue(delayed60 > current60, "60Hz delayed $delayed60 must trail above current $current60")
        assertTrue(delayed240 > current240, "240Hz delayed $delayed240 must trail above current $current240")

        // Both step rates must resolve the same 30ms lookback within a tight tolerance.
        assertTrue(
            abs(delayed60 - delayed240) < 0.15f,
            "60Hz (${delayed60}) and 240Hz (${delayed240}) delayed taps must agree",
        )
        assertTrue(
            abs(current60 - current240) < 0.15f,
            "60Hz (${current60}) and 240Hz (${current240}) current levels must agree",
        )

        // Out-of-range delay/band requests are safe.
        val store = AudioReactivityStore()
        assertEquals(0f, store.delayed(0, 0.030f))
        assertEquals(0f, store.delayed(-1, 0.030f))
        assertEquals(0f, store.delayed(48, 0.030f))
        assertEquals(0f, store.delayed(0, -1f))
        assertEquals(0f, store.delayed(0, Float.NaN))

        val populated = AudioReactivityStore()
        val engine = AudioReactivityEngine()
        val packed = FloatArray(116) { if (it == 3) 900f else 0f }
        packed[115] = 0.1f
        repeat(20) { engine.samplePackedFrame(packed, 1f / 60f, 1f, populated) }
        assertTrue(populated.delayed(3, 0.030f) > 0f, "History must expose a delayed band after frames were sampled")

        // resetToIdle clears the entire delayed history ring buffer.
        populated.resetToIdle()
        assertEquals(0f, populated.delayed(3, 0.030f))
    }

    @Test
    fun audio_runtime_status_defaults_to_idle_and_resets_cleanly() {
        val store = AudioReactivityStore()
        assertEquals(AudioRuntimeStatus.IDLE, store.audioStatus)

        store.audioStatus = AudioRuntimeStatus.BUFFERING
        assertEquals(AudioRuntimeStatus.BUFFERING, store.audioStatus)
        store.audioStatus = AudioRuntimeStatus.PLAYING
        assertEquals(AudioRuntimeStatus.PLAYING, store.audioStatus)
        store.audioStatus = AudioRuntimeStatus.SUSPENDED
        assertEquals(AudioRuntimeStatus.SUSPENDED, store.audioStatus)

        store.resetToIdle()
        assertEquals(AudioRuntimeStatus.IDLE, store.audioStatus)

        // Full enum surface required by the draw/caption read path.
        assertEquals(4, AudioRuntimeStatus.entries.size)
    }

    @Test
    fun font_pack_exposes_jp_loaded_stage_flag() {
        val stage1 = MinkoiFontPack()
        assertFalse(stage1.isJpLoaded)

        val stage2 = stage1.copy(isJpLoaded = true)
        assertTrue(stage2.isJpLoaded)
    }
}

private fun abs(value: Float): Float = if (value < 0f) -value else value
