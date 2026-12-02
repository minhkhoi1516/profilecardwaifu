@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import dev.minkoi.app.data.MinkoiCatalog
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
    """{
        if (!window.__MINKOI_AUDIO__) {
            var el = document.createElement('audio');
            el.preload = 'metadata';
            el.crossOrigin = 'anonymous';
            el.volume = 0.45;
            el.__endedFlag = false;
            el.__pendingSeek = null;
            el.addEventListener('ended', function() { el.__endedFlag = true; });
            el.addEventListener('loadedmetadata', function() {
                if (el.__pendingSeek !== null && isFinite(el.duration) && el.duration > 0) {
                    try { el.currentTime = Math.max(0, Math.min(el.duration, el.__pendingSeek)); } catch (e) {}
                    el.__pendingSeek = null;
                }
            });
            document.body.appendChild(el);
            window.__MINKOI_AUDIO__ = el;
            window.__MINKOI_EQ_GAINS__ = [0, 0, 0, 0, 0];
            window.__MINKOI_ENSURE_FX__ = function() {
                try {
                    if (window.__MINKOI_FX_CTX__) {
                        if (window.__MINKOI_FX_CTX__.state === 'suspended') {
                            window.__MINKOI_FX_CTX__.resume().catch(function(){});
                        }
                        return true;
                    }
                    var Ctx = window.AudioContext || window.webkitAudioContext;
                    if (!Ctx || !window.__MINKOI_AUDIO__) return false;
                    var ctx = new Ctx();
                    var src = ctx.createMediaElementSource(window.__MINKOI_AUDIO__);
                    var freqs = [60, 230, 910, 3600, 14000];
                    var types = ['lowshelf', 'peaking', 'peaking', 'peaking', 'highshelf'];
                    var gains = window.__MINKOI_EQ_GAINS__ || [0, 0, 0, 0, 0];
                    var filters = [];
                    var prev = src;
                    for (var i = 0; i < 5; i++) {
                        var f = ctx.createBiquadFilter();
                        f.type = types[i];
                        f.frequency.value = freqs[i];
                        f.Q.value = 1.1;
                        f.gain.value = gains[i] || 0;
                        prev.connect(f);
                        prev = f;
                        filters.push(f);
                    }
                    var analyser = ctx.createAnalyser();
                    analyser.fftSize = 128;
                    analyser.smoothingTimeConstant = 0.78;
                    prev.connect(analyser);
                    analyser.connect(ctx.destination);
                    window.__MINKOI_FX_CTX__ = ctx;
                    window.__MINKOI_FX_FILTERS__ = filters;
                    window.__MINKOI_FX_ANALYSER__ = analyser;
                    window.__MINKOI_FX_BINS__ = new Uint8Array(analyser.frequencyBinCount);
                    window.__MINKOI_FX_BANDS12__ = new Float32Array(12);
                    if (ctx.state === 'suspended') ctx.resume().catch(function(){});
                    return true;
                } catch (e) {
                    return false;
                }
            };
        }
    }""",
)

private fun jsAudioLoad(url: String, autoPlay: Boolean): Unit = js(
    """{
        var el = window.__MINKOI_AUDIO__;
        if (el) {
            el.__endedFlag = false;
            var encoded = encodeURI(url);
            if (el.getAttribute('data-src') !== encoded) {
                el.__pendingSeek = null;
                el.setAttribute('data-src', encoded);
                el.src = encoded;
                el.load();
            }
            if (autoPlay) {
                if (window.__MINKOI_ENSURE_FX__) window.__MINKOI_ENSURE_FX__();
                el.play().catch(function() {});
            }
        }
    }""",
)

private fun jsAudioSetPlaying(playing: Boolean): Unit = js(
    """{
        var el = window.__MINKOI_AUDIO__;
        if (el) {
            if (playing) {
                if (window.__MINKOI_ENSURE_FX__) window.__MINKOI_ENSURE_FX__();
                el.play().catch(function() {});
            } else {
                el.pause();
            }
        }
    }""",
)

private fun jsAudioSeek(seconds: Double): Unit = js(
    """{
        var el = window.__MINKOI_AUDIO__;
        if (el) {
            var target = Math.max(0, seconds);
            if (el.readyState >= 1 && isFinite(el.duration) && el.duration > 0) {
                el.__pendingSeek = null;
                try { el.currentTime = Math.min(el.duration, target); } catch (e) {}
            } else {
                el.__pendingSeek = target;
            }
        }
    }""",
)

private fun jsAudioSetVolume(vol: Double): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { el.volume = Math.max(0, Math.min(1, vol)); } }",
)

private fun jsAudioSetRate(rate: Double): Unit = js(
    "{ var el = window.__MINKOI_AUDIO__; if (el) { el.playbackRate = rate; } }",
)

private fun jsAudioSetEq(b0: Double, b1: Double, b2: Double, b3: Double, b4: Double): Unit = js(
    """{
        var arr = [b0, b1, b2, b3, b4];
        window.__MINKOI_EQ_GAINS__ = arr;
        var filters = window.__MINKOI_FX_FILTERS__;
        var ctx = window.__MINKOI_FX_CTX__;
        if (filters && filters.length === 5 && ctx) {
            var now = ctx.currentTime;
            for (var i = 0; i < 5; i++) {
                try { filters[i].gain.setTargetAtTime(arr[i], now, 0.04); }
                catch (e) { filters[i].gain.value = arr[i]; }
            }
        }
    }""",
)

private fun jsSampleSpectrumAndReturnEnergy(): Double = js(
    """(function() {
        var an = window.__MINKOI_FX_ANALYSER__;
        var bins = window.__MINKOI_FX_BINS__;
        var out = window.__MINKOI_FX_BANDS12__;
        var el = window.__MINKOI_AUDIO__;
        if (!an || !bins || !out || !el || el.paused || el.ended) return -1;
        an.getByteFrequencyData(bins);
        var usable = Math.min(bins.length, 48);
        var step = Math.max(1, Math.floor(usable / 12));
        var total = 0;
        for (var i = 0; i < 12; i++) {
            var sum = 0;
            var cnt = 0;
            var start = i * step;
            for (var j = start; j < start + step && j < bins.length; j++) {
                sum += bins[j];
                cnt++;
            }
            var v = cnt > 0 ? (sum / cnt) / 255 : 0;
            out[i] = v;
            total += v;
        }
        return total / 12;
    })()""",
)

private fun jsSpectrumBandAt(idx: Int): Double = js(
    "((window.__MINKOI_FX_BANDS12__ && idx >= 0 && idx < 12) ? window.__MINKOI_FX_BANDS12__[idx] : 0)",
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

private fun jsNowMs(): Double = js("Date.now()")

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

private fun jsRegisterGlobalKeydown(onKey: (String, Boolean) -> Unit): Unit = js(
    """{
        window.__MINKOI_KEY_HANDLER__ = onKey;
        if (!window.__MINKOI_KEY_LISTENER_BOUND__) {
            window.__MINKOI_KEY_LISTENER_BOUND__ = true;
            window.addEventListener('keydown', function(e) {
                var tag = (e.target && e.target.tagName) ? e.target.tagName.toUpperCase() : '';
                if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT') return;
                if (e.metaKey || e.ctrlKey || e.altKey) return;
                var k = e.key || '';
                if (k === ' ' || k === 'Escape' || k === 'z' || k === 'Z' || k === 'm' || k === 'M' || k === 'ArrowLeft' || k === 'ArrowRight') {
                    e.preventDefault();
                    e.stopPropagation();
                    e.stopImmediatePropagation();
                    if (window.__MINKOI_KEY_HANDLER__) {
                        window.__MINKOI_KEY_HANDLER__(k, Boolean(e.shiftKey));
                    }
                }
            }, { capture: true });
        }
    }""",
)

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
        if (!MinkoiCatalog.hasLyrics(trackId)) return emptyList()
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
    override fun setEqGains(b0: Float, b1: Float, b2: Float, b3: Float, b4: Float) =
        jsAudioSetEq(b0.toDouble(), b1.toDouble(), b2.toDouble(), b3.toDouble(), b4.toDouble())

    override fun sampleAudioSpectrum(out12: FloatArray): Float {
        val avg = jsSampleSpectrumAndReturnEnergy().toFloat()
        if (avg < 0f) return -1f
        val n = minOf(out12.size, 12)
        for (i in 0 until n) {
            out12[i] = jsSpectrumBandAt(i).toFloat().coerceIn(0f, 1f)
        }
        return avg.coerceIn(0f, 1f)
    }

    override fun currentTimeSeconds(): Float = jsAudioCurrentTime().toFloat()
    override fun durationSeconds(): Float = jsAudioDuration().toFloat()
    override fun isActuallyPlaying(): Boolean = jsAudioIsPlaying()
    override fun consumeTrackEndedFlag(): Boolean = jsAudioConsumeEnded()
    override fun currentTimeMillis(): Long = jsNowMs().toLong()
    override fun currentVietnamClock(): String = jsVietnamClock()
    override fun copyProfileUrl(): Boolean = jsCopyProfileUrl()
    override fun shareProfileUrl(title: String) = jsShareProfile(title)
    override fun playInteractionTick() = jsPlayTick()
    override fun triggerLightHaptic() = jsVibrateLight()
    override fun openExternalUrl(url: String) = jsOpenUrl(url)
    override fun registerGlobalKeyHandler(onKey: (key: String, shift: Boolean) -> Unit) =
        jsRegisterGlobalKeydown(onKey)
}
