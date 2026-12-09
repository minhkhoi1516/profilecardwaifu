@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.bridge

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkikoFont
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.data.MinkoiTrack
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import org.jetbrains.skia.Image
import kotlin.coroutines.resume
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

    private var freqInts = IntArray(1024)
    private var timeFloats = FloatArray(2048)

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
        reactivityEngine.reset(trackChange = true)
        val encoded = safeEncodeUrl(url)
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

    override fun sampleAudioReactivityInto(store: AudioReactivityStore, nowMs: Double) {
        val playing = isActuallyPlaying()
        if (playing && jsSampleAnalyser(audioState)) {
            val freqLen = jsGetFreqBufferLength(audioState)
            val timeLen = jsGetTimeBufferLength(audioState)
            if (freqLen > 0 && timeLen > 0) {
                if (freqInts.size != freqLen) freqInts = IntArray(freqLen)
                if (timeFloats.size != timeLen) timeFloats = FloatArray(timeLen)

                val freqBuf = jsGetFreqBuffer(audioState)
                val timeBuf = jsGetTimeBuffer(audioState)
                if (freqBuf != null && timeBuf != null) {
                    var i = 0
                    val aligned = freqLen and 3.inv()
                    while (i < aligned) {
                        val packed = jsReadUint8Packed4(freqBuf, i)
                        freqInts[i] = packed and 0xff
                        freqInts[i + 1] = (packed ushr 8) and 0xff
                        freqInts[i + 2] = (packed ushr 16) and 0xff
                        freqInts[i + 3] = (packed ushr 24) and 0xff
                        i += 4
                    }
                    while (i < freqLen) {
                        freqInts[i] = jsReadUint8At(freqBuf, i)
                        i++
                    }
                    for (j in 0 until timeLen) {
                        timeFloats[j] = jsReadFloat32At(timeBuf, j)
                    }
                    reactivityEngine.sampleFrame(
                        store = store,
                        nowMs = nowMs,
                        isPlaying = true,
                        sampleRate = jsGetSampleRate(audioState).toFloat(),
                        freqBytes = freqInts,
                        timeDomain = timeFloats,
                        minDb = jsGetMinDecibels(audioState).toFloat(),
                        maxDb = jsGetMaxDecibels(audioState).toFloat(),
                    )
                    return
                }
            }
        }
        reactivityEngine.sampleDecay(store = store, nowMs = nowMs, isPlaying = playing)
    }

    override suspend fun loadFonts(): MinkoiFontPack {
        cachedFontPack?.let { return it }

        val result = coroutineScope {
            val sg500 = async { loadSkikoFont("fonts/SpaceGrotesk-500.ttf", FontWeight.Medium) }
            val sg600 = async { loadSkikoFont("fonts/SpaceGrotesk-600.ttf", FontWeight.SemiBold) }
            val sg700 = async { loadSkikoFont("fonts/SpaceGrotesk-700.ttf", FontWeight.Bold) }

            val pjs400 = async { loadSkikoFont("fonts/PlusJakartaSans-400.ttf", FontWeight.Normal) }
            val pjs500 = async { loadSkikoFont("fonts/PlusJakartaSans-500.ttf", FontWeight.Medium) }
            val pjs600 = async { loadSkikoFont("fonts/PlusJakartaSans-600.ttf", FontWeight.SemiBold) }
            val pjs700 = async { loadSkikoFont("fonts/PlusJakartaSans-700.ttf", FontWeight.Bold) }
            val pjs800 = async { loadSkikoFont("fonts/PlusJakartaSans-800.ttf", FontWeight.ExtraBold) }

            val fc500 = async { loadSkikoFont("fonts/FiraCode-500.ttf", FontWeight.Medium) }
            val fc600 = async { loadSkikoFont("fonts/FiraCode-600.ttf", FontWeight.SemiBold) }
            val fc700 = async { loadSkikoFont("fonts/FiraCode-700.ttf", FontWeight.Bold) }

            val jp500 = async { loadSkikoFont("fonts/MPLUS1p-500.ttf", FontWeight.Medium) }
            val jp700 = async { loadSkikoFont("fonts/MPLUS1p-700.ttf", FontWeight.Bold) }

            val faSolid = async { loadSkikoFont("fonts/fa-solid-900.ttf", FontWeight.Black) }
            val faRegular = async { loadSkikoFont("fonts/fa-regular-400.ttf", FontWeight.Normal) }
            val faBrands = async { loadSkikoFont("fonts/fa-brands-400.ttf", FontWeight.Normal) }

            val displayFonts = listOfNotNull(sg500.await(), sg600.await(), sg700.await())
            val sansFonts = listOfNotNull(pjs400.await(), pjs500.await(), pjs600.await(), pjs700.await(), pjs800.await())
            val monoFonts = listOfNotNull(fc500.await(), fc600.await(), fc700.await())
            val jpFonts = listOfNotNull(jp500.await(), jp700.await())
            val faSolidFonts = listOfNotNull(faSolid.await())
            val faRegularFonts = listOfNotNull(faRegular.await())
            val faBrandsFonts = listOfNotNull(faBrands.await())

            val allLoaded = displayFonts.size == 3 &&
                sansFonts.size == 5 &&
                monoFonts.size == 3 &&
                jpFonts.size == 2 &&
                faSolidFonts.size == 1 &&
                faRegularFonts.size == 1 &&
                faBrandsFonts.size == 1

            val pack = MinkoiFontPack(
                display = if (displayFonts.isNotEmpty()) FontFamily(displayFonts) else FontFamily.SansSerif,
                sans = if (sansFonts.isNotEmpty()) FontFamily(sansFonts) else FontFamily.SansSerif,
                mono = if (monoFonts.isNotEmpty()) FontFamily(monoFonts) else FontFamily.Monospace,
                jp = if (jpFonts.isNotEmpty()) FontFamily(jpFonts) else FontFamily.SansSerif,
                faSolid = if (faSolidFonts.isNotEmpty()) FontFamily(faSolidFonts) else FontFamily.Default,
                faRegular = if (faRegularFonts.isNotEmpty()) FontFamily(faRegularFonts) else FontFamily.Default,
                faBrands = if (faBrandsFonts.isNotEmpty()) FontFamily(faBrandsFonts) else FontFamily.Default,
            )
            if (allLoaded) {
                cachedFontPack = pack
            }
            pack
        }
        return result
    }

    private suspend fun loadSkikoFont(path: String, weight: FontWeight): Font? {
        val bytes = fetchBytes(path) ?: return null
        return try {
            SkikoFont(identity = path, data = bytes, weight = weight)
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun loadImageBitmap(url: String): ImageBitmap? {
        val bytes = fetchBytes(safeEncodeUrl(url)) ?: return null
        return try {
            val skiaImage = Image.makeFromEncoded(bytes)
            try {
                skiaImage.toComposeImageBitmap()
            } finally {
                skiaImage.close()
            }
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun fetchText(url: String): String? = suspendCancellableCoroutine { cont ->
        jsFetchText(safeEncodeUrl(url)) { ok, text ->
            if (cont.isActive) {
                cont.resume(if (ok) text else null)
            }
        }
    }

    private suspend fun fetchBytes(url: String): ByteArray? = suspendCancellableCoroutine { cont ->
        jsFetchBytes(url) { ok, u8, len ->
            if (!cont.isActive) return@jsFetchBytes
            if (!ok || u8 == null || len <= 0) {
                cont.resume(null)
                return@jsFetchBytes
            }
            val bytes = ByteArray(len)
            var i = 0
            val aligned = len and 3.inv()
            while (i < aligned) {
                val packed = jsReadUint8Packed4(u8, i)
                bytes[i] = (packed and 0xff).toByte()
                bytes[i + 1] = ((packed ushr 8) and 0xff).toByte()
                bytes[i + 2] = ((packed ushr 16) and 0xff).toByte()
                bytes[i + 3] = ((packed ushr 24) and 0xff).toByte()
                i += 4
            }
            while (i < len) {
                bytes[i] = jsReadUint8At(u8, i).toByte()
                i++
            }
            cont.resume(bytes)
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
        val album = track.album ?: "${persona.name} · MinKoi Studio"
        jsUpdateMediaSession(
            audioState = audioState,
            title = track.name,
            artist = track.artist,
            album = album,
            artworkPath = safeEncodeUrl(persona.avatarPath),
            isPlaying = isPlaying,
            isCrossfading = crossfadeTimerId != 0,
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
    }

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
        jsPlayUiSfx(kind)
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
        return {
            audio: audio,
            ctx: null,
            gain: null,
            filters: null,
            analyser: null,
            source: null,
            ready: false,
            freqBuf: null,
            timeBuf: null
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
            const AC = window.AudioContext || window.webkitAudioContext;
            if (!AC) return;
            if (!window.__minkoiAudioCtx) {
                try {
                    window.__minkoiAudioCtx = new AC({ latencyHint: 'playback' });
                } catch (_) {
                    window.__minkoiAudioCtx = new AC();
                }
            }
            const ctx = window.__minkoiAudioCtx;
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

private fun jsSampleAnalyser(state: JsAny): Boolean = js(
    """(() => {
        if (!state.ready || !state.analyser || !state.ctx || state.ctx.state !== 'running') return false;
        if (state.audio.seeking || state.audio.readyState < 2) return false;
        if (!state.freqBuf || state.freqBuf.length !== state.analyser.frequencyBinCount) {
            state.freqBuf = new Uint8Array(state.analyser.frequencyBinCount);
        }
        if (!state.timeBuf || state.timeBuf.length !== state.analyser.fftSize) {
            state.timeBuf = new Float32Array(state.analyser.fftSize);
        }
        state.analyser.getByteFrequencyData(state.freqBuf);
        state.analyser.getFloatTimeDomainData(state.timeBuf);
        return true;
    })()""",
)

private fun jsGetFreqBufferLength(state: JsAny): Int =
    js("state.freqBuf ? state.freqBuf.length : 0")

private fun jsGetTimeBufferLength(state: JsAny): Int =
    js("state.timeBuf ? state.timeBuf.length : 0")

private fun jsGetFreqBuffer(state: JsAny): JsAny? = js("state.freqBuf || null")

private fun jsGetTimeBuffer(state: JsAny): JsAny? = js("state.timeBuf || null")

private fun jsGetSampleRate(state: JsAny): Double =
    js("state.ctx ? Number(state.ctx.sampleRate) : 48000")

private fun jsGetMinDecibels(state: JsAny): Double =
    js("state.analyser ? Number(state.analyser.minDecibels) : -95")

private fun jsGetMaxDecibels(state: JsAny): Double =
    js("state.analyser ? Number(state.analyser.maxDecibels) : -15")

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

private fun jsUpdateMediaSession(
    audioState: JsAny,
    title: String,
    artist: String,
    album: String,
    artworkPath: String,
    isPlaying: Boolean,
    isCrossfading: Boolean,
    onPlay: () -> Unit,
    onPause: () -> Unit,
    onSeekTo: (Double) -> Unit,
    onPrevTrack: () -> Unit,
    onNextTrack: () -> Unit,
): Unit = js(
    """(() => {
        if (!('mediaSession' in navigator)) return;
        try {
            const absArt = new URL(artworkPath || 'assets/avatar_alya.png', window.location.href).href;
            const meta = navigator.mediaSession.metadata;
            if (!meta || meta.title !== title || meta.artist !== artist || meta.album !== album) {
                navigator.mediaSession.metadata = new MediaMetadata({
                    title: title,
                    artist: artist,
                    album: album,
                    artwork: [
                        { src: absArt, sizes: '96x96', type: 'image/png' },
                        { src: absArt, sizes: '128x128', type: 'image/png' },
                        { src: absArt, sizes: '256x256', type: 'image/png' },
                        { src: absArt, sizes: '512x512', type: 'image/png' }
                    ]
                });
            }
            navigator.mediaSession.playbackState = isPlaying ? 'playing' : 'paused';
            const safeAction = (name, fn) => {
                try { navigator.mediaSession.setActionHandler(name, fn); } catch (_) {}
            };
            safeAction('play', () => onPlay());
            safeAction('pause', () => onPause());
            safeAction('seekto', (details) => {
                if (details && details.seekTime !== undefined) {
                    const sec = Number(details.seekTime);
                    if (Number.isFinite(sec)) onSeekTo(sec);
                }
            });
            safeAction('previoustrack', () => onPrevTrack());
            safeAction('nexttrack', () => onNextTrack());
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

private fun jsPlayUiSfx(kind: String): Unit = js(
    """(() => {
        try {
            if (document.hidden) return;
            const AC = window.AudioContext || window.webkitAudioContext;
            if (!AC) return;
            const nowMs = (window.performance && window.performance.now) ? window.performance.now() : Date.now();
            const lastMs = window.__minkoiLastSfxMs || -Infinity;
            if (nowMs - lastMs < 85) return;
            window.__minkoiLastSfxMs = nowMs;
            const ctx = window.__minkoiSfxCtx || (window.__minkoiSfxCtx = new AC());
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
        window.addEventListener('keydown', (e) => {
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
            const handled = handler(String(e.key || ''), Boolean(e.shiftKey), Boolean(e.ctrlKey || e.metaKey), inInput);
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
