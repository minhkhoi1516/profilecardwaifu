package dev.minkoi.app.ui.zen

import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.LyricsLayerMode
import dev.minkoi.app.data.LyricsSyncLevel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZenLyricPreviewTest {

    private fun doc(
        syncLevel: LyricsSyncLevel = LyricsSyncLevel.Line,
        instrumental: Boolean = false,
        lines: List<LyricLine> = defaultLines,
    ) = LyricsDocument(
        trackId = 60,
        title = "Same Blue",
        artist = "Official髭男dism",
        syncLevel = syncLevel,
        source = "test",
        confidence = "verified",
        isInstrumental = instrumental,
        lines = lines,
    )

    private val defaultLines = listOf(
        LyricLine(0L, 1000L, "イントロ", "intoro", "mở đầu", isInterlude = true),
        LyricLine(1000L, 3000L, "夜明けの空", "Yoake no sora", "Bầu trời bình minh"),
        LyricLine(3000L, 5000L, "次の歌詞", "Tsugi no kashi", "Câu tiếp theo"),
    )

    @Test
    fun preview_uses_first_non_interlude_line_and_respects_layer_mode() {
        val all = resolveZenLyricPreview("Same Blue", doc(), LyricsLayerMode.All)
        assertTrue(all.hasLayers)
        assertEquals("夜明けの空", all.jp)
        assertEquals("Yoake no sora", all.romaji)
        assertEquals("Bầu trời bình minh", all.vi)
        assertNull(all.fallback)

        val jpOnly = resolveZenLyricPreview("Same Blue", doc(), LyricsLayerMode.JpOnly)
        assertEquals("夜明けの空", jpOnly.jp)
        assertNull(jpOnly.romaji)
        assertNull(jpOnly.vi)

        val viOnly = resolveZenLyricPreview("Same Blue", doc(), LyricsLayerMode.ViOnly)
        assertNull(viOnly.jp)
        assertNull(viOnly.romaji)
        assertEquals("Bầu trời bình minh", viOnly.vi)

        val romaji = resolveZenLyricPreview("Same Blue", doc(), LyricsLayerMode.RomajiOnly)
        assertNull(romaji.jp)
        assertEquals("Yoake no sora", romaji.romaji)
        assertNull(romaji.vi)
    }

    @Test
    fun preview_skips_blank_layers_to_the_first_line_with_selected_content() {
        val lines = listOf(
            LyricLine(0L, 1000L, "夜明けの空", "", ""),
            LyricLine(1000L, 2000L, "次の歌詞", "", "Câu hai"),
        )
        val vi = resolveZenLyricPreview("T", doc(lines = lines), LyricsLayerMode.ViOnly)
        assertTrue(vi.hasLayers)
        assertNull(vi.jp)
        assertNull(vi.romaji)
        assertEquals("Câu hai", vi.vi)
    }

    @Test
    fun preview_matches_stage_fallback_messages() {
        val missing = resolveZenLyricPreview("Same Blue", null, LyricsLayerMode.All)
        assertFalse(missing.hasLayers)
        assertEquals("Chưa có lời cho bài này", missing.fallback)
        assertEquals("Same Blue", missing.trackTitle)

        val instrumental = resolveZenLyricPreview("Same Blue", doc(syncLevel = LyricsSyncLevel.Instrumental, instrumental = true), LyricsLayerMode.All)
        assertFalse(instrumental.hasLayers)
        assertEquals("Bản không lời", instrumental.fallback)

        val plain = resolveZenLyricPreview("Same Blue", doc(syncLevel = LyricsSyncLevel.Plain), LyricsLayerMode.All)
        assertFalse(plain.hasLayers)
        assertEquals("Lời chưa có thời gian · xem toàn bài trong Lyrics", plain.fallback)

        val restricted = resolveZenLyricPreview("Same Blue", doc(syncLevel = LyricsSyncLevel.Restricted), LyricsLayerMode.All)
        assertEquals("Chưa có lời cho bài này", restricted.fallback)

        val unavailable = resolveZenLyricPreview("Same Blue", doc(syncLevel = LyricsSyncLevel.Unavailable), LyricsLayerMode.All)
        assertEquals("Chưa có lời cho bài này", unavailable.fallback)

        val empty = resolveZenLyricPreview("Same Blue", doc(lines = emptyList()), LyricsLayerMode.All)
        assertEquals("Chưa có lời cho bài này", empty.fallback)

        val noSelectedLayer = resolveZenLyricPreview(
            "Same Blue",
            doc(lines = listOf(LyricLine(0L, 1000L, "夜明けの空", "", ""))),
            LyricsLayerMode.ViOnly,
        )
        assertFalse(noSelectedLayer.hasLayers)
        assertEquals("Tầng lời đã chọn chưa có nội dung", noSelectedLayer.fallback)

        val onlyInterlude = resolveZenLyricPreview(
            "Same Blue",
            doc(lines = listOf(LyricLine(0L, 1000L, "イントロ", "intoro", "mở đầu", isInterlude = true))),
            LyricsLayerMode.All,
        )
        assertEquals("Tầng lời đã chọn chưa có nội dung", onlyInterlude.fallback)

        val noVi = resolveZenLyricPreview(
            "Same Blue",
            doc(lines = listOf(LyricLine(0L, 1000L, "夜明けの空", "Yoake", ""))),
            LyricsLayerMode.ViOnly,
        )
        assertEquals("Tầng lời đã chọn chưa có nội dung", noVi.fallback)
    }
}
