package dev.minkoi.app.coui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CouiRk4HighHzTest {
    @Test
    fun rk4_spring_back_matches_between_60hz_and_240hz_over_250ms() {
        val scroller60 = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0)
        }
        val scroller240 = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0)
        }

        repeat(15) { i ->
            scroller60.update(nowMs = (i + 1) * 16L, frameDeltaSec = 1f / 60f)
        }
        repeat(60) { i ->
            scroller240.update(nowMs = (i + 1) * 4L, frameDeltaSec = 1f / 240f)
        }

        val diff = abs(scroller60.position - scroller240.position)
        assertTrue(scroller60.position in 5.0..110.0, "60Hz did not spring toward 0: ${scroller60.position}")
        assertTrue(scroller240.position in 5.0..110.0, "240Hz did not spring toward 0: ${scroller240.position}")
        assertTrue(diff < 6.0, "60Hz (${scroller60.position}) vs 240Hz (${scroller240.position}) diverged by $diff")
    }

    @Test
    fun rk4_spring_back_matches_between_60hz_and_144hz_over_250ms() {
        val scroller60 = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0)
        }
        val scroller144 = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 120, edge = 0, min = 0, max = 0)
        }

        repeat(15) { i ->
            scroller60.update(nowMs = (i + 1) * 16L, frameDeltaSec = 1f / 60f)
        }
        repeat(36) { i ->
            scroller144.update(nowMs = (i + 1) * 7L, frameDeltaSec = 1f / 144f)
        }

        val diff = abs(scroller60.position - scroller144.position)
        assertTrue(scroller144.position in 5.0..110.0, "144Hz did not spring toward 0: ${scroller144.position}")
        assertTrue(diff < 6.0, "60Hz (${scroller60.position}) vs 144Hz (${scroller144.position}) diverged by $diff")
    }

    @Test
    fun rk4_clamps_background_tab_dt_spike_without_nan_or_explosion() {
        val positiveScroller = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 100, edge = 0, min = 0, max = 0)
        }
        positiveScroller.update(nowMs = 800L, frameDeltaSec = 0.8f)

        assertFalse(positiveScroller.position.isNaN())
        assertFalse(positiveScroller.velocity.isNaN())
        assertTrue(positiveScroller.position.isFinite())
        assertTrue(positiveScroller.velocity.isFinite())
        assertTrue(
            positiveScroller.position in 0.0..99.9,
            "Expected clamped forward step without overshoot, got ${positiveScroller.position}",
        )

        val negativeScroller = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = -100, edge = 0, min = 0, max = 0)
        }
        negativeScroller.update(nowMs = 800L, frameDeltaSec = 0.8f)

        assertTrue(negativeScroller.position.isFinite())
        assertTrue(negativeScroller.velocity.isFinite())
        assertTrue(
            negativeScroller.position in -99.9..0.0,
            "Expected clamped negative step without overshoot, got ${negativeScroller.position}",
        )

        val nanDtScroller = CouiReboundOverScroller(1.0f).apply {
            notifyEdgeReached(start = 100, edge = 0, min = 0, max = 0)
        }
        nanDtScroller.update(nowMs = 16L, frameDeltaSec = Float.NaN)
        assertTrue(nanDtScroller.position.isFinite())
        assertTrue(nanDtScroller.velocity.isFinite())
    }

    @Test
    fun coui_light_and_dark_schemes_match_55_tokens() {
        val accent = Color(0xFF38BDF8)
        val secondary = Color(0xFFF43F5E)

        val light = couiLightColorScheme(accent, secondary)
        assertFalse(light.isDark)
        assertEquals(Color(0xFFEAE7DF), light.background)
        assertEquals(Color(0xBDF5F2EA), light.surface)
        assertEquals(Color(0x2132302B), light.cardBorder)
        assertEquals(Color(0xBAFAF7F0), light.cardInnerSurface)
        assertEquals(Color(0x0E464137), light.secondaryButton)
        assertEquals(Color(0x18464137), light.transparentButton)
        assertEquals(Color(0xFF262B33), light.labelPrimary)
        assertEquals(Color(0xFF454E5C), light.labelSecondary)
        assertEquals(Color(0xFF5D6876), light.labelTertiary)
        assertEquals(Color(0x1F32302B), light.divider)
        assertEquals(lerp(accent, Color(0xFF101826), 0.52f), light.accentInk)
        assertEquals(Color(0xFF205A46), light.positiveInk)

        val dark = couiDarkColorScheme(accent, secondary)
        assertTrue(dark.isDark)
        assertEquals(Color(0xFF101217), dark.background)
        assertEquals(Color(0xAD191C23), dark.surface)
        assertEquals(Color(0x1FFFFFFF), dark.cardBorder)
        assertEquals(Color(0x9E232730), dark.cardInnerSurface)
        assertEquals(Color(0x12FFFFFF), dark.secondaryButton)
        assertEquals(Color(0x1CFFFFFF), dark.transparentButton)
        assertEquals(Color(0xFFF1F2F5), dark.labelPrimary)
        assertEquals(Color(0xFFC9CDD5), dark.labelSecondary)
        assertEquals(Color(0xFFA3AAB7), dark.labelTertiary)
        assertEquals(Color(0x17FFFFFF), dark.divider)
        assertEquals(lerp(accent, Color.White, 0.22f), dark.accentInk)
        assertEquals(Color(0xFF34D399), dark.positiveInk)

        assertEquals(0.6f, CouiSquircleDefaults.Weight)
        val squircle = CouiSquircleShape(14.dp)
        assertEquals(14.dp, squircle.cornerRadius)
        assertEquals(0.6f, squircle.smoothing)
    }
}
