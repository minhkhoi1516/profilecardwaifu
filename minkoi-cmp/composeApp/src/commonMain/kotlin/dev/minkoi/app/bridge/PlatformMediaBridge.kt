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

/**
 * Full MINKOI 5.5 editorial typography + Font Awesome 6.5.1 Free pack.
 * - `display`: Space Grotesk (500/600/700) — Headings, `MK`, `MINKOI`, `MinKoi`, Latin titles
 * - `body`: Plus Jakarta Sans (400/500/600/700/800) — UI copy, buttons, Vietnamese diacritics
 * - `mono`: Fira Code (500/600/700) — Technical telemetry (`ICT`, `AVAILABLE`, `STUDIO AUDIO SUITE`, timers)
 * - `jp`: M PLUS 1p (500/700) — Sharp geometric Japanese Kanji/Kana + Cyrillic + symbols (`☺`, `♥`)
 * - `faSolid` / `faRegular` / `faBrands`: Real Font Awesome 6.5.1 Free icon glyphs
 */
@Immutable
data class MinkoiFontPack(
    val display: FontFamily? = null,
    val body: FontFamily? = null,
    val mono: FontFamily? = null,
    val jp: FontFamily? = null,
    val faSolid: FontFamily? = null,
    val faRegular: FontFamily? = null,
    val faBrands: FontFamily? = null,
) {
    fun pickDisplay(text: String): FontFamily? =
        if (needsJpOrSymbolFont(text)) (jp ?: display ?: body) else (display ?: body ?: jp)

    fun pickBody(text: String): FontFamily? =
        if (needsJpOrSymbolFont(text)) (jp ?: body) else (body ?: jp)

    fun pickMono(text: String): FontFamily? = when {
        needsJpOrSymbolFont(text) -> jp ?: body ?: mono
        hasVietnameseExtended(text) -> body ?: jp ?: mono
        else -> mono ?: body ?: jp
    }

    companion object {
        fun needsJpOrSymbolFont(text: String): Boolean {
            for (ch in text) {
                val c = ch.code
                if (
                    c in 0x3000..0x30FF || // CJK punctuation, Hiragana, Katakana
                    c in 0x4E00..0x9FFF || // CJK Unified Ideographs
                    c in 0xFF00..0xFFEF || // Fullwidth forms
                    c in 0x0400..0x04FF || // Cyrillic (Alya Russian quotes)
                    c in 0x2600..0x27BF || // Symbols (`☺`, `♥`, `♫`)
                    c > 0xFFFF // Emoji surrogate
                ) {
                    return true
                }
            }
            return false
        }

        fun hasVietnameseExtended(text: String): Boolean {
            for (ch in text) {
                val c = ch.code
                if (c in 0x1E00..0x1EFF || c in 0x0100..0x017F || c in 0x00C0..0x00FF) {
                    return true
                }
            }
            return false
        }
    }
}

@Immutable
data class AudioFrameStats(
    val active: Boolean = false,
    val energy: Float = 0f,
    val bass: Float = 0f,
    val mid: Float = 0f,
    val treble: Float = 0f,
    val kick: Float = 0f,
    val onset: Float = 0f,
)

@Stable
interface MinkoiMediaBridge {
    suspend fun loadImageBitmap(relativePath: String): ImageBitmap?
    suspend fun loadFontPack(): MinkoiFontPack
    suspend fun loadTrackLyrics(trackId: Int): List<LyricLine>
    fun loadAndPlayTrack(relativePath: String, autoPlay: Boolean)
    fun setPlaying(playing: Boolean)
    fun seekTo(seconds: Float)
    fun setVolume(volume01: Float)
    fun setPlaybackRate(rate: Float)
    fun setEqGains(b0: Float, b1: Float, b2: Float, b3: Float, b4: Float)
    fun sampleAudioFeatures(outBands48: FloatArray, outWave64: FloatArray): AudioFrameStats
    fun currentTimeSeconds(): Float
    fun durationSeconds(): Float
    fun isActuallyPlaying(): Boolean
    fun consumeTrackEndedFlag(): Boolean
    fun currentTimeMillis(): Long
    fun currentVietnamClock(): String
    fun copyProfileUrl(): Boolean
    fun copyPlainText(text: String): Boolean
    fun shareProfileUrl(title: String)
    fun exportProfileSnapshot(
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
    ): Boolean
    fun readStorage(key: String): String?
    fun writeStorage(key: String, value: String)
    fun updateMediaSession(
        title: String,
        artist: String,
        album: String,
        artworkPath: String,
        isPlaying: Boolean,
        onPlay: () -> Unit,
        onPause: () -> Unit,
        onPrev: () -> Unit,
        onNext: () -> Unit,
    )
    fun playInteractionTick()
    fun triggerLightHaptic()
    fun openExternalUrl(url: String)
    fun setTextInputMode(active: Boolean)
    fun registerGlobalKeyHandler(onKey: (key: String, shift: Boolean) -> Unit)
}
