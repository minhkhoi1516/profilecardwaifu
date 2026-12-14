package dev.minkoi.app.ui.zen

import androidx.compose.ui.graphics.Color
import dev.minkoi.app.data.MinkoiCatalog
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ZenLyricThemeTest {

    @Test
    fun auto_ink_follows_scene_tint_and_pulses_without_changing_the_outline() {
        val warm = scoreWallpaperInkSample(IntArray(80) { 0xFF801329.toInt() })
        val cool = scoreWallpaperInkSample(IntArray(80) { 0xFF162680.toInt() })
        val warmInk = resolveZenLyricColors(
            ZenLyricColorPreset.Auto, 0L, ZenLyricLayerHarmony.Unified, Color.Cyan, warm,
        )
        val coolInk = resolveZenLyricColors(
            ZenLyricColorPreset.Auto, 0L, ZenLyricLayerHarmony.Unified, Color.Cyan, cool,
        )
        assertNotEquals(warmInk.jpSung, coolInk.jpSung)
        val pulse = warmInk.withCueTint(4)
        assertNotEquals(warmInk.jpSung, pulse.jpSung)
        assertEquals(warmInk.outlineColor, pulse.outlineColor)
        assertEquals(warmInk, warmInk.withCueTint(0))
        assertEquals(warmInk, warmInk.withCueTint(8))
    }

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
    fun auto_strengthens_the_outline_on_a_smooth_low_contrast_band() {
        val quietNight = WallpaperInkSample(false, 13f, 1.6f, 0.08f, 0.02f)
        val middleGray = WallpaperInkSample(false, 2.8f, 3.4f, 0.30f, 0.02f)
        val accent = Color(0xFF56B6F9)
        val quiet = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0, ZenLyricLayerHarmony.Unified, accent, quietNight)
        val gray = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0, ZenLyricLayerHarmony.Unified, accent, middleGray)

        assertEquals(quiet.jpSung, gray.jpSung)
        assertTrue(gray.outlineWidthDp > quiet.outlineWidthDp)
        assertTrue(gray.groundingShadowBlurDp > quiet.groundingShadowBlurDp)
    }

    @Test
    fun presets_and_custom_enforce_100_percent_opaque_foregrounds() {
        assertEquals(9, ZenLyricColorPreset.entries.size)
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
    fun duet_uses_two_readable_inks_and_reverses_both_on_bright_artwork() {
        val bright = WallpaperInkSample(true, 1.1f, 16f, .92f, .06f)
        val night = WallpaperInkSample.DefaultDarkScene
        for (sample in listOf(bright, night)) {
            val ink = resolveZenLyricColors(
                ZenLyricColorPreset.Duet, 0, ZenLyricLayerHarmony.Unified,
                Color(0xFF38BDF8), sample, Color(0xFFF43F5E),
            )
            val tint = requireNotNull(ink.leadTint)
            assertNotEquals(ink.jpSung, tint)
            assertTrue(ink.jpSung.blue > ink.jpSung.red, "Alya's first tint stays blue")
            assertTrue(tint.red > tint.blue, "Alya's second tint stays rose")
            for (fill in listOf(ink.jpSung, tint)) {
                assertEquals(1f, fill.alpha)
                if (sample.preferDarkInk) assertTrue(linearLuminance(fill) < .13f)
                else assertTrue(linearLuminance(fill) > .55f)
            }
        }
    }

    @Test
    fun duet_uses_both_persona_accents_instead_of_a_fixed_second_color() {
        val sample = WallpaperInkSample.DefaultDarkScene
        val alya = resolveZenLyricColors(
            ZenLyricColorPreset.Duet, 0, ZenLyricLayerHarmony.Unified,
            Color(0xFF38BDF8), sample, Color(0xFFF43F5E),
        )
        val ruby = resolveZenLyricColors(
            ZenLyricColorPreset.Duet, 0, ZenLyricLayerHarmony.Unified,
            Color(0xFFF970AB), sample, Color(0xFFFFC373),
        )
        assertNotEquals(alya.jpSung, ruby.jpSung)
        assertNotEquals(alya.leadTint, ruby.leadTint)
    }

    @Test
    fun every_persona_has_its_own_zen_inks_in_both_adaptive_styles() {
        val personas = MinkoiCatalog.personas
        val accents = personas.flatMap { listOf(it.zenLyricAccentHex, it.zenLyricSecondaryHex) }
        assertEquals(personas.size * 2, accents.toSet().size, "Zen ink colors must not be shared between personas")
        val bright = WallpaperInkSample(true, 1.1f, 16f, .9f, .06f)
        for (sample in listOf(WallpaperInkSample.DefaultDarkScene, bright)) {
            for (preset in listOf(ZenLyricColorPreset.Auto, ZenLyricColorPreset.Duet)) {
                val pairs = personas.map {
                    val ink = resolveZenLyricColors(
                        preset, 0, ZenLyricLayerHarmony.Unified,
                        Color(it.zenLyricAccentHex), sample, Color(it.zenLyricSecondaryHex),
                    )
                    setOf(ink.jpSung, requireNotNull(ink.leadTint))
                }
                assertTrue(pairs.all { it.size == 2 })
                assertEquals(personas.size, pairs.toSet().size, "$preset palettes must stay distinct after contrast correction")
            }
        }
    }

    @Test
    fun auto_preset_switches_between_dark_ink_alabaster_rim_and_light_ink_dark_rim() {
        val brightSample = WallpaperInkSample(true, 1.1f, 16.0f, 0.92f, 0.06f)
        val darkSample = WallpaperInkSample.DefaultDarkScene
        val accent = Color(0xFF38BDF8)

        val brightResolved = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, brightSample)
        // Dark-ink family with a visible persona tint (legacy `zen-ink.js` mixes the accent into
        // the base), NOT the flat near-black that read as "chữ đen sì".
        assertTrue(linearLuminance(brightResolved.jpSung) <= 0.12f, "Bright band must still use dark ink")
        assertTrue(brightResolved.jpSung.blue > brightResolved.jpSung.red, "Cyan accent must lift blue above red")
        assertNotEquals(Color(0xFF151924), brightResolved.jpSung, "Auto ink must not be flat greyscale")
        assertEquals(Color(0xFFFAF8F2), brightResolved.outlineColor)
        assertEquals(Color(0xFF1E2433), brightResolved.viColor)

        val darkResolved = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, darkSample)
        assertTrue(linearLuminance(darkResolved.jpSung) >= 0.55f, "Night band must use light ink")
        assertTrue(darkResolved.jpSung.blue > darkResolved.jpSung.red, "Cyan accent must tint the light ink")
        assertEquals(Color(0xFF0F131D), darkResolved.outlineColor)
        assertEquals(Color(0xFFF4F6FA), darkResolved.viColor)
    }

    @Test
    fun auto_uses_light_ink_when_a_dark_silhouette_crosses_a_mostly_bright_lyric_band() {
        val pixels = IntArray(560) { i ->
            if (i < 420) 0xFFEFF4FF.toInt() else 0xFF101520.toInt()
        }
        val sample = scoreWallpaperInkSample(pixels)
        assertTrue(sample.preferDarkInk, "The bright majority must still win the raw scorer")
        assertTrue(sample.avgLuminance >= 0.45f)
        assertTrue(sample.darkP10Contrast < 4.5f)

        val colors = resolveZenLyricColors(
            ZenLyricColorPreset.Auto,
            0xFFC084FCL,
            ZenLyricLayerHarmony.Unified,
            Color(0xFF38BDF8),
            sample,
        )
        assertTrue(linearLuminance(colors.jpSung) >= 0.55f)
        assertEquals(Color(0xFF0F131D), colors.outlineColor)
    }

    @Test
    fun auto_tints_from_both_persona_colors_without_changing_neon_presets() {
        val primary = Color(0xFF38BDF8)
        val secondary = Color(0xFFFF82DD)
        val sample = WallpaperInkSample.DefaultDarkScene
        val auto = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0L, ZenLyricLayerHarmony.Unified, primary, sample)
        val mixed = resolveZenLyricColors(ZenLyricColorPreset.Auto, 0L, ZenLyricLayerHarmony.Unified, primary, sample, secondary)
        val neon = resolveZenLyricColors(ZenLyricColorPreset.NeonSakura, 0L, ZenLyricLayerHarmony.Unified, primary, sample, secondary)

        assertEquals(auto.jpSung, mixed.jpSung)
        assertTrue(requireNotNull(mixed.leadTint).red > requireNotNull(auto.leadTint).red)
        assertTrue(linearLuminance(mixed.jpSung) >= 0.55f)
        assertEquals(0f, mixed.neonGlowBlurDp)
        assertEquals(Color(0xFFFF82DD), neon.jpSung)
        assertTrue(neon.neonGlowBlurDp > 0f)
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

    // -------------------------------------------------------------------------------------------
    // Regression: "chữ đen sì" / monochrome / stray hues in Zen Auto mode
    // -------------------------------------------------------------------------------------------

    @Test
    fun auto_mode_never_returns_near_black_ink_when_the_band_is_not_truly_bright() {
        val accent = Color(0xFF38BDF8)

        // Mixed / mid-luminance band (what a veiled wallpaper actually looks like in Zen): the
        // scorer must not demand near-black ink, because that is unreadable on a mid-dark backdrop.
        val midBand = WallpaperInkSample(
            preferDarkInk = true,
            lightP10Contrast = 3.2f,
            darkP10Contrast = 4.9f,
            avgLuminance = 0.22f,
            stdDev = 0.12f,
        )
        val resolved = resolveZenLyricColors(
            preset = ZenLyricColorPreset.Auto,
            customHex = 0xFFC084FCL,
            harmony = ZenLyricLayerHarmony.Unified,
            personaAccent = accent,
            sample = midBand,
        )
        val lum = linearLuminance(resolved.jpSung)
        assertTrue(
            lum >= 0.30f,
            "Auto ink must not collapse to near-black on a mid band (luminance=$lum)",
        )

        // A genuinely bright band still allows dark ink, but it must stay above pure black.
        val brightBand = WallpaperInkSample(true, 1.2f, 15.0f, 0.92f, 0.06f)
        val brightResolved = resolveZenLyricColors(
            ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, brightBand,
        )
        assertTrue(linearLuminance(brightResolved.jpSung) <= 0.12f, "Bright band may use dark ink")
    }

    @Test
    fun auto_mode_tints_ink_with_persona_accent_instead_of_flat_greyscale() {
        val sample = WallpaperInkSample.DefaultDarkScene
        val cyanAccent = Color(0xFF38BDF8)
        val roseAccent = Color(0xFFF43F5E)

        val withCyan = resolveZenLyricColors(
            ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, cyanAccent, sample,
        )
        val withRose = resolveZenLyricColors(
            ZenLyricColorPreset.Auto, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, roseAccent, sample,
        )

        // Legacy `zen-ink.js` mixes the persona accent into the Auto base (never a flat greyscale).
        assertNotEquals(withCyan.jpSung, withRose.jpSung, "Auto ink must react to the persona accent")
        assertNotEquals(withCyan.jpUnsung, withRose.jpUnsung, "Auto unsung ink must react to the accent")

        val saturated = saturationOf(withCyan.jpSung)
        assertTrue(saturated > 0.04f, "Auto sung ink must carry a visible accent tint, got saturation=$saturated")

        // Three visible layers must not be the same colour (reported as "toàn đơn sắc").
        assertNotEquals(withCyan.jpSung, withCyan.romajiColor)
        assertNotEquals(withCyan.jpSung, withCyan.viColor)
        assertNotEquals(withCyan.romajiColor, withCyan.viColor)
    }

    @Test
    fun layered_harmony_keeps_the_romaji_hue_close_to_the_sung_hue() {
        val accent = Color(0xFF38BDF8)
        val sample = WallpaperInkSample.DefaultDarkScene

        // Only saturated presets are in scope: near-greyscale presets (Ivory) intentionally borrow
        // the persona hue for their soft layer, so a hue delta is not meaningful there.
        val saturatedPresets = listOf(
            ZenLyricColorPreset.Waifu,
            ZenLyricColorPreset.NeonCyan,
            ZenLyricColorPreset.NeonSakura,
            ZenLyricColorPreset.NeonGold,
            ZenLyricColorPreset.NeonMint,
            ZenLyricColorPreset.Custom,
        )
        for (preset in saturatedPresets) {
            val unified = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Unified, accent, sample)
            val layered = resolveZenLyricColors(preset, 0xFFC084FCL, ZenLyricLayerHarmony.Layered, accent, sample)
            val hueDelta = hueDistance(hueOf(unified.jpSung), hueOf(layered.romajiColor))
            assertTrue(
                hueDelta <= 20f,
                "$preset Layered romaji hue drifted ${hueDelta}° from the main ink (stray colours)",
            )
        }
    }

    @Test
    fun auto_text_layers_keep_wcag_readability_on_the_default_night_scene() {
        val resolved = resolveZenLyricColors(
            ZenLyricColorPreset.Auto,
            0xFFC084FCL,
            ZenLyricLayerHarmony.Unified,
            Color(0xFF38BDF8),
            WallpaperInkSample.DefaultDarkScene,
        )
        val nightLuminance = 0.02
        for ((name, color) in listOf(
            "jpSung" to resolved.jpSung,
            "romaji" to resolved.romajiColor,
            "vi" to resolved.viColor,
        )) {
            val ratio = contrastAgainst(color, nightLuminance)
            assertTrue(ratio >= 4.5f, "Auto $name contrast $ratio must stay >= 4.5:1 on a night scene")
        }
    }
}

private fun linearLuminance(color: Color): Float {
    fun channel(v: Float): Float =
        if (v <= 0.04045f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * channel(color.red) + 0.7152f * channel(color.green) + 0.0722f * channel(color.blue)
}

private fun contrastAgainst(color: Color, backgroundLuminance: Double): Float {
    val l = linearLuminance(color).toDouble()
    val lighter = maxOf(l, backgroundLuminance)
    val darker = minOf(l, backgroundLuminance)
    return ((lighter + 0.05) / (darker + 0.05)).toFloat()
}

private fun saturationOf(color: Color): Float {
    val max = maxOf(color.red, color.green, color.blue)
    val min = minOf(color.red, color.green, color.blue)
    if (max <= 0f) return 0f
    return (max - min) / max
}

private fun hueOf(color: Color): Float {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    if (delta <= 1e-6f) return 0f
    val h = when (max) {
        r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    return ((h % 360f) + 360f) % 360f
}

private fun hueDistance(a: Float, b: Float): Float {
    val raw = kotlin.math.abs(a - b) % 360f
    return if (raw > 180f) 360f - raw else raw
}

