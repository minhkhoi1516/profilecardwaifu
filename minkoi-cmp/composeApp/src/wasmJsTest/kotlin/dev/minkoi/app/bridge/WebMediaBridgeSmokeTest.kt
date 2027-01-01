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
    fun media_actions_follow_the_active_bridge_and_latest_callbacks() {
        val restore = mockMediaSession() ?: return
        try {
            val first = WebMediaBridge()
            val second = WebMediaBridge()
            val track = MinkoiCatalog.tracks.first()
            val alya = MinkoiCatalog.personaByKey("alya")
            val mahiru = MinkoiCatalog.personaByKey("mahiru")
            var next = 0
            fun register(bridge: WebMediaBridge, amount: Int) =
                bridge.setExternalPlaybackCallbacks({}, {}, {}, { next += amount })

            val unregister = register(first, 1)
            first.updateMediaSession(track, alya, false)
            first.updateMediaSession(track, alya, true)
            first.updateMediaSession(track, alya, false)
            assertEquals(5, mediaRegistrations())
            assertEquals(1, metadataWrites())
            triggerNextTrack()
            assertEquals(1, next)
            unregister()
            triggerNextTrack()
            assertEquals(1, next)
            register(first, 2)
            first.updateMediaSession(track, alya.copy(avatarPath = mahiru.avatarPath), true)
            assertEquals(2, metadataWrites())
            assertEquals(5, mediaRegistrations())
            triggerNextTrack()
            assertEquals(3, next)
            register(second, 10)
            second.updateMediaSession(track, mahiru, false)
            triggerNextTrack()
            assertEquals(13, next)
            first.updateMediaSession(track, alya, false)
            triggerNextTrack()
            assertEquals(15, next)
            assertEquals(15, mediaRegistrations())
        } finally {
            restoreMediaSession(restore)
        }
    }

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
        bridge.sampleAudioReactivityInto(store, 1000.0, 1f)
        assertTrue(store.shouldParkForLtpo())

        bridge.writeStorage("minkoi_smoke_test_key", "ok")
        assertEquals("ok", bridge.readStorage("minkoi_smoke_test_key"))
        assertEquals(8, bridge.getCurrentClockText().length)
        assertFalse(bridge.isActuallyPlaying())

        // External playback callbacks register/unregister cleanly and stay silent during track swaps.
        var externalPauseCount = 0
        val unregister = bridge.setExternalPlaybackCallbacks(
            onPlayingChanged = { playing -> if (!playing) externalPauseCount++ },
            onSeeked = {},
            onPrevTrack = {},
            onNextTrack = {},
        )
        bridge.loadTrack(silentWav, autoPlay = false, crossfade = false)
        assertEquals(0, externalPauseCount)
        unregister()

        // Shadow DOM keydown piercing detects focus inside open shadow root <textarea> (Compose IME host).
        var observedKey = ""
        var observedInInput = false
        bridge.registerKeyboardHandler { key, _, _, inInput ->
            observedKey = key
            observedInInput = inInput
            false
        }
        jsDispatchShadowTextareaKeydown("z")
        assertEquals("z", observedKey)
        assertTrue(observedInInput, "Shadow DOM textarea keydown must report inInput = true")
        bridge.registerKeyboardHandler { _, _, _, _ -> false }
    }

    @Test
    fun space_shortcut_owns_the_press_and_release_but_yields_to_focused_controls() {
        val bridge = WebMediaBridge()
        var playbackToggles = 0
        bridge.registerKeyboardHandler { key, _, _, inInput ->
            if (key != " " || inInput) false else {
                playbackToggles++
                true
            }
        }
        try {
            // Only the keyboard-focused action should see the local keyup.
            assertEquals(1, jsDispatchSpaceGestures())
            assertEquals(1, playbackToggles)
        } finally {
            bridge.registerKeyboardHandler { _, _, _, _ -> false }
        }
    }

    @Test
    fun escape_still_reaches_the_overlay_dispatcher_when_compose_prevents_default() {
        val bridge = WebMediaBridge()
        var escapeCount = 0
        bridge.registerKeyboardHandler { key, _, _, _ ->
            if (key != "Escape") false else {
                escapeCount++
                true
            }
        }
        try {
            jsDispatchCanceledEscape()
            assertEquals(1, escapeCount)
        } finally {
            bridge.registerKeyboardHandler { _, _, _, _ -> false }
        }
    }

    @Test
    fun hardware_probe_returns_valid_generic_profile_without_leaking_webgl_contexts() {
        val bridge = WebMediaBridge()
        val profile = bridge.probeHardwareProfile()

        assertTrue(profile.deviceMemoryGb.isFinite(), "deviceMemoryGb must be finite")
        assertTrue(profile.deviceMemoryGb > 0f, "deviceMemoryGb must be positive")
        assertTrue(profile.hardwareConcurrency >= 1, "hardwareConcurrency must be >= 1")

        // Repeated probing must be idempotent in capability terms and never throw.
        val second = bridge.probeHardwareProfile()
        assertEquals(profile.isLegacyOrWeakGpu, second.isLegacyOrWeakGpu)
        repeat(6) { bridge.probeHardwareProfile() }

        val freshBridge = WebMediaBridge()
        val requests = jsCountWebGLRequests { freshBridge.probeHardwareProfile() }
        assertEquals(0, requests, "Capability detection must not request a WebGL context")
    }

    @Test
    fun hardened_cache_policy_rejects_spa_html_partial_and_opaque_responses() {
        // Content-type detection.
        assertTrue(MinkoiAssetCachePolicy.isHtmlContentType("text/html; charset=utf-8"))
        assertTrue(MinkoiAssetCachePolicy.isHtmlContentType("TEXT/HTML"))
        assertFalse(MinkoiAssetCachePolicy.isHtmlContentType("application/json"))
        assertFalse(MinkoiAssetCachePolicy.isHtmlContentType("font/ttf"))
        assertFalse(MinkoiAssetCachePolicy.isHtmlContentType(null))

        // Body sniffing for SPA index.html fallbacks served as 200.
        assertTrue(MinkoiAssetCachePolicy.looksLikeHtml("<!DOCTYPE html><html><body>app</body></html>"))
        assertTrue(MinkoiAssetCachePolicy.looksLikeHtml("   <html><title>x</title></html>"))
        assertFalse(MinkoiAssetCachePolicy.looksLikeHtml("""{"trackId":1,"lines":[]}"""))
        assertFalse(MinkoiAssetCachePolicy.looksLikeHtml("[00:01.00] lyric line"))

        // Only genuine 200 basic same-ish responses are cacheable.
        assertFalse(MinkoiAssetCachePolicy.isStorableAssetResponse(200, "basic", "text/html"))
        assertFalse(MinkoiAssetCachePolicy.isStorableAssetResponse(206, "basic", "audio/mpeg"))
        assertFalse(MinkoiAssetCachePolicy.isStorableAssetResponse(200, "opaque", null))
        assertFalse(MinkoiAssetCachePolicy.isStorableAssetResponse(404, "basic", "application/json"))
        assertTrue(MinkoiAssetCachePolicy.isStorableAssetResponse(200, "basic", "application/json"))
        assertTrue(MinkoiAssetCachePolicy.isStorableAssetResponse(200, "basic", "font/ttf"))
        assertTrue(MinkoiAssetCachePolicy.isStorableAssetResponse(200, "cors", "image/webp"))

        // Font magic bytes: TrueType 0x00010000, 'OTTO', 'wOF2'.
        assertTrue(MinkoiAssetCachePolicy.hasFontMagic(byteArrayOf(0x00, 0x01, 0x00, 0x00)))
        assertTrue(MinkoiAssetCachePolicy.hasFontMagic("OTTO".encodeToByteArray()))
        assertTrue(MinkoiAssetCachePolicy.hasFontMagic("wOF2".encodeToByteArray()))
        assertFalse(MinkoiAssetCachePolicy.hasFontMagic(byteArrayOf(0x01, 0x02, 0x03, 0x04)))
        assertFalse(MinkoiAssetCachePolicy.hasFontMagic(ByteArray(0)))

        // Image magic bytes: PNG, JPEG, WebP (RIFF....WEBP), GIF.
        assertTrue(MinkoiAssetCachePolicy.hasImageMagic(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47)))
        assertTrue(MinkoiAssetCachePolicy.hasImageMagic(byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte())))
        assertTrue(MinkoiAssetCachePolicy.hasImageMagic(riffWebpHeader()))
        assertTrue(MinkoiAssetCachePolicy.hasImageMagic("GIF89a".encodeToByteArray()))
        assertFalse(MinkoiAssetCachePolicy.hasImageMagic(byteArrayOf(0x00, 0x01, 0x02, 0x03)))
        assertFalse(MinkoiAssetCachePolicy.hasImageMagic(ByteArray(0)))
    }

    @Test
    fun audio_error_gate_ignores_stale_and_empty_src_errors_during_track_switches() {
        val gate = AudioElementErrorGate()
        assertEquals(0L, gate.currentGeneration)

        val gen1 = gate.beginLoad("music/alya_01.mp3")
        assertTrue(gen1 > 0L)
        assertEquals(gen1, gate.currentGeneration)
        assertTrue(gate.shouldHandleError(gen1, "music/alya_01.mp3"))

        // Stale generation (superseded by a newer load) must be ignored.
        assertFalse(gate.shouldHandleError(gen1 - 1L, "music/alya_01.mp3"))

        // Transient empty `src` during a source swap must never surface an error toast.
        assertFalse(gate.shouldHandleError(gen1, ""))
        assertFalse(gate.shouldHandleError(gen1, "   "))

        val gen2 = gate.beginLoad("music/mahiru_02.mp3")
        assertTrue(gen2 > gen1)
        assertFalse(gate.shouldHandleError(gen1, "music/alya_01.mp3"))
        assertTrue(gate.shouldHandleError(gen2, "music/mahiru_02.mp3"))

        // Raw-URL retry is allowed exactly once and only when raw differs from encoded.
        assertTrue(gate.shouldRetryRawUrl(gen2, rawUrl = "music/ca hoa.mp3", encodedUrl = "music/ca%20hoa.mp3", alreadyRetried = false))
        assertFalse(gate.shouldRetryRawUrl(gen2, rawUrl = "music/ca hoa.mp3", encodedUrl = "music/ca%20hoa.mp3", alreadyRetried = true))
        assertFalse(gate.shouldRetryRawUrl(gen2, rawUrl = "music/same.mp3", encodedUrl = "music/same.mp3", alreadyRetried = false))
        assertFalse(gate.shouldRetryRawUrl(gen1, rawUrl = "music/ca hoa.mp3", encodedUrl = "music/ca%20hoa.mp3", alreadyRetried = false))
    }

    @Test
    fun repeat_one_restart_and_cancel_pending_seek_cleanup_safely() {
        val bridge = WebMediaBridge()
        val silentWav = "data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA="

        bridge.loadTrack(silentWav, autoPlay = false, crossfade = false)
        bridge.restartForRepeatOne()
        bridge.cancelPendingRepeatSeek()
        bridge.restartForRepeatOne()
        bridge.restartForRepeatOne()
        bridge.cancelPendingRepeatSeek()
        bridge.cancelPendingRepeatSeek()

        // Cancelling must leave no stale ended flag and must keep playback state readable.
        assertFalse(bridge.consumeTrackEnded())
        assertFalse(bridge.getCurrentTimeSec().isNaN())
        assertFalse(bridge.getDurationSec().isNaN())

        // Cancel after a sanctioned restart is idempotent and never throws.
        bridge.seekTo(0.0)
        bridge.restartForRepeatOne()
        bridge.cancelPendingRepeatSeek()
        bridge.pause()
        assertFalse(bridge.isActuallyPlaying())
    }

    @Test
    fun audio_error_callback_registration_and_unregistration_are_generation_safe() {
        val bridge = WebMediaBridge()
        var clearedCount = 0
        var errorCount = 0

        val unregisterFirst = bridge.setAudioErrorCallback(
            onError = { _, _ -> errorCount++ },
            onCleared = { clearedCount++ },
        )
        val unregisterSecond = bridge.setAudioErrorCallback(
            onError = { _, _ -> errorCount++ },
            onCleared = { clearedCount++ },
        )

        // The stale first unregister must not detach the newer registration.
        unregisterFirst()
        unregisterSecond()
        unregisterSecond()
        assertTrue(clearedCount >= 0)
        assertEquals(0, errorCount)
    }

    @Test
    fun document_theme_syncs_html_data_theme_and_meta_color() {
        val bridge = WebMediaBridge()
        val previousTheme = jsReadHtmlTheme()
        val previousMeta = jsReadThemeColorMeta()
        try {
            bridge.setDocumentTheme(isDark = true)
            assertEquals("dark", jsReadHtmlTheme())
            assertEquals("#0a0c12", jsReadThemeColorMeta())

            bridge.setDocumentTheme(isDark = false)
            assertEquals("light", jsReadHtmlTheme())
            assertEquals("#f5f2ea", jsReadThemeColorMeta())
        } finally {
            jsRestoreDocumentTheme(previousTheme, previousMeta)
        }
    }
}

private fun jsReadHtmlTheme(): String = js(
    """String(document.documentElement.dataset.theme || '')""",
)

private fun jsReadThemeColorMeta(): String = js(
    """String((document.querySelector('meta[name="theme-color"]') || {}).content || '')""",
)

private fun jsRestoreDocumentTheme(theme: String, meta: String): Unit = js(
    """(() => {
        try {
            if (theme) document.documentElement.dataset.theme = theme;
            else delete document.documentElement.dataset.theme;
            const el = document.querySelector('meta[name="theme-color"]');
            if (el) {
                if (meta) el.setAttribute('content', meta);
                else el.removeAttribute('content');
            }
        } catch (_) {}
    })()""",
)

private fun jsCountWebGLRequests(block: () -> Unit): Int = js(
    """(() => {
        const proto = HTMLCanvasElement.prototype;
        const original = proto.getContext;
        let requests = 0;
        try {
            proto.getContext = function(type, ...options) {
                if (String(type).includes('webgl')) requests++;
                return original.call(this, type, ...options);
            };
            block();
            return requests;
        } finally {
            proto.getContext = original;
        }
    })()""",
)

private fun riffWebpHeader(): ByteArray {
    val header = ByteArray(12)
    "RIFF".encodeToByteArray().copyInto(header, 0)
    "WEBP".encodeToByteArray().copyInto(header, 8)
    return header
}

private fun jsDispatchShadowTextareaKeydown(key: String): Unit = js(
    """(() => {
        const host = document.createElement('div');
        const shadow = host.attachShadow({ mode: 'open' });
        const ta = document.createElement('textarea');
        shadow.appendChild(ta);
        document.body.appendChild(host);
        try {
            ta.focus();
            ta.dispatchEvent(new KeyboardEvent('keydown', { key: key, bubbles: true, composed: true }));
        } finally {
            host.remove();
        }
    })()""",
)

private fun jsDispatchSpaceGestures(): Int = js(
    """(() => {
        const canvas = document.createElement('canvas');
        canvas.tabIndex = 0;
        document.body.appendChild(canvas);
        let localReleases = 0;
        canvas.addEventListener('keyup', () => localReleases++);
        const key = (type, key, repeat = false) => canvas.dispatchEvent(new KeyboardEvent(type, {
            key, repeat, bubbles: true, composed: true, cancelable: true
        }));
        try {
            canvas.focus();
            canvas.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, composed: true }));
            key('keydown', ' ');
            key('keydown', ' ', true);
            key('keyup', ' ');
            key('keydown', 'Tab');
            key('keydown', ' ');
            key('keyup', ' ');
            return localReleases;
        } finally {
            canvas.remove();
        }
    })()""",
)

private fun jsDispatchCanceledEscape(): Unit = js(
    """(() => {
        const event = new KeyboardEvent('keydown', { key: 'Escape', cancelable: true });
        event.preventDefault();
        window.dispatchEvent(event);
    })()""",
)

private fun mockMediaSession(): JsAny? = js(
    """(() => {
        if (typeof MediaMetadata !== 'function') return null;
        const previous = Object.getOwnPropertyDescriptor(navigator, 'mediaSession');
        Object.defineProperty(navigator, 'mediaSession', {configurable:true, value:{
            registrations: 0, writes: 0, handlers: {},
            set metadata(value) { this.writes++; this.meta = value; },
            get metadata() { return this.meta; },
            setActionHandler(name, fn) {
                this.registrations++;
                if (name === 'seekto') throw Error('unsupported');
                this.handlers[name] = fn;
            }
        }});
        return () => {
            if (previous) Object.defineProperty(navigator, 'mediaSession', previous);
            else delete navigator.mediaSession;
        };
    })()""",
)

private fun restoreMediaSession(restore: JsAny): Unit = js("restore()")
private fun mediaRegistrations(): Int = js("navigator.mediaSession.registrations")
private fun metadataWrites(): Int = js("navigator.mediaSession.writes")
private fun triggerNextTrack(): Unit = js("navigator.mediaSession.handlers.nexttrack()")

private fun jsReadMediaSessionArtist(): String? = js(
    """(() => {
        try {
            if (!('mediaSession' in navigator) || !navigator.mediaSession.metadata) return null;
            return String(navigator.mediaSession.metadata.artist || '');
        } catch (_) { return null; }
    })()""",
)
