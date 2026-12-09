package dev.minkoi.app.text

import androidx.compose.ui.text.font.FontFamily
import dev.minkoi.app.ui.shared.MinkoiIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ScriptTextAndFontTest {
    @Test
    fun mixed_jp_and_english_splits_cleanly_at_boundary() {
        val runs = segmentScriptRuns("可愛くてごめん (Kawaikute Gomen)")
        assertEquals(
            listOf(
                ScriptRun("可愛くてごめん", isSecondaryScript = true),
                ScriptRun(" (Kawaikute Gomen)", isSecondaryScript = false),
            ),
            runs,
        )
    }

    @Test
    fun leading_and_trailing_fullwidth_cjk_punctuation_stays_secondary_script() {
        assertEquals(
            listOf(ScriptRun("何が悪いの？", isSecondaryScript = true)),
            segmentScriptRuns("何が悪いの？"),
        )
        assertEquals(
            listOf(ScriptRun("「テスト」", isSecondaryScript = true)),
            segmentScriptRuns("「テスト」"),
        )
        assertEquals(
            listOf(ScriptRun("五等分の花嫁～ありがとうの花～", isSecondaryScript = true)),
            segmentScriptRuns("五等分の花嫁～ありがとうの花～"),
        )
        assertEquals(
            listOf(ScriptRun("（バレンタイン・キッス）〜！", isSecondaryScript = true)),
            segmentScriptRuns("（バレンタイン・キッス）〜！"),
        )
    }

    @Test
    fun alya_cyrillic_and_vietnamese_quote_routes_each_script_accurately() {
        val quote = "Было бы неплохо... (Nếu như vậy thì tốt biết mấy...)"
        val runs = segmentScriptRuns(quote)
        assertEquals(
            listOf(
                ScriptRun("Было бы неплохо", isSecondaryScript = true),
                ScriptRun("... (Nếu như vậy thì tốt biết mấy...)", isSecondaryScript = false),
            ),
            runs,
        )
    }

    @Test
    fun musical_and_decorative_symbols_missing_from_latin_route_to_secondary_script() {
        val runs = segmentScriptRuns("♪~")
        assertEquals(
            listOf(
                ScriptRun("♪", isSecondaryScript = true),
                ScriptRun("~", isSecondaryScript = false),
            ),
            runs,
        )
        assertTrue(isSecondaryScriptChar('♪'))
        assertTrue(isSecondaryScriptChar('♫'))
        assertTrue(isSecondaryScriptChar('☆'))
        assertTrue(isSecondaryScriptChar('♥'))
        assertTrue(isSecondaryScriptChar('✦'))
        assertFalse(isSecondaryScriptChar('A'))
        assertFalse(isSecondaryScriptChar('ệ'))
    }

    @Test
    fun intra_secondary_ascii_spaces_and_simple_punctuation_coalesce_into_single_run() {
        assertEquals(
            listOf(ScriptRun("届きませんね そのリプライ", isSecondaryScript = true)),
            segmentScriptRuns("届きませんね そのリプライ"),
        )
        assertEquals(
            listOf(
                ScriptRun("うれしい! たのしい! 大好き", isSecondaryScript = true),
                ScriptRun("!", isSecondaryScript = false),
            ),
            segmentScriptRuns("うれしい! たのしい! 大好き!"),
        )
        assertEquals(
            listOf(ScriptRun("♪ ~ ♪", isSecondaryScript = true)),
            segmentScriptRuns("♪ ~ ♪"),
        )
    }

    @Test
    fun pure_vietnamese_stays_entirely_latin_script() {
        val vi = "Tuturu tôi chỉ muốn bình yên — Tiếng Việt đầy đủ dấu ẮẰẲẴẶ ẾỀỂỄỆ ỨỪỬỮỰ Đđ"
        assertEquals(
            listOf(ScriptRun(vi, isSecondaryScript = false)),
            segmentScriptRuns(vi),
        )
    }

    @Test
    fun build_minkoi_script_text_applies_exact_font_families_and_handles_fast_paths() {
        val latinFont = FontFamily.SansSerif
        val jpFont = FontFamily.Serif

        val empty = buildMinkoiScriptText("", latinFont, jpFont)
        assertEquals("", empty.text)
        assertTrue(empty.spanStyles.isEmpty())

        val mixed = buildMinkoiScriptText("可愛くてごめん (Kawaikute Gomen)", latinFont, jpFont)
        assertEquals("可愛くてごめん (Kawaikute Gomen)", mixed.text)
        assertEquals(2, mixed.spanStyles.size)
        assertEquals(0, mixed.spanStyles[0].start)
        assertEquals(7, mixed.spanStyles[0].end)
        assertEquals(jpFont, mixed.spanStyles[0].item.fontFamily)
        assertEquals(7, mixed.spanStyles[1].start)
        assertEquals(mixed.text.length, mixed.spanStyles[1].end)
        assertEquals(latinFont, mixed.spanStyles[1].item.fontFamily)

        val sameFont = buildMinkoiScriptText("可愛くてごめん (Kawaikute Gomen)", latinFont, latinFont)
        assertEquals("可愛くてごめん (Kawaikute Gomen)", sameFont.text)
        assertEquals(1, sameFont.spanStyles.size)
        assertEquals(latinFont, sameFont.spanStyles[0].item.fontFamily)

        val pureSecondary = buildMinkoiScriptText("何が悪いの？", latinFont, jpFont)
        assertEquals(1, pureSecondary.spanStyles.size)
        assertEquals(jpFont, pureSecondary.spanStyles[0].item.fontFamily)
    }

    @Test
    fun minkoi_icons_expose_face_smile_and_spotify_codepoints() {
        assertEquals("\uF118", MinkoiIcons.FaceSmile)
        assertEquals("\uF1BC", MinkoiIcons.Spotify)
    }
}
