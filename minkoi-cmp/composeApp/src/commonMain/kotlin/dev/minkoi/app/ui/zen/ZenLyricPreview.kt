package dev.minkoi.app.ui.zen

import androidx.compose.runtime.Immutable
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsSyncLevel

/**
 * First-line sample shown inside the Zen palette sheet. Mirrors the real Zen fallback
 * states so the preview never advertises text the stage would not display.
 */
@Immutable
data class ZenLyricPreview(
    val trackTitle: String,
    val jp: String? = null,
    val romaji: String? = null,
    val vi: String? = null,
    val fallback: String? = null,
) {
    val hasLayers: Boolean get() = jp != null || romaji != null || vi != null
}

fun resolveZenLyricPreview(
    trackTitle: String,
    lyricsDoc: LyricsDocument?,
    layerMode: LyricsLayerMode,
): ZenLyricPreview {
    val fallback = when {
        lyricsDoc == null -> "Chưa có lời cho bài này"
        lyricsDoc.isInstrumental || lyricsDoc.syncLevel == LyricsSyncLevel.Instrumental -> "Bản không lời"
        lyricsDoc.syncLevel == LyricsSyncLevel.Plain -> "Lời chưa có thời gian · xem toàn bài trong Lyrics"
        lyricsDoc.syncLevel == LyricsSyncLevel.Restricted ||
            lyricsDoc.syncLevel == LyricsSyncLevel.Unavailable ||
            lyricsDoc.lines.isEmpty() -> "Chưa có lời cho bài này"
        else -> null
    }
    if (fallback != null) return ZenLyricPreview(trackTitle = trackTitle, fallback = fallback)

    val first = lyricsDoc?.lines?.firstOrNull { line ->
        !line.isInterlude && (
            (layerMode.showJp && line.jp.isNotBlank()) ||
                (layerMode.showRomaji && line.romaji.isNotBlank()) ||
                (layerMode.showVi && line.vi.isNotBlank())
            )
    } ?: return ZenLyricPreview(
        trackTitle = trackTitle,
        fallback = "Tầng lời đã chọn chưa có nội dung",
    )

    return ZenLyricPreview(
        trackTitle = trackTitle,
        jp = first.jp.takeIf { layerMode.showJp && it.isNotBlank() },
        romaji = first.romaji.takeIf { layerMode.showRomaji && it.isNotBlank() },
        vi = first.vi.takeIf { layerMode.showVi && it.isNotBlank() },
    )
}
