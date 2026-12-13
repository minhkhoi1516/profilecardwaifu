package dev.minkoi.app.ui.desktop

import androidx.compose.ui.graphics.Color
import dev.minkoi.app.data.MinkoiCatalog
import dev.minkoi.app.ui.shared.buildCategoryNavTabs
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopScrollbarGeometryTest {

    @Test
    fun returnsNullWhenContentDoesNotOverflow() {
        assertNull(computeScrollbarThumbMetrics(viewportHeightPx = 800f, scrollValuePx = 0, maxScrollValuePx = 0))
        assertNull(computeScrollbarThumbMetrics(viewportHeightPx = 800f, scrollValuePx = 0, maxScrollValuePx = -20))
        assertNull(computeScrollbarThumbMetrics(viewportHeightPx = 0f, scrollValuePx = 0, maxScrollValuePx = 400))
        assertNull(computeScrollbarThumbMetrics(viewportHeightPx = Float.NaN, scrollValuePx = 0, maxScrollValuePx = 400))
    }

    @Test
    fun computesProportionalThumbAndTrackTravelAccurately() {
        // Viewport 500px + maxScroll 500px => content 1000px => thumb 250px, scrollableTrack 250px
        val top = computeScrollbarThumbMetrics(viewportHeightPx = 500f, scrollValuePx = 0, maxScrollValuePx = 500)
        assertNotNull(top)
        assertEquals(250f, top.thumbHeightPx, 0.01f)
        assertEquals(0f, top.thumbTopPx, 0.01f)
        assertEquals(250f, top.scrollableTrackPx, 0.01f)

        val mid = computeScrollbarThumbMetrics(viewportHeightPx = 500f, scrollValuePx = 250, maxScrollValuePx = 500)
        assertNotNull(mid)
        assertEquals(125f, mid.thumbTopPx, 0.01f)

        val bottom = computeScrollbarThumbMetrics(viewportHeightPx = 500f, scrollValuePx = 500, maxScrollValuePx = 500)
        assertNotNull(bottom)
        assertEquals(250f, bottom.thumbTopPx, 0.01f)
    }

    @Test
    fun clampsMinimumThumbHeightForVeryTallContent() {
        val metrics = computeScrollbarThumbMetrics(
            viewportHeightPx = 400f,
            scrollValuePx = 5000,
            maxScrollValuePx = 10000,
            minThumbHeightPx = 40f,
        )
        assertNotNull(metrics)
        assertEquals(40f, metrics.thumbHeightPx, 0.01f)
        assertEquals(360f, metrics.scrollableTrackPx, 0.01f)
        assertEquals(180f, metrics.thumbTopPx, 0.01f)
    }

    @Test
    fun dragAndTrackClickMapBackToClampedScrollOffsets() {
        val metrics = computeScrollbarThumbMetrics(
            viewportHeightPx = 600f,
            scrollValuePx = 0,
            maxScrollValuePx = 1200,
        )
        assertNotNull(metrics)
        // thumbHeight = 200f, scrollableTrack = 400f
        assertEquals(0, computeScrollTargetFromThumbTop(-30f, metrics.scrollableTrackPx, 1200))
        assertEquals(600, computeScrollTargetFromThumbTop(200f, metrics.scrollableTrackPx, 1200))
        assertEquals(1200, computeScrollTargetFromThumbTop(999f, metrics.scrollableTrackPx, 1200))

        // Clicking exact center of track (300px) centers the 200px thumb at thumbTop = 200px => scroll 600
        val centerJump = computeScrollTargetFromTrackClick(300f, metrics, 1200)
        assertTrue(abs(centerJump - 600) <= 1)

        // Clicking near top edge clamps cleanly to 0; clicking near bottom edge clamps cleanly to max
        assertEquals(0, computeScrollTargetFromTrackClick(5f, metrics, 1200))
        assertEquals(1200, computeScrollTargetFromTrackClick(595f, metrics, 1200))
    }

    @Test
    fun categoryNavTabsIncludeFavoritesOnlyWhenPresent() {
        val withoutFavs = buildCategoryNavTabs(activeAccent = Color(0xFF38BDF8), favoriteIds = emptySet())
        assertEquals("all", withoutFavs.first().id)
        assertEquals(MinkoiCatalog.displayPlaylist.size, withoutFavs.first().count)
        assertEquals(1 + MinkoiCatalog.personas.size, withoutFavs.size)

        val withFavs = buildCategoryNavTabs(activeAccent = Color(0xFF38BDF8), favoriteIds = setOf(1, 12))
        assertEquals("all", withFavs[0].id)
        assertEquals("favorites", withFavs[1].id)
        assertEquals(2, withFavs[1].count)
        assertEquals(2 + MinkoiCatalog.personas.size, withFavs.size)
    }

    @Test
    fun textFieldEchoFilterIgnoresStaleLocalEchoesAndBackspaceRaces() {
        val filter = TextFieldEchoFilter(initialText = "")

        // Initial emission matching initial text does not re-emit upstream.
        assertFalse(filter.consumeLocalChange(""))

        // Rapid typing: "a" -> "ab" -> "abc" before recomposition echoes arrive.
        assertTrue(filter.consumeLocalChange("a"))
        assertTrue(filter.consumeLocalChange("ab"))
        assertTrue(filter.consumeLocalChange("abc"))
        assertEquals(3, filter.pendingCount)

        // Stale echo "a" arrives while live field is already "abc": must NOT overwrite!
        assertFalse(filter.shouldApplyExternal(externalText = "a", currentFieldText = "abc"))
        assertEquals(2, filter.pendingCount)

        // Skipping intermediate echo: "abc" pops both "ab" and "abc".
        assertFalse(filter.shouldApplyExternal(externalText = "abc", currentFieldText = "abc"))
        assertEquals(0, filter.pendingCount)

        // Rapid type "x" then immediate Backspace back to "abc" before "x" recomposes.
        assertTrue(filter.consumeLocalChange("abcx"))
        assertTrue(filter.consumeLocalChange("abc"))
        assertFalse(filter.shouldApplyExternal(externalText = "abcx", currentFieldText = "abc"))
        assertFalse(filter.shouldApplyExternal(externalText = "abc", currentFieldText = "abc"))
        assertEquals(0, filter.pendingCount)
    }

    @Test
    fun textFieldEchoFilterAppliesGenuineExternalMutationsWithoutLoop() {
        val filter = TextFieldEchoFilter(initialText = "draft")
        assertTrue(filter.consumeLocalChange("draft edit"))

        // Genuinely external change (e.g. "Chọn file" or Track 14 transcript load) must apply.
        val loaded = "[00:12.50] Loaded from file"
        assertTrue(filter.shouldApplyExternal(externalText = loaded, currentFieldText = "draft edit"))
        assertEquals(0, filter.pendingCount)

        // Subsequent snapshotFlow observation of the programmatically applied text must NOT bounce upstream.
        assertFalse(filter.consumeLocalChange(loaded))

        // Bounded queue cap (16) evicts oldest without throwing.
        repeat(24) { i ->
            assertTrue(filter.consumeLocalChange("k$i"))
        }
        assertEquals(16, filter.pendingCount)
    }
}
