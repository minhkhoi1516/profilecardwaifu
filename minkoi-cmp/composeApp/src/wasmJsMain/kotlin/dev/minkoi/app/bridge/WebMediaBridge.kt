@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import dev.minkoi.app.data.MinkoiCatalog
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
            window.__MINKOI_PREV_BASS__ = 0;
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
                    analyser.fftSize = 256;
                    analyser.smoothingTimeConstant = 0.78;
                    prev.connect(analyser);
                    analyser.connect(ctx.destination);
                    window.__MINKOI_FX_CTX__ = ctx;
                    window.__MINKOI_FX_FILTERS__ = filters;
                    window.__MINKOI_FX_ANALYSER__ = analyser;
                    window.__MINKOI_FX_BINS__ = new Uint8Array(analyser.frequencyBinCount);
                    window.__MINKOI_FX_WAVE_RAW__ = new Uint8Array(analyser.fftSize);
                    window.__MINKOI_FX_BANDS48__ = new Float32Array(48);
                    window.__MINKOI_FX_WAVE64__ = new Float32Array(64);
                    window.__MINKOI_FX_STATS__ = new Float32Array(6);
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

private fun jsSampleAudioFrame(): Boolean = js(
    """(function() {
        var an = window.__MINKOI_FX_ANALYSER__;
        var bins = window.__MINKOI_FX_BINS__;
        var waveRaw = window.__MINKOI_FX_WAVE_RAW__;
        var outB = window.__MINKOI_FX_BANDS48__;
        var outW = window.__MINKOI_FX_WAVE64__;
        var stats = window.__MINKOI_FX_STATS__;
        var el = window.__MINKOI_AUDIO__;
        if (!an || !bins || !waveRaw || !outB || !outW || !stats || !el || el.paused || el.ended) return false;
        an.getByteFrequencyData(bins);
        an.getByteTimeDomainData(waveRaw);
        var usable = Math.min(bins.length, 96);
        var total = 0, bassSum = 0, midSum = 0, trebSum = 0;
        for (var i = 0; i < 48; i++) {
            var idx = Math.min(usable - 1, Math.floor(i * usable / 48));
            var v = bins[idx] / 255;
            outB[i] = v;
            total += v;
            if (i < 10) bassSum += v;
            else if (i < 28) midSum += v;
            else trebSum += v;
        }
        var wStep = Math.max(1, Math.floor(waveRaw.length / 64));
        for (var j = 0; j < 64; j++) {
            outW[j] = (waveRaw[j * wStep] - 128) / 128;
        }
        var bass = bassSum / 10;
        var mid = midSum / 18;
        var treble = trebSum / 20;
        var energy = total / 48;
        var prevB = window.__MINKOI_PREV_BASS__ || 0;
        var deltaB = Math.max(0, bass - prevB);
        window.__MINKOI_PREV_BASS__ = prevB * 0.72 + bass * 0.28;
        var kick = Math.min(1, deltaB * 4.5);
        var onset = deltaB > 0.065 ? Math.min(1, deltaB * 5.0) : 0;
        stats[0] = energy;
        stats[1] = bass;
        stats[2] = mid;
        stats[3] = treble;
        stats[4] = kick;
        stats[5] = onset;
        return true;
    })()""",
)

private fun jsFxBandAt(idx: Int): Double = js("((window.__MINKOI_FX_BANDS48__ && idx >= 0 && idx < 48) ? window.__MINKOI_FX_BANDS48__[idx] : 0)")
private fun jsFxWaveAt(idx: Int): Double = js("((window.__MINKOI_FX_WAVE64__ && idx >= 0 && idx < 64) ? window.__MINKOI_FX_WAVE64__[idx] : 0)")
private fun jsFxStatAt(idx: Int): Double = js("((window.__MINKOI_FX_STATS__ && idx >= 0 && idx < 6) ? window.__MINKOI_FX_STATS__[idx] : 0)")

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

private fun jsCopyText(text: String): Boolean = js(
    "(function(){ try { if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(text); return true; } } catch (e) {} return false; })()",
)

private fun jsCopyProfileUrl(): Boolean = js(
    "(function(){ try { if (navigator.clipboard && navigator.clipboard.writeText) { navigator.clipboard.writeText(window.location.href); return true; } } catch (e) {} return false; })()",
)

private fun jsShareProfile(title: String): Unit = js(
    "{ try { if (navigator.share) { navigator.share({ title: title, url: window.location.href }).catch(function(){}); } else if (navigator.clipboard) { navigator.clipboard.writeText(window.location.href); } } catch (e) {} }",
)

private fun jsReadStorage(key: String): String? = js(
    "(function(){ try { var v = window.localStorage.getItem(key); return v === null ? null : String(v); } catch (e) { return null; } })()",
)

private fun jsWriteStorage(key: String, value: String): Unit = js(
    "{ try { window.localStorage.setItem(key, value); } catch (e) {} }",
)

private fun jsUpdateMediaSession(
    title: String,
    artist: String,
    album: String,
    artworkUrl: String,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
): Unit = js(
    """{
        try {
            if ('mediaSession' in navigator) {
                navigator.mediaSession.metadata = new MediaMetadata({
                    title: title,
                    artist: artist,
                    album: album,
                    artwork: [{ src: artworkUrl, sizes: '256x256', type: 'image/png' }]
                });
                navigator.mediaSession.playbackState = isPlaying ? 'playing' : 'paused';
                navigator.mediaSession.setActionHandler('play', function() { onPlay(); });
                navigator.mediaSession.setActionHandler('pause', function() { onPause(); });
                navigator.mediaSession.setActionHandler('previoustrack', function() { onPrev(); });
                navigator.mediaSession.setActionHandler('nexttrack', function() { onNext(); });
            }
        } catch (e) {}
    }""",
)

/** Exact 1200x675 Retina Profile Card PNG Exporter ported 1-to-1 from MINKOI 5.5 `js/snapshot.js`. */
private fun jsExportSnapshot(
    personaKey: String,
    personaName: String,
    personaTitle: String,
    personaQuote: String,
    avatarUrl: String,
    accentHex: String,
    accentSecHex: String,
    trackName: String,
    trackArtist: String,
    trackDuration: String,
): Boolean = js(
    """(function() {
        try {
            var canvas = document.createElement('canvas');
            var W = 1200, H = 675;
            canvas.width = W;
            canvas.height = H;
            var ctx = canvas.getContext('2d');
            if (!ctx) return false;
            function hexToRgba(hex, alpha) {
                var c = String(hex || '#38bdf8').replace('#', '');
                if (c.length === 3) c = c[0]+c[0]+c[1]+c[1]+c[2]+c[2];
                var n = parseInt(c, 16);
                return 'rgba(' + ((n >> 16) & 255) + ',' + ((n >> 8) & 255) + ',' + (n & 255) + ',' + alpha + ')';
            }
            function roundRect(x, y, w, h, r) {
                ctx.beginPath();
                ctx.moveTo(x + r, y);
                ctx.lineTo(x + w - r, y);
                ctx.quadraticCurveTo(x + w, y, x + w, y + r);
                ctx.lineTo(x + w, y + h - r);
                ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h);
                ctx.lineTo(x + r, y + h);
                ctx.quadraticCurveTo(x, y + h, x, y + h - r);
                ctx.lineTo(x, y + r);
                ctx.quadraticCurveTo(x, y, x + r, y);
                ctx.closePath();
            }
            var bgGrad = ctx.createLinearGradient(0, 0, W, H);
            bgGrad.addColorStop(0, '#0a0d18');
            bgGrad.addColorStop(0.5, '#070912');
            bgGrad.addColorStop(1, '#04050a');
            ctx.fillStyle = bgGrad;
            ctx.fillRect(0, 0, W, H);

            var glow1 = ctx.createRadialGradient(250, 200, 20, 250, 200, 450);
            glow1.addColorStop(0, hexToRgba(accentHex, 0.28));
            glow1.addColorStop(1, 'transparent');
            ctx.fillStyle = glow1;
            ctx.fillRect(0, 0, W, H);

            var glow2 = ctx.createRadialGradient(950, 450, 30, 950, 450, 500);
            glow2.addColorStop(0, hexToRgba(accentSecHex, 0.22));
            glow2.addColorStop(1, 'transparent');
            ctx.fillStyle = glow2;
            ctx.fillRect(0, 0, W, H);

            ctx.strokeStyle = 'rgba(255,255,255,0.08)';
            ctx.lineWidth = 2;
            ctx.strokeRect(32, 32, W - 64, H - 64);

            ctx.strokeStyle = hexToRgba(accentHex, 0.42);
            ctx.lineWidth = 2;
            var cLen = 40;
            ctx.beginPath();
            ctx.moveTo(32, 32 + cLen); ctx.lineTo(32, 32); ctx.lineTo(32 + cLen, 32);
            ctx.moveTo(W - 32 - cLen, 32); ctx.lineTo(W - 32, 32); ctx.lineTo(W - 32, 32 + cLen);
            ctx.moveTo(W - 32, H - 32 - cLen); ctx.lineTo(W - 32, H - 32); ctx.lineTo(W - 32 - cLen, H - 32);
            ctx.moveTo(32 + cLen, H - 32); ctx.lineTo(32, H - 32); ctx.lineTo(32, H - 32 - cLen);
            ctx.stroke();

            ctx.fillStyle = 'rgba(255,255,255,0.52)';
            ctx.font = '600 14px monospace';
            ctx.fillText('MINKOI STUDIO · DIGITAL IDENTITY', 70, 78);
            ctx.fillStyle = accentHex;
            ctx.font = '700 13px monospace';
            ctx.textAlign = 'right';
            ctx.fillText('PRO5-WAIFU-MINKOI.VERCEL.APP', W - 70, 78);
            ctx.textAlign = 'left';

            function finish(img) {
                var avX = 180, avY = 280, avR = 90;
                ctx.save();
                ctx.beginPath();
                ctx.arc(avX, avY, avR + 12, 0, Math.PI * 2);
                ctx.strokeStyle = hexToRgba(accentHex, 0.35);
                ctx.lineWidth = 3;
                ctx.stroke();
                ctx.beginPath();
                ctx.arc(avX, avY, avR, 0, Math.PI * 2);
                ctx.closePath();
                ctx.clip();
                if (img) ctx.drawImage(img, avX - avR, avY - avR, avR * 2, avR * 2);
                else { ctx.fillStyle = '#1e293b'; ctx.fillRect(avX - avR, avY - avR, avR * 2, avR * 2); }
                ctx.restore();

                ctx.beginPath();
                ctx.arc(avX + 60, avY + 60, 14, 0, Math.PI * 2);
                ctx.fillStyle = '#10b981';
                ctx.fill();
                ctx.strokeStyle = '#0a0d18';
                ctx.lineWidth = 3;
                ctx.stroke();

                var textStartX = 320;
                ctx.fillStyle = '#ffffff';
                ctx.font = '800 48px sans-serif';
                ctx.fillText('MinKoi', textStartX, 230);
                var nw = ctx.measureText('MinKoi').width;
                ctx.fillStyle = accentHex;
                ctx.beginPath();
                ctx.arc(textStartX + nw + 24, 215, 12, 0, Math.PI * 2);
                ctx.fill();
                ctx.fillStyle = '#0a0d18';
                ctx.font = '700 13px sans-serif';
                ctx.fillText('✓', textStartX + nw + 19, 220);

                ctx.fillStyle = 'rgba(255,255,255,0.48)';
                ctx.font = '500 18px monospace';
                ctx.fillText('@minkoi · ' + personaName, textStartX, 265);
                ctx.fillStyle = 'rgba(255,255,255,0.86)';
                ctx.font = '500 20px sans-serif';
                ctx.fillText(personaTitle, textStartX, 305);

                ctx.fillStyle = 'rgba(255,255,255,0.04)';
                roundRect(textStartX, 335, 780, 50, 10);
                ctx.fill();
                ctx.strokeStyle = 'rgba(255,255,255,0.08)';
                ctx.lineWidth = 1;
                ctx.stroke();
                ctx.fillStyle = accentHex;
                ctx.font = 'italic 16px sans-serif';
                ctx.fillText('“ ' + personaQuote + ' ”', textStartX + 20, 366);

                var musicY = 430;
                ctx.fillStyle = 'rgba(255,255,255,0.03)';
                roundRect(70, musicY, W - 140, 140, 16);
                ctx.fill();
                ctx.strokeStyle = 'rgba(255,255,255,0.06)';
                ctx.stroke();

                ctx.beginPath();
                ctx.arc(145, musicY + 70, 42, 0, Math.PI * 2);
                ctx.fillStyle = '#0f172a';
                ctx.fill();
                ctx.strokeStyle = accentHex;
                ctx.lineWidth = 2;
                ctx.stroke();
                ctx.beginPath();
                ctx.arc(145, musicY + 70, 14, 0, Math.PI * 2);
                ctx.fillStyle = accentHex;
                ctx.fill();

                ctx.fillStyle = accentHex;
                ctx.font = '700 13px monospace';
                ctx.fillText('FEATURED SOUNDTRACK', 220, musicY + 48);
                ctx.fillStyle = '#ffffff';
                ctx.font = '700 24px sans-serif';
                ctx.fillText(trackName, 220, musicY + 80);
                ctx.fillStyle = 'rgba(255,255,255,0.55)';
                ctx.font = '500 16px monospace';
                ctx.fillText(trackArtist + ' · Duration ' + trackDuration, 220, musicY + 108);

                var url = canvas.toDataURL('image/png');
                var link = document.createElement('a');
                link.download = 'minkoi-profile-' + personaKey + '.png';
                link.href = url;
                document.body.appendChild(link);
                link.click();
                link.remove();
            }

            var av = new Image();
            av.crossOrigin = 'anonymous';
            av.onload = function() { finish(av); };
            av.onerror = function() { finish(null); };
            av.src = avatarUrl;
            return true;
        } catch (e) {
            return false;
        }
    })()""",
)

private fun jsPlayTick(): Unit = js(
    "{ try { var Ctx = window.AudioContext || window.webkitAudioContext; if (Ctx) { var ctx = window.__MINKOI_UI_SFX__ || (window.__MINKOI_UI_SFX__ = new Ctx()); if (ctx.state === 'suspended') ctx.resume(); var osc = ctx.createOscillator(); var g = ctx.createGain(); osc.type = 'sine'; osc.frequency.setValueAtTime(640, ctx.currentTime); osc.frequency.exponentialRampToValueAtTime(320, ctx.currentTime + 0.035); g.gain.setValueAtTime(0.03, ctx.currentTime); g.gain.exponentialRampToValueAtTime(0.0001, ctx.currentTime + 0.04); osc.connect(g); g.connect(ctx.destination); osc.start(); osc.stop(ctx.currentTime + 0.045); } } catch (e) {} }",
)

private fun jsVibrateLight(): Unit = js(
    "{ try { if (navigator.vibrate) navigator.vibrate(10); } catch (e) {} }",
)

private fun jsOpenUrl(url: String): Unit = js("{ window.open(url, '_blank', 'noopener,noreferrer'); }")

private fun jsSetTextInputMode(active: Boolean): Unit = js("{ window.__MINKOI_TEXT_INPUT_FOCUSED__ = active; }")

private fun jsRegisterGlobalKeydown(onKey: (String, Boolean) -> Unit): Unit = js(
    """{
        window.__MINKOI_KEY_HANDLER__ = onKey;
        if (!window.__MINKOI_KEY_LISTENER_BOUND__) {
            window.__MINKOI_KEY_LISTENER_BOUND__ = true;
            window.addEventListener('keydown', function(e) {
                var tag = (e.target && e.target.tagName) ? e.target.tagName.toUpperCase() : '';
                if (tag === 'INPUT' || tag === 'TEXTAREA' || tag === 'SELECT' || (e.target && e.target.isContentEditable)) return;
                if (e.metaKey || e.ctrlKey || e.altKey) return;
                var k = e.key || '';
                if (window.__MINKOI_TEXT_INPUT_FOCUSED__ && k !== 'Escape') return;
                if (
                    k === ' ' || k === 'Escape' ||
                    k === 'z' || k === 'Z' ||
                    k === 'm' || k === 'M' ||
                    k === 'j' || k === 'J' ||
                    k === 'k' || k === 'K' ||
                    k === 's' || k === 'S' ||
                    k === 'r' || k === 'R' ||
                    k === 'ArrowLeft' || k === 'ArrowRight'
                ) {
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
    private var cachedFontPack: MinkoiFontPack? = null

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

    override suspend fun loadFontPack(): MinkoiFontPack {
        cachedFontPack?.let { return it }
        val pack = coroutineScope {
            val sg500 = async { fetchBytes("fonts/SpaceGrotesk-500.ttf") }
            val sg600 = async { fetchBytes("fonts/SpaceGrotesk-600.ttf") }
            val sg700 = async { fetchBytes("fonts/SpaceGrotesk-700.ttf") }

            val pjs400 = async { fetchBytes("fonts/PlusJakartaSans-400.ttf") }
            val pjs500 = async { fetchBytes("fonts/PlusJakartaSans-500.ttf") }
            val pjs600 = async { fetchBytes("fonts/PlusJakartaSans-600.ttf") }
            val pjs700 = async { fetchBytes("fonts/PlusJakartaSans-700.ttf") }
            val pjs800 = async { fetchBytes("fonts/PlusJakartaSans-800.ttf") }

            val fc500 = async { fetchBytes("fonts/FiraCode-500.ttf") }
            val fc600 = async { fetchBytes("fonts/FiraCode-600.ttf") }
            val fc700 = async { fetchBytes("fonts/FiraCode-700.ttf") }

            val jp500 = async { fetchBytes("fonts/MPLUS1p-500.ttf") }
            val jp700 = async { fetchBytes("fonts/MPLUS1p-700.ttf") }

            val faSolidBytes = async { fetchBytes("fonts/fa-solid-900.ttf") }
            val faRegBytes = async { fetchBytes("fonts/fa-regular-400.ttf") }
            val faBrandBytes = async { fetchBytes("fonts/fa-brands-400.ttf") }

            val display = runCatching {
                val b5 = sg500.await()
                val b6 = sg600.await() ?: b5
                val b7 = sg700.await() ?: b6
                if (b5 != null && b6 != null && b7 != null) {
                    FontFamily(
                        SkikoFont("SpaceGrotesk-400", b5, FontWeight.Normal),
                        SkikoFont("SpaceGrotesk-500", b5, FontWeight.Medium),
                        SkikoFont("SpaceGrotesk-600", b6, FontWeight.SemiBold),
                        SkikoFont("SpaceGrotesk-700", b7, FontWeight.Bold),
                        SkikoFont("SpaceGrotesk-800", b7, FontWeight.ExtraBold),
                    )
                } else null
            }.getOrNull()

            val body = runCatching {
                val b4 = pjs400.await()
                val b5 = pjs500.await() ?: b4
                val b6 = pjs600.await() ?: b5
                val b7 = pjs700.await() ?: b6
                val b8 = pjs800.await() ?: b7
                if (b4 != null && b5 != null && b6 != null && b7 != null && b8 != null) {
                    FontFamily(
                        SkikoFont("PlusJakartaSans-400", b4, FontWeight.Normal),
                        SkikoFont("PlusJakartaSans-500", b5, FontWeight.Medium),
                        SkikoFont("PlusJakartaSans-600", b6, FontWeight.SemiBold),
                        SkikoFont("PlusJakartaSans-700", b7, FontWeight.Bold),
                        SkikoFont("PlusJakartaSans-800", b8, FontWeight.ExtraBold),
                    )
                } else null
            }.getOrNull()

            val mono = runCatching {
                val b5 = fc500.await()
                val b6 = fc600.await() ?: b5
                val b7 = fc700.await() ?: b6
                if (b5 != null && b6 != null && b7 != null) {
                    FontFamily(
                        SkikoFont("FiraCode-400", b5, FontWeight.Normal),
                        SkikoFont("FiraCode-500", b5, FontWeight.Medium),
                        SkikoFont("FiraCode-600", b6, FontWeight.SemiBold),
                        SkikoFont("FiraCode-700", b7, FontWeight.Bold),
                        SkikoFont("FiraCode-800", b7, FontWeight.ExtraBold),
                    )
                } else null
            }.getOrNull()

            val jp = runCatching {
                val b5 = jp500.await()
                val b7 = jp700.await() ?: b5
                if (b5 != null && b7 != null) {
                    FontFamily(
                        SkikoFont("MPLUS1p-400", b5, FontWeight.Normal),
                        SkikoFont("MPLUS1p-500", b5, FontWeight.Medium),
                        SkikoFont("MPLUS1p-600", b5, FontWeight.SemiBold),
                        SkikoFont("MPLUS1p-700", b7, FontWeight.Bold),
                        SkikoFont("MPLUS1p-800", b7, FontWeight.ExtraBold),
                    )
                } else null
            }.getOrNull()

            val faSolid = runCatching {
                faSolidBytes.await()?.let { FontFamily(SkikoFont("FA6-Solid", it, FontWeight.Black)) }
            }.getOrNull()

            val faReg = runCatching {
                faRegBytes.await()?.let { FontFamily(SkikoFont("FA6-Regular", it, FontWeight.Normal)) }
            }.getOrNull()

            val faBrands = runCatching {
                faBrandBytes.await()?.let { FontFamily(SkikoFont("FA6-Brands", it, FontWeight.Normal)) }
            }.getOrNull()

            MinkoiFontPack(
                display = display,
                body = body,
                mono = mono,
                jp = jp,
                faSolid = faSolid,
                faRegular = faReg,
                faBrands = faBrands,
            )
        }
        cachedFontPack = pack
        return pack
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

    override fun sampleAudioFeatures(outBands48: FloatArray, outWave64: FloatArray): AudioFrameStats {
        if (!jsSampleAudioFrame()) return AudioFrameStats(active = false)
        val nb = minOf(outBands48.size, 48)
        for (i in 0 until nb) outBands48[i] = jsFxBandAt(i).toFloat().coerceIn(0f, 1f)
        val nw = minOf(outWave64.size, 64)
        for (i in 0 until nw) outWave64[i] = jsFxWaveAt(i).toFloat().coerceIn(-1f, 1f)
        return AudioFrameStats(
            active = true,
            energy = jsFxStatAt(0).toFloat().coerceIn(0f, 1f),
            bass = jsFxStatAt(1).toFloat().coerceIn(0f, 1f),
            mid = jsFxStatAt(2).toFloat().coerceIn(0f, 1f),
            treble = jsFxStatAt(3).toFloat().coerceIn(0f, 1f),
            kick = jsFxStatAt(4).toFloat().coerceIn(0f, 1f),
            onset = jsFxStatAt(5).toFloat().coerceIn(0f, 1f),
        )
    }

    override fun currentTimeSeconds(): Float = jsAudioCurrentTime().toFloat()
    override fun durationSeconds(): Float = jsAudioDuration().toFloat()
    override fun isActuallyPlaying(): Boolean = jsAudioIsPlaying()
    override fun consumeTrackEndedFlag(): Boolean = jsAudioConsumeEnded()
    override fun currentTimeMillis(): Long = jsNowMs().toLong()
    override fun currentVietnamClock(): String = jsVietnamClock()
    override fun copyProfileUrl(): Boolean = jsCopyProfileUrl()
    override fun copyPlainText(text: String): Boolean = jsCopyText(text)
    override fun shareProfileUrl(title: String) = jsShareProfile(title)

    override fun exportProfileSnapshot(
        personaKey: String,
        personaName: String,
        personaTitle: String,
        personaQuote: String,
        avatarPath: String,
        accentHex: String,
        accentSecondaryHex: String,
        trackName: String,
        trackArtist: String,
        trackDuration: String,
    ): Boolean = jsExportSnapshot(
        personaKey = personaKey,
        personaName = personaName,
        personaTitle = personaTitle,
        personaQuote = personaQuote,
        avatarUrl = jsResolveAssetUrl(avatarPath),
        accentHex = accentHex,
        accentSecHex = accentSecondaryHex,
        trackName = trackName,
        trackArtist = trackArtist,
        trackDuration = trackDuration,
    )

    override fun readStorage(key: String): String? = jsReadStorage(key)
    override fun writeStorage(key: String, value: String) = jsWriteStorage(key, value)

    override fun updateMediaSession(
        title: String,
        artist: String,
        album: String,
        artworkPath: String,
        isPlaying: Boolean,
        onPlay: () -> Unit,
        onPause: () -> Unit,
        onPrev: () -> Unit,
        onNext: () -> Unit,
    ) = jsUpdateMediaSession(
        title = title,
        artist = artist,
        album = album,
        artworkUrl = jsResolveAssetUrl(artworkPath),
        isPlaying = isPlaying,
        onPlay = onPlay,
        onPause = onPause,
        onPrev = onPrev,
        onNext = onNext,
    )

    override fun playInteractionTick() = jsPlayTick()
    override fun triggerLightHaptic() = jsVibrateLight()
    override fun openExternalUrl(url: String) = jsOpenUrl(url)
    override fun setTextInputMode(active: Boolean) = jsSetTextInputMode(active)
    override fun registerGlobalKeyHandler(onKey: (key: String, shift: Boolean) -> Unit) =
        jsRegisterGlobalKeydown(onKey)
}
