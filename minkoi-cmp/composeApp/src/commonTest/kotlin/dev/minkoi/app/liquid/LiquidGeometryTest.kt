package dev.minkoi.app.liquid

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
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

    @Test
    fun damped_drag_sync_external_value_preserves_active_tap_spring_without_snapping() {
        val frameClock = StepFrameClock()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined + frameClock)
        try {
            val drag = DampedDragAnimation(
                animationScope = scope,
                initialValue = 0f,
                initialValueRange = -12f..12f,
                visibilityThreshold = 0.02f,
                initialScale = 1f,
                pressedScale = 1.38f,
                consumeAxis = true,
                isVertical = true,
                onDragStarted = {},
                onDragStopped = {},
                onDrag = { _, _ -> },
            )

            // Small tap (+2.4 dB is 10% of the 24 dB span, inside the 15% snap threshold)
            drag.updateValue(2.4f)
            // Immediate external sync in the same frame must not snap-cancel the started spring
            drag.syncExternalValue(2.4f)
            assertEquals(0f, drag.value, 0.001f)

            // Frame 0 latches start time; Frame 1 (16ms) advances partway along the spring
            frameClock.stepFrame(16_000_000L)
            frameClock.stepFrame(32_000_000L)
            val midFlight = drag.value
            assertTrue(midFlight in 0.05f..2.35f, "Expected active spring mid-flight, got $midFlight")

            // Pointer-up external sync with same target must NOT snap-cancel the active spring
            drag.syncExternalValue(2.4f)
            assertEquals(midFlight, drag.value, 0.001f)

            // Spring continues smoothly to settle at 2.4f
            var nowNs = 48_000_000L
            repeat(30) {
                frameClock.stepFrame(nowNs)
                nowNs += 16_000_000L
            }
            assertEquals(2.4f, drag.value, 0.03f)

            // Genuine external value change (e.g., preset update) still applies once idle
            drag.syncExternalValue(3.2f)
            assertEquals(3.2f, drag.value, 0.001f)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun keyboard_seek_target_handles_arrows_home_end_and_clamps_to_range() {
        val range = 0f..215.7f

        // ArrowLeft / ArrowRight move by one 5s step.
        assertEquals(45f, liquidKeyboardSeekTarget("ArrowLeft", 50f, range))
        assertEquals(55f, liquidKeyboardSeekTarget("ArrowRight", 50f, range))
        assertEquals(5f, liquidKeyboardSeekTarget("ArrowLeft", 10f, range, stepSec = 5f))
        assertEquals(15f, liquidKeyboardSeekTarget("ArrowRight", 10f, range, stepSec = 5f))

        // Custom step honoured.
        assertEquals(60f, liquidKeyboardSeekTarget("ArrowRight", 50f, range, stepSec = 10f))
        assertEquals(40f, liquidKeyboardSeekTarget("ArrowLeft", 50f, range, stepSec = 10f))

        // Home / End jump to range bounds.
        assertEquals(0f, liquidKeyboardSeekTarget("Home", 123f, range))
        assertEquals(215.7f, liquidKeyboardSeekTarget("End", 12f, range))

        // Clamped cleanly at both edges (never negative, never past duration).
        assertEquals(0f, liquidKeyboardSeekTarget("ArrowLeft", 2f, range))
        assertEquals(215.7f, liquidKeyboardSeekTarget("ArrowRight", 214f, range))
        assertEquals(0f, liquidKeyboardSeekTarget("ArrowLeft", 0f, range))
        assertEquals(215.7f, liquidKeyboardSeekTarget("End", 215.7f, range))

        // Unrelated keys are not consumed (null => caller does not seek).
        assertNull(liquidKeyboardSeekTarget("Space", 50f, range))
        assertNull(liquidKeyboardSeekTarget("KeyA", 50f, range))
        assertNull(liquidKeyboardSeekTarget("", 50f, range))

        // Degenerate ranges / non-finite value stay safe.
        assertEquals(0f, liquidKeyboardSeekTarget("ArrowRight", 5f, 0f..0f))
        val nanSeek = liquidKeyboardSeekTarget("ArrowLeft", Float.NaN, range)
        assertNull(nanSeek)
        val nanRangeSeek = liquidKeyboardSeekTarget("ArrowRight", 50f, Float.NaN..100f)
        assertNull(nanRangeSeek)
    }

    @Test
    fun prefer_light_resting_glass_activates_live_lens_only_while_interacting() {
        // High tier (or any caller that wants always-live optics): always true.
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = false, isHovered = false, isPressed = false, isDragging = false, pressProgress = 0f))
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = false, isHovered = true, isPressed = false, isDragging = false, pressProgress = 0f))

        // Smooth tier at rest: crisp drawWithCache glass, 0 FBO passes.
        assertFalse(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = false, isDragging = false, pressProgress = 0f))
        assertFalse(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = false, isDragging = false, pressProgress = 0.01f))
        assertFalse(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = false, isDragging = false, pressProgress = Float.NaN))

        // Smooth tier promotes to live optical refraction on hover / press / drag / bounce.
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = true, isPressed = false, isDragging = false, pressProgress = 0f))
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = true, isDragging = false, pressProgress = 0f))
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = false, isDragging = true, pressProgress = 0f))
        assertTrue(shouldUseLiveLiquidLens(preferLightRestingGlass = true, isHovered = false, isPressed = false, isDragging = false, pressProgress = 0.02f))
    }
}

private class StepFrameClock : MonotonicFrameClock {
    private val waiters = mutableListOf<Pair<Continuation<Any?>, (Long) -> Any?>>()

    @Suppress("UNCHECKED_CAST")
    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
        suspendCancellableCoroutine { cont ->
            val entry = (cont as Continuation<Any?>) to (onFrame as (Long) -> Any?)
            waiters += entry
            cont.invokeOnCancellation { waiters.remove(entry) }
        }

    fun stepFrame(frameTimeNanos: Long) {
        val snapshot = waiters.toList()
        waiters.clear()
        for ((cont, cb) in snapshot) {
            cont.resume(cb(frameTimeNanos))
        }
    }
}
