@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.Image as SkiaImage
import kotlin.coroutines.resume
import kotlin.js.Promise

private fun jsFetchUint8(url: String): Promise<JsAny?> = js(
    "fetch(url).then(function(res){if(!res.ok)return null;return res.arrayBuffer().then(function(buf){return new Uint8Array(buf);});}).catch(function(){return null;})",
)

private fun jsFetchLyricsArray(url: String): Promise<JsAny?> = js(
    "fetch(url).then(function(res){if(!res.ok)return null;return res.json().then(function(d){return Array.isArray(d && d.lines) ? d.lines : [];});}).catch(function(){return null;})",
)

private fun jsByteLength(arr: JsAny): Int = js("arr.length")
private fun jsByteAt(arr: JsAny, idx: Int): Int = js("arr[idx]")

private fun jsArrayLen(arr: JsAny): Int = js("arr.length")
private fun jsLyricStartMs(arr: JsAny, idx: Int): Double = js("Number(arr[idx].startMs || 0)")
private fun jsLyricEndMs(arr: JsAny, idx: Int): Double = js("Number(arr[idx].endMs || 0)")
private fun jsLyricJp(arr: JsAny, idx: Int): String = js("String(arr[idx].jp || '')")
private fun jsLyricRomaji(arr: JsAny, idx: Int): String = js("String(arr[idx].romaji || '')")
private fun jsLyricVi(arr: JsAny, idx: Int): String = js("String(arr[idx].vi || '')")

private fun jsAudioInit(): Unit = js(
    "{ if (!window.__MINKOI_AUDIO__) { var el = document.createElement('audio'); el.preload = 'metadata'; el.crossOrigin = 'anonymous'; el.volume = 0.45; el.__endedFlag = false; el.addEventListener('ended', function() { el.__endedFlag = true; }); document.body.appendChild(el); window.__MINKOI_AUDIO__ = el; } }",
)

private fun jsAudioLoad(url: String, autoPlay: Boolean): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { el.__endedFlag = false; var encoded = encodeURI(url); if (el.getAttribute('data-src') !== encoded) { el.setAttribute('data-src', encoded); el.src = encoded; el.load(); } if (autoPlay) { el.play().catch(function() {}); } } }",
)

private fun jsAudioSetPlaying(playing: Boolean): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { if (playing) el.play().catch(function() {}); else el.pause(); } }",
)

private fun jsAudioSeek(seconds: Double): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { try { el.currentTime = seconds; } catch (e) {} } }",
)

private fun jsAudioSetVolume(vol: Double): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { el.volume = Math.max(0, Math.min(1, vol)); } }",
)

private fun jsAudioSetRate(rate: Double): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { el.playbackRate = rate; } }",
)

private fun jsAudioCurrentTime(): Double =
    js("((window.__MINKOI_AUDIO__ && isFinite(window.__MINKOI_AUDIO__.currentTime)) ? window.__MINKOI_AUDIO__.currentTime : 0)")

private fun jsAudioDuration(): Double =
    js("((window.__MINKOI_AUDIO__ && isFinite(window.__MINKOI_AUDIO__.duration)) ? window.__MINKOI_AUDIO__.duration : 0)")

private fun jsAudioIsPlaying(): Boolean =
    js("Boolean(window.__MINKOI_AUDIO__ && !window.__MINKOI_AUDIO__.paused && !window.__MINKOI_AUDIO__.ended)")

private fun jsAudioConsumeEnded(): Boolean = js(
    "(function(){ var el = window.__MINKOI_AUDIO__; if (!el || !el.__endedFlag) return false; el.__endedFlag = false; return true; })()",
)

private fun jsVietnamClock(): String = js(
    "(function(){ try { return new Intl.DateTimeFormat('en-GB', { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false }).format(new Date()); } catch (e) { var d = new Date(); return String(d.getHours()).padStart(2,'0') + ':' + String(d.getMinutes()).padStart(2,'0') + ':' + String(d.getSeconds()).padStart(2,'0'); } })()",
)

private fun jsCopyProfileUrl(): Boolean = js(
    "(function(){ try { if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(window.location.href); return true; } } catch (e) {} return false; })()",
)

private fun jsShareProfile(title: String): Unit = js(
    "{ try { if (navigator.share) { navigator.share({ title: title, url: window.location.href }).catch(function(){}); } else if (navigator.clipboard) { navigator.clipboard.writeText(window.location.href); } } catch (e) {} }",
)

private fun jsPlayTick(): Unit = js(
    "{ try { var Ctx = window.AudioContext || window.webkitAudioContext; if (Ctx) { var ctx = window.__MINKOI_UI_SFX__ || (window.__MINKOI_UI_SFX__ = new Ctx()); if (ctx.state === 'suspended') ctx.resume(); var osc = ctx.createOscillator(); var g = ctx.createGain(); osc.type = 'sine'; osc.frequency.setValueAtTime(640, ctx.currentTime); osc.frequency.exponentialRampToValueAtTime(320, ctx.currentTime + 0.035); g.gain.setValueAtTime(0.03, ctx.currentTime); g.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + 0.04); osc.connect(g); g.connect(ctx.destination); osc.start(); osc.stop(ctx.currentTime + 0.045); } } catch (e) {} }",
)

private fun jsVibrateLight(): Unit = js(
    "{ try { if (navigator.vibrate) navigator.vibrate(10); } catch (e) {} }",
)

private fun jsOpenUrl(url: String): Unit = js("{ window.open(url, '_blank', 'noopener,noreferrer'); }")

private fun jsResolveAssetUrl(relativePath: String): String =
    js("('/' + relativePath.replace(/^\\/+/, ''))")

private fun jsPromiseAwait(promise: Promise<JsAny?>, onDone: (JsAny?) -> Unit): Unit = js(
    "{ promise.then(function(v) { onDone(v); }).catch(function() { onDone(null); }); }",
)

object WebMediaBridge : MinkoiMediaBridge {
    private val imageCache = mutableMapOf<String, ImageBitmap>()
    private val lyricsCache = mutableMapOf<Int, List<LyricLine>>()
    private var cachedFontFamily: FontFamily? = null

    init {
        jsAudioInit()
    }

    private suspend fun fetchBytes(relativePath: String): ByteArray? {
        val url = jsResolveAssetUrl(relativePath)
        val uint8: JsAny? = suspendCancellableCoroutine { cont ->
            jsPromiseAwait(jsFetchUint8(url)) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }
        if (uint8 == null) return null
        val len = jsByteLength(uint8)
        val bytes = ByteArray(len)
        for (i in 0 until len) {
            bytes[i] = jsByteAt(uint8, i).toByte()
        }
        return bytes
    }

    override suspend fun loadImageBitmap(relativePath: String): ImageBitmap? {
        imageCache[relativePath]?.let { return it }
        val bytes = fetchBytes(relativePath) ?: return null
        return try {
            val bitmap = SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
            imageCache[relativePath] = bitmap
            bitmap
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun loadAppFontFamily(): FontFamily? {
        cachedFontFamily?.let { return it }
        val bytes = fetchBytes("fonts/MPLUSRounded1c-Medium.ttf") ?: return null
        return try {
            val family = FontFamily(
                SkikoFont("MPLUSRounded1c-Normal", bytes, FontWeight.Normal),
                SkikoFont("MPLUSRounded1c-Medium", bytes, FontWeight.Medium),
                SkikoFont("MPLUSRounded1c-SemiBold", bytes, FontWeight.SemiBold),
                SkikoFont("MPLUSRounded1c-Bold", bytes, FontWeight.Bold),
                SkikoFont("MPLUSRounded1c-ExtraBold", bytes, FontWeight.ExtraBold),
            )
            cachedFontFamily = family
            family
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun loadTrackLyrics(trackId: Int): List<LyricLine> {
        lyricsCache[trackId]?.let { return it }
        val url = jsResolveAssetUrl("js/lyrics/data/track-$trackId.json")
        val jsLines: JsAny? = suspendCancellableCoroutine { cont ->
            jsPromiseAwait(jsFetchLyricsArray(url)) { result ->
                if (cont.isActive) cont.resume(result)
            }
        }
        if (jsLines == null) return emptyList()
        val count = jsArrayLen(jsLines)
        val parsed = buildList(count) {
            for (i in 0 until count) {
                add(
                    LyricLine(
                        startMs = jsLyricStartMs(jsLines, i).toLong(),
                        endMs = jsLyricEndMs(jsLines, i).toLong(),
                        jp = jsLyricJp(jsLines, i),
                        romaji = jsLyricRomaji(jsLines, i),
                        vi = jsLyricVi(jsLines, i),
                    ),
                )
            }
        }
        lyricsCache[trackId] = parsed
        return parsed
    }

    override fun loadAndPlayTrack(relativePath: String, autoPlay: Boolean) {
        jsAudioLoad(jsResolveAssetUrl(relativePath), autoPlay)
    }

    override fun setPlaying(playing: Boolean) = jsAudioSetPlaying(playing)
    override fun seekTo(seconds: Float) = jsAudioSeek(seconds.toDouble())
    override fun setVolume(volume01: Float) = jsAudioSetVolume(volume01.toDouble())
    override fun setPlaybackRate(rate: Float) = jsAudioSetRate(rate.toDouble())
    override fun currentTimeSeconds(): Float = jsAudioCurrentTime().toFloat()
    override fun durationSeconds(): Float = jsAudioDuration().toFloat()
    override fun isActuallyPlaying(): Boolean = jsAudioIsPlaying()
    override fun consumeTrackEndedFlag(): Boolean = jsAudioConsumeEnded()
    override fun currentVietnamClock(): String = jsVietnamClock()
    override fun copyProfileUrl(): Boolean = jsCopyProfileUrl()
    override fun shareProfileUrl(title: String) = jsShareProfile(title)
    override fun playInteractionTick() = jsPlayTick()
    override fun triggerLightHaptic() = jsVibrateLight()
    override fun openExternalUrl(url: String) = jsOpenUrl(url)
}
