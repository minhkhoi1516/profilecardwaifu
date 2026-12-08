package dev.minkoi.app.miuix

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OverlayPlacementTest {

    @Test
    fun overlay_coordinator_enforces_single_open_overlay_at_a_time() {
        val coordinator = OverlayCoordinator()

        assertEquals(MinkoiOverlayId.None, coordinator.active)
        assertFalse(coordinator.isOpen(MinkoiOverlayId.None))
        assertFalse(coordinator.isOpen(MinkoiOverlayId.Eq))

        // Opening one overlay activates it and deactivates all others.
        coordinator.open(MinkoiOverlayId.Eq)
        assertEquals(MinkoiOverlayId.Eq, coordinator.active)
        assertTrue(coordinator.isOpen(MinkoiOverlayId.Eq))
        assertFalse(coordinator.isOpen(MinkoiOverlayId.Sleep))
        assertFalse(coordinator.isOpen(MinkoiOverlayId.None))

        // Opening a second overlay replaces the first rather than stacking both.
        coordinator.open(MinkoiOverlayId.Visualizer)
        assertEquals(MinkoiOverlayId.Visualizer, coordinator.active)
        assertTrue(coordinator.isOpen(MinkoiOverlayId.Visualizer))
        assertFalse(coordinator.isOpen(MinkoiOverlayId.Eq))

        // Toggling the active overlay closes it; toggling another switches directly to it.
        coordinator.toggle(MinkoiOverlayId.Visualizer)
        assertEquals(MinkoiOverlayId.None, coordinator.active)
        assertFalse(coordinator.isOpen(MinkoiOverlayId.Visualizer))

        coordinator.toggle(MinkoiOverlayId.Lyrics)
        assertEquals(MinkoiOverlayId.Lyrics, coordinator.active)
        assertTrue(coordinator.isOpen(MinkoiOverlayId.Lyrics))

        coordinator.toggle(MinkoiOverlayId.More)
        assertEquals(MinkoiOverlayId.More, coordinator.active)
        assertFalse(coordinator.isOpen(MinkoiOverlayId.Lyrics))
        assertTrue(coordinator.isOpen(MinkoiOverlayId.More))

        // closeAll resets to None; open(None) and toggle(None) also close cleanly.
        coordinator.closeAll()
        assertEquals(MinkoiOverlayId.None, coordinator.active)

        coordinator.open(MinkoiOverlayId.Playlist)
        assertTrue(coordinator.isOpen(MinkoiOverlayId.Playlist))
        coordinator.open(MinkoiOverlayId.None)
        assertEquals(MinkoiOverlayId.None, coordinator.active)

        // Anchor registry stores and updates named trigger/stage bounds.
        assertNull(coordinator.anchor("stage"))
        val stageBounds = AnchorBoundsPx(left = 40f, top = 72f, right = 420f, bottom = 520f)
        coordinator.registerAnchor("stage", stageBounds)
        assertEquals(stageBounds, coordinator.anchor("stage"))
    }

    @Test
    fun visualizer_beside_stage_places_right_of_avatar_without_covering_it() {
        val avatarStage = AnchorBoundsPx(left = 40f, top = 72f, right = 420f, bottom = 520f)
        val popoverW = 344f
        val popoverH = 360f
        val gap = 10f
        val edgePad = 12f

        // Desktop: ample space on the right -> anchors at anchor.right + gap, zero overlap with Avatar.
        val desktopLayout = computeAnchoredPopoverLayout(
            anchor = avatarStage,
            viewportWidth = 1280f,
            viewportHeight = 800f,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BesideStageRight,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(avatarStage.right + gap, desktopLayout.left, 0.01f)
        assertTrue(desktopLayout.left >= avatarStage.right, "Visualizer must not cover Avatar stage")
        assertTrue(desktopLayout.top in edgePad..(800f - edgePad - popoverH))
        assertFalse(desktopLayout.flippedUp)
        assertEquals(0f, desktopLayout.originFracX, 0.01f)

        // Narrower viewport where right side lacks space, but left side fits -> fallback to left of stage.
        val rightShiftedStage = AnchorBoundsPx(left = 420f, top = 80f, right = 780f, bottom = 520f)
        val leftFallback = computeAnchoredPopoverLayout(
            anchor = rightShiftedStage,
            viewportWidth = 840f,
            viewportHeight = 760f,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BesideStageRight,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(rightShiftedStage.left - gap - popoverW, leftFallback.left, 0.01f)
        assertTrue(leftFallback.left + popoverW <= rightShiftedStage.left)
        assertEquals(1f, leftFallback.originFracX, 0.01f)

        // Very narrow viewport where neither left nor right fits -> fallback below/clamped inside viewport.
        val centeredStage = AnchorBoundsPx(left = 100f, top = 60f, right = 400f, bottom = 300f)
        val narrowFallback = computeAnchoredPopoverLayout(
            anchor = centeredStage,
            viewportWidth = 500f,
            viewportHeight = 760f,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BesideStageRight,
            edgePad = edgePad,
            gap = gap,
        )
        assertTrue(narrowFallback.left in edgePad..(500f - edgePad - popoverW))
        assertEquals(centeredStage.bottom + gap, narrowFallback.top, 0.01f)
        assertTrue(narrowFallback.top >= centeredStage.bottom)
    }

    @Test
    fun below_center_flips_above_trigger_when_bottom_space_is_insufficient() {
        val edgePad = 12f
        val gap = 10f
        val popoverW = 300f
        val popoverH = 260f

        // Trigger near top -> stays below trigger, centered horizontally.
        val topTrigger = AnchorBoundsPx(left = 590f, top = 80f, right = 690f, bottom = 120f)
        val belowLayout = computeAnchoredPopoverLayout(
            anchor = topTrigger,
            viewportWidth = 1280f,
            viewportHeight = 800f,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowCenter,
            edgePad = edgePad,
            gap = gap,
        )
        assertFalse(belowLayout.flippedUp)
        assertEquals(topTrigger.bottom + gap, belowLayout.top, 0.01f)
        assertEquals(490f, belowLayout.left, 0.01f)
        assertEquals(0.5f, belowLayout.originFracX, 0.01f)
        assertEquals(0f, belowLayout.originFracY, 0.01f)

        // Trigger near bottom -> insufficient bottom space, flips above trigger.
        val bottomTrigger = AnchorBoundsPx(left = 590f, top = 680f, right = 690f, bottom = 724f)
        val flippedLayout = computeAnchoredPopoverLayout(
            anchor = bottomTrigger,
            viewportWidth = 1280f,
            viewportHeight = 800f,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowCenter,
            edgePad = edgePad,
            gap = gap,
        )
        assertTrue(flippedLayout.flippedUp)
        assertEquals(bottomTrigger.top - gap - popoverH, flippedLayout.top, 0.01f)
        assertTrue(flippedLayout.top + popoverH <= bottomTrigger.top)
        assertEquals(490f, flippedLayout.left, 0.01f)
        assertEquals(0.5f, flippedLayout.originFracX, 0.01f)
        assertEquals(1f, flippedLayout.originFracY, 0.01f)
    }

    @Test
    fun right_column_lyrics_anchors_over_audio_suite_without_covering_left_avatar() {
        val viewportW = 1280f
        val viewportH = 800f
        val popoverW = 440f
        val popoverH = 420f
        val edgePad = 12f
        val gap = 10f
        val leftAvatarRightEdge = 620f

        // Trigger (`❞`) near the right edge of the Audio Suite column (bottom controls -> flips up).
        val quoteButtonBottomRight = AnchorBoundsPx(left = 1120f, top = 660f, right = 1168f, bottom = 700f)
        val bottomRightLyrics = computeAnchoredPopoverLayout(
            anchor = quoteButtonBottomRight,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.RightColumnLyrics,
            edgePad = edgePad,
            gap = gap,
        )
        assertTrue(
            bottomRightLyrics.left >= leftAvatarRightEdge,
            "Lyrics popover (${bottomRightLyrics.left}) must stay in right Audio Suite column without covering left Avatar",
        )
        assertTrue(bottomRightLyrics.left + popoverW <= viewportW - edgePad)
        assertTrue(bottomRightLyrics.flippedUp)
        assertTrue(bottomRightLyrics.top >= edgePad)

        // Even if `❞` sits on the left side of the right Audio Suite column, Lyrics must stay in the right half.
        val quoteButtonInnerRightCol = AnchorBoundsPx(left = 680f, top = 120f, right = 720f, bottom = 156f)
        val innerLyrics = computeAnchoredPopoverLayout(
            anchor = quoteButtonInnerRightCol,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.RightColumnLyrics,
            edgePad = edgePad,
            gap = gap,
        )
        assertTrue(
            innerLyrics.left >= leftAvatarRightEdge,
            "Lyrics popover (${innerLyrics.left}) must not invade left Avatar/Visualizer column",
        )
        assertTrue(innerLyrics.left + popoverW <= viewportW - edgePad)
        assertEquals(quoteButtonInnerRightCol.bottom + gap, innerLyrics.top, 0.01f)
    }

    @Test
    fun below_left_and_below_right_clamp_within_viewport_edge_padding() {
        val viewportW = 1000f
        val viewportH = 700f
        val popoverW = 320f
        val popoverH = 240f
        val edgePad = 12f
        val gap = 10f

        // BelowRight near the left edge of the screen would go negative without clamping.
        val farLeftTrigger = AnchorBoundsPx(left = 16f, top = 60f, right = 64f, bottom = 96f)
        val belowRightClampedLeft = computeAnchoredPopoverLayout(
            anchor = farLeftTrigger,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowRight,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(edgePad, belowRightClampedLeft.left, 0.01f)
        assertTrue(belowRightClampedLeft.originFracX in 0f..0.2f)

        // BelowLeft near the right edge of the screen would overflow viewportWidth without clamping.
        val farRightTrigger = AnchorBoundsPx(left = 930f, top = 60f, right = 984f, bottom = 96f)
        val belowLeftClampedRight = computeAnchoredPopoverLayout(
            anchor = farRightTrigger,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowLeft,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(viewportW - edgePad - popoverW, belowLeftClampedRight.left, 0.01f)
        assertTrue(belowLeftClampedRight.originFracX in 0.8f..1f)

        // BelowRight inside viewport aligns its right edge cleanly with anchor.right.
        val rightMenuTrigger = AnchorBoundsPx(left = 820f, top = 40f, right = 880f, bottom = 76f)
        val belowRightNominal = computeAnchoredPopoverLayout(
            anchor = rightMenuTrigger,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowRight,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(rightMenuTrigger.right - popoverW, belowRightNominal.left, 0.01f)
        assertEquals(rightMenuTrigger.bottom + gap, belowRightNominal.top, 0.01f)

        // BelowLeft inside viewport aligns its left edge cleanly with anchor.left.
        val leftMenuTrigger = AnchorBoundsPx(left = 120f, top = 40f, right = 180f, bottom = 76f)
        val belowLeftNominal = computeAnchoredPopoverLayout(
            anchor = leftMenuTrigger,
            viewportWidth = viewportW,
            viewportHeight = viewportH,
            popoverWidth = popoverW,
            popoverHeight = popoverH,
            placement = PopoverPlacement.BelowLeft,
            edgePad = edgePad,
            gap = gap,
        )
        assertEquals(leftMenuTrigger.left, belowLeftNominal.left, 0.01f)
        assertEquals(leftMenuTrigger.bottom + gap, belowLeftNominal.top, 0.01f)

        // Super narrow viewport (popover wider than viewport - 2 * edgePad) never produces NaN or negative left.
        val tinyViewport = computeAnchoredPopoverLayout(
            anchor = AnchorBoundsPx(left = 10f, top = 20f, right = 50f, bottom = 50f),
            viewportWidth = 300f,
            viewportHeight = 400f,
            popoverWidth = 320f,
            popoverHeight = 200f,
            placement = PopoverPlacement.BelowLeft,
            edgePad = edgePad,
            gap = gap,
        )
        assertTrue(tinyViewport.left >= 0f && tinyViewport.left.isFinite())
        assertTrue(tinyViewport.top >= edgePad && tinyViewport.top.isFinite())
    }
}
