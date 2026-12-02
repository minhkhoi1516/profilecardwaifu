package dev.minkoi.app.bridge

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontFamily

@Stable
interface MinkoiMediaBridge {
    suspend fun loadImageBitmap(relativePath: String): ImageBitmap?
    suspend fun loadAppFontFamily(): FontFamily?
    fun loadAndPlayTrack(relativePath: String, autoPlay: Boolean)
    fun setPlaying(playing: Boolean)
    fun seekTo(seconds: Float)
    fun setVolume(volume01: Float)
    fun setPlaybackRate(rate: Float)
    fun currentTimeSeconds(): Float
    fun durationSeconds(): Float
    fun isActuallyPlaying(): Boolean
    fun consumeTrackEndedFlag(): Boolean
    fun openExternalUrl(url: String)
}
