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
}
