package dev.minkoi.app.ui.zen

import dev.minkoi.app.data.MinkoiCatalog
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ZenLyricMotionTest {

    @Test
    fun every_catalog_track_resolves_a_valid_and_varied_spec() {
        val specs = MinkoiCatalog.tracks.map { track ->
            val doc = dev.minkoi.app.data.LyricsDocument(
                trackId = track.id,
                title = track.name,
                artist = track.artist,
                syncLevel = dev.minkoi.app.data.LyricsSyncLevel.Line,
                source = "test",
                confidence = "verified",
                lines = listOf(
                    dev.minkoi.app.data.LyricLine(
                        startMs = 0L,
                        endMs = 1000L,
                        jp = track.name,
                        romaji = "",
                        vi = "",
                    ),
                ),
            )
            resolveZenLyricMotionSpec(track, doc)
        }
        assertTrue(specs.size >= 60)
        for (spec in specs) {
            assertTrue(spec.enterDurationMs in 400..1000, "enterDurationMs=${spec.enterDurationMs}")
            assertTrue(spec.exitDurationMs in 400..900, "exitDurationMs=${spec.exitDurationMs}")
            assertTrue(spec.layerStaggerMs in 0..48, "stagger=${spec.layerStaggerMs}")
            assertTrue(spec.particleCount in 5..9, "particles=${spec.particleCount}")
            assertTrue(spec.enterScale in 0.8f..1.1f)
            assertTrue(spec.exitScale in 0.9f..1.1f)
            assertTrue(spec.particleSizeDp > 0f)
            assertTrue(spec.particleSpreadDp > 0f)
        }
        // The corpus must not collapse into a single motion family.
        assertTrue(specs.map { it.kind }.toSet().size >= 6)
        assertTrue(specs.map { it.seed }.toSet().size >= 40)
    }

    @Test
    fun chinatsu_tracks_60_to_67_use_curated_contextual_kinds() {
        val expected = mapOf(
            60 to ZenLyricMotionKind.Tide,
            61 to ZenLyricMotionKind.Breeze,
            62 to ZenLyricMotionKind.Bounce,
            63 to ZenLyricMotionKind.Prism,
            64 to ZenLyricMotionKind.Bloom,
            65 to ZenLyricMotionKind.Ripple,
            66 to ZenLyricMotionKind.Rain,
            67 to ZenLyricMotionKind.Ember,
        )
        for ((id, kind) in expected) {
            val track = MinkoiCatalog.tracks.first { it.id == id }
            assertEquals(kind, resolveZenLyricMotionSpec(track).kind, "track $id")
        }
        val curated = expected.keys.map { id ->
            resolveZenLyricMotionSpec(MinkoiCatalog.tracks.first { it.id == id })
        }
        assertEquals(8, curated.map { it.kind }.toSet().size)
        // Curated families also get per-track offset variance rather than identical parameters.
        assertTrue(curated.map { it.enterOffsetYDp }.toSet().size >= 5)
        assertTrue(curated.map { it.particleCount }.toSet().size >= 2)
    }

    @Test
    fun auto_inference_reads_title_artist_and_first_line_keywords() {
        assertEquals(
            ZenLyricMotionKind.Rain,
            resolveZenLyricMotionSpec(101, "夏の雨音", "Test").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Rain,
            resolveZenLyricMotionSpec(107, "Rain", "Test").kind,
        )
        // "RAIN" glued to a stylised title is part of the idol name, not a rain cue.
        assertEquals(
            ZenLyricMotionKind.Prism,
            resolveZenLyricMotionSpec(108, "STAR☆T☆RAIN", "Test").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Ember,
            resolveZenLyricMotionSpec(102, "Burning Fire", "Test").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Snow,
            resolveZenLyricMotionSpec(103, "White Winter", "Test").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Starlight,
            resolveZenLyricMotionSpec(104, "Generic", "Test", firstLine = "星が降る夜").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Bloom,
            resolveZenLyricMotionSpec(105, "花咲く頃", "Test").kind,
        )
        assertEquals(
            ZenLyricMotionKind.Pulse,
            resolveZenLyricMotionSpec(106, "Suki", "Test", firstLine = "恋の鼓動").kind,
        )
        // Same input resolves deterministically; different titles produce distinct seeds/offsets.
        val a = resolveZenLyricMotionSpec(999, "Some Song", "Artist")
        val b = resolveZenLyricMotionSpec(999, "Some Song", "Artist")
        val c = resolveZenLyricMotionSpec(999, "Another Song", "Artist")
        assertEquals(a, b)
        assertNotEquals(a.seed, c.seed)
        assertEquals(a.kind, b.kind)
    }

    @Test
    fun frame_math_is_whole_line_fade_when_motion_off_or_reduced() {
        val spec = resolveZenLyricMotionSpec(60, "Same Blue", "Official髭男dism")
        for (progress in listOf(0f, 0.25f, 0.5f, 1f)) {
            for (motionOn in listOf(false, true)) {
                for (reduced in listOf(false, true)) {
                    val frame = computeZenLyricLayerFrame(
                        spec = spec,
                        layerIndex = 1,
                        layerCount = 3,
                        enterProgress = progress,
                        exitProgress = 0f,
                        motionEnabled = motionOn,
                        reducedMotion = reduced,
                    )
                    if (!motionOn || reduced) {
                        assertEquals(progress, frame.alpha, 1e-5f)
                        assertEquals(0f, frame.translateXDp, 1e-5f)
                        assertEquals(4f * (1f - progress), frame.translateYDp, 1e-5f)
                        assertEquals(1f, frame.scale, 1e-5f)
                        assertEquals(0f, frame.rotationDeg, 1e-5f)
                    }
                }
            }
        }
        val exitOnly = computeZenLyricLayerFrame(
            spec = spec,
            layerIndex = 0,
            layerCount = 2,
            enterProgress = 1f,
            exitProgress = 1f,
            motionEnabled = false,
            reducedMotion = false,
        )
        assertEquals(0f, exitOnly.alpha, 1e-5f)
        assertEquals(-3f, exitOnly.translateYDp, 1e-5f)
    }

    @Test
    fun frame_math_transforms_and_staggers_layers_only_when_motion_is_active() {
        val spec = resolveZenLyricMotionSpec(62, "然らば", "マカロニえんぴつ")
        val enterStart = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 3,
            enterProgress = 0f, exitProgress = 0f, motionEnabled = true, reducedMotion = false,
        )
        val enterEnd = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 3,
            enterProgress = 1f, exitProgress = 0f, motionEnabled = true, reducedMotion = false,
        )
        assertEquals(0f, enterStart.alpha, 1e-5f)
        assertEquals(1f, enterEnd.alpha, 1e-5f)
        assertEquals(spec.enterOffsetXDp, enterStart.translateXDp, 0.02f)
        assertTrue(abs(enterStart.translateYDp - spec.enterOffsetYDp) < 0.01f)
        assertTrue(abs(enterStart.rotationDeg - spec.enterRotationDeg) < 0.01f)
        assertNotEquals(1f, enterStart.scale)

        // Later layers start after a stagger, so mid-enter they sit behind the first layer.
        val front = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 3,
            enterProgress = 0.5f, exitProgress = 0f, motionEnabled = true, reducedMotion = false,
        )
        val back = computeZenLyricLayerFrame(
            spec, layerIndex = 2, layerCount = 3,
            enterProgress = 0.5f, exitProgress = 0f, motionEnabled = true, reducedMotion = false,
        )
        assertTrue(front.alpha > back.alpha, "stagger should delay deeper layers")
        assertTrue(abs(back.translateXDp) > abs(front.translateXDp))

        val exitMid = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 1,
            enterProgress = 1f, exitProgress = 0.5f, motionEnabled = true, reducedMotion = false,
        )
        assertTrue(exitMid.alpha in 0f..1f)
        assertEquals(spec.exitOffsetXDp * (1f - easeInOutCubicForTest(0.5f)),
            exitMid.translateXDp, 0.02f)
        assertTrue(exitMid.translateYDp < 0f)

        // Handoff opacity: early in a cue change the old line is already dimming
        // fast and the new line has barely started to show, so the two lines never
        // ghost heavily over each other mid-transition.
        val earlyIncoming = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 1,
            enterProgress = 0.3f, exitProgress = 0f, motionEnabled = true, reducedMotion = false,
        )
        val earlyOutgoing = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 1,
            enterProgress = 1f, exitProgress = 0.3f, motionEnabled = true, reducedMotion = false,
        )
        assertTrue(earlyIncoming.alpha < 0.15f, "incoming alpha=${earlyIncoming.alpha}")
        assertTrue(earlyOutgoing.alpha < 0.1f, "outgoing alpha=${earlyOutgoing.alpha}")
        assertTrue(earlyIncoming.alpha + earlyOutgoing.alpha < 0.25f)
        val halfOutgoing = computeZenLyricLayerFrame(
            spec, layerIndex = 0, layerCount = 1,
            enterProgress = 1f, exitProgress = 0.5f, motionEnabled = true, reducedMotion = false,
        )
        assertEquals(0f, halfOutgoing.alpha, 1e-5f)
    }

    @Test
    fun particle_palette_stays_opaque_and_never_empty() {
        val ink = resolveZenLyricColors(
            ZenLyricColorPreset.Auto,
            0xFFC084FCL,
            ZenLyricLayerHarmony.Unified,
            androidx.compose.ui.graphics.Color(0xFF38BDF8),
            WallpaperInkSample.DefaultDarkScene,
        )
        for (kind in ZenLyricMotionKind.entries) {
            val colors = zenLyricParticleColors(kind, ink)
            assertTrue(colors.isNotEmpty(), "$kind")
            assertTrue(colors.all { it.alpha > 0.99f }, "$kind must use opaque base inks")
            assertNotNull(colors.firstOrNull())
        }
        val tide = zenLyricParticleColors(ZenLyricMotionKind.Tide, ink)
        val ember = zenLyricParticleColors(ZenLyricMotionKind.Ember, ink)
        assertNotEquals(tide, ember)
    }

    private fun easeInOutCubicForTest(t: Float): Float =
        if (t < 0.5f) 4f * t * t * t
        else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f
}
