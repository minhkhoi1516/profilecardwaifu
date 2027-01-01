package dev.minkoi.app.bridge

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.perf.HardwareCapabilityProfile
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Immutable
data class MinkoiFontPack(
    val display: FontFamily = FontFamily.SansSerif,
    val sans: FontFamily = FontFamily.SansSerif,
    val mono: FontFamily = FontFamily.Monospace,
    val jp: FontFamily = FontFamily.SansSerif,
    val faSolid: FontFamily = FontFamily.Default,
    val faRegular: FontFamily = FontFamily.Default,
    val faBrands: FontFamily = FontFamily.Default,
    /** `true` only after the Stage-2 Japanese (`Zen Maru Gothic`) pack has resolved. */
    val isJpLoaded: Boolean = false,
)

/** Lightweight `<audio>` runtime state readable from draw/caption code without root recomposition. */
enum class AudioRuntimeStatus {
    IDLE,
    BUFFERING,
    PLAYING,
    SUSPENDED,
}

@Immutable
data class DiscordPresenceState(
    val label: String,
    val isOnline: Boolean,
    val activity: String? = null,
)

@Stable
class AudioReactivityStore {
    var frameTick: Long = 0L
    val bands48: FloatArray = FloatArray(BAND_COUNT)
    val wave64: FloatArray = FloatArray(WAVE_COUNT)
    var bass: Float = 0f
    var mid: Float = 0f
    var treble: Float = 0f
    var envelope: Float = 0f
    var onset: Float = 0f
    var kick: Float = 0f
    var isPlaying: Boolean = false
    var sceneOpacity: Float = 0f
    var audioStatus: AudioRuntimeStatus = AudioRuntimeStatus.IDLE

    /**
     * Timestamped 16-slot ring buffer of `bands48` history in seconds, populated by
     * [AudioReactivityEngine] every frame so [delayed] can sample a time-matched past band
     * without any extra bridge call or recomposition.
     */
    private val historyBands = FloatArray(HISTORY_SLOTS * BAND_COUNT)
    private val historyTimes = FloatArray(HISTORY_SLOTS)
    private var historyHead = 0
    private var historyCount = 0

    fun shouldParkForLtpo(): Boolean = !isPlaying && sceneOpacity < 0.005f

    /** Pushes the current 48-band snapshot into the timestamped delay ring buffer. */
    fun pushBandHistory(nowSec: Float, bands: FloatArray) {
        if (!nowSec.isFinite() || bands.size < BAND_COUNT) return
        val slot = historyHead
        val base = slot * BAND_COUNT
        for (i in 0 until BAND_COUNT) {
            val v = bands[i]
            historyBands[base + i] = if (v.isFinite()) v else 0f
        }
        historyTimes[slot] = nowSec
        historyHead = (slot + 1) % HISTORY_SLOTS
        if (historyCount < HISTORY_SLOTS) historyCount += 1
    }

    /**
     * Returns `bandIdx` as it was perceived ~`delaySec` seconds ago (time-matched against the
     * actual sampled frame timestamps, so 60Hz and 240Hz step rates agree), or `0f` when the
     * requested history window is not available yet.
     */
    fun delayed(bandIdx: Int, delaySec: Float): Float {
        if (bandIdx < 0 || bandIdx >= BAND_COUNT) return 0f
        if (!delaySec.isFinite() || delaySec < 0f) return 0f
        if (historyCount == 0) return 0f
        if (delaySec == 0f) {
            val latest = (historyHead - 1 + HISTORY_SLOTS) % HISTORY_SLOTS
            return historyBands[latest * BAND_COUNT + bandIdx]
        }
        val latestIdx = (historyHead - 1 + HISTORY_SLOTS) % HISTORY_SLOTS
        val target = historyTimes[latestIdx] - delaySec
        var bestIdx = -1
        var bestScore = Float.MAX_VALUE
        for (k in 0 until historyCount) {
            val idx = (historyHead - 1 - k + HISTORY_SLOTS * 2) % HISTORY_SLOTS
            val delta = historyTimes[idx] - target
            // Samples older than the target are preferred over "future" ones (delta > 0).
            val score = if (delta <= 0f) -delta else delta * 3f
            if (score < bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        if (bestIdx < 0) return 0f
        return historyBands[bestIdx * BAND_COUNT + bandIdx]
    }

    fun resetToIdle() {
        isPlaying = false
        sceneOpacity = 0f
        bass = 0f
        mid = 0f
        treble = 0f
        envelope = 0f
        onset = 0f
        kick = 0f
        audioStatus = AudioRuntimeStatus.IDLE
        bands48.fill(0f)
        wave64.fill(0f)
        historyBands.fill(0f)
        historyTimes.fill(0f)
        historyHead = 0
        historyCount = 0
        frameTick = 0L
    }

    companion object {
        const val BAND_COUNT = 48
        const val WAVE_COUNT = 64
        const val HISTORY_SLOTS = 16
    }
}

class FadeGenerationGate {
    private var generation: Long = 0L
    private var active: Boolean = false

    fun beginFade(): Long {
        generation += 1L
        active = true
        return generation
    }

    fun isCurrent(token: Long): Boolean = active && token == generation

    fun cancelAll(): Long {
        generation += 1L
        active = false
        return generation
    }
}

/**
 * Pure gate deciding whether raw `<audio>` DOM events (`play`, `pause`, `seeked`) should be
 * forwarded to UI state, suppressing transient pauses/seeks caused by active crossfades
 * or intentional `loadTrack` source swaps.
 */
internal class ExternalPlaybackEventGate {
    var isSwitchingTrack: Boolean = false
    var isCrossfading: Boolean = false

    fun shouldEmitPlayingChange(playing: Boolean): Boolean {
        if (isSwitchingTrack) return false
        if (!playing && isCrossfading) return false
        return true
    }

    fun shouldEmitSeeked(seconds: Double): Boolean {
        if (isSwitchingTrack || isCrossfading) return false
        return seconds.isFinite() && seconds >= 0.0
    }
}

fun isValidDiscordUserId(discordId: String): Boolean =
    discordId.length == 18 && discordId.all(Char::isDigit)

/**
 * Pure generation gate for the `<audio>` `'error'` listener.
 *
 * A source swap deliberately clears `src` first, which makes the browser emit a bogus error for
 * the empty element. Only errors belonging to the *current* load generation AND carrying a real
 * `src` may surface to the user, so no stale error toast can ever appear mid-skip.
 */
@Stable
class AudioElementErrorGate {
    var currentGeneration: Long = 0L
        private set

    private var lastEncodedUrl: String = ""

    fun beginLoad(encodedUrl: String): Long {
        currentGeneration += 1L
        lastEncodedUrl = encodedUrl
        return currentGeneration
    }

    fun shouldHandleError(generation: Long, currentSrc: String): Boolean {
        if (generation != currentGeneration) return false
        return currentSrc.isNotBlank()
    }

    /**
     * One-shot raw-URL auto-retry guard: only for the current generation, only when the raw URL
     * actually differs from the encoded one (otherwise the retry would repeat the identical 404).
     */
    fun shouldRetryRawUrl(
        generation: Long,
        rawUrl: String,
        encodedUrl: String,
        alreadyRetried: Boolean,
    ): Boolean {
        if (generation != currentGeneration) return false
        if (alreadyRetried) return false
        if (rawUrl.isBlank()) return false
        return rawUrl != encodedUrl
    }

    fun lastLoadedUrl(): String = lastEncodedUrl
}

/**
 * Pure, platform-free response validation for the hardened `minkoi-assets-v2` Cache Storage layer.
 *
 * Guarantees the cache can never be poisoned by an SPA `200 text/html` fallback, a `206 Partial
 * Content` slice, or an opaque cross-origin response, and provides cheap magic-byte sniffing so
 * truncated/HTML payloads are rejected before `cache.put`.
 */
object MinkoiAssetCachePolicy {
    fun isHtmlContentType(contentType: String?): Boolean {
        val normalized = contentType?.trim()?.lowercase() ?: return false
        return normalized.contains("text/html")
    }

    /** Sniffs an SPA `index.html` body that a static host returned instead of the real asset. */
    fun looksLikeHtml(text: String): Boolean {
        val trimmed = text.trimStart()
        if (trimmed.isEmpty() || trimmed[0] != '<') return false
        val head = trimmed.take(256).lowercase()
        return head.contains("<html") ||
            head.contains("<!doctype html") ||
            head.contains("<body") ||
            head.contains("<head") ||
            head.startsWith("<?xml") && head.contains("html")
    }

    fun isStorableAssetResponse(status: Int, type: String, contentType: String?): Boolean {
        if (status != 200) return false
        if (type.equals("opaque", ignoreCase = true)) return false
        if (isHtmlContentType(contentType)) return false
        return true
    }

    fun hasFontMagic(bytes: ByteArray): Boolean {
        if (bytes.size >= 4) {
            if (bytes[0] == 0x00.toByte() &&
                bytes[1] == 0x01.toByte() &&
                bytes[2] == 0x00.toByte() &&
                bytes[3] == 0x00.toByte()
            ) {
                return true
            }
            if (matchesAscii(bytes, 0, "OTTO") ||
                matchesAscii(bytes, 0, "wOF2") ||
                matchesAscii(bytes, 0, "wOFF") ||
                matchesAscii(bytes, 0, "true") ||
                matchesAscii(bytes, 0, "ttcf")
            ) {
                return true
            }
        }
        return false
    }

    fun hasImageMagic(bytes: ByteArray): Boolean {
        if (bytes.size >= 4 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
        ) {
            return true
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return true
        }
        if (bytes.size >= 12 && matchesAscii(bytes, 0, "RIFF") && matchesAscii(bytes, 8, "WEBP")) {
            return true
        }
        if (bytes.size >= 6 && (matchesAscii(bytes, 0, "GIF87a") || matchesAscii(bytes, 0, "GIF89a"))) {
            return true
        }
        return false
    }

    private fun matchesAscii(bytes: ByteArray, offset: Int, magic: String): Boolean {
        if (offset < 0 || bytes.size < offset + magic.length) return false
        for (i in magic.indices) {
            if (bytes[offset + i].toInt() != magic[i].code) return false
        }
        return true
    }
}

/**
 * Pure-Kotlin port of MINKOI 5.5 `js/audio-reactivity.js`:
 * 48 log bands (`40..14000Hz`), 75th-percentile rolling AGC, spectral flux onset/kick,
 * 64-pt positive-zero-crossing PCM waveform, and elapsed-time (`dt.coerceIn(0.002f, 0.05f)`) smoothing.
 */
class AudioReactivityEngine {
    private val amplitude = FloatArray(256)
    private val starts = IntArray(AudioReactivityStore.BAND_COUNT)
    private val ends = IntArray(AudioReactivityStore.BAND_COUNT)
    private val previous = FloatArray(AudioReactivityStore.BAND_COUNT)
    private val means = FloatArray(AudioReactivityStore.BAND_COUNT) { 0.006f }
    private val statistics = FloatArray(96) { -32f }
    private val sorted = FloatArray(96)
    private val bandSquares = FloatArray(AudioReactivityStore.BAND_COUNT)

    private var statisticsHead = 0
    private var statisticsCount = 0
    private var statisticsClock = 0f
    private var reference = 0.025f
    private var wantedReference = 0.025f
    private var fluxMean = 0.005f
    private var fluxVariance = 0.0001f
    private var clock = 0f
    private var lastOnset = -1f
    private var holdOnsets = 0.15f
    private var silenceTime = 0f
    private var silent = true

    private var configuredSampleRate = -1f
    private var configuredBinCount = -1
    private var configuredFftSize = -1
    private var configuredMinDb = Float.NaN
    private var configuredMaxDb = Float.NaN
    private var binHz = 48000f / 2048f
    private var lastSampleMs = Double.NaN

    fun computeClampedDt(nowMs: Double): Float {
        val rawDt = if (lastSampleMs.isFinite() && nowMs >= lastSampleMs) {
            ((nowMs - lastSampleMs) / 1000.0).toFloat()
        } else {
            1f / 60f
        }
        lastSampleMs = nowMs
        return rawDt.coerceIn(0.002f, 0.05f)
    }

    fun reset(trackChange: Boolean) {
        previous.fill(0f)
        holdOnsets = 0.18f
        fluxMean = 0.005f
        fluxVariance = 0.0001f
        if (trackChange) {
            statistics.fill(-32f)
            means.fill(0.006f)
            wantedReference = 0.025f
            reference = 0.025f
            statisticsHead = 0
            statisticsCount = 0
            statisticsClock = 0f
            silenceTime = 0f
            silent = true
            lastSampleMs = Double.NaN
        }
    }

    fun sampleFrame(
        store: AudioReactivityStore,
        nowMs: Double,
        isPlaying: Boolean,
        sampleRate: Float,
        freqBytes: IntArray,
        timeDomain: FloatArray,
        minDb: Float = -95f,
        maxDb: Float = -15f,
        reactivity: Float = 1.0f,
    ) {
        val dt = computeClampedDt(nowMs)
        if (freqBytes.isEmpty() || timeDomain.isEmpty() || sampleRate <= 0f) {
            applyDecay(store, dt, isPlaying)
            return
        }

        ensureConfig(sampleRate, freqBytes.size, timeDomain.size, minDb, maxDb)
        clock += dt
        holdOnsets = max(0f, holdOnsets - dt)

        var sum = 0.0
        var squares = 0.0
        for (i in timeDomain.indices) {
            val s = timeDomain[i].toDouble()
            sum += s
            squares += s * s
        }
        val n = timeDomain.size.toDouble()
        val mean = sum / n
        val rms = sqrt(max(0.0, squares / n - mean * mean)).toFloat()

        val upper = min(14000f, sampleRate * 0.45f)
        val rawBass = bandEnergy(freqBytes, 40f, 220f)
        val rawMid = bandEnergy(freqBytes, 220f, 4000f)
        val rawTreble = bandEnergy(freqBytes, 4000f, upper)

        for (i in 0 until AudioReactivityStore.BAND_COUNT) {
            var p = 0f
            val sIdx = starts[i]
            val eIdx = ends[i]
            for (j in sIdx until eIdx) {
                val a = amplitude[freqBytes[j].coerceIn(0, 255)]
                p += a * a
            }
            bandSquares[i] = p
        }

        integrateBands(
            store = store,
            dt = dt,
            isPlaying = isPlaying,
            rms = rms,
            rawBass = rawBass,
            rawMid = rawMid,
            rawTreble = rawTreble,
            bandSquares = bandSquares,
            reactivity = reactivity,
        )

        readWaveform(rms, dt, timeDomain, store.wave64)
    }

    /**
     * Consumes the single packed `Float32Array(116)` produced by the JS analyser:
     * `[0..47]` raw log-spaced band squared-energy sums, `[48..50]` raw macro band amplitudes,
     * `[51..114]` 64 raw un-gained decimated PCM wave bin averages, `[115]` raw PCM RMS.
     *
     * Eliminates the 2,048-call `timeBuf` JS↔Wasm bridge loop while keeping 100% of the stateful
     * DSP math (AGC, onset flux, pre-compression reactivity, `dt` smoothing) in `commonMain`.
     */
    fun samplePackedFrame(
        packed: FloatArray,
        dtSec: Float,
        reactivity: Float,
        store: AudioReactivityStore,
    ) {
        samplePackedFrame(packed, dtSec, reactivity, store, isPlaying = true)
    }

    fun samplePackedFrame(
        packed: FloatArray,
        dtSec: Float,
        reactivity: Float,
        store: AudioReactivityStore,
        isPlaying: Boolean,
    ) {
        val dt = if (dtSec.isFinite() && dtSec > 0f) dtSec.coerceIn(0.002f, 0.05f) else 1f / 60f
        if (packed.size < PACKED_FRAME_SIZE) {
            applyDecay(store, dt, isPlaying)
            return
        }

        clock += dt
        holdOnsets = max(0f, holdOnsets - dt)

        val rms = finiteNonNegative(packed[115])
        for (i in 0 until AudioReactivityStore.BAND_COUNT) {
            bandSquares[i] = finiteNonNegative(packed[i])
        }

        integrateBands(
            store = store,
            dt = dt,
            isPlaying = isPlaying,
            rms = rms,
            rawBass = finiteNonNegative(packed[48]),
            rawMid = finiteNonNegative(packed[49]),
            rawTreble = finiteNonNegative(packed[50]),
            bandSquares = bandSquares,
            reactivity = reactivity,
        )

        // Packed wave bins are already decimated raw PCM averages: only AGC gain + `dt` smoothing.
        val gain = 1f / max(max(rms * 1.7f, reference * 0.2f), 0.001f)
        val smoothing = 1f - exp(-dt / 0.045f)
        for (i in 0 until AudioReactivityStore.WAVE_COUNT) {
            val raw = packed[51 + i]
            val scaled = (if (raw.isFinite()) raw else 0f) * gain
            val clamped = if (scaled > 1f) 1f else if (scaled < -1f) -1f else scaled
            store.wave64[i] += (clamped - store.wave64[i]) * smoothing
        }
    }

    /**
     * Shared DSP core: 75th-percentile AGC reference, envelope, macro bands, 48 log-band springs,
     * spectral-flux onset/kick, scene opacity, runtime status, and timestamped delay history.
     */
    private fun integrateBands(
        store: AudioReactivityStore,
        dt: Float,
        isPlaying: Boolean,
        rms: Float,
        rawBass: Float,
        rawMid: Float,
        rawTreble: Float,
        bandSquares: FloatArray,
        reactivity: Float,
    ) {
        val audible = rms > 0.00025f
        silenceTime = if (audible) 0f else silenceTime + dt
        silent = silenceTime > 0.12f

        updateStatistics(rms, dt)
        reference = follow(reference, wantedReference, dt, 1.2f, 3.5f)

        val sensitivity = reactivity.coerceIn(0.45f, 1.45f)
        val absoluteLoudness = compress(rms / 0.06f)
        val targetEnvelope = if (audible) {
            compress(rms / max(0.0015f, reference) * sensitivity) * 0.78f + absoluteLoudness * 0.22f
        } else {
            0f
        }
        store.envelope = follow(store.envelope, targetEnvelope, dt, 0.024f, 0.24f)

        val common = max(0.001f, reference * 0.32f)
        store.bass = follow(store.bass, if (audible) compress(rawBass / common * sensitivity) else 0f, dt, 0.025f, 0.22f)
        store.mid = follow(store.mid, if (audible) compress(rawMid / (common * 0.6f) * sensitivity) else 0f, dt, 0.045f, 0.27f)
        store.treble = follow(store.treble, if (audible) compress(rawTreble / (common * 0.22f) * sensitivity) else 0f, dt, 0.018f, 0.16f)

        var flux = 0f
        var lowFlux = 0f
        for (i in 0 until AudioReactivityStore.BAND_COUNT) {
            val value = sqrt(max(0f, bandSquares[i]))
            val positive = max(0f, value - previous[i])
            flux += positive
            if (i < 14) lowFlux += positive
            previous[i] = value

            means[i] = follow(means[i], value, dt, 2.5f, 5f)
            val localReference = common * 0.72f + min(common * 2f, means[i]) * 0.28f
            val target = if (audible) {
                compress(value / max(0.0005f, localReference) * sensitivity) * (0.7f + absoluteLoudness * 0.3f)
            } else {
                0f
            }
            store.bands48[i] = follow(store.bands48[i], target, dt, 0.018f, 0.16f)
        }

        val fluxTimeScale = ((1f / 60f) / max(0.004f, dt)).coerceIn(0.3f, 3f)
        lowFlux *= fluxTimeScale
        flux *= fluxTimeScale / (AudioReactivityStore.BAND_COUNT * max(reference, 0.002f))
        val difference = flux - fluxMean
        val historyWeight = 1f - exp(-dt / 2.5f)
        val threshold = max(0.012f, fluxMean + sqrt(max(0f, fluxVariance)) * 1.35f)
        store.onset = 0f
        store.kick = 0f
        if (audible && holdOnsets <= 0f && clock - lastOnset > 0.14f && flux > threshold) {
            store.onset = ((flux - threshold) / (threshold + 0.04f)).coerceIn(0f, 1f)
            store.kick = store.onset * (lowFlux / max(0.00001f, flux * AudioReactivityStore.BAND_COUNT * reference) * 2f).coerceIn(0f, 1f)
            lastOnset = clock
        }
        fluxMean += difference * historyWeight
        fluxVariance += (difference * difference - fluxVariance) * historyWeight

        val activeVisible = isPlaying && !silent
        store.isPlaying = isPlaying
        val fade = 1f - exp(-dt / (if (activeVisible) 0.1f else 0.25f))
        store.sceneOpacity += ((if (activeVisible) 1f else 0f) - store.sceneOpacity) * fade
        store.frameTick += 1L
        if (isPlaying) {
            store.audioStatus = AudioRuntimeStatus.PLAYING
        } else if (store.audioStatus == AudioRuntimeStatus.PLAYING) {
            store.audioStatus = AudioRuntimeStatus.SUSPENDED
        }
        store.pushBandHistory(clock, store.bands48)
    }

    fun sampleDecay(
        store: AudioReactivityStore,
        nowMs: Double,
        isPlaying: Boolean = false,
    ) {
        val dt = computeClampedDt(nowMs)
        applyDecay(store, dt, isPlaying)
    }

    private fun applyDecay(store: AudioReactivityStore, dt: Float, isPlaying: Boolean) {
        store.isPlaying = isPlaying
        if (isPlaying) {
            store.audioStatus = AudioRuntimeStatus.PLAYING
        } else if (store.audioStatus == AudioRuntimeStatus.PLAYING) {
            store.audioStatus = AudioRuntimeStatus.SUSPENDED
        }
        if (store.shouldParkForLtpo() && isSettledZero(store)) {
            return
        }
        clock += dt
        val k = exp(-dt / 0.17f)
        store.bass *= k
        store.mid *= k
        store.treble *= k
        store.envelope *= k
        store.onset = 0f
        store.kick = 0f
        silent = true
        for (i in store.bands48.indices) store.bands48[i] *= k
        for (i in store.wave64.indices) store.wave64[i] *= k

        val fade = 1f - exp(-dt / 0.25f)
        store.sceneOpacity += (0f - store.sceneOpacity) * fade
        if (!isPlaying && store.sceneOpacity < 0.005f) {
            val nextTick = store.frameTick + 1L
            store.resetToIdle()
            // Emit one final zeroed frame tick so Canvas clears residual glow cleanly.
            store.frameTick = nextTick
            return
        }
        store.frameTick += 1L
        store.pushBandHistory(clock, store.bands48)
    }

    private fun isSettledZero(store: AudioReactivityStore): Boolean {
        if (store.sceneOpacity != 0f ||
            store.bass != 0f ||
            store.mid != 0f ||
            store.treble != 0f ||
            store.envelope != 0f ||
            store.onset != 0f ||
            store.kick != 0f
        ) {
            return false
        }
        for (v in store.bands48) if (v != 0f) return false
        for (v in store.wave64) if (v != 0f) return false
        return true
    }

    private fun ensureConfig(
        sampleRate: Float,
        binCount: Int,
        fftSize: Int,
        minDb: Float,
        maxDb: Float,
    ) {
        if (configuredSampleRate == sampleRate &&
            configuredBinCount == binCount &&
            configuredFftSize == fftSize &&
            configuredMinDb == minDb &&
            configuredMaxDb == maxDb
        ) {
            return
        }
        configuredSampleRate = sampleRate
        configuredBinCount = binCount
        configuredFftSize = fftSize
        configuredMinDb = minDb
        configuredMaxDb = maxDb
        binHz = sampleRate / fftSize.toFloat()

        amplitude[0] = 0f
        val dbSpan = (maxDb - minDb).toDouble()
        for (i in 1 until 256) {
            amplitude[i] = 10.0.pow((minDb + (i / 255.0) * dbSpan) / 20.0).toFloat()
        }

        val upper = min(14000.0, sampleRate * 0.45)
        val ratio = upper / 40.0
        val maxStart = max(1, binCount - 1)
        val maxEnd = max(2, binCount)
        for (i in 0 until AudioReactivityStore.BAND_COUNT) {
            val low = 40.0 * ratio.pow(i.toDouble() / AudioReactivityStore.BAND_COUNT)
            val high = 40.0 * ratio.pow((i + 1).toDouble() / AudioReactivityStore.BAND_COUNT)
            val start = (low / binHz).roundToInt().coerceIn(1, maxStart)
            val end = max(start + 1, (high / binHz).roundToInt()).coerceIn(2, maxEnd)
            starts[i] = start
            ends[i] = end
        }
        previous.fill(0f)
        holdOnsets = 0.15f
    }

    private fun bandEnergy(freqBytes: IntArray, low: Float, high: Float): Float {
        val start = max(1, floor(low / binHz).toInt())
        val end = min(freqBytes.size, ceil(high / binHz).toInt())
        var sum = 0f
        for (i in start until end) {
            val a = amplitude[freqBytes[i].coerceIn(0, 255)]
            sum += a * a
        }
        return sqrt(sum)
    }

    private fun updateStatistics(rms: Float, dt: Float) {
        statisticsClock += dt
        if (statisticsClock < 0.1f || rms < 0.00025f) return
        statisticsClock %= 0.1f
        statistics[statisticsHead] = (20f * log10(rms)).coerceIn(-84f, -6f)
        statisticsHead = (statisticsHead + 1) % statistics.size
        statisticsCount = min(statistics.size, statisticsCount + 1)

        if (statisticsHead % 3 == 0 && statisticsCount > 0) {
            for (i in 0 until statisticsCount) {
                sorted[i] = statistics[i]
            }
            // In-place insertion sort on small buffer (<= 96 items) with zero allocation.
            for (i in 1 until statisticsCount) {
                val key = sorted[i]
                var j = i - 1
                while (j >= 0 && sorted[j] > key) {
                    sorted[j + 1] = sorted[j]
                    j--
                }
                sorted[j + 1] = key
            }
            val p75Idx = floor((statisticsCount - 1) * 0.75f).toInt().coerceIn(0, statisticsCount - 1)
            wantedReference = 10f.pow(sorted[p75Idx] / 20f).coerceIn(0.0015f, 0.18f)
        }
    }

    private fun readWaveform(rms: Float, dt: Float, time: FloatArray, outWave: FloatArray) {
        var anchor = 0
        var best = Float.POSITIVE_INFINITY
        val searchEnd = min(512, time.size / 3)
        for (i in 1 until searchEnd) {
            if (time[i - 1] <= 0f && time[i] > 0f) {
                val score = abs(time[i] - time[i - 1]) + i * 0.000003f
                if (score < best) {
                    best = score
                    anchor = i
                }
            }
        }
        val windowLength = min(1024, time.size - anchor - 1).coerceAtLeast(1)
        val stride = windowLength.toFloat() / outWave.size.toFloat()
        val smoothing = 1f - exp(-dt / 0.045f)
        val gain = 1f / max(max(rms * 1.7f, reference * 0.2f), 0.001f)
        for (i in outWave.indices) {
            val from = (anchor + floor(i * stride).toInt()).coerceIn(0, time.lastIndex)
            val to = min(time.size, from + max(1, floor(stride).toInt()))
            var sum = 0f
            for (j in from until to) sum += time[j]
            val value = ((sum / max(1, to - from)) * gain).coerceIn(-1f, 1f)
            outWave[i] += (value - outWave[i]) * smoothing
        }
    }

    private fun follow(x: Float, target: Float, dt: Float, attack: Float, release: Float): Float =
        x + (target - x) * (1f - exp(-dt / (if (target > x) attack else release)))

    private fun compress(x: Float): Float =
        min(1.15f, (ln(1.0 + max(0f, x) * 2.0) / LN_5).toFloat())

    private companion object {
        const val LN_5 = 1.6094379124341003
        const val PACKED_FRAME_SIZE = 116
    }
}

private fun finiteNonNegative(value: Float): Float = if (value.isFinite() && value > 0f) value else 0f

interface MinkoiMediaBridge {
    // Audio
    fun loadTrack(url: String, autoPlay: Boolean, crossfade: Boolean)
    fun play()
    fun pause()
    fun seekTo(seconds: Double)
    fun setVolume(percent: Int)
    fun setMuted(muted: Boolean)
    fun setPlaybackRate(rate: Float)
    fun getCurrentTimeSec(): Double
    fun getDurationSec(): Double
    fun isActuallyPlaying(): Boolean
    fun consumeTrackEnded(): Boolean

    // DSP / Fades
    fun setEqBandGain(bandIndex: Int, db: Float)
    fun setEqGains(gains: List<Float>)
    fun setCrossfadeEnabled(enabled: Boolean)
    fun fadeOutAndPause(durationSec: Float, onPaused: () -> Unit)
    fun cancelActiveFade()

    /**
     * Fills [store] from the platform analyser. `reactivity` is the pre-compression visual
     * sensitivity (`0.45f..1.45f`) applied inside [AudioReactivityEngine] so UI code never
     * multiplies post-compression levels again.
     */
    fun sampleAudioReactivityInto(
        store: AudioReactivityStore,
        nowMs: Double,
        reactivity: Float = 1.0f,
    )

    // Assets & Lyrics
    /** Stage-1 core fonts (latin/VI/mono/icon). */
    suspend fun loadCoreFonts(): MinkoiFontPack = MinkoiFontPack()

    /** Stage-2 Japanese pack built on top of [base]; a failed Stage 2 never freezes Stage 1. */
    suspend fun loadJpFonts(base: MinkoiFontPack): MinkoiFontPack = base

    /** Backwards-compatible combined two-stage load. */
    suspend fun loadFonts(): MinkoiFontPack = loadJpFonts(loadCoreFonts())

    /** Viewport-capped decode; the physical pixel cap defaults to 2048. */
    suspend fun loadImageBitmap(url: String): ImageBitmap? =
        loadImageBitmap(url, DEFAULT_MAX_PHYSICAL_PX)

    suspend fun loadImageBitmap(url: String, maxPhysicalPx: Int, speculative: Boolean = false): ImageBitmap?

    /** Fetch ahead; the gallery owns the decoded bitmap and schedules conversion on a free frame. */
    suspend fun prepareAvatar(url: String): () -> ImageBitmap? {
        val bitmap = loadImageBitmap(url)
        return { bitmap }
    }

    suspend fun fetchText(url: String): String?

    /** Network-first lyrics JSON with hardened Cache Storage fallback. */
    suspend fun fetchLyricsJson(url: String): String? = fetchText(url)

    fun pickTextFile(accept: String, onLoaded: (filename: String, text: String) -> Unit)
    fun downloadTextFile(filename: String, content: String)

    // Platform / OS
    fun readStorage(key: String): String?
    fun writeStorage(key: String, value: String)
    suspend fun fetchDiscordPresence(discordId: String): DiscordPresenceState?
    fun setZenWakeLock(enabled: Boolean)
    fun captureSnapshotPng(persona: MinkoiPersona, track: MinkoiTrack)

    /** Async snapshot capture reporting success plus a user-facing notice. */
    fun captureSnapshotPng(
        persona: MinkoiPersona,
        track: MinkoiTrack,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        captureSnapshotPng(persona, track)
        onResult(true, "")
    }

    fun updateMediaSession(track: MinkoiTrack, persona: MinkoiPersona, isPlaying: Boolean)
    fun copyToClipboard(text: String): Boolean

    /** Invokes Web Share API if available and returns true, or false when unavailable. */
    fun shareProfile(title: String, text: String, url: String): Boolean
    fun openExternalUrl(url: String)
    fun playUiSfx(kind: String)
    fun triggerHaptic(durationMs: Int)
    fun isDocumentHidden(): Boolean
    fun getCurrentClockText(): String

    // Silent hardware / environment probe (capability flags stay strictly internal)
    /** Silent WebGL/CPU/RAM probe. Hardware strings must NEVER reach UI text. */
    fun probeHardwareProfile(): HardwareCapabilityProfile = HardwareCapabilityProfile()

    fun isReducedMotionPreferred(): Boolean = false
    fun observeReducedMotion(onChange: (Boolean) -> Unit): () -> Unit = { }
    fun isHapticSupported(): Boolean = false
    fun isFinePointerDesktop(): Boolean = false
    fun isSystemLightMode(): Boolean = false

    /** Registers a live `prefers-color-scheme: light` observer; returns an unregister lambda. */
    fun observeSystemLightMode(onChange: (Boolean) -> Unit): () -> Unit = { }

    // Document chrome
    fun setDocumentTitle(title: String) {}
    fun setThemeColor(hexColor: String) {}

    /** Updates `html[data-theme]` plus the theme-color meta in one synchronized step. */
    fun setDocumentTheme(isDark: Boolean) {
        setThemeColor(if (isDark) "#0a0c12" else "#f5f2ea")
    }

    /** Returns the canonical share URL, or [fallbackUrl] on `file://`/loopback hosts. */
    fun getShareUrl(fallbackUrl: String): String = fallbackUrl

    // Connection-gated prefetch & repeat-one lifecycle
    fun prefetchNextAudio(url: String) {}
    fun restartForRepeatOne() {}
    fun cancelPendingRepeatSeek() {}

    /** Registers an `<audio>` error/clear callback; the returned lambda unregisters it. */
    fun setAudioErrorCallback(
        onError: (code: Int, message: String) -> Unit,
        onCleared: () -> Unit,
    ): () -> Unit = { }

    fun registerKeyboardHandler(
        handler: (key: String, shift: Boolean, ctrlOrMeta: Boolean, inInput: Boolean) -> Boolean,
    )
    fun setExternalPlaybackCallbacks(
        onPlayingChanged: (Boolean) -> Unit,
        onSeeked: (Double) -> Unit,
        onPrevTrack: () -> Unit,
        onNextTrack: () -> Unit,
    ): () -> Unit = {}
    fun notifyAppMounted()

    companion object {
        const val DEFAULT_MAX_PHYSICAL_PX = 2048
        const val AVATAR_MAX_PHYSICAL_PX = 384
    }
}
