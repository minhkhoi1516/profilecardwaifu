@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import dev.minkoi.app.data.MinkoiCatalog
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class WebMediaBridgeSmokeTest {
    @Test
    fun bridge_dormant_discord_and_lifecycle_smoke_test() {
        val bridge = WebMediaBridge()

        // Dormant Discord ID guard resolves synchronously with null and zero HTTP requests.
        var resolved = false
        var presence: DiscordPresenceState? = DiscordPresenceState("sentinel", isOnline = true)
        val block: suspend () -> DiscordPresenceState? = { bridge.fetchDiscordPresence("") }
        block.startCoroutine(
            object : Continuation<DiscordPresenceState?> {
                override val context = EmptyCoroutineContext

                override fun resumeWith(result: Result<DiscordPresenceState?>) {
                    presence = result.getOrThrow()
                    resolved = true
                }
            },
        )
        assertTrue(resolved)
        assertNull(presence)

        // Rapid track load + fade + cancel cycle does not throw or leave stale ended flags.
        val track2 = MinkoiCatalog.tracks.first { it.id == 2 }
        val track5 = MinkoiCatalog.tracks.first { it.id == 5 }
        val alya = MinkoiCatalog.personaByKey("alya")
        val mahiru = MinkoiCatalog.personaByKey("mahiru")
        val silentWav = "data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA="

        bridge.setVolume(65)
        bridge.setMuted(false)
        bridge.setPlaybackRate(1.0f)
        bridge.setEqGains(listOf(7f, 4f, 0f, 1f, 2f))
        bridge.setEqBandGain(0, 3f)
        bridge.loadTrack(silentWav, autoPlay = false, crossfade = true)
        bridge.loadTrack(silentWav, autoPlay = false, crossfade = true)
        bridge.fadeOutAndPause(5f) {}
        bridge.cancelActiveFade()
        assertFalse(bridge.consumeTrackEnded())

        // Shared-title tracks ("小さな恋のうた (Chiisana Koi no Uta)") must refresh artist/album/artwork.
        bridge.updateMediaSession(track2, alya, isPlaying = false)
        jsReadMediaSessionArtist()?.let { assertEquals(track2.artist, it) }
        bridge.updateMediaSession(track5, mahiru, isPlaying = false)
        jsReadMediaSessionArtist()?.let { assertEquals(track5.artist, it) }

        // Rapid Zen WakeLock toggles + reactivity sampling + clock + storage smoke checks.
        bridge.setZenWakeLock(true)
        bridge.setZenWakeLock(false)
        bridge.setZenWakeLock(true)
        bridge.setZenWakeLock(false)

        val store = AudioReactivityStore()
        bridge.sampleAudioReactivityInto(store, 1000.0)
        assertTrue(store.shouldParkForLtpo())

        bridge.writeStorage("minkoi_smoke_test_key", "ok")
        assertEquals("ok", bridge.readStorage("minkoi_smoke_test_key"))
        assertEquals(8, bridge.getCurrentClockText().length)
        assertFalse(bridge.isActuallyPlaying())
    }
}

private fun jsReadMediaSessionArtist(): String? = js(
    """(() => {
        try {
            if (!('mediaSession' in navigator) || !navigator.mediaSession.metadata) return null;
            return String(navigator.mediaSession.metadata.artist || '');
        } catch (_) { return null; }
    })()""",
)
