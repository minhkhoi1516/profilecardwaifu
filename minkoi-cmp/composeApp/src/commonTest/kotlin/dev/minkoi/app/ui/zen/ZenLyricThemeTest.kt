package dev.minkoi.app.ui.zen

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ZenLyricThemeTest {

    @Test
    fun wcag_p10_scorer_evaluates_empty_bright_dark_and_mixed_cloud_scenes() {
        val empty = scoreWallpaperInkSample(IntArray(0))
        assertEquals(WallpaperInkSample.DefaultDarkScene, empty)

        // Bright white sky -> dark ink preferred with strong dark P10 contrast
        val brightSky = IntArray(560) { 0xFFF4F7FF.toInt() }
        val brightSample = scoreWallpaperInkSample(brightSky)
        assertTrue(brightSample.preferDarkInk, "Bright sky must prefer dark ink")
        assertTrue(brightSample.darkP10Contrast >= 12f)
        assertTrue(brightSample.lightP10Contrast <= 1.2f)
        assertTrue(brightSample.avgLuminance > 0.85f)
        assertTrue(brightSample.stdDev < 0.02f)

        // Dark night scene -> light ink preferred with strong light P10 contrast
        val darkNight = IntArray(560) { 0xFF0E1320.toInt() }
        val darkSample = scoreWallpaperInkSample(darkNight)
        assertFalse(darkSample.preferDarkInk, "Dark night must prefer light ink")
        assertTrue(darkSample.lightP10Contrast >= 14f)
        assertTrue(darkSample.darkP10Contrast <= 1.5f)
        assertTrue(darkSample.avgLuminance < 0.05f)
        assertTrue(darkSample.stdDev < 0.02f)

        // 50/50 split dark night & bright cloud -> high stdDev and low worst-case P10 contrast
        val splitCloud = IntArray(560) { i -> if (i < 280) 0xFF0C101A.toInt() else 0xFFF6F8FF.toInt() }
        val splitSample = scoreWallpaperInkSample(splitCloud)
        assertTrue(splitSample.stdDev > 0.35f, "Half-dark/half-bright scene must report high stdDev")
        assertTrue(splitSample.lightP10Contrast < 1.5f)
        assertTrue(splitSample.darkP10Contrast < 1.5f)
        assertFalse(splitSample.preferDarkInk, "Exact tie should default cleanly to light ink")

        // 75% bright sky + 25% dark silhouette -> dark ink passes on far more pixels
        val mostlyBright = IntArray(560) { i -> if (i < 420) 0xFFEFF4FF.toInt() else 0xFF101520.toInt() }
        val mostlyBrightSample = scoreWallpaperInkSample(mostlyBright)
        assertTrue(mostlyBrightSample.preferDarkInk)
    }

    @Test
    fun outline_width_scales_smoothly_with_std_dev_within_2_4_to_3_4_dp() {
        val calmSample = WallpaperInkSample(false, 14f, 1.4f, 0.08f, stdDev = 0.02f)
        val mediumSample = WallpaperInkSample(false, 8f, 2.2f, 0.18f, stdDev = 0.16f)
        val busySample = WallpaperInkSample(false, 3.2f, 2.8f, 0.35f, stdDev = 0.42f)
        val accent = Color(0xFF38BDF8)

        for (preset in ZenLyricColorPreset.entries) {
            val calm = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, calmSample)
            val medium = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, mediumSample)
            val busy = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, busySample)

            assertTrue(calm.outlineWidthDp in 2.4f..3.4f, "$preset calm outline=${calm.outlineWidthDp}")
            assertTrue(medium.outlineWidthDp in 2.4f..3.4f, "$preset medium outline=${medium.outlineWidthDp}")
            assertTrue(busy.outlineWidthDp in 2.4f..3.4f, "$preset busy outline=${busy.outlineWidthDp}")
            assertTrue(calm.outlineWidthDp < medium.outlineWidthDp, "$preset should thicken from calm to medium")
            assertTrue(medium.outlineWidthDp < busy.outlineWidthDp, "$preset should thicken from medium to busy")
        }
    }

    @Test
    fun all_eight_presets_and_custom_enforce_100_percent_opaque_foregrounds() {
        assertEquals(8, ZenLyricColorPreset.entries.size)
        val darkSample = WallpaperInkSample.DefaultDarkScene
        val brightSample = WallpaperInkSample(true, 1.1f, 15.0f, 0.90f, 0.08f)
        val personaAccents = listOf(Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFFFB7185), Color(0xFFA855F7))
        val customHexes = listOf(0xFFC084FCL, 0x33120805L, 0x000000FFL, 0xFF000000L, 0xFFFFFFFFL)

        for (preset in ZenLyricColorPreset.entries) {
            for (harmony in ZenLyricLayerHarmony.entries) {
                for (sample in listOf(darkSample, brightSample)) {
                    for (accent in personaAccents) {
                        val hex = if (preset == ZenLyricColorPreset.Custom) customHexes[1] else customHexes[0]
                        val resolved = resolveZenLyricColors(preset, hex, harmony, accent, sample)
                        assertEquals(1.0f, resolved.jpSung.alpha, "$preset/$harmony jpSung must be 100% opaque")
                        assertEquals(1.0f, resolved.jpUnsung.alpha, "$preset/$harmony jpUnsung must be 100% opaque")
                        assertEquals(1.0f, resolved.romajiColor.alpha, "$preset/$harmony romaji must be 100% opaque")
                        assertEquals(1.0f, resolved.viColor.alpha, "$preset/$harmony vi must be 100% opaque")
                        assertNotEquals(resolved.jpSung, resolved.jpUnsung, "$preset sung and unsung must remain distinguishable")
                    }
                }
            }
        }

        for (hex in customHexes) {
            val resolved = resolveZenLyricColors(
                ZenLyricColorPreset.Custom,
                hex,
                ZenLyricLayerHarmony.Unified,
                Color(0xFF38BDF8),
                darkSample,
            )
            assertEquals(1.0f, resolved.jpSung.alpha)
            assertEquals(1.0f, resolved.jpUnsung.alpha)
            assertEquals(1.0f, resolved.romajiColor.alpha)
            assertEquals(1.0f, resolved.viColor.alpha)
        }
    }

    @Test
    fun auto_preset_switches_between_dark_ink_alabaster_rim_and_light_ink_dark_rim() {
        val brightSample = WallpaperInkSample(true, 1.1f, 16.0f, 0.92f, 0.06f)
        val darkSample = WallpaperInkSample.DefaultDarkScene
        val accent = Color(0xFF38BDF8)

        val brightResolved = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, brightSample)
        assertEquals(Color(0xFF151924), brightResolved.jpSung)
        assertEquals(Color(0xFF556074), brightResolved.jpUnsung)
        assertEquals(Color(0xFFFAF8F2), brightResolved.outlineColor)
        assertEquals(Color(0xFF1E2433), brightResolved.viColor)

        val darkResolved = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, darkSample)
        assertEquals(Color(0xFFFAFBFF), darkResolved.jpSung)
        assertEquals(Color(0xFFB4BCCB), darkResolved.jpUnsung)
        assertEquals(Color(0xFF0F131D), darkResolved.outlineColor)
        assertEquals(Color(0xFFF4F6FA), darkResolved.viColor)
    }

    @Test
    fun custom_swatches_has_12_luminous_opaque_entries_and_dark_custom_hex_is_lifted_safely() {
        assertEquals(12, ZEN_CUSTOM_SWATCHES.size)
        for (swatch in ZEN_CUSTOM_SWATCHES) {
            assertEquals(0xFFL, (swatch ushr 24) and 0xFFL, "Swatch 0x${swatch.toString(16)} must be opaque")
        }

        val lifted = resolveZenLyricColors(
            preset = ZenLyricColorPreset.Custom,
            customHex = 0xFF0D0806L, // very dark muddy input
            harmony = ZenLyricLayerHarmony.Unified,
            personaAccent = Color(0xFF38BDF8),
            sample = WallpaperInkSample.DefaultDarkScene,
        )
        // Lifted color must be bright enough for clear readability over dark rim
        val liftedLuminance = 0.2126f * lifted.jpSung.red + 0.7152f * lifted.jpSung.green + 0.0722f * lifted.jpSung.blue
        assertTrue(liftedLuminance >= 0.45f, "Muddy custom color must be lifted for legibility (got $liftedLuminance)")
        assertEquals(1.0f, lifted.jpSung.alpha)
    }

    @Test
    fun unified_and_layered_harmonies_are_distinct_and_keys_roundtrip() {
        val sample = WallpaperInkSample.DefaultDarkScene
        val accent = Color(0xFF38BDF8)

        for (preset in ZenLyricColorPreset.entries) {
            val unified = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, sample)
            val layered = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Layered, accent, sample)
            assertNotEquals(unified.romajiColor, layered.romajiColor, "$preset Layered romaji should differ from Unified")
        }

        for (preset in ZenLyricColorPreset.entries) {
            assertEquals(preset, ZenLyricColorPreset.fromKey(preset.key))
        }
        assertEquals(ZenLyricColorPreset.Auto, ZenLyricColorPreset.fromKey("nonexistent"))

        assertEquals(ZenLyricLayerHarmony.Unified, ZenLyricLayerHarmony.fromKey("unified"))
        assertEquals(ZenLyricLayerHarmony.Layered, ZenLyricLayerHarmony.fromKey("layered"))
        assertEquals(ZenLyricLayerHarmony.Unified, ZenLyricLayerHarmony.fromKey(null))
        assertEquals(ZenLyricLayerHarmony.Layered, ZenLyricLayerHarmony.toggle(ZenLyricLayerHarmony.Unified))
        assertEquals(ZenLyricLayerHarmony.Unified, ZenLyricLayerHarmony.toggle(ZenLyricLayerHarmony.Layered))
    }
}
