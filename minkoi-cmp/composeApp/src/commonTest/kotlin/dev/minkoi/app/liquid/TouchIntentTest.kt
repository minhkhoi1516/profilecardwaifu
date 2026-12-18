package dev.minkoi.app.liquid

import androidx.compose.ui.geometry.Offset
import dev.minkoi.app.coui.yieldGlassToScroll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TouchIntentTest {
    @Test
    fun slider_waits_for_direction_and_accepts_diagonal_adjustments() {
        assertEquals(SliderIntent.Pending, sliderIntent(Offset(2f, -2f), false, 4f))
        assertEquals(SliderIntent.Yield, sliderIntent(Offset(1f, -8f), false, 4f))
        assertEquals(SliderIntent.Adjust, sliderIntent(Offset(-7f, 8f), false, 4f))
        assertEquals(SliderIntent.Adjust, sliderIntent(Offset(1f, -8f), true, 4f))
        assertEquals(SliderIntent.Yield, sliderIntent(Offset(-8f, 1f), true, 4f))
    }

    @Test
    fun glass_allows_vertical_pulls_at_edges_and_on_held_buttons() {
        val vertical = Offset(0f, -20f)
        assertFalse(yieldGlassToScroll(vertical, false, 20, false))
        assertTrue(yieldGlassToScroll(vertical, true, 20, true))
        assertTrue(yieldGlassToScroll(vertical, true, 200, false))
        assertFalse(yieldGlassToScroll(vertical, true, 200, true))
        assertFalse(yieldGlassToScroll(Offset(20f, 18f), true, 20, false))
    }
}
