package dev.minkoi.app.liquid

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LiquidGeometryTest {
    @Test
    fun seek_tooltip_clamps_cleanly_at_left_and_right_edges_with_wide_lyric() {
        val trackWidthPx = 400f
        val wideTipWidthPx = 180f
        val edgePadPx = 8f

        // Left edge clamp: center >= edgePadPx + wideTipWidthPx / 2 = 98f
        assertEquals(98f, computeSeekTooltipCenterX(0f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)
        assertEquals(98f, computeSeekTooltipCenterX(0.05f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)

        // Interior tracks pointer directly
        assertEquals(200f, computeSeekTooltipCenterX(0.5f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)

        // Right edge clamp: center <= trackWidthPx - edgePadPx - wideTipWidthPx / 2 = 302f
        assertEquals(302f, computeSeekTooltipCenterX(0.95f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)
        assertEquals(302f, computeSeekTooltipCenterX(1f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)

        // Out-of-bounds / non-finite posFrac clamps safely without NaN
        assertEquals(98f, computeSeekTooltipCenterX(-0.5f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)
        assertEquals(302f, computeSeekTooltipCenterX(1.5f, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)
        assertEquals(98f, computeSeekTooltipCenterX(Float.NaN, trackWidthPx, wideTipWidthPx, edgePadPx), 0.01f)

        // Edge case: tipWidthPx >= trackWidthPx - 2 * edgePadPx centers safely at trackWidthPx / 2f
        val narrowTrackPx = 220f
        val exactFitTipPx = narrowTrackPx - 2f * edgePadPx // 204f
        val overflowingJapaneseTipPx = 310f
        assertEquals(110f, computeSeekTooltipCenterX(0f, narrowTrackPx, exactFitTipPx, edgePadPx), 0.01f)
        assertEquals(110f, computeSeekTooltipCenterX(1f, narrowTrackPx, exactFitTipPx, edgePadPx), 0.01f)
        assertEquals(110f, computeSeekTooltipCenterX(0f, narrowTrackPx, overflowingJapaneseTipPx, edgePadPx), 0.01f)
        assertEquals(110f, computeSeekTooltipCenterX(0.25f, narrowTrackPx, overflowingJapaneseTipPx, edgePadPx), 0.01f)
        assertEquals(110f, computeSeekTooltipCenterX(1f, narrowTrackPx, overflowingJapaneseTipPx, edgePadPx), 0.01f)

        // Zero-width track safely returns 0f
        assertEquals(0f, computeSeekTooltipCenterX(0.5f, 0f, 120f, edgePadPx), 0.01f)
    }

    @Test
    fun seek_tooltip_payload_omits_lyric_when_duration_invalid_or_instrumental() {
        var peekCalledOnInvalidDuration = false
        val leakedLyric = "君のことが大好き"

        // Invalid durations (0, negative, NaN, Infinity) must show "0:00" and lyricLine == null
        val zeroDur = buildSeekTooltipPayload(0.5f, 0.0) {
            peekCalledOnInvalidDuration = true
            leakedLyric
        }
        assertEquals(SeekTooltipPayload(timeLabel = "0:00", lyricLine = null), zeroDur)
        assertFalse(peekCalledOnInvalidDuration)

        val negativeDur = buildSeekTooltipPayload(0.75f, -42.0) {
            peekCalledOnInvalidDuration = true
            leakedLyric
        }
        assertEquals(SeekTooltipPayload(timeLabel = "0:00", lyricLine = null), negativeDur)
        assertFalse(peekCalledOnInvalidDuration)

        val nanDur = buildSeekTooltipPayload(0.25f, Double.NaN) { leakedLyric }
        assertEquals("0:00", nanDur.timeLabel)
        assertNull(nanDur.lyricLine)

        val infDur = buildSeekTooltipPayload(0.25f, Double.POSITIVE_INFINITY) { leakedLyric }
        assertEquals("0:00", infDur.timeLabel)
        assertNull(infDur.lyricLine)

        // Instrumental track (lyricPeek returns null or provider omitted) shows formatted timestamp only
        val instPayload = buildSeekTooltipPayload(0.5f, 200.0) { null }
        assertEquals(SeekTooltipPayload(timeLabel = "1:40", lyricLine = null), instPayload)

        val noProviderPayload = buildSeekTooltipPayload(0.5f, 200.0, lyricPeek = null)
        assertEquals(SeekTooltipPayload(timeLabel = "1:40", lyricLine = null), noProviderPayload)

        val blankLyricPayload = buildSeekTooltipPayload(0.4f, 200.0) { "   \n  " }
        assertEquals(SeekTooltipPayload(timeLabel = "1:20", lyricLine = null), blankLyricPayload)

        // Vocal track formats timestamp and collapses whitespace cleanly
        val vocalPayload = buildSeekTooltipPayload(0.4f, 200.0) { sec ->
            if (sec >= 79.0) "  私だけの\n秘密だよ  " else null
        }
        assertEquals(SeekTooltipPayload(timeLabel = "1:20", lyricLine = "私だけの 秘密だよ"), vocalPayload)
    }

    @Test
    fun category_nav_cancels_tab_click_once_kieu2_drag_exceeds_slop() {
        val slopPx = 6f

        // Sub-slop micro jitter / tap does NOT cancel tab click
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 0f, slopPx = slopPx))
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 3.5f, slopPx = slopPx))
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = -5.9f, slopPx = slopPx))
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 6f, slopPx = slopPx))

        // Exceeding slop in either direction cancels child tab click
        assertTrue(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 6.1f, slopPx = slopPx))
        assertTrue(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = -6.1f, slopPx = slopPx))
        assertTrue(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = 28f, slopPx = 12f))

        // Non-finite drag distance does not spuriously crash or match
        assertFalse(CategoryNavDragDecision.shouldCancelTabClick(totalDragPx = Float.NaN, slopPx = slopPx))
    }
}
