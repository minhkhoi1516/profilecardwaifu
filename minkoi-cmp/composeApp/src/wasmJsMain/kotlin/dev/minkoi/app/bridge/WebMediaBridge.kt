@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.perf.HardwareCapabilityProfile
import dev.minkoi.app.perf.classifyLegacyOrWeakGpu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Canvas
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.min

class WebMediaBridge : MinkoiMediaBridge {
    private val fadeGate = FadeGenerationGate()
    private val reactivityEngine = AudioReactivityEngine()
    private val playbackEventGate = ExternalPlaybackEventGate()

    private var trackEndedFlag = false
    private var volumePercent = 45
    private var isMuted = false
    private var playbackRate = 1.0f
    private var crossfadeEnabled = true
    private val eqBandGains = FloatArray(5)

    private var crossfadeTimerId = 0
    private var sleepFadeTimerId = 0
    private var sleepFadeIntervalId = 0
    private var playAttemptGen = 0L

    private var cachedFontPack: MinkoiFontPack? = null
    private var zenWakeLockRequested = false
    private var wakeLockSentinel: JsAny? = null
    private var wakeLockGeneration = 0L
    private var wakeLockVisibilityRegistered = false

    private var keyboardHandler: ((String, Boolean, Boolean, Boolean) -> Boolean)? = null
    private var keyboardListenerInstalled = false

    private var externalCallbackGen = 0L
    private var onExternalPlayingChanged: ((Boolean) -> Unit)? = null
    private var onExternalSeeked: ((Double) -> Unit)? = null
    private var onExternalPrevTrack: (() -> Unit)? = null
    private var onExternalNextTrack: (() -> Unit)? = null

    private val audioErrorGate = AudioElementErrorGate()
    private val bridgeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val inflightImages = mutableMapOf<String, Deferred<FetchedBuffer?>>()
    private var latestImageUrl: String? = null
    private var latestImageBytes: FetchedBuffer? = null
    private val imageLru = LinkedHashMap<String, ImageBitmap>()
    private val wallpaperWorker = WallpaperWorker()
    private val decodeLock = Mutex()
    private var onAudioError: ((Int, String) -> Unit)? = null
    private var onAudioCleared: (() -> Unit)? = null
    private var audioErrorCallbackGen = 0L
    private var browserBuffering = false
    private var repeatSeekTimerId = 0
    private var repeatRestartGen = 0L
    private var cachedHardwareProfile: HardwareCapabilityProfile? = null
    private var lastPackedSampleMs = Double.NaN
    private var packedFft = FloatArray(PACKED_FRAME_SIZE)
    private var autoRetriedRawUrl = false
    private var currentLoadEncodedUrl = ""
    private var currentLoadRawUrl = ""

    private val audioState: JsAny = jsCreateAudioState(
        onEnded = {
            if (crossfadeTimerId == 0 && !playbackEventGate.isSwitchingTrack) {
                trackEndedFlag = true
            }
        },
        onPlay = {
            playbackEventGate.isCrossfading = crossfadeTimerId != 0
            if (playbackEventGate.shouldEmitPlayingChange(playing = true)) {
                onExternalPlayingChanged?.invoke(true)
            }
        },
        onPause = {
            playbackEventGate.isCrossfading = crossfadeTimerId != 0
            if (!trackEndedFlag && !jsIsAudioEnded(audioState) &&
                playbackEventGate.shouldEmitPlayingChange(playing = false)
            ) {
                onExternalPlayingChanged?.invoke(false)
            }
        },
        onSeeked = { sec ->
            playbackEventGate.isCrossfading = crossfadeTimerId != 0
            if (playbackEventGate.shouldEmitSeeked(sec)) {
                onExternalSeeked?.invoke(sec)
            }
        },
        onWaiting = { browserBuffering = true },
        onPlayingNow = { browserBuffering = false },
        onCleared = { onAudioCleared?.invoke() },
        onError = { code, message ->
            val generation = audioErrorGate.currentGeneration
            val src = jsAudioCurrentSrc(audioState)
            if (audioErrorGate.shouldHandleError(generation, src)) {
                val canRetry = audioErrorGate.shouldRetryRawUrl(
                    generation = generation,
                    rawUrl = currentLoadRawUrl,
                    encodedUrl = currentLoadEncodedUrl,
                    alreadyRetried = autoRetriedRawUrl,
                )
                if (canRetry) {
                    autoRetriedRawUrl = true
                    jsLoadAudioTrack(audioState, currentLoadRawUrl, playbackRate.toDouble())
                } else {
                    browserBuffering = false
                    onAudioError?.invoke(code, message)
                }
            }
        },
    )

    init {
        applyVolumeAndGainImmediate()
    }

    private fun volumeRatio(): Double =
        if (isMuted) 0.0 else (volumePercent.coerceIn(0, 100) / 100.0)

    private fun volumeGainTarget(): Double {
        val requested = volumeRatio()
        val elemVol = jsGetAudioVolume(audioState)
        return if (elemVol > 0.0) {
            min(1.0, requested / elemVol)
        } else if (requested == 0.0) {
            0.0
        } else {
            1.0
        }
    }

    private fun clearFadeTimers() {
        if (crossfadeTimerId != 0) {
            jsClearTimeout(crossfadeTimerId)
            crossfadeTimerId = 0
        }
        playbackEventGate.isCrossfading = false
        if (sleepFadeTimerId != 0) {
            jsClearTimeout(sleepFadeTimerId)
            sleepFadeTimerId = 0
        }
        if (sleepFadeIntervalId != 0) {
            jsClearInterval(sleepFadeIntervalId)
            sleepFadeIntervalId = 0
        }
    }

    private fun applyVolumeAndGainImmediate() {
        val elemVol = volumeRatio()
        jsSetAudioVolume(audioState, elemVol)
        val targetGain = volumeGainTarget()
        jsRestoreGainImmediate(audioState, targetGain)
    }

    private fun ensureAudioGraph() {
        val elemVol = volumeRatio()
        jsSetAudioVolume(audioState, elemVol)
        val targetGain = volumeGainTarget()
        jsInitAudioContext(
            audioState,
            targetGain,
            eqBandGains[0].toDouble(),
            eqBandGains[1].toDouble(),
            eqBandGains[2].toDouble(),
            eqBandGains[3].toDouble(),
            eqBandGains[4].toDouble(),
        )
    }

    private fun loadTrackImmediate(url: String, autoPlay: Boolean) {
        playAttemptGen += 1L
        trackEndedFlag = false
        repeatRestartGen += 1L
        if (repeatSeekTimerId != 0) {
            jsClearTimeout(repeatSeekTimerId)
            repeatSeekTimerId = 0
        }
        reactivityEngine.reset(trackChange = true)
        val encoded = safeEncodeUrl(url)
        currentLoadRawUrl = url
        currentLoadEncodedUrl = encoded
        autoRetriedRawUrl = false
        browserBuffering = false
        audioErrorGate.beginLoad(encoded)
        playbackEventGate.isSwitchingTrack = true
        try {
            jsLoadAudioTrack(audioState, encoded, playbackRate.toDouble())
        } finally {
            playbackEventGate.isSwitchingTrack = false
        }
        if (autoPlay) {
            playInternal()
        }
    }

    private fun playInternal() {
        val attemptGen = ++playAttemptGen
        ensureAudioGraph()
        jsPlayAudio(audioState, playbackRate.toDouble()) { errName ->
            if (attemptGen == playAttemptGen &&
                errName != "AbortError" &&
                !playbackEventGate.isSwitchingTrack &&
                crossfadeTimerId == 0 &&
                !isActuallyPlaying()
            ) {
                onExternalPlayingChanged?.invoke(false)
            }
        }
    }

    override fun loadTrack(url: String, autoPlay: Boolean, crossfade: Boolean) {
        val canCrossfade = crossfade &&
            crossfadeEnabled &&
            !isMuted &&
            volumePercent > 0 &&
            jsCanCrossfade(audioState)
        if (canCrossfade) {
            clearFadeTimers()
            val token = fadeGate.beginFade()
            playbackEventGate.isCrossfading = true
            jsRampGain(audioState, 0.001, 0.48)
            crossfadeTimerId = jsSetTimeout(500) {
                if (!fadeGate.isCurrent(token)) return@jsSetTimeout
                crossfadeTimerId = 0
                playbackEventGate.isCrossfading = false
                fadeGate.cancelAll()
                loadTrackImmediate(url, autoPlay)
                val targetGain = volumeGainTarget()
                if (autoPlay && targetGain > 0.001) {
                    jsStartFadeInRamp(audioState, targetGain, 0.52)
                } else {
                    applyVolumeAndGainImmediate()
                }
            }
        } else {
            cancelActiveFade()
            loadTrackImmediate(url, autoPlay)
        }
    }

    override fun play() {
        cancelActiveFade()
        playInternal()
    }

    override fun pause() {
        playAttemptGen += 1L
        cancelActiveFade()
        jsPauseAudio(audioState)
    }

    override fun seekTo(seconds: Double) {
        if (!seconds.isFinite() || crossfadeTimerId != 0) return
        val dur = getDurationSec()
        val clamped = if (dur > 0.0) seconds.coerceIn(0.0, dur) else seconds.coerceAtLeast(0.0)
        jsSetCurrentTime(audioState, clamped)
        reactivityEngine.reset(trackChange = false)
    }

    override fun setVolume(percent: Int) {
        volumePercent = percent.coerceIn(0, 100)
        syncVolumeAfterUserAdjustment()
    }

    override fun setMuted(muted: Boolean) {
        isMuted = muted
        syncVolumeAfterUserAdjustment()
    }

    private fun syncVolumeAfterUserAdjustment() {
        if (sleepFadeTimerId != 0 || sleepFadeIntervalId != 0 || crossfadeTimerId == 0) {
            cancelActiveFade()
        } else {
            // An outgoing crossfade skip is pending: preserve the skip timer and never jump volume upward mid-fade.
            val requested = volumeRatio()
            val currentVol = jsGetAudioVolume(audioState)
            if (isMuted || volumePercent == 0) {
                jsSetAudioVolume(audioState, 0.0)
                jsRestoreGainImmediate(audioState, 0.0)
            } else if (!currentVol.isFinite() || requested < currentVol) {
                jsSetAudioVolume(audioState, requested)
            }
        }
    }

    override fun setPlaybackRate(rate: Float) {
        if (!rate.isFinite()) return
        playbackRate = rate.coerceIn(0.25f, 4.0f)
        jsSetPlaybackRate(audioState, playbackRate.toDouble())
    }

    override fun getCurrentTimeSec(): Double {
        if (crossfadeTimerId != 0) return 0.0
        val t = jsGetCurrentTime(audioState)
        return if (t.isFinite() && t >= 0.0) t else 0.0
    }

    override fun getDurationSec(): Double {
        if (crossfadeTimerId != 0) return 0.0
        val d = jsGetDuration(audioState)
        return if (d.isFinite() && d >= 0.0) d else 0.0
    }

    override fun isActuallyPlaying(): Boolean = jsIsActuallyPlaying(audioState)

    override fun consumeTrackEnded(): Boolean {
        val ended = trackEndedFlag
        trackEndedFlag = false
        return ended
    }

    override fun setEqBandGain(bandIndex: Int, db: Float) {
        if (bandIndex !in 0..4 || !db.isFinite()) return
        val clamped = db.coerceIn(-12f, 12f)
        eqBandGains[bandIndex] = clamped
        jsSetEqBandGain(audioState, bandIndex, clamped.toDouble(), 0.08)
    }

    override fun setEqGains(gains: List<Float>) {
        for (i in 0..4) {
            val raw = gains.getOrNull(i) ?: 0f
            val clamped = if (raw.isFinite()) raw.coerceIn(-12f, 12f) else 0f
            eqBandGains[i] = clamped
            jsSetEqBandGain(audioState, i, clamped.toDouble(), 0.12)
        }
    }

    override fun setCrossfadeEnabled(enabled: Boolean) {
        crossfadeEnabled = enabled
    }

    override fun fadeOutAndPause(durationSec: Float, onPaused: () -> Unit) {
        clearFadeTimers()
        val token = fadeGate.beginFade()
        if (durationSec <= 0f) {
            if (!fadeGate.isCurrent(token)) return
            fadeGate.cancelAll()
            jsPauseAudio(audioState)
            applyVolumeAndGainImmediate()
            onPaused()
            return
        }

        if (jsIsAudioContextRunning(audioState)) {
            jsRampGain(audioState, 0.0001, durationSec.toDouble())
            val timeoutMs = (durationSec * 1000f).toInt().coerceAtLeast(16) + 150
            sleepFadeTimerId = jsSetTimeout(timeoutMs) {
                if (!fadeGate.isCurrent(token)) return@jsSetTimeout
                sleepFadeTimerId = 0
                fadeGate.cancelAll()
                jsPauseAudio(audioState)
                applyVolumeAndGainImmediate()
                onPaused()
            }
        } else {
            val targetVol = volumeRatio()
            val steps = 25
            val stepMs = ((durationSec * 1000f) / steps).toInt().coerceAtLeast(16)
            var currentStep = 0
            sleepFadeIntervalId = jsSetInterval(stepMs) {
                if (!fadeGate.isCurrent(token)) {
                    if (sleepFadeIntervalId != 0) {
                        jsClearInterval(sleepFadeIntervalId)
                        sleepFadeIntervalId = 0
                    }
                    return@jsSetInterval
                }
                currentStep += 1
                val nextVol = (targetVol * (1.0 - currentStep.toDouble() / steps)).coerceAtLeast(0.0)
                jsSetAudioVolume(audioState, nextVol)
                if (currentStep >= steps) {
                    if (sleepFadeIntervalId != 0) {
                        jsClearInterval(sleepFadeIntervalId)
                        sleepFadeIntervalId = 0
                    }
                    fadeGate.cancelAll()
                    jsPauseAudio(audioState)
                    applyVolumeAndGainImmediate()
                    onPaused()
                }
            }
        }
    }

    override fun cancelActiveFade() {
        fadeGate.cancelAll()
        clearFadeTimers()
        applyVolumeAndGainImmediate()
    }

    override fun sampleAudioReactivityInto(
        store: AudioReactivityStore,
        nowMs: Double,
        reactivity: Float,
    ) {
        val playing = isActuallyPlaying()
        if (playing && jsSamplePackedAnalyser(audioState)) {
            val packedBuffer = jsGetPackedBuffer(audioState)
            if (packedBuffer != null) {
                for (i in 0 until PACKED_FRAME_SIZE) {
                    packedFft[i] = jsReadFloat32At(packedBuffer, i)
                }
                val dt = if (lastPackedSampleMs.isFinite() && nowMs >= lastPackedSampleMs) {
                    ((nowMs - lastPackedSampleMs) / 1000.0).toFloat()
                } else {
                    1f / 60f
                }
                lastPackedSampleMs = nowMs
                reactivityEngine.samplePackedFrame(
                    packed = packedFft,
                    dtSec = dt,
                    reactivity = reactivity,
                    store = store,
                    isPlaying = true,
                )
                store.audioStatus = if (browserBuffering) {
                    AudioRuntimeStatus.BUFFERING
                } else {
                    AudioRuntimeStatus.PLAYING
                }
                return
            }
        }
        lastPackedSampleMs = Double.NaN
        reactivityEngine.sampleDecay(store = store, nowMs = nowMs, isPlaying = playing)
        if (browserBuffering) {
            store.audioStatus = AudioRuntimeStatus.BUFFERING
        }
    }

    override suspend fun loadCoreFonts(): MinkoiFontPack {
        cachedFontPack?.let { return it }

        val result = coroutineScope {
            val bv400 = async { loadSkikoFont("fonts/BeVietnamPro-400.ttf", FontWeight.Normal) }
            val bv500 = async { loadSkikoFont("fonts/BeVietnamPro-500.ttf", FontWeight.Medium) }
            val bv600 = async { loadSkikoFont("fonts/BeVietnamPro-600.ttf", FontWeight.SemiBold) }
            val bv700 = async { loadSkikoFont("fonts/BeVietnamPro-700.ttf", FontWeight.Bold) }
            val bv800 = async { loadSkikoFont("fonts/BeVietnamPro-800.ttf", FontWeight.ExtraBold) }

            val jbm500 = async { loadSkikoFont("fonts/JetBrainsMonoNL-500.ttf", FontWeight.Medium) }
            val jbm600 = async { loadSkikoFont("fonts/JetBrainsMonoNL-600.ttf", FontWeight.SemiBold) }
            val jbm700 = async { loadSkikoFont("fonts/JetBrainsMonoNL-700.ttf", FontWeight.Bold) }

            val faSolid = async { loadSkikoFont("fonts/fa-solid-900.ttf", FontWeight.Black) }
            val faRegular = async { loadSkikoFont("fonts/fa-regular-400.ttf", FontWeight.Normal) }
            val faBrands = async { loadSkikoFont("fonts/fa-brands-400.ttf", FontWeight.Normal) }

            val beVietnamFonts = listOfNotNull(bv400.await(), bv500.await(), bv600.await(), bv700.await(), bv800.await())
            val monoFonts = listOfNotNull(jbm500.await(), jbm600.await(), jbm700.await())
            val faSolidFonts = listOfNotNull(faSolid.await())
            val faRegularFonts = listOfNotNull(faRegular.await())
            val faBrandsFonts = listOfNotNull(faBrands.await())

            val coreComplete = beVietnamFonts.size == 5 &&
                monoFonts.size == 3 &&
                faSolidFonts.size == 1 &&
                faRegularFonts.size == 1 &&
                faBrandsFonts.size == 1

            val beVietnamFamily = if (beVietnamFonts.isNotEmpty()) FontFamily(beVietnamFonts) else FontFamily.SansSerif
            val pack = MinkoiFontPack(
                display = beVietnamFamily,
                sans = beVietnamFamily,
                mono = if (monoFonts.isNotEmpty()) FontFamily(monoFonts) else FontFamily.Monospace,
                jp = FontFamily.SansSerif,
                faSolid = if (faSolidFonts.isNotEmpty()) FontFamily(faSolidFonts) else FontFamily.Default,
                faRegular = if (faRegularFonts.isNotEmpty()) FontFamily(faRegularFonts) else FontFamily.Default,
                faBrands = if (faBrandsFonts.isNotEmpty()) FontFamily(faBrandsFonts) else FontFamily.Default,
                isJpLoaded = false,
            )
            if (coreComplete) {
                cachedFontPack = pack
            }
            pack
        }
        return result
    }

    override suspend fun loadJpFonts(base: MinkoiFontPack): MinkoiFontPack {
        val existing = cachedFontPack
        if (existing != null && existing.isJpLoaded) return existing

        val jpFonts = coroutineScope {
            val zmg500 = async { loadSkikoFont("fonts/ZenMaruGothic-500.ttf", FontWeight.Medium) }
            val zmg700 = async { loadSkikoFont("fonts/ZenMaruGothic-700.ttf", FontWeight.Bold) }
            listOfNotNull(zmg500.await(), zmg700.await())
        }
        val merged = base.copy(
            jp = if (jpFonts.isNotEmpty()) FontFamily(jpFonts) else base.jp,
            isJpLoaded = true,
        )
        cachedFontPack = merged
        return merged
    }

    override suspend fun loadFonts(): MinkoiFontPack = loadJpFonts(loadCoreFonts())

    private suspend fun loadSkikoFont(path: String, weight: FontWeight): Font? {
        val bytes = fetchBytes(path) ?: return null
        return try {
            SkikoFont(identity = path, data = bytes, weight = weight)
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun loadImageBitmap(url: String, maxPhysicalPx: Int, speculative: Boolean): ImageBitmap? {
        val encoded = safeEncodeUrl(url)
        if (encoded.isEmpty()) return null
        val isBanner = encoded.startsWith("banners-4k/") || MinkoiCatalog.hasNativeBannerPool(encoded)
        val maxEdge = if (isBanner) 3840 else 2048
        val bucket = sizeBucketPx(maxPhysicalPx, maxEdge)
        val key = "$encoded|$bucket"
        imageLru.remove(key)?.let { cached ->
            imageLru[key] = cached
            return cached
        }

        val scaledBanner = isBanner && bucket <= CODEC_SCALE_LIMIT
        val profile = cachedHardwareProfile
        // Mitchell needs a full source raster and a transfer buffer. On low-core
        // machines it also competes with the renderer for several seconds.
        val useWorker = isBanner && imageLru.isNotEmpty() && profile != null &&
            profile.hardwareConcurrency >= 4 && profile.deviceMemoryGb >= 4f && profile.allowPrefetch() &&
            (scaledBanner || (profile.hardwareConcurrency >= 8 && jsHasLargeRasterBudget()))
        // Overlap worker startup with a requested download. A hover alone must
        // not start a worker until its image has arrived and is still needed.
        if (useWorker && !speculative) wallpaperWorker.start()

        // Only the fetch outlives its callers. An abandoned hover or obsolete resize
        // must not start a synchronous Skia decode when the response arrives.
        val bytes = fetchImageBuffer(encoded) ?: return null
        val skiko = if (scaledBanner || useWorker) skikoModule() else null
        currentCoroutineContext().ensureActive()
        // Queue only compressed data. Cancelled hovers leave the queue before
        // allocating a raster, and a click can use a decode already in progress.
        return decodeLock.withLock {
            imageLru[key]?.let { return@withLock it }
            val background = if (useWorker && skiko != null) wallpaperWorker.decode(skiko, bytes.u8, bucket) else null
            val bitmap = background ?: run {
                currentCoroutineContext().ensureActive()
                val scaled = if (scaledBanner && skiko != null) bytes.decode(skiko, bucket, scaleWebp = true) else null
                scaled?.asComposeImageBitmap() ?: decodeCapped(bytes.toByteArray(), bucket)
            }
            if (bitmap == null) {
                if (latestImageBytes === bytes) latestImageBytes = null
                return@withLock null
            }
            imageLru[key] = bitmap
            trimImageLru()
            currentCoroutineContext().ensureActive()
            bitmap
        }
    }

    private suspend fun fetchImageBuffer(encoded: String): FetchedBuffer? {
        // Keep one bounded compressed response across the hover -> click handoff
        // and viewport bucket changes. Older responses must not displace it.
        if (latestImageUrl != encoded) {
            latestImageUrl = encoded
            latestImageBytes = null
        }
        latestImageBytes?.let { return it }
        val deferred = inflightImages[encoded] ?: bridgeScope.async(start = CoroutineStart.LAZY) {
            fetchBuffer(encoded)?.also { bytes ->
                if (latestImageUrl == encoded && bytes.length <= 2 * 1024 * 1024) latestImageBytes = bytes
            }
        }.also { created ->
            inflightImages[encoded] = created
            created.invokeOnCompletion {
                if (inflightImages[encoded] === created) inflightImages.remove(encoded)
            }
        }
        return deferred.await()
    }

    private fun sizeBucketPx(maxPhysicalPx: Int, maxEdge: Int): Int {
        val capped = maxPhysicalPx.coerceIn(64, maxEdge)
        return ((capped + 255) / 256) * 256
    }

    private fun trimImageLru() {
        val limit = recommendedImageCacheLimit()
        val megabytes = if ((cachedHardwareProfile?.deviceMemoryGb ?: 8f) <= 4f) 48 else 80
        val byteBudget = megabytes * 1024L * 1024L
        fun bytes(bitmap: ImageBitmap) = bitmap.width.toLong() * bitmap.height * 4
        var retainedBytes = imageLru.values.sumOf(::bytes)
        val entries = imageLru.entries.iterator()
        while (imageLru.size > 1 && (imageLru.size > limit || retainedBytes > byteBudget)) {
            retainedBytes -= bytes(entries.next().value)
            entries.remove()
        }
    }

    private fun recommendedImageCacheLimit(): Int {
        val memoryGb = cachedHardwareProfile?.deviceMemoryGb ?: 8f
        return if (memoryGb <= 4f) 4 else if (memoryGb <= 8f) 6 else 8
    }

    override suspend fun prepareAvatar(url: String): () -> ImageBitmap? {
        // The root keeps all avatars for its lifetime. They need no second owner in
        // the wallpaper LRU (and must not evict the active/prefetched wallpapers).
        val bytes = fetchBuffer(safeEncodeUrl(url))
        val skiko = skikoModule()
        return {
            bytes?.let {
                val limit = MinkoiMediaBridge.DEFAULT_MAX_PHYSICAL_PX
                it.decode(skiko, limit, scaleWebp = false)?.asComposeImageBitmap()
                    ?: decodeCapped(it.toByteArray(), limit)
            }
        }
    }

    internal companion object {
        const val CODEC_SCALE_LIMIT = 2048

        fun decodeCapped(bytes: ByteArray, maxPhysicalPx: Int): ImageBitmap? {
            var fullRes: Image? = null
            var output: Bitmap? = null
            var canvas: Canvas? = null
            return try {
                val decoded = Image.makeFromEncoded(bytes).also { fullRes = it }
                val width = decoded.width
                val height = decoded.height
                if (width <= 0 || height <= 0) return null
                val longest = maxOf(width, height)
                if (longest <= maxPhysicalPx) return decoded.toComposeImageBitmap()
                val scale = maxPhysicalPx.toFloat() / longest.toFloat()
                val targetW = (width * scale).toInt().coerceAtLeast(1)
                val targetH = (height * scale).toInt().coerceAtLeast(1)
                // Draw Mitchell directly into the final pixels. Taking a surface
                // snapshot and reading it back would duplicate the entire raster.
                val raster = Bitmap().also { output = it }
                // Match Compose's RGBA readback even when Skia's N32 is BGRA.
                val info = ImageInfo.makeN32Premul(targetW, targetH).withColorType(ColorType.RGBA_8888)
                if (!raster.allocPixels(info)) return null
                raster.erase(0)
                val target = Canvas(raster).also { canvas = it }
                target.drawImageRect(
                    decoded,
                    Rect.makeWH(width.toFloat(), height.toFloat()),
                    Rect.makeWH(targetW.toFloat(), targetH.toFloat()),
                    SamplingMode.MITCHELL,
                    null,
                    true,
                )
                target.close()
                canvas = null
                raster.setImmutable().asComposeImageBitmap().also { output = null }
            } catch (_: Throwable) {
                null
            } finally {
                try { canvas?.close() } catch (_: Throwable) {}
                try { output?.close() } catch (_: Throwable) {}
                try { fullRes?.close() } catch (_: Throwable) {}
            }
        }
    }

    @OptIn(InternalSkikoApi::class)
    private suspend fun skikoModule(): JsAny = awaitSkiko.await<JsAny>()

    override suspend fun fetchText(url: String): String? = suspendCancellableCoroutine { cont ->
        jsFetchText(safeEncodeUrl(url)) { ok, text ->
            if (cont.isActive) {
                cont.resume(if (ok) text else null)
            }
        }
    }

    override suspend fun fetchLyricsJson(url: String): String? = suspendCancellableCoroutine { cont ->
        jsFetchLyricsJson(safeEncodeUrl(url)) { ok, text ->
            if (cont.isActive) {
                cont.resume(if (ok && text.isNotEmpty()) text else null)
            }
        }
    }

    private suspend fun fetchBuffer(url: String): FetchedBuffer? = suspendCancellableCoroutine { cont ->
        jsFetchBytes(url) { ok, u8, len ->
            if (!cont.isActive) return@jsFetchBytes
            cont.resume(if (ok && u8 != null && len > 0) FetchedBuffer(u8, len) else null)
        }
    }

    private suspend fun fetchBytes(url: String): ByteArray? = fetchBuffer(url)?.toByteArray()

    internal class FetchedBuffer(val u8: JsAny, val length: Int) {
        /** Both the UI and the worker use the same Skia codec and sampling. Caller owns the bitmap. */
        fun decode(skiko: JsAny, maxPhysicalPx: Int, scaleWebp: Boolean): Bitmap? {
            var data: Data? = null
            var codec: Codec? = null
            var bitmap: Bitmap? = null
            return try {
                val storage = Data.makeUninitialized(length).also { data = it }
                val encoded = if (storage.size == length &&
                    jsCopyToSkiko(skiko, u8, storage.writableData(), length)
                ) {
                    storage
                } else {
                    data = null
                    storage.close()
                    Data.makeFromBytes(toByteArray()).also { data = it }
                }
                val decoder = Codec.makeFromData(encoded).also { codec = it }
                val source = decoder.imageInfo
                val longest = maxOf(source.width, source.height)
                if (minOf(source.width, source.height) <= 0) return null
                if (longest > maxPhysicalPx && !scaleWebp) return null
                val scale = minOf(1f, maxPhysicalPx.toFloat() / longest)
                val width = (source.width * scale).toInt().coerceAtLeast(1)
                val height = (source.height * scale).toInt().coerceAtLeast(1)
                val pixels = Bitmap().also { bitmap = it }
                val info = ImageInfo.makeN32Premul(width, height, source.colorSpace)
                if (!pixels.allocPixels(if (scaleWebp) info else info.withColorType(ColorType.RGBA_8888))) return null
                decoder.readPixels(pixels)
                pixels.setImmutable().also { bitmap = null }
            } catch (_: Throwable) {
                null
            } finally {
                bitmap?.close()
                codec?.close()
                data?.close()
            }
        }

        fun toByteArray(): ByteArray {
            val bytes = ByteArray(length)
            var i = 0
            val aligned = length and 3.inv()
            while (i < aligned) {
                val packed = jsReadUint8Packed4(u8, i)
                bytes[i] = (packed and 0xff).toByte()
                bytes[i + 1] = ((packed ushr 8) and 0xff).toByte()
                bytes[i + 2] = ((packed ushr 16) and 0xff).toByte()
                bytes[i + 3] = ((packed ushr 24) and 0xff).toByte()
                i += 4
            }
            while (i < length) {
                bytes[i] = jsReadUint8At(u8, i).toByte()
                i++
            }
            return bytes
        }
    }

    override fun pickTextFile(accept: String, onLoaded: (filename: String, text: String) -> Unit) {
        jsPickTextFile(accept, onLoaded)
    }

    override fun downloadTextFile(filename: String, content: String) {
        jsDownloadTextFile(filename, content)
    }

    override fun readStorage(key: String): String? = jsReadStorage(key)

    override fun writeStorage(key: String, value: String) {
        jsWriteStorage(key, value)
    }

    override suspend fun fetchDiscordPresence(discordId: String): DiscordPresenceState? {
        if (!isValidDiscordUserId(discordId)) return null
        return suspendCancellableCoroutine { cont ->
            jsFetchDiscordPresence(discordId) { ok, label, isOnline, activity ->
                if (cont.isActive) {
                    if (ok) {
                        cont.resume(
                            DiscordPresenceState(
                                label = label,
                                isOnline = isOnline,
                                activity = activity.ifEmpty { null },
                            ),
                        )
                    } else {
                        cont.resume(null)
                    }
                }
            }
        }
    }

    override fun setZenWakeLock(enabled: Boolean) {
        zenWakeLockRequested = enabled
        wakeLockGeneration += 1L
        if (!wakeLockVisibilityRegistered) {
            wakeLockVisibilityRegistered = true
            jsRegisterVisibilityChange { hidden ->
                if (!hidden && zenWakeLockRequested && wakeLockSentinel == null) {
                    requestWakeLockInternal()
                }
            }
        }
        if (enabled) {
            if (wakeLockSentinel == null) {
                requestWakeLockInternal()
            }
        } else {
            val current = wakeLockSentinel
            wakeLockSentinel = null
            if (current != null) {
                jsReleaseWakeLock(current)
            }
        }
    }

    private fun requestWakeLockInternal() {
        val requestGen = wakeLockGeneration
        jsRequestWakeLock(
            onAcquired = { sentinel ->
                if (sentinel == null) return@jsRequestWakeLock
                if (zenWakeLockRequested && requestGen == wakeLockGeneration) {
                    val previous = wakeLockSentinel
                    wakeLockSentinel = sentinel
                    if (previous != null && !jsIsSameRef(previous, sentinel)) {
                        jsReleaseWakeLock(previous)
                    }
                } else {
                    jsReleaseWakeLock(sentinel)
                }
            },
            onReleased = { releasedSentinel ->
                if (jsIsSameRef(wakeLockSentinel, releasedSentinel)) {
                    wakeLockSentinel = null
                }
            },
        )
    }

    override fun captureSnapshotPng(persona: MinkoiPersona, track: MinkoiTrack) {
        val quote = persona.quotes.firstOrNull() ?: "Tuturu tôi chỉ muốn bình yên ☺"
        jsCaptureSnapshotPng(
            creatorName = "MinKoi",
            handle = "@minkoi",
            personaKey = persona.key,
            personaName = persona.name,
            personaTitle = persona.title,
            avatarPath = safeEncodeUrl(persona.avatarPath),
            quote = quote,
            accentHex = toHexRgb(persona.accentHex),
            accentSecondaryHex = toHexRgb(persona.accentSecondaryHex),
            trackName = track.name,
            trackArtist = track.artist,
            trackDuration = track.durationLabel,
        )
    }

    override fun updateMediaSession(track: MinkoiTrack, persona: MinkoiPersona, isPlaying: Boolean) {
        // The document has one MediaSession. Its handlers read live bridge fields,
        // so a track or callback change does not require another registration.
        if (mediaActionOwner !== this && installMediaActions()) mediaActionOwner = this
        val album = track.album ?: "${persona.name} · MinKoi Studio"
        jsUpdateMediaSession(
            audioState = audioState,
            title = track.name,
            artist = track.artist,
            album = album,
            artworkPath = safeEncodeUrl(persona.avatarPath),
            isPlaying = isPlaying,
            isCrossfading = crossfadeTimerId != 0,
        )
    }

    private fun installMediaActions(): Boolean =
        jsInstallMediaActions(
            onPlay = { play() },
            onPause = { pause() },
            onSeekTo = { sec ->
                if (sec.isFinite() && crossfadeTimerId == 0) {
                    seekTo(sec)
                    val clamped = sec.coerceAtLeast(0.0)
                    onExternalSeeked?.invoke(clamped)
                }
            },
            onPrevTrack = { onExternalPrevTrack?.invoke() },
            onNextTrack = { onExternalNextTrack?.invoke() },
        )

    override fun copyToClipboard(text: String): Boolean = jsCopyToClipboard(text)

    override fun shareProfile(title: String, text: String, url: String): Boolean =
        jsShareProfile(title, text, url)

    override fun openExternalUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("http://", ignoreCase = true)
        ) {
            jsOpenExternalUrl(trimmed)
        }
    }

    override fun playUiSfx(kind: String) {
        jsPlayUiSfx(audioState, kind)
    }

    override fun triggerHaptic(durationMs: Int) {
        jsTriggerHaptic(durationMs.coerceIn(1, 50))
    }

    override fun isDocumentHidden(): Boolean = jsIsDocumentHidden()

    override fun getCurrentClockText(): String = jsGetCurrentClockText()

    override fun registerKeyboardHandler(
        handler: (key: String, shift: Boolean, ctrlOrMeta: Boolean, inInput: Boolean) -> Boolean,
    ) {
        keyboardHandler = handler
        if (!keyboardListenerInstalled) {
            keyboardListenerInstalled = true
            jsRegisterKeydown { key, shift, ctrlOrMeta, inInput ->
                keyboardHandler?.invoke(key, shift, ctrlOrMeta, inInput) ?: false
            }
        }
    }

    override fun setExternalPlaybackCallbacks(
        onPlayingChanged: (Boolean) -> Unit,
        onSeeked: (Double) -> Unit,
        onPrevTrack: () -> Unit,
        onNextTrack: () -> Unit,
    ): () -> Unit {
        val gen = ++externalCallbackGen
        onExternalPlayingChanged = onPlayingChanged
        onExternalSeeked = onSeeked
        onExternalPrevTrack = onPrevTrack
        onExternalNextTrack = onNextTrack
        return {
            if (externalCallbackGen == gen) {
                onExternalPlayingChanged = null
                onExternalSeeked = null
                onExternalPrevTrack = null
                onExternalNextTrack = null
            }
        }
    }

    override fun notifyAppMounted() {
        jsNotifyAppMounted()
    }

    // ---------------------------------------------------------------------------------------
    // Silent hardware / environment probe (capability flags stay strictly internal to bridge/)
    // ---------------------------------------------------------------------------------------
    override fun probeHardwareProfile(): HardwareCapabilityProfile {
        cachedHardwareProfile?.let { return it }
        jsRunHardwareProbe()
        val profile = HardwareCapabilityProfile(
            isLegacyOrWeakGpu = classifyLegacyOrWeakGpu(
                renderer = jsProbeRenderer(),
                shadingLangVersion = jsProbeShadingLanguageVersion(),
            ),
            hardwareConcurrency = jsProbeHardwareConcurrency(),
            deviceMemoryGb = jsProbeDeviceMemoryGb(),
            saveData = jsProbeSaveData(),
            slowNetwork = jsProbeSlowNetwork(),
            reducedMotion = jsProbeReducedMotion(),
        )
        cachedHardwareProfile = profile
        return profile
    }

    override fun isReducedMotionPreferred(): Boolean = jsMatchesReducedMotion()

    override fun observeReducedMotion(onChange: (Boolean) -> Unit): () -> Unit {
        val id = jsObserveReducedMotion { reduced -> onChange(reduced) }
        return { jsUnobserveReducedMotion(id) }
    }

    override fun isHapticSupported(): Boolean = jsSupportsVibration()

    override fun isFinePointerDesktop(): Boolean = jsIsFinePointerDesktop()

    override fun isSystemLightMode(): Boolean = jsPrefersLightScheme()

    override fun observeSystemLightMode(onChange: (Boolean) -> Unit): () -> Unit {
        val id = jsObserveSystemLightMode { light -> onChange(light) }
        return { jsUnobserveSystemLightMode(id) }
    }

    // ---------------------------------------------------------------------------------------
    // Document chrome
    // ---------------------------------------------------------------------------------------
    override fun setDocumentTitle(title: String) {
        jsSetDocumentTitle(title)
    }

    override fun setThemeColor(hexColor: String) {
        jsSetThemeColor(hexColor)
    }

    override fun setDocumentTheme(isDark: Boolean) {
        setThemeColor(if (isDark) "#0a0c12" else "#f5f2ea")
        jsSetDocumentTheme(isDark)
    }

    override fun getShareUrl(fallbackUrl: String): String = jsGetShareUrl(fallbackUrl)

    // ---------------------------------------------------------------------------------------
    // Connection-gated prefetch & repeat-one lifecycle
    // ---------------------------------------------------------------------------------------
    override fun prefetchNextAudio(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        jsPrefetchNextAudio(safeEncodeUrl(trimmed))
    }

    override fun restartForRepeatOne() {
        repeatRestartGen += 1L
        val generation = repeatRestartGen
        if (repeatSeekTimerId != 0) {
            jsClearTimeout(repeatSeekTimerId)
            repeatSeekTimerId = 0
        }
        if (!jsIsAudioSeeking(audioState)) {
            seekTo(0.0)
            playInternal()
            return
        }
        // The element is mid-seek; retry on the next macrotask instead of fighting it.
        repeatSeekTimerId = jsSetTimeout(0) {
            repeatSeekTimerId = 0
            if (generation == repeatRestartGen && !jsIsAudioSeeking(audioState)) {
                seekTo(0.0)
                playInternal()
            }
        }
    }

    override fun cancelPendingRepeatSeek() {
        repeatRestartGen += 1L
        if (repeatSeekTimerId != 0) {
            jsClearTimeout(repeatSeekTimerId)
            repeatSeekTimerId = 0
        }
    }

    override fun setAudioErrorCallback(
        onError: (code: Int, message: String) -> Unit,
        onCleared: () -> Unit,
    ): () -> Unit {
        val generation = ++audioErrorCallbackGen
        onAudioError = onError
        onAudioCleared = onCleared
        return {
            if (audioErrorCallbackGen == generation) {
                onAudioError = null
                onAudioCleared = null
            }
        }
    }

    override fun captureSnapshotPng(
        persona: MinkoiPersona,
        track: MinkoiTrack,
        onResult: (success: Boolean, message: String) -> Unit,
    ) {
        val quote = persona.quotes.firstOrNull() ?: "Tuturu tôi chỉ muốn bình yên ☺"
        jsCaptureSnapshotPngAsync(
            creatorName = "MinKoi",
            handle = "@minkoi",
            personaKey = persona.key,
            personaName = persona.name,
            personaTitle = persona.title,
            avatarPath = safeEncodeUrl(persona.avatarPath),
            quote = quote,
            accentHex = toHexRgb(persona.accentHex),
            accentSecondaryHex = toHexRgb(persona.accentSecondaryHex),
            trackName = track.name,
            trackArtist = track.artist,
            trackDuration = track.durationLabel,
            onResult = onResult,
        )
    }

    private fun safeEncodeUrl(path: String): String {
        if (path.isEmpty()) return ""
        if (path.startsWith("http://") ||
            path.startsWith("https://") ||
            path.startsWith("data:") ||
            path.startsWith("blob:")
        ) {
            return path
        }
        return jsSafeEncodePath(path)
    }

    private fun toHexRgb(argb: Long): String {
        val rgb = (argb and 0xFFFFFFL).toInt()
        return "#" + rgb.toString(16).padStart(6, '0')
    }
}

private fun jsCreateAudioState(
    onEnded: () -> Unit,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSeeked: (Double) -> Unit,
    onWaiting: () -> Unit,
    onPlayingNow: () -> Unit,
    onCleared: () -> Unit,
    onError: (Int, String) -> Unit,
): JsAny = js(
    """(() => {
        const audio = document.createElement('audio');
        audio.preload = 'none';
        audio.addEventListener('ended', () => { onEnded(); });
        audio.addEventListener('play', () => { onPlay(); });
        audio.addEventListener('pause', () => {
            if (!audio.ended) onPause();
        });
        audio.addEventListener('seeked', () => {
            const t = Number(audio.currentTime);
            if (Number.isFinite(t) && t >= 0) onSeeked(t);
        });
        audio.addEventListener('waiting', () => { onWaiting(); });
        audio.addEventListener('stalled', () => { onWaiting(); });
        audio.addEventListener('playing', () => { onPlayingNow(); });
        audio.addEventListener('canplay', () => { onPlayingNow(); });
        audio.addEventListener('emptied', () => { onCleared(); });
        audio.addEventListener('error', () => {
            const err = audio.error;
            const code = err && Number.isFinite(Number(err.code)) ? Number(err.code) : 0;
            const message = err && err.message ? String(err.message) : 'media-error';
            onError(code, message);
        });
        return {
            audio: audio,
            ctx: null,
            gain: null,
            filters: null,
            analyser: null,
            source: null,
            ready: false,
            freqBuf: null,
            timeBuf: null,
            packed116: null,
            bandRanges: null,
            // Open the output only on demand, in the original user gesture. The
            // music graph and short UI sounds have separate paths to this output.
            outputContext() {
                const existing = window.__minkoiAudioCtx;
                if (existing && existing.state !== 'closed') return existing;
                const AC = window.AudioContext || window.webkitAudioContext;
                if (!AC) return null;
                try {
                    window.__minkoiAudioCtx = new AC({ latencyHint: 'playback' });
                } catch (_) {
                    window.__minkoiAudioCtx = new AC();
                }
                return window.__minkoiAudioCtx;
            },
            binPower: null,
            bandFftSize: 0,
            bandMinDb: null,
            bandMaxDb: null
        };
    })()""",
)

private fun jsInitAudioContext(
    state: JsAny,
    targetGain: Double,
    g0: Double,
    g1: Double,
    g2: Double,
    g3: Double,
    g4: Double,
) {
    jsInitAudioContextImpl(state, targetGain, g0, g1, g2, g3, g4)
}

private fun jsInitAudioContextImpl(
    state: JsAny,
    targetGain: Double,
    g0: Double,
    g1: Double,
    g2: Double,
    g3: Double,
    g4: Double,
): Unit = js(
    """(() => {
        if (state.ready) {
            if (state.ctx && state.ctx.state === 'suspended') {
                try { state.ctx.resume().catch(() => {}); } catch (_) {}
            }
            return;
        }
        try {
            const ctx = state.outputContext();
            if (!ctx) return;
            const gain = ctx.createGain();
            const sub = ctx.createBiquadFilter();
            sub.type = 'lowshelf';
            sub.frequency.value = 60;
            const bass = ctx.createBiquadFilter();
            bass.type = 'peaking';
            bass.frequency.value = 250;
            bass.Q.value = 1.0;
            const mid = ctx.createBiquadFilter();
            mid.type = 'peaking';
            mid.frequency.value = 1000;
            mid.Q.value = 1.0;
            const treble = ctx.createBiquadFilter();
            treble.type = 'peaking';
            treble.frequency.value = 4000;
            treble.Q.value = 1.0;
            const air = ctx.createBiquadFilter();
            air.type = 'highshelf';
            air.frequency.value = 12000;
            const analyser = ctx.createAnalyser();
            analyser.fftSize = 2048;
            analyser.minDecibels = -95;
            analyser.maxDecibels = -15;
            analyser.smoothingTimeConstant = 0.25;
            const source = ctx.createMediaElementSource(state.audio);
            source.connect(gain);
            gain.connect(sub);
            sub.connect(bass);
            bass.connect(mid);
            mid.connect(treble);
            treble.connect(air);
            air.connect(analyser);
            analyser.connect(ctx.destination);
            const now = ctx.currentTime;
            gain.gain.setValueAtTime(targetGain, now);
            const gains = [g0, g1, g2, g3, g4];
            const filters = [sub, bass, mid, treble, air];
            for (let i = 0; i < 5; i++) {
                filters[i].gain.setValueAtTime(gains[i] || 0, now);
            }
            state.ctx = ctx;
            state.gain = gain;
            state.filters = filters;
            state.analyser = analyser;
            state.source = source;
            state.freqBuf = new Uint8Array(analyser.frequencyBinCount);
            state.timeBuf = new Float32Array(analyser.fftSize);
            state.ready = true;
            window.__minkoiAnalyser = analyser;
            if (ctx.state === 'suspended') {
                try { ctx.resume().catch(() => {}); } catch (_) {}
            }
        } catch (_) {}
    })()""",
)

private fun jsSafeEncodePath(path: String): String = js(
    """path.split('/').map((segment) => {
        try { return encodeURIComponent(decodeURIComponent(segment)); }
        catch (_) { return encodeURIComponent(segment); }
    }).join('/')""",
)

private fun jsLoadAudioTrack(state: JsAny, url: String, rate: Double): Unit = js(
    """(() => {
        const audio = state.audio;
        audio.pause();
        audio.removeAttribute('src');
        audio.load();
        if (url.startsWith('http://') || url.startsWith('https://')) {
            if (!url.startsWith(window.location.origin)) {
                audio.crossOrigin = 'anonymous';
            } else {
                audio.removeAttribute('crossorigin');
            }
        } else {
            audio.removeAttribute('crossorigin');
        }
        audio.src = url;
        audio.load();
        audio.playbackRate = rate;
    })()""",
)

private fun jsPlayAudio(state: JsAny, rate: Double, onRejected: (String) -> Unit): Unit = js(
    """(() => {
        try {
            state.audio.playbackRate = rate;
            const p = state.audio.play();
            if (p && typeof p.catch === 'function') {
                p.catch((err) => {
                    const name = err && err.name ? String(err.name) : 'Error';
                    onRejected(name);
                });
            }
        } catch (err) {
            const name = err && err.name ? String(err.name) : 'Error';
            onRejected(name);
        }
    })()""",
)

private fun jsPauseAudio(state: JsAny): Unit = js(
    """(() => {
        try { state.audio.pause(); } catch (_) {}
    })()""",
)

private fun jsSetCurrentTime(state: JsAny, sec: Double): Unit = js(
    """(() => {
        try { state.audio.currentTime = sec; } catch (_) {}
    })()""",
)

private fun jsGetCurrentTime(state: JsAny): Double = js("Number(state.audio.currentTime) || 0")

private fun jsGetDuration(state: JsAny): Double = js("Number(state.audio.duration) || 0")

private fun jsSetPlaybackRate(state: JsAny, rate: Double): Unit = js(
    """(() => {
        try { state.audio.playbackRate = rate; } catch (_) {}
    })()""",
)

private fun jsSetAudioVolume(state: JsAny, vol: Double): Unit = js(
    """(() => {
        try { state.audio.volume = Math.max(0, Math.min(1, vol)); } catch (_) {}
    })()""",
)

private fun jsGetAudioVolume(state: JsAny): Double = js("Number(state.audio.volume)")

private fun jsIsActuallyPlaying(state: JsAny): Boolean =
    js("Boolean(state.audio && !state.audio.paused && !state.audio.ended)")

private fun jsIsAudioEnded(state: JsAny): Boolean =
    js("Boolean(state.audio && state.audio.ended)")

private fun jsCanCrossfade(state: JsAny): Boolean =
    js("Boolean(state.ready && state.ctx && state.gain && !state.audio.paused && state.audio.currentTime > 0)")

private fun jsIsAudioContextRunning(state: JsAny): Boolean =
    js("Boolean(state.ready && state.ctx && state.gain && state.ctx.state === 'running')")

private fun jsRestoreGainImmediate(state: JsAny, targetGain: Double): Unit = js(
    """(() => {
        if (state.ctx && state.gain) {
            const now = state.ctx.currentTime;
            state.gain.gain.cancelScheduledValues(now);
            state.gain.gain.setValueAtTime(targetGain, now);
        }
    })()""",
)

private fun jsRampGain(state: JsAny, endGain: Double, durationSec: Double): Unit = js(
    """(() => {
        if (state.ctx && state.gain) {
            const now = state.ctx.currentTime;
            state.gain.gain.cancelScheduledValues(now);
            state.gain.gain.setValueAtTime(state.gain.gain.value, now);
            state.gain.gain.linearRampToValueAtTime(endGain, now + durationSec);
        }
    })()""",
)

private fun jsStartFadeInRamp(state: JsAny, targetGain: Double, durationSec: Double): Unit = js(
    """(() => {
        if (state.ctx && state.gain) {
            const now = state.ctx.currentTime;
            state.gain.gain.cancelScheduledValues(now);
            state.gain.gain.setValueAtTime(0.001, now);
            state.gain.gain.linearRampToValueAtTime(targetGain, now + durationSec);
        }
    })()""",
)

private fun jsSetEqBandGain(state: JsAny, bandIndex: Int, db: Double, rampSec: Double): Unit = js(
    """(() => {
        if (state.ctx && state.filters && state.filters[bandIndex]) {
            const f = state.filters[bandIndex];
            const now = state.ctx.currentTime;
            f.gain.cancelScheduledValues(now);
            f.gain.setValueAtTime(f.gain.value, now);
            f.gain.linearRampToValueAtTime(db, now + rampSec);
        }
    })()""",
)

private fun jsSetTimeout(delayMs: Int, callback: () -> Unit): Int =
    js("window.setTimeout(() => { callback(); }, delayMs)")

private fun jsClearTimeout(id: Int): Unit = js("window.clearTimeout(id)")

private fun jsSetInterval(intervalMs: Int, callback: () -> Unit): Int =
    js("window.setInterval(() => { callback(); }, intervalMs)")

private fun jsClearInterval(id: Int): Unit = js("window.clearInterval(id)")

// Same module memory as Skiko's webext.copyBufferToSkiko. Allocation can grow Wasm
// memory and detach old views, so obtain a fresh, bounded view after writableData().
internal fun jsCopyToSkiko(skiko: JsAny, u8: JsAny, address: Int, length: Int): Boolean = js(
    """(() => {
        const buffer = skiko?.wasmExports?.memory?.buffer;
        const offset = address >>> 0;
        if (!buffer || !offset || u8.byteLength !== length || offset + length > buffer.byteLength) return false;
        new Uint8Array(buffer, offset, length).set(u8);
        return true;
    })()""",
)

private fun jsReadUint8Packed4(u8: JsAny, offset: Int): Int = js(
    """((u8[offset] | 0) & 0xff) |
        (((u8[offset + 1] | 0) & 0xff) << 8) |
        (((u8[offset + 2] | 0) & 0xff) << 16) |
        (((u8[offset + 3] | 0) & 0xff) << 24)""",
)

private fun jsReadUint8At(u8: JsAny, index: Int): Int = js("(u8[index] | 0) & 0xff")

private fun jsReadFloat32At(f32: JsAny, index: Int): Float = js("f32[index]")

private fun jsFetchBytes(url: String, onDone: (Boolean, JsAny?, Int) -> Unit): Unit = js(
    """(() => {
        fetch(url).then((res) => {
            if (!res.ok) {
                onDone(false, null, 0);
                return null;
            }
            return res.arrayBuffer();
        }).then((buf) => {
            if (!buf) return;
            const u8 = new Uint8Array(buf);
            onDone(true, u8, u8.length);
        }).catch(() => {
            onDone(false, null, 0);
        });
    })()""",
)

private fun jsFetchText(url: String, onDone: (Boolean, String) -> Unit): Unit = js(
    """(() => {
        fetch(url).then((res) => {
            if (!res.ok) {
                onDone(false, '');
                return null;
            }
            return res.text();
        }).then((txt) => {
            if (txt !== null && txt !== undefined) {
                onDone(true, String(txt));
            }
        }).catch(() => {
            onDone(false, '');
        });
    })()""",
)

private fun jsPickTextFile(accept: String, onLoaded: (String, String) -> Unit): Unit = js(
    """(() => {
        const existing = document.getElementById('minkoi-file-picker');
        if (existing && existing.parentNode) existing.parentNode.removeChild(existing);
        const input = document.createElement('input');
        input.id = 'minkoi-file-picker';
        input.type = 'file';
        input.accept = accept || '*/*';
        input.style.display = 'none';
        const cleanup = () => { if (input.parentNode) input.parentNode.removeChild(input); };
        input.addEventListener('change', () => {
            const file = input.files && input.files[0];
            if (!file) { cleanup(); return; }
            const reader = new FileReader();
            reader.onload = () => {
                cleanup();
                onLoaded(file.name || 'lyrics.txt', typeof reader.result === 'string' ? reader.result : '');
            };
            reader.onerror = () => cleanup();
            reader.readAsText(file);
        }, { once: true });
        input.addEventListener('cancel', cleanup, { once: true });
        document.body.appendChild(input);
        input.click();
    })()""",
)

private fun jsDownloadTextFile(filename: String, content: String): Unit = js(
    """(() => {
        try {
            const blob = new Blob([content], { type: 'text/plain;charset=utf-8' });
            const url = URL.createObjectURL(blob);
            const a = document.createElement('a');
            a.href = url;
            a.download = filename;
            document.body.appendChild(a);
            a.click();
            a.remove();
            window.setTimeout(() => URL.revokeObjectURL(url), 1000);
        } catch (_) {}
    })()""",
)

private fun jsReadStorage(key: String): String? = js(
    """(() => {
        try {
            const v = window.localStorage.getItem(key);
            return v === null || v === undefined ? null : String(v);
        } catch (_) { return null; }
    })()""",
)

private fun jsWriteStorage(key: String, value: String): Unit = js(
    """(() => {
        try { window.localStorage.setItem(key, value); } catch (_) {}
    })()""",
)

private fun jsFetchDiscordPresence(
    discordId: String,
    onDone: (Boolean, String, Boolean, String) -> Unit,
): Unit = js(
    """(() => {
        fetch('https://api.lanyard.rest/v1/users/' + encodeURIComponent(discordId))
            .then((res) => res.ok ? res.json() : null)
            .then((json) => {
                if (!json || !json.success || !json.data) {
                    onDone(false, '', false, '');
                    return;
                }
                const d = json.data;
                const status = d.discord_status || 'offline';
                if (d.listening_to_spotify && d.spotify && d.spotify.song) {
                    const song = String(d.spotify.song);
                    const artist = d.spotify.artist ? String(d.spotify.artist) : '';
                    const activity = artist ? ('Listening to: ' + song + ' by ' + artist) : ('Listening to: ' + song);
                    onDone(true, 'SPOTIFY: ' + song, true, activity);
                } else if (status === 'online') {
                    onDone(true, 'ONLINE', true, 'Discord: Online');
                } else if (status === 'idle') {
                    onDone(true, 'IDLE', true, 'Discord: Idle / Đang chờ');
                } else if (status === 'dnd') {
                    onDone(true, 'DND', true, 'Discord: Do Not Disturb');
                } else {
                    onDone(true, 'OFFLINE', false, 'Discord: Offline');
                }
            })
            .catch(() => {
                onDone(false, '', false, '');
            });
    })()""",
)

private fun jsRequestWakeLock(
    onAcquired: (JsAny?) -> Unit,
    onReleased: (JsAny) -> Unit,
): Unit = js(
    """(() => {
        try {
            if (!('wakeLock' in navigator)) return;
            navigator.wakeLock.request('screen').then((sentinel) => {
                sentinel.addEventListener('release', () => { onReleased(sentinel); });
                onAcquired(sentinel);
            }).catch(() => {});
        } catch (_) {}
    })()""",
)

private fun jsIsSameRef(a: JsAny?, b: JsAny?): Boolean = js("a === b")

private fun jsReleaseWakeLock(sentinel: JsAny): Unit = js(
    """(() => {
        try { sentinel.release().catch(() => {}); } catch (_) {}
    })()""",
)

private fun jsRegisterVisibilityChange(onChange: (Boolean) -> Unit): Unit = js(
    """(() => {
        document.addEventListener('visibilitychange', () => {
            onChange(Boolean(document.hidden));
        });
    })()""",
)

private fun jsCaptureSnapshotPng(
    creatorName: String,
    handle: String,
    personaKey: String,
    personaName: String,
    personaTitle: String,
    avatarPath: String,
    quote: String,
    accentHex: String,
    accentSecondaryHex: String,
    trackName: String,
    trackArtist: String,
    trackDuration: String,
): Unit = js(
    """(() => {
        const W = 1200;
        const H = 675;
        const canvas = document.createElement('canvas');
        canvas.width = W;
        canvas.height = H;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;

        const hexToRgba = (hex, alpha) => {
            let c = String(hex || '#38bdf8').replace('#', '');
            if (c.length === 3) c = c.split('').map((x) => x + x).join('');
            const num = parseInt(c, 16) || 0;
            return 'rgba(' + ((num >> 16) & 255) + ', ' + ((num >> 8) & 255) + ', ' + (num & 255) + ', ' + alpha + ')';
        };

        const roundRect = (x, y, width, height, radius) => {
            ctx.beginPath();
            ctx.moveTo(x + radius, y);
            ctx.lineTo(x + width - radius, y);
            ctx.quadraticCurveTo(x + width, y, x + width, y + radius);
            ctx.lineTo(x + width, y + height - radius);
            ctx.quadraticCurveTo(x + width, y + height, x + width - radius, y + height);
            ctx.lineTo(x + radius, y + height);
            ctx.quadraticCurveTo(x, y + height, x, y + height - radius);
            ctx.lineTo(x, y + radius);
            ctx.quadraticCurveTo(x, y, x + radius, y);
            ctx.closePath();
        };

        const bgGrad = ctx.createLinearGradient(0, 0, W, H);
        bgGrad.addColorStop(0, '#0a0d18');
        bgGrad.addColorStop(0.5, '#070912');
        bgGrad.addColorStop(1, '#04050a');
        ctx.fillStyle = bgGrad;
        ctx.fillRect(0, 0, W, H);

        const glow1 = ctx.createRadialGradient(250, 200, 20, 250, 200, 450);
        glow1.addColorStop(0, hexToRgba(accentHex, 0.28));
        glow1.addColorStop(1, 'transparent');
        ctx.fillStyle = glow1;
        ctx.fillRect(0, 0, W, H);

        const glow2 = ctx.createRadialGradient(950, 450, 30, 950, 450, 500);
        glow2.addColorStop(0, hexToRgba(accentSecondaryHex, 0.22));
        glow2.addColorStop(1, 'transparent');
        ctx.fillStyle = glow2;
        ctx.fillRect(0, 0, W, H);

        ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
        ctx.lineWidth = 2;
        ctx.strokeRect(32, 32, W - 64, H - 64);

        ctx.strokeStyle = hexToRgba(accentHex, 0.4);
        ctx.lineWidth = 2;
        ctx.beginPath();
        const cLen = 40;
        ctx.moveTo(32, 32 + cLen); ctx.lineTo(32, 32); ctx.lineTo(32 + cLen, 32);
        ctx.moveTo(W - 32 - cLen, 32); ctx.lineTo(W - 32, 32); ctx.lineTo(W - 32, 32 + cLen);
        ctx.moveTo(W - 32, H - 32 - cLen); ctx.lineTo(W - 32, H - 32); ctx.lineTo(W - 32 - cLen, H - 32);
        ctx.moveTo(32 + cLen, H - 32); ctx.lineTo(32, H - 32); ctx.lineTo(32, H - 32 - cLen);
        ctx.stroke();

        ctx.fillStyle = 'rgba(255, 255, 255, 0.5)';
        ctx.font = '600 14px "Fira Code", "JetBrains Mono", monospace';
        ctx.fillText('MINKOI STUDIO · DIGITAL IDENTITY', 70, 78);

        ctx.fillStyle = accentHex;
        ctx.font = '700 13px "Fira Code", "JetBrains Mono", monospace';
        ctx.textAlign = 'right';
        ctx.fillText('PRO5-WAIFU-MINKOI.VERCEL.APP', W - 70, 78);
        ctx.textAlign = 'left';

        const drawCardContent = (img) => {
            const avX = 180;
            const avY = 280;
            const avR = 90;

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
            if (img) {
                ctx.drawImage(img, avX - avR, avY - avR, avR * 2, avR * 2);
            } else {
                ctx.fillStyle = '#1e293b';
                ctx.fillRect(avX - avR, avY - avR, avR * 2, avR * 2);
            }
            ctx.restore();

            ctx.beginPath();
            ctx.arc(avX + 60, avY + 60, 14, 0, Math.PI * 2);
            ctx.fillStyle = '#10b981';
            ctx.fill();
            ctx.strokeStyle = '#0a0d18';
            ctx.lineWidth = 3;
            ctx.stroke();

            const textStartX = 320;
            ctx.fillStyle = '#ffffff';
            ctx.font = '800 48px "Space Grotesk", sans-serif';
            ctx.fillText(creatorName, textStartX, 230);

            const nameWidth = ctx.measureText(creatorName).width;
            ctx.fillStyle = accentHex;
            ctx.beginPath();
            ctx.arc(textStartX + nameWidth + 24, 215, 12, 0, Math.PI * 2);
            ctx.fill();
            ctx.fillStyle = '#0a0d18';
            ctx.font = '700 13px sans-serif';
            ctx.fillText('✓', textStartX + nameWidth + 19, 220);

            ctx.fillStyle = 'rgba(255, 255, 255, 0.45)';
            ctx.font = '500 18px "Fira Code", "JetBrains Mono", monospace';
            ctx.fillText(handle + ' · ' + personaName, textStartX, 265);

            ctx.fillStyle = 'rgba(255, 255, 255, 0.85)';
            ctx.font = '500 20px "Space Grotesk", sans-serif';
            ctx.fillText(personaTitle, textStartX, 305, 780);

            ctx.fillStyle = 'rgba(255, 255, 255, 0.04)';
            roundRect(textStartX, 335, 780, 50, 10);
            ctx.fill();
            ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
            ctx.lineWidth = 1;
            ctx.stroke();

            ctx.fillStyle = accentHex;
            ctx.font = 'italic 16px "Space Grotesk", sans-serif';
            ctx.fillText('“ ' + quote + ' ”', textStartX + 20, 366, 740);

            const musicY = 430;
            ctx.fillStyle = 'rgba(255, 255, 255, 0.03)';
            roundRect(70, musicY, W - 140, 140, 16);
            ctx.fill();
            ctx.strokeStyle = 'rgba(255, 255, 255, 0.06)';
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
            ctx.font = '700 13px "Fira Code", "JetBrains Mono", monospace';
            ctx.fillText('FEATURED SOUNDTRACK', 220, musicY + 48);

            ctx.fillStyle = '#ffffff';
            ctx.font = '700 24px "Space Grotesk", sans-serif';
            ctx.fillText(trackName, 220, musicY + 80, 880);

            ctx.fillStyle = 'rgba(255, 255, 255, 0.55)';
            ctx.font = '500 16px "Fira Code", "JetBrains Mono", monospace';
            ctx.fillText(trackArtist + ' · Duration ' + trackDuration, 220, musicY + 108, 880);

            try {
                const dataUrl = canvas.toDataURL('image/png');
                const link = document.createElement('a');
                link.download = 'minkoi-profile-' + (personaKey || 'card') + '.png';
                link.href = dataUrl;
                document.body.appendChild(link);
                link.click();
                link.remove();
            } catch (_) {}
        };

        const avatarImg = new Image();
        avatarImg.crossOrigin = 'anonymous';
        avatarImg.onload = () => drawCardContent(avatarImg);
        avatarImg.onerror = () => drawCardContent(null);
        avatarImg.src = avatarPath || 'assets/avatar_alya.png';
    })()""",
)

private fun jsHasLargeRasterBudget(): Boolean = js("Number(navigator.deviceMemory) >= 8")

private var mediaActionOwner: WebMediaBridge? = null

private fun jsInstallMediaActions(
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
): Boolean = js(
    """(() => {
        const session = navigator.mediaSession;
        if (!session || typeof session.setActionHandler !== 'function') return false;
        let installed = false;
        const bind = (name, action) => {
            try {
                session.setActionHandler(name, action);
                installed = true;
            } catch (_) {} // Some browsers support only a subset of actions.
        };
        bind('play', () => onPlay());
        bind('pause', () => onPause());
        bind('seekto', details => {
            if (details && details.seekTime !== undefined) {
                const sec = Number(details.seekTime);
                if (Number.isFinite(sec)) onSeekTo(sec);
            }
        });
        bind('previoustrack', () => onPrevTrack());
        bind('nexttrack', () => onNextTrack());
        return installed;
    })()""",
)

private fun jsUpdateMediaSession(
    audioState: JsAny,
    title: String,
    artist: String,
    album: String,
    artworkPath: String,
    isPlaying: Boolean,
    isCrossfading: Boolean,
): Unit = js(
    """(() => {
        if (!('mediaSession' in navigator)) return;
        try {
            const meta = navigator.mediaSession.metadata;
            if (!meta || meta.title !== title || meta.artist !== artist || meta.album !== album ||
                audioState.artworkPath !== artworkPath || audioState.metadata !== meta) {
                const absArt = new URL(artworkPath || 'assets/avatar_alya.png', window.location.href).href;
                navigator.mediaSession.metadata = new MediaMetadata({
                    title: title,
                    artist: artist,
                    album: album,
                    // One original image serves all sizes. Separate entries for the
                    // same URL can trigger four identical OS artwork requests.
                    artwork: [{ src: absArt, sizes: '96x96 128x128 256x256 512x512', type: 'image/png' }]
                });
                audioState.artworkPath = artworkPath;
                audioState.metadata = navigator.mediaSession.metadata;
            }
            const state = isPlaying ? 'playing' : 'paused';
            if (navigator.mediaSession.playbackState !== state) navigator.mediaSession.playbackState = state;
            const audio = audioState.audio;
            if (!isCrossfading && 'setPositionState' in navigator.mediaSession && audio && Number.isFinite(audio.duration) && audio.duration > 0) {
                navigator.mediaSession.setPositionState({
                    duration: audio.duration,
                    playbackRate: audio.playbackRate || 1.0,
                    position: Math.min(audio.currentTime || 0, audio.duration)
                });
            }
        } catch (_) {}
    })()""",
)

private fun jsCopyToClipboard(text: String): Boolean = js(
    """(() => {
        const copyFallback = () => {
            const ta = document.createElement('textarea');
            ta.value = text;
            ta.style.position = 'fixed';
            ta.style.left = '-9999px';
            ta.style.top = '-9999px';
            ta.setAttribute('readonly', '');
            document.body.appendChild(ta);
            ta.select();
            ta.setSelectionRange(0, 99999);
            try {
                const ok = Boolean(document.execCommand('copy'));
                ta.remove();
                return ok;
            } catch (_) {
                ta.remove();
                return false;
            }
        };
        if (navigator.clipboard && window.isSecureContext) {
            try {
                navigator.clipboard.writeText(text).catch(() => { copyFallback(); });
                return true;
            } catch (_) {
                return copyFallback();
            }
        }
        return copyFallback();
    })()""",
)

private fun jsShareProfile(title: String, text: String, url: String): Boolean = js(
    """(() => {
        if (typeof navigator.share === 'function') {
            try {
                navigator.share({ title: title, text: text, url: url }).catch(() => {});
                return true;
            } catch (_) {
                return false;
            }
        }
        return false;
    })()""",
)

private fun jsOpenExternalUrl(url: String): Unit = js(
    """(() => {
        try { window.open(url, '_blank', 'noopener,noreferrer'); } catch (_) {}
    })()""",
)

private fun jsPlayUiSfx(state: JsAny, kind: String): Unit = js(
    """(() => {
        try {
            if (document.hidden) return;
            const nowMs = (window.performance && window.performance.now) ? window.performance.now() : Date.now();
            const lastMs = window.__minkoiLastSfxMs || -Infinity;
            if (nowMs - lastMs < 85) return;
            window.__minkoiLastSfxMs = nowMs;
            const ctx = state.outputContext();
            if (!ctx) return;
            if (ctx.state === 'suspended') {
                ctx.resume().catch(() => {});
            }
            const k = String(kind || '').toLowerCase();
            let freq = 540;
            if (k === 'slider') freq = 360;
            else if (k === 'menu_open') freq = 620;
            else if (k === 'menu_close') freq = 420;
            else if (k === 'selection' || k === 'tab' || k === 'persona' || k === 'chime') freq = 740;
            const t = ctx.currentTime;
            const osc = ctx.createOscillator();
            const gain = ctx.createGain();
            osc.type = 'sine';
            osc.frequency.setValueAtTime(freq, t);
            osc.frequency.exponentialRampToValueAtTime(freq * 0.65, t + 0.055);
            gain.gain.setValueAtTime(0, t);
            gain.gain.linearRampToValueAtTime(0.025, t + 0.004);
            gain.gain.exponentialRampToValueAtTime(0.0001, t + 0.065);
            osc.connect(gain);
            gain.connect(ctx.destination);
            osc.onended = () => {
                try { osc.disconnect(); gain.disconnect(); } catch (_) {}
            };
            osc.start(t);
            osc.stop(t + 0.07);
        } catch (_) {}
    })()""",
)

private fun jsTriggerHaptic(durationMs: Int): Unit = js(
    """(() => {
        try {
            if (typeof navigator.vibrate !== 'function') return;
            const nowMs = (window.performance && window.performance.now) ? window.performance.now() : Date.now();
            const lastMs = window.__minkoiLastHapticMs || -Infinity;
            if (nowMs - lastMs < 85) return;
            window.__minkoiLastHapticMs = nowMs;
            navigator.vibrate(durationMs);
        } catch (_) {}
    })()""",
)

private fun jsIsDocumentHidden(): Boolean = js("Boolean(document.hidden)")

private fun jsGetCurrentClockText(): String = js(
    """(() => {
        try {
            const fmt = new Intl.DateTimeFormat('en-GB', {
                timeZone: 'Asia/Ho_Chi_Minh',
                hour: '2-digit',
                minute: '2-digit',
                second: '2-digit',
                hour12: false
            });
            return fmt.format(new Date());
        } catch (_) {
            const d = new Date(Date.now() + 7 * 3600000);
            const p = (n) => String(n).padStart(2, '0');
            return p(d.getUTCHours()) + ':' + p(d.getUTCMinutes()) + ':' + p(d.getUTCSeconds());
        }
    })()""",
)

private fun jsRegisterKeydown(
    handler: (String, Boolean, Boolean, Boolean) -> Boolean,
): Unit = js(
    """(() => {
        let keyboardNavigation = false;
        let ownsSpace = false;
        const isSpace = (e) => e.code === 'Space' || e.key === ' ' || e.key === 'Spacebar';
        const consume = (e) => { e.preventDefault(); e.stopPropagation(); };
        window.addEventListener('pointerdown', () => { keyboardNavigation = false; }, true);
        window.addEventListener('blur', () => { ownsSpace = false; });
        const dispatch = (e, key) => {
            let active = document.activeElement;
            while (active && active.shadowRoot && active.shadowRoot.activeElement) {
                active = active.shadowRoot.activeElement;
            }
            const path = typeof e.composedPath === 'function' ? e.composedPath() : [];
            const isEditable = (el) => {
                if (!el || !el.tagName) return false;
                const t = el.tagName.toLowerCase();
                return t === 'input' || t === 'textarea' || t === 'select' || Boolean(el.isContentEditable);
            };
            const inInput = isEditable(active) || path.some(isEditable);
            return handler(key, Boolean(e.shiftKey), Boolean(e.ctrlKey || e.metaKey), inInput);
        };
        window.addEventListener('keydown', (e) => {
            if (e.key === 'Tab') keyboardNavigation = true;
            if (!isSpace(e)) return;
            if (!e.repeat) {
                // Keyboard-focused controls own both events. A pointer-focused Compose control
                // must not receive Space if the player takes it: clickable acts on keyup.
                const nativeControl = e.composedPath().some((el) => el.matches?.(
                    'button, a[href], summary, [role="button"], [role="tab"], [role="slider"], [role^="menuitem"]'
                ));
                ownsSpace = !keyboardNavigation && !nativeControl &&
                    !e.defaultPrevented && !e.isComposing && !e.altKey && dispatch(e, ' ');
            }
            if (ownsSpace) consume(e);
        }, true);
        window.addEventListener('keyup', (e) => {
            if (!isSpace(e) || !ownsSpace) return;
            ownsSpace = false;
            consume(e);
        }, true);
        window.addEventListener('keydown', (e) => {
            if (isSpace(e) || e.isComposing || e.altKey) return;
            // The root owns Escape precedence even when a focused Compose control
            // has already prevented the browser's default for that key.
            if (e.defaultPrevented && e.key !== 'Escape') return;
            const canRepeat = e.key === 'PageUp' || e.key === 'PageDown' ||
                (!e.shiftKey && (e.key === 'ArrowLeft' || e.key === 'ArrowRight'));
            if (e.repeat && !canRepeat) return;
            const handled = dispatch(e, String(e.key || ''));
            if (handled) {
                e.preventDefault();
            }
        });
    })()""",
)

private fun jsNotifyAppMounted(): Unit = js(
    """(() => {
        try {
            if (typeof window.__MINKOI_ON_APP_MOUNTED__ === 'function') {
                window.__MINKOI_ON_APP_MOUNTED__();
            }
        } catch (_) {}
    })()""",
)

// ===========================================================================================
// Packed 116-float FFT bridge (Task 3)
// ===========================================================================================

private const val PACKED_FRAME_SIZE = 116
private const val ASSET_CACHE_NAME = "minkoi-assets-v2"

/**
 * Fills the pre-allocated `Float32Array(116)` in one JS pass:
 * `[0..47]` band squared-energy sums, `[48..50]` macro band amplitudes,
 * `[51..114]` 64 decimated raw PCM bins, `[115]` raw RMS.
 */
private fun jsSamplePackedAnalyser(state: JsAny): Boolean = js(
    """(() => {
        try {
            if (!state.ready || !state.analyser || !state.ctx || state.ctx.state !== 'running') return false;
            if (state.audio.seeking || state.audio.readyState < 2) return false;
            const an = state.analyser;
            const bins = an.frequencyBinCount;
            if (!state.freqBuf || state.freqBuf.length !== bins) state.freqBuf = new Uint8Array(bins);
            if (!state.timeBuf || state.timeBuf.length !== an.fftSize) state.timeBuf = new Float32Array(an.fftSize);
            if (!state.packed116) state.packed116 = new Float32Array(116);
            const f = state.freqBuf;
            const t = state.timeBuf;
            const p = state.packed116;
            an.getByteFrequencyData(f);
            an.getFloatTimeDomainData(t);

            const sr = an.context && Number(an.context.sampleRate) > 0 ? Number(an.context.sampleRate) : 48000;
            if (!state.bandRanges || state.bandSampleRate !== sr || state.bandFftSize !== an.fftSize ||
                state.bandMinDb !== an.minDecibels || state.bandMaxDb !== an.maxDecibels) {
                const binHz = sr / an.fftSize;
                const upper = Math.min(14000, sr * 0.45);
                const ratio = upper / 40;
                const maxStart = Math.max(1, bins - 1);
                const maxEnd = Math.max(2, bins);
                const ranges = new Array(51);
                for (let i = 0; i < 48; i++) {
                    const low = 40 * Math.pow(ratio, i / 48);
                    const high = 40 * Math.pow(ratio, (i + 1) / 48);
                    let s = Math.round(low / binHz);
                    s = Math.min(maxStart, Math.max(1, s));
                    let e = Math.round(high / binHz);
                    e = Math.min(maxEnd, Math.max(2, e));
                    if (e <= s) e = Math.min(maxEnd, s + 1);
                    ranges[i] = [s, e];
                }
                const minDb = Number(an.minDecibels);
                const maxDb = Number(an.maxDecibels);
                // Macro bands use different rounding than the 48 spectrum bins.
                const macro = (lo, hi) => [Math.max(1, Math.floor(lo / binHz)), Math.min(bins, Math.ceil(hi / binHz))];
                ranges[48] = macro(40, 220);
                ranges[49] = macro(220, 4000);
                ranges[50] = macro(4000, upper);
                // Preserve the original float32 amplitude followed by JS double multiplication.
                const power = new Float64Array(256);
                const span = maxDb - minDb;
                for (let i = 1; i < 256; i++) {
                    const amp = Math.fround(Math.pow(10, (minDb + (i / 255) * span) / 20));
                    power[i] = amp * amp;
                }
                state.bandRanges = ranges;
                state.binPower = power;
                state.bandFftSize = an.fftSize;
                state.bandMinDb = minDb;
                state.bandMaxDb = maxDb;
                state.bandSampleRate = sr;
            }

            const power = state.binPower;
            const ranges = state.bandRanges;
            for (let i = 0; i < ranges.length; i++) {
                const range = ranges[i];
                let sum = 0;
                for (let j = range[0]; j < range[1]; j++) {
                    sum += power[f[j]];
                }
                p[i] = i < 48 ? sum : Math.sqrt(sum);
            }

            // Zero-crossing anchored decimation of the raw PCM time domain.
            let anchor = 0;
            let best = Infinity;
            const searchEnd = Math.min(512, Math.floor(t.length / 3));
            for (let i = 1; i < searchEnd; i++) {
                if (t[i - 1] <= 0 && t[i] > 0) {
                    const score = Math.abs(t[i] - t[i - 1]) + i * 0.000003;
                    if (score < best) {
                        best = score;
                        anchor = i;
                    }
                }
            }
            const windowLength = Math.max(1, Math.min(1024, t.length - anchor - 1));
            const stride = windowLength / 64;
            for (let i = 0; i < 64; i++) {
                const from = Math.min(t.length - 1, anchor + Math.floor(i * stride));
                const to = Math.min(t.length, from + Math.max(1, Math.floor(stride)));
                let sum = 0;
                for (let j = from; j < to; j++) sum += t[j];
                p[51 + i] = sum / Math.max(1, to - from);
            }

            let sum = 0;
            let squares = 0;
            for (let i = 0; i < t.length; i++) {
                const s = t[i];
                sum += s;
                squares += s * s;
            }
            const n = t.length;
            const mean = sum / n;
            p[115] = Math.sqrt(Math.max(0, squares / n - mean * mean));
            return true;
        } catch (_) {
            return false;
        }
    })()""",
)

private fun jsGetPackedBuffer(state: JsAny): JsAny? = js("state.packed116 || null")

private fun jsIsAudioSeeking(state: JsAny): Boolean = js("Boolean(state.audio && state.audio.seeking)")

private fun jsAudioCurrentSrc(state: JsAny): String = js(
    """(() => { try { return String(state.audio.currentSrc || state.audio.src || ''); } catch (_) { return ''; } })()""",
)

// ===========================================================================================
// Silent hardware probe — capability flags never leave bridge/ or perf/
// ===========================================================================================

private fun jsRunHardwareProbe(): Unit = js(
    """(() => {
        const out = { renderer: '', shading: '', hc: 4, mem: 8, saveData: false, slow: false, reduced: false };
        try {
            const nav = window.navigator || {};
            const hc = Number(nav.hardwareConcurrency);
            out.hc = Number.isFinite(hc) && hc > 0 ? hc : 4;
            const mem = Number(nav.deviceMemory);
            out.mem = Number.isFinite(mem) && mem > 0 ? mem : 8;
            const conn = nav.connection || nav.mozConnection || nav.webkitConnection;
            if (conn) {
                out.saveData = Boolean(conn.saveData);
                const et = String(conn.effectiveType || '');
                out.slow = et === 'slow-2g' || et === '2g' || et === '3g';
            }
            out.reduced = Boolean(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);
        } catch (_) {}
        try {
            // Skiko/Emscripten has already registered the renderer by first composition.
            // Treat a missing binding as unknown hardware; never initialize a second GPU
            // context or change the canvas's rendering mode just to classify a device.
            const host = document.querySelector('#compose-root compose-component > div');
            const canvas = (host && host.shadowRoot && host.shadowRoot.querySelector('canvas')) ||
                document.querySelector('#compose-root canvas');
            const gl = canvas && canvas.GLctxObject && canvas.GLctxObject.GLctx;
            if (gl && !gl.isContextLost()) {
                // Skiko's compatibility shim reports an empty renderer to Skia.
                // Ask the browser on the same context; leave Skiko's methods intact.
                const api = gl.webGlContextPatched && typeof WebGL2RenderingContext !== 'undefined' &&
                    gl instanceof WebGL2RenderingContext ? WebGL2RenderingContext.prototype : gl;
                const dbg = api.getExtension.call(gl, 'WEBGL_debug_renderer_info');
                if (dbg) out.renderer = String(api.getParameter.call(gl, dbg.UNMASKED_RENDERER_WEBGL) || '');
                out.shading = String(gl.getParameter(gl.SHADING_LANGUAGE_VERSION) || '');
            }
        } catch (_) {}
        window.__minkoiProbe = out;
    })()""",
)

private fun jsProbeRenderer(): String = js(
    """(() => { try { return String(window.__minkoiProbe.renderer || ''); } catch (_) { return ''; } })()""",
)

private fun jsProbeShadingLanguageVersion(): String? = js(
    """(() => { try { const v = String(window.__minkoiProbe.shading || ''); return v ? v : null; } catch (_) { return null; } })()""",
)

private fun jsProbeHardwareConcurrency(): Int = js(
    """(() => { try { const v = Number(window.__minkoiProbe.hc); return Number.isFinite(v) && v > 0 ? (v | 0) : 4; } catch (_) { return 4; } })()""",
)

private fun jsProbeDeviceMemoryGb(): Float = js(
    """(() => { try { const v = Number(window.__minkoiProbe.mem); return Number.isFinite(v) && v > 0 ? v : 8; } catch (_) { return 8; } })()""",
)

private fun jsProbeSaveData(): Boolean = js(
    """(() => { try { return Boolean(window.__minkoiProbe.saveData); } catch (_) { return false; } })()""",
)

private fun jsProbeSlowNetwork(): Boolean = js(
    """(() => { try { return Boolean(window.__minkoiProbe.slow); } catch (_) { return false; } })()""",
)

private fun jsProbeReducedMotion(): Boolean = js(
    """(() => { try { return Boolean(window.__minkoiProbe.reduced); } catch (_) { return false; } })()""",
)

// ===========================================================================================
// Environment / chrome / prefetch helpers
// ===========================================================================================

private fun jsMatchesReducedMotion(): Boolean = js(
    """(() => { try { return Boolean(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches); } catch (_) { return false; } })()""",
)

private fun jsObserveReducedMotion(onChange: (Boolean) -> Unit): Int = js(
    """(() => {
        try {
            const mq = window.matchMedia ? window.matchMedia('(prefers-reduced-motion: reduce)') : null;
            if (!mq) return 0;
            window.__minkoiReducedMotion = window.__minkoiReducedMotion || { seq: 0, handlers: {} };
            const store = window.__minkoiReducedMotion;
            store.seq += 1;
            const id = store.seq;
            const handler = (e) => { try { onChange(Boolean(e.matches)); } catch (_) {} };
            store.handlers[id] = { mq: mq, handler: handler };
            if (mq.addEventListener) mq.addEventListener('change', handler);
            else if (mq.addListener) mq.addListener(handler);
            return id;
        } catch (_) {
            return 0;
        }
    })()""",
)

private fun jsUnobserveReducedMotion(id: Int): Unit = js(
    """(() => {
        try {
            if (!id) return;
            const store = window.__minkoiReducedMotion;
            if (!store || !store.handlers) return;
            const entry = store.handlers[id];
            if (!entry) return;
            if (entry.mq.removeEventListener) entry.mq.removeEventListener('change', entry.handler);
            else if (entry.mq.removeListener) entry.mq.removeListener(entry.handler);
            delete store.handlers[id];
        } catch (_) {}
    })()""",
)

private fun jsSupportsVibration(): Boolean = js(
    """(() => { try { return typeof window.navigator.vibrate === 'function'; } catch (_) { return false; } })()""",
)

private fun jsIsFinePointerDesktop(): Boolean = js(
    """(() => {
        try {
            const fine = window.matchMedia ? window.matchMedia('(pointer: fine)').matches : false;
            const hover = window.matchMedia ? window.matchMedia('(hover: hover)').matches : false;
            const wide = Number(window.innerWidth || 0) >= 1024;
            return Boolean(fine && hover && wide);
        } catch (_) {
            return false;
        }
    })()""",
)

private fun jsPrefersLightScheme(): Boolean = js(
    """(() => { try { return Boolean(window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches); } catch (_) { return false; } })()""",
)

private fun jsObserveSystemLightMode(onChange: (Boolean) -> Unit): Int = js(
    """(() => {
        try {
            const mq = window.matchMedia ? window.matchMedia('(prefers-color-scheme: light)') : null;
            if (!mq) return 0;
            window.__minkoiSystemLightMode = window.__minkoiSystemLightMode || { seq: 0, handlers: {} };
            const store = window.__minkoiSystemLightMode;
            store.seq += 1;
            const id = store.seq;
            const handler = (e) => { try { onChange(Boolean(e.matches)); } catch (_) {} };
            store.handlers[id] = { mq: mq, handler: handler };
            if (mq.addEventListener) mq.addEventListener('change', handler);
            else if (mq.addListener) mq.addListener(handler);
            return id;
        } catch (_) {
            return 0;
        }
    })()""",
)

private fun jsUnobserveSystemLightMode(id: Int): Unit = js(
    """(() => {
        try {
            if (!id) return;
            const store = window.__minkoiSystemLightMode;
            if (!store || !store.handlers) return;
            const entry = store.handlers[id];
            if (!entry) return;
            if (entry.mq.removeEventListener) entry.mq.removeEventListener('change', entry.handler);
            else if (entry.mq.removeListener) entry.mq.removeListener(entry.handler);
            delete store.handlers[id];
        } catch (_) {}
    })()""",
)

private fun jsSetDocumentTheme(isDark: Boolean): Unit = js(
    """(() => { try { document.documentElement.dataset.theme = isDark ? 'dark' : 'light'; } catch (_) {} })()""",
)

private fun jsSetDocumentTitle(title: String): Unit = js(
    """(() => { try { document.title = title; } catch (_) {} })()""",
)

private fun jsSetThemeColor(hexColor: String): Unit = js(
    """(() => {
        try {
            let meta = document.querySelector('meta[name="theme-color"]');
            if (!meta) {
                meta = document.createElement('meta');
                meta.setAttribute('name', 'theme-color');
                document.head.appendChild(meta);
            }
            meta.setAttribute('content', hexColor);
        } catch (_) {}
    })()""",
)

private fun jsGetShareUrl(fallbackUrl: String): String = js(
    """(() => {
        try {
            const proto = String(window.location.protocol || '');
            if (proto === 'file:') return fallbackUrl;
            const host = String(window.location.hostname || '');
            if (host === '127.0.0.1' || host === 'localhost' || host === '[::1]' || host === '::1') return fallbackUrl;
            return String(window.location.href || fallbackUrl);
        } catch (_) {
            return fallbackUrl;
        }
    })()""",
)

private fun jsPrefetchNextAudio(url: String): Unit = js(
    """(() => {
        try {
            let link = document.getElementById('minkoi-next-prefetch');
            if (!link) {
                link = document.createElement('link');
                link.id = 'minkoi-next-prefetch';
                link.rel = 'prefetch';
                link.as = 'fetch';
                document.head.appendChild(link);
            }
            link.setAttribute('href', url);
        } catch (_) {}
    })()""",
)

// ===========================================================================================
// Hardened Cache Storage lyrics fetch (network-first, HTML/partial/opaque rejected)
// ===========================================================================================

private fun jsFetchLyricsJson(url: String, onDone: (Boolean, String) -> Unit): Unit = js(
    """(() => {
        const cacheName = 'minkoi-assets-v2';
        const finish = (ok, text) => { try { onDone(Boolean(ok), String(text || '')); } catch (_) {} };
        const cacheable = (text) => {
            if (!text) return false;
            if (/^\s*</.test(text)) return false;
            try { JSON.parse(text); return true; } catch (_) { return false; }
        };
        const putCache = (text) => {
            try {
                if (!window.caches || !cacheable(text)) return;
                caches.open(cacheName).then((cache) => {
                    const res = new Response(text, {
                        status: 200,
                        headers: { 'Content-Type': 'application/json' }
                    });
                    return cache.put(url, res);
                }).catch(() => {});
            } catch (_) {}
        };
        const fromCache = () => {
            try {
                if (!window.caches) return finish(false, '');
                caches.open(cacheName)
                    .then((cache) => cache.match(url))
                    .then((hit) => {
                        if (!hit || hit.status !== 200) return finish(false, '');
                        return hit.text().then((body) => {
                            if (!cacheable(body)) return finish(false, '');
                            finish(true, body);
                        });
                    })
                    .catch(() => finish(false, ''));
            } catch (_) {
                finish(false, '');
            }
        };
        try {
            fetch(url, { cache: 'no-store' })
                .then((res) => {
                    if (!res || res.status !== 200 || res.type === 'opaque') throw new Error('bad-response');
                    const ct = String(res.headers.get('content-type') || '').toLowerCase();
                    if (ct.indexOf('text/html') >= 0) throw new Error('html-fallback');
                    return res.text().then((body) => {
                        if (!cacheable(body)) throw new Error('not-json');
                        putCache(body);
                        finish(true, body);
                    });
                })
                .catch(() => fromCache());
        } catch (_) {
            fromCache();
        }
    })()""",
)

// ===========================================================================================
// Async snapshot PNG (multi-weight document.fonts.load + Zen Maru fallback + onResult)
// ===========================================================================================

private fun jsCaptureSnapshotPngAsync(
    creatorName: String,
    handle: String,
    personaKey: String,
    personaName: String,
    personaTitle: String,
    avatarPath: String,
    quote: String,
    accentHex: String,
    accentSecondaryHex: String,
    trackName: String,
    trackArtist: String,
    trackDuration: String,
    onResult: (Boolean, String) -> Unit,
): Unit = js(
    """(() => {
        const finish = (ok, message) => { try { onResult(Boolean(ok), String(message || '')); } catch (_) {} };
        const run = () => {
            try {
                const W = 1200;
                const H = 675;
                const canvas = document.createElement('canvas');
                canvas.width = W;
                canvas.height = H;
                const ctx = canvas.getContext('2d');
                if (!ctx) return finish(false, 'Không tạo được canvas');

                const roundRect = (x, y, width, height, radius) => {
                    ctx.beginPath();
                    ctx.moveTo(x + radius, y);
                    ctx.lineTo(x + width - radius, y);
                    ctx.quadraticCurveTo(x + width, y, x + width, y + radius);
                    ctx.lineTo(x + width, y + height - radius);
                    ctx.quadraticCurveTo(x + width, y + height, x + width - radius, y + height);
                    ctx.lineTo(x + radius, y + height);
                    ctx.quadraticCurveTo(x, y + height, x, y + height - radius);
                    ctx.lineTo(x, y + radius);
                    ctx.quadraticCurveTo(x, y, x + radius, y);
                    ctx.closePath();
                };

                const bgGrad = ctx.createLinearGradient(0, 0, W, H);
                bgGrad.addColorStop(0, '#0a0d18');
                bgGrad.addColorStop(0.5, '#070912');
                bgGrad.addColorStop(1, '#04050a');
                ctx.fillStyle = bgGrad;
                ctx.fillRect(0, 0, W, H);

                ctx.strokeStyle = 'rgba(255, 255, 255, 0.08)';
                ctx.lineWidth = 2;
                ctx.strokeRect(32, 32, W - 64, H - 64);

                ctx.fillStyle = 'rgba(255, 255, 255, 0.5)';
                ctx.font = '600 14px "JetBrains Mono", monospace';
                ctx.fillText('MINKOI STUDIO · DIGITAL IDENTITY', 70, 78);

                ctx.fillStyle = '#ffffff';
                ctx.font = '800 48px "Be Vietnam Pro", "Zen Maru Gothic", sans-serif';
                ctx.fillText(creatorName, 320, 230);

                ctx.fillStyle = 'rgba(255, 255, 255, 0.45)';
                ctx.font = '500 18px "JetBrains Mono", monospace';
                ctx.fillText(handle + ' · ' + personaName, 320, 265);

                ctx.fillStyle = 'rgba(255, 255, 255, 0.85)';
                ctx.font = '500 20px "Be Vietnam Pro", "Zen Maru Gothic", sans-serif';
                ctx.fillText(personaTitle, 320, 305, 780);

                ctx.fillStyle = accentHex;
                ctx.font = 'italic 16px "Be Vietnam Pro", "Zen Maru Gothic", sans-serif';
                ctx.fillText('“ ' + quote + ' ”', 340, 366, 740);

                ctx.fillStyle = accentHex;
                ctx.font = '700 13px "JetBrains Mono", monospace';
                ctx.fillText('FEATURED SOUNDTRACK', 220, 478);

                ctx.fillStyle = '#ffffff';
                ctx.font = '700 24px "Be Vietnam Pro", "Zen Maru Gothic", sans-serif';
                ctx.fillText(trackName, 220, 510, 880);

                ctx.fillStyle = 'rgba(255, 255, 255, 0.55)';
                ctx.font = '500 16px "JetBrains Mono", monospace';
                ctx.fillText(trackArtist + ' · Duration ' + trackDuration, 220, 538, 880);

                try {
                    const dataUrl = canvas.toDataURL('image/png');
                    const link = document.createElement('a');
                    link.download = 'minkoi-profile-' + (personaKey || 'card') + '.png';
                    link.href = dataUrl;
                    document.body.appendChild(link);
                    link.click();
                    link.remove();
                    finish(true, 'Đã lưu ảnh profile');
                } catch (_) {
                    finish(false, 'Không lưu được ảnh');
                }
            } catch (_) {
                finish(false, 'Lỗi tạo ảnh');
            }
        };

        try {
            if (document.fonts && typeof document.fonts.load === 'function') {
                Promise.all([
                    document.fonts.load('800 48px "Be Vietnam Pro"').catch(() => {}),
                    document.fonts.load('500 20px "Be Vietnam Pro"').catch(() => {}),
                    document.fonts.load('700 13px "JetBrains Mono"').catch(() => {}),
                    document.fonts.load('700 24px "Zen Maru Gothic"').catch(() => {})
                ]).then(() => run()).catch(() => run());
                return;
            }
        } catch (_) {}
        run();
    })()""",
)

