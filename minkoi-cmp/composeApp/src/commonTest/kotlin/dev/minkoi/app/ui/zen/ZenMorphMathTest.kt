package dev.minkoi.app.ui.zen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ZenMorphMathTest {

    @Test
    fun three_phase_zen_morph_matches_55_exact_choreography() {
        // Phase 0 (f = 0): Player fully visible, Zen dock hidden below and scaled down.
        val s0 = computeZenMorphState(0f)
        assertEquals(1f, s0.cardAlpha, 1e-5f)
        assertEquals(0f, s0.cardTranslateYDp, 1e-5f)
        assertEquals(1f, s0.cardScale, 1e-5f)
        assertEquals(1f, s0.headerAlpha, 1e-5f)
        assertEquals(0f, s0.headerTranslateYDp, 1e-5f)
        assertEquals(1f, s0.headerScale, 1e-5f)
        assertEquals(1f, s0.bannerScale, 1e-5f)
        assertEquals(0f, s0.dockAlpha, 1e-5f)
        assertEquals(18f, s0.dockTranslateYDp, 1e-5f)
        assertEquals(0.94f, s0.dockScale, 1e-5f)

        // Phase 1 -> 2 boundary (f = 0.32): Card/header still fading, dock about to begin entrance.
        val s32 = computeZenMorphState(0.32f)
        val expectedCardFade32 = easeOutQuadExpected(1f - 0.32f / 0.56f)
        assertEquals(expectedCardFade32, s32.cardAlpha, 1e-5f)
        assertEquals(18f * 0.32f, s32.cardTranslateYDp, 1e-5f)
        assertEquals(1f - 0.034f * 0.32f, s32.cardScale, 1e-5f)
        assertEquals(expectedCardFade32, s32.headerAlpha, 1e-5f)
        assertEquals(-12f * 0.32f, s32.headerTranslateYDp, 1e-5f)
        assertEquals(1f - 0.014f * 0.32f, s32.headerScale, 1e-5f)
        assertEquals(1f + 0.018f * 0.32f, s32.bannerScale, 1e-5f)
        assertEquals(0f, s32.dockAlpha, 1e-5f)
        assertEquals(18f, s32.dockTranslateYDp, 1e-5f)
        assertEquals(0.94f, s32.dockScale, 1e-5f)

        // Phase 2 -> 3 boundary (f = 0.56): Card/header fully faded out while dock is mid-entrance.
        val s56 = computeZenMorphState(0.56f)
        val expectedDockProg56 = (0.56f - 0.32f) / 0.68f
        val expectedDockAlpha56 = easeOutQuadExpected(expectedDockProg56)
        assertEquals(0f, s56.cardAlpha, 1e-5f)
        assertEquals(18f * 0.56f, s56.cardTranslateYDp, 1e-5f)
        assertEquals(1f - 0.034f * 0.56f, s56.cardScale, 1e-5f)
        assertEquals(0f, s56.headerAlpha, 1e-5f)
        assertEquals(-12f * 0.56f, s56.headerTranslateYDp, 1e-5f)
        assertEquals(1f - 0.014f * 0.56f, s56.headerScale, 1e-5f)
        assertEquals(1f + 0.018f * 0.56f, s56.bannerScale, 1e-5f)
        assertEquals(expectedDockAlpha56, s56.dockAlpha, 1e-5f)
        assertEquals((1f - expectedDockProg56) * 18f, s56.dockTranslateYDp, 1e-5f)
        assertEquals(0.94f + 0.06f * expectedDockProg56, s56.dockScale, 1e-5f)

        // Phase 3 complete (f = 1.0): Banner at exact 1.018x handoff, Zen dock settled.
        val s1 = computeZenMorphState(1f)
        assertEquals(0f, s1.cardAlpha, 1e-5f)
        assertEquals(18f, s1.cardTranslateYDp, 1e-5f)
        assertEquals(0.966f, s1.cardScale, 1e-5f)
        assertEquals(0f, s1.headerAlpha, 1e-5f)
        assertEquals(-12f, s1.headerTranslateYDp, 1e-5f)
        assertEquals(0.986f, s1.headerScale, 1e-5f)
        assertEquals(1.018f, s1.bannerScale, 1e-5f)
        assertEquals(1f, s1.dockAlpha, 1e-5f)
        assertEquals(0f, s1.dockTranslateYDp, 1e-5f)
        assertEquals(1f, s1.dockScale, 1e-5f)

        // Verify smooth monotonic progression across [0..1].
        var prev = s0
        for (step in 1..20) {
            val cur = computeZenMorphState(step / 20f)
            assertTrue(cur.cardAlpha <= prev.cardAlpha + 1e-6f)
            assertTrue(cur.dockAlpha >= prev.dockAlpha - 1e-6f)
            assertTrue(cur.bannerScale >= prev.bannerScale - 1e-6f)
            assertTrue(cur.dockTranslateYDp <= prev.dockTranslateYDp + 1e-6f)
            prev = cur
        }
    }

    @Test
    fun zen_morph_clamps_out_of_range_and_nan_inputs_safely() {
        val zero = computeZenMorphState(0f)
        val one = computeZenMorphState(1f)

        assertEquals(zero, computeZenMorphState(-0.5f))
        assertEquals(zero, computeZenMorphState(-100f))
        assertEquals(zero, computeZenMorphState(Float.NEGATIVE_INFINITY))
        assertEquals(zero, computeZenMorphState(Float.NaN))

        assertEquals(one, computeZenMorphState(1.25f))
        assertEquals(one, computeZenMorphState(999f))
        assertEquals(one, computeZenMorphState(Float.POSITIVE_INFINITY))

        val extremeSamples = listOf(
            computeZenMorphState(Float.NaN),
            computeZenMorphState(Float.NEGATIVE_INFINITY),
            computeZenMorphState(Float.POSITIVE_INFINITY),
            computeZenMorphState(-42f),
            computeZenMorphState(42f),
        )
        for (state in extremeSamples) {
            assertTrue(state.cardAlpha.isFinite() && state.cardAlpha in 0f..1f)
            assertTrue(state.cardTranslateYDp.isFinite() && state.cardTranslateYDp in 0f..18f)
            assertTrue(state.cardScale.isFinite() && state.cardScale in 0.966f..1f)
            assertTrue(state.headerAlpha.isFinite() && state.headerAlpha in 0f..1f)
            assertTrue(state.headerTranslateYDp.isFinite() && state.headerTranslateYDp in -12f..0f)
            assertTrue(state.headerScale.isFinite() && state.headerScale in 0.986f..1f)
            assertTrue(state.bannerScale.isFinite() && state.bannerScale in 1f..1.018f)
            assertTrue(state.dockAlpha.isFinite() && state.dockAlpha in 0f..1f)
            assertTrue(state.dockTranslateYDp.isFinite() && state.dockTranslateYDp in 0f..18f)
            assertTrue(state.dockScale.isFinite() && state.dockScale in 0.94f..1f)
        }
    }

    private fun easeOutQuadExpected(t: Float): Float = t * (2f - t)
}
