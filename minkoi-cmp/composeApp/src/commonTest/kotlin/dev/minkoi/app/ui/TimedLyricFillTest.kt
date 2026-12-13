package dev.minkoi.app.ui

import dev.minkoi.app.data.LyricLine
import dev.minkoi.app.data.LyricToken
import dev.minkoi.app.ui.shared.mapTimedRanges
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimedLyricFillTest {
    @Test
    fun repeated_words_use_separate_ranges_and_their_real_timing() {
        val line = LyricLine(
            startMs = 200L,
            endMs = 800L,
            jp = "",
            romaji = "la la",
            vi = "hát",
            tokens = listOf(LyricToken("la", 200L, 300L), LyricToken("la", 600L, null)),
        )

        val ranges = mapTimedRanges(line.romaji, line)
        assertEquals(listOf(0..1, 3..4), ranges.map { it.characters })
        assertEquals(1f, ranges[0].progressAt(700L))
        assertEquals(0.5f, ranges[1].progressAt(700L))
        assertEquals(0f, ranges[1].progressAt(599L))
        assertTrue(mapTimedRanges(line.vi, line).isEmpty())
    }
}
