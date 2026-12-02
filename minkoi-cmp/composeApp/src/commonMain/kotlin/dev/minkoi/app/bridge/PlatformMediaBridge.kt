package dev.minkoi.app.bridge

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily

@Immutable
data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val jp: String,
    val romaji: String,
    val vi: String,
)

@Stable
interface MinkoiMediaBridge {
    suspend fun loadImageBitmap(relativePath: String): ImageBitmap?
    suspend fun loadAppFontFamily(): FontFamily?
    suspend fun loadTrackLyrics(trackId: Int): List<LyricLine>
    fun loadAndPlayTrack(relativePath: String, autoPlay: Boolean)
    fun setPlaying(playing: Boolean)
    fun seekTo(seconds: Float)
    fun setVolume(volume01: Float)
    fun setPlaybackRate(rate: Float)
    fun setEqGains(b0: Float, b1: Float, b2: Float, b3: Float, b4: Float)
    fun sampleAudioSpectrum(out12: FloatArray): Float
    fun currentTimeSeconds(): Float
    fun durationSeconds(): Float
    fun isActuallyPlaying(): Boolean
    fun consumeTrackEndedFlag(): Boolean
    fun currentTimeMillis(): Long
    fun currentVietnamClock(): String
    fun copyProfileUrl(): Boolean
    fun shareProfileUrl(title: String)
    fun playInteractionTick()
    fun triggerLightHaptic()
    fun openExternalUrl(url: String)
    fun registerGlobalKeyHandler(onKey: (key: String, shift: Boolean) -> Unit)
}
