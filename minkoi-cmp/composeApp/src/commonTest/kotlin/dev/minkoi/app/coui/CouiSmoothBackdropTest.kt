package dev.minkoi.app.coui

import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CouiSmoothBackdropTest {

    // ---------------------------------------------------------------------------------------
    // Root-crop math: root Rect -> downscaled 0.35x blurred wallpaper IntOffset/IntSize
    // ---------------------------------------------------------------------------------------

    @Test
    fun root_crop_math_maps_viewport_rect_into_downscaled_bitmap_bounds() {
        // 1440x900 viewport, blurred bitmap is 0.35x => 504x315.
        val crop = computeCouiBackdropCrop(
            rootLeft = 0f,
            rootTop = 0f,
            rootRight = 1440f,
            rootBottom = 900f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(0, crop.offsetX)
        assertEquals(0, crop.offsetY)
        assertEquals(504, crop.width)
        assertEquals(315, crop.height)

        // A card occupying the lower-right quarter must map to the same quarter of the bitmap.
        val quarter = computeCouiBackdropCrop(
            rootLeft = 720f,
            rootTop = 450f,
            rootRight = 1440f,
            rootBottom = 900f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(252, quarter.offsetX)
        assertEquals(158, quarter.offsetY)
        assertEquals(252, quarter.width)
        assertEquals(157, quarter.height)
    }

    @Test
    fun root_crop_math_clamps_negative_scroll_and_overscroll_into_bitmap_bounds() {
        // Negative offsets (over-scroll / off-screen scroll container) clamp to zero.
        val negative = computeCouiBackdropCrop(
            rootLeft = -240f,
            rootTop = -120f,
            rootRight = 480f,
            rootBottom = 300f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(0, negative.offsetX)
        assertEquals(0, negative.offsetY)
        assertTrue(negative.width > 0)
        assertTrue(negative.height > 0)

        // Right/bottom overscroll clamps inside the blurred bitmap.
        val overscroll = computeCouiBackdropCrop(
            rootLeft = 1000f,
            rootTop = 700f,
            rootRight = 2400f,
            rootBottom = 1800f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertTrue(overscroll.offsetX + overscroll.width <= 504)
        assertTrue(overscroll.offsetY + overscroll.height <= 315)
        assertEquals(504, overscroll.offsetX + overscroll.width)
        assertEquals(315, overscroll.offsetY + overscroll.height)
    }

    @Test
    fun root_crop_math_handles_zero_size_and_non_finite_inputs_without_throwing() {
        val zeroViewport = computeCouiBackdropCrop(
            rootLeft = 0f,
            rootTop = 0f,
            rootRight = 100f,
            rootBottom = 100f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 0f,
            viewportHeightPx = 0f,
        )
        assertEquals(0, zeroViewport.width)
        assertEquals(0, zeroViewport.height)

        val zeroRect = computeCouiBackdropCrop(
            rootLeft = 100f,
            rootTop = 100f,
            rootRight = 100f,
            rootBottom = 100f,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(0, zeroRect.width)
        assertEquals(0, zeroRect.height)

        val nanRect = computeCouiBackdropCrop(
            rootLeft = Float.NaN,
            rootTop = Float.NaN,
            rootRight = Float.NaN,
            rootBottom = Float.NaN,
            bitmapWidth = 504,
            bitmapHeight = 315,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(0, nanRect.offsetX)
        assertEquals(0, nanRect.offsetY)
        assertTrue(nanRect.width >= 0)
        assertTrue(nanRect.height >= 0)

        val zeroBitmap = computeCouiBackdropCrop(
            rootLeft = 0f,
            rootTop = 0f,
            rootRight = 1440f,
            rootBottom = 900f,
            bitmapWidth = 0,
            bitmapHeight = 0,
            viewportWidthPx = 1440f,
            viewportHeightPx = 900f,
        )
        assertEquals(0, zeroBitmap.width)
        assertEquals(0, zeroBitmap.height)
    }

    // ---------------------------------------------------------------------------------------
    // Calibrated translucent COUI 17 tokens (Spec §3 table)
    // ---------------------------------------------------------------------------------------

    @Test
    fun calibrated_card_and_header_tints_are_luminous_translucent_not_muddy() {
        val cardDark = CouiMaterialBlurDefaults.card(true)
        val cardLight = CouiMaterialBlurDefaults.card(false)
        val headerDark = CouiMaterialBlurDefaults.header(true)
        val headerLight = CouiMaterialBlurDefaults.header(false)
        val dialogDark = CouiMaterialBlurDefaults.dialog(true)
        val dialogLight = CouiMaterialBlurDefaults.dialog(false)

        // Spec: Card Dark surfaceTint 0x5C (36%), Light 0x7D (49%) — must stay luminous glass.
        assertEquals(0x5C / 255f, cardDark.surfaceTint.alpha, 0.005f)
        assertEquals(0x7D / 255f, cardLight.surfaceTint.alpha, 0.005f)
        assertEquals(0x52 / 255f, headerDark.surfaceTint.alpha, 0.005f)
        assertEquals(0x78 / 255f, headerLight.surfaceTint.alpha, 0.005f)
        assertEquals(0x8A / 255f, dialogDark.surfaceTint.alpha, 0.005f)
        assertEquals(0xA6 / 255f, dialogLight.surfaceTint.alpha, 0.005f)

        // The old muddy 68% card tint must be gone.
        assertTrue(cardDark.surfaceTint.alpha <= 0.42f, "Card dark tint must be translucent glass, got ${cardDark.surfaceTint.alpha}")
        assertTrue(cardLight.surfaceTint.alpha <= 0.52f)

        // Exact Kawase input blur radii from the calibrated table.
        assertEquals(88f, cardDark.blurRadiusPx)
        assertEquals(88f, cardLight.blurRadiusPx)
        assertEquals(78f, headerDark.blurRadiusPx)
        assertEquals(78f, headerLight.blurRadiusPx)
        assertEquals(116f, dialogDark.blurRadiusPx)
        assertEquals(116f, dialogLight.blurRadiusPx)

        // Shim colors stay translucent so wallpaper contours read through.
        assertTrue(cardDark.mixColor.alpha <= 0.16f)
        assertTrue(cardLight.mixColor.alpha <= 0.27f)
        assertTrue(cardDark.blendColor.alpha <= 0.18f)
        assertTrue(cardLight.blendColor.alpha <= 0.10f)
        assertEquals(CouiMaterialBlendMode.Overlay, cardDark.blendMode)
        assertEquals(CouiMaterialBlendMode.ColorDodge, cardLight.blendMode)
    }

    @Test
    fun scrolled_header_elevation_sharpens_rim_without_recreating_backdrop() {
        val restDark = CouiMaterialBlurDefaults.header(true, isScrolled = false)
        val scrolledDark = CouiMaterialBlurDefaults.header(true, isScrolled = true)
        val restLight = CouiMaterialBlurDefaults.header(false, isScrolled = false)
        val scrolledLight = CouiMaterialBlurDefaults.header(false, isScrolled = true)

        // `.is-scrolled` sharpens the rim (+~6%) and must NOT change the Kawase blur input,
        // so the backdrop FBO is never recreated while scrolling.
        assertTrue(scrolledDark.rimColor.alpha > restDark.rimColor.alpha)
        assertTrue(scrolledLight.rimColor.alpha > restLight.rimColor.alpha)
        assertEquals(restDark.blurRadiusPx, scrolledDark.blurRadiusPx)
        assertEquals(restLight.blurRadiusPx, scrolledLight.blurRadiusPx)
        assertEquals(restDark.surfaceTint, scrolledDark.surfaceTint)
        assertEquals(restLight.surfaceTint, scrolledLight.surfaceTint)
    }

    @Test
    fun zen_hint_pill_is_translucent_blur_with_wcag_7_to_1_text_contrast() {
        val dark = CouiMaterialBlurDefaults.zenHint(true)
        val light = CouiMaterialBlurDefaults.zenHint(false)

        assertEquals(64f, dark.blurRadiusPx)
        assertEquals(64f, light.blurRadiusPx)
        assertEquals(0x42 / 255f, dark.surfaceTint.alpha, 0.005f)
        assertEquals(0x64 / 255f, light.surfaceTint.alpha, 0.005f)

        // The old muddy 0x6E hard overlay is gone: the pill must stay visibly translucent.
        assertTrue(dark.surfaceTint.alpha <= 0.26f, "Zen hint dark tint must be translucent, got ${dark.surfaceTint.alpha}")
        assertTrue(light.surfaceTint.alpha <= 0.40f)

        val darkText = CouiMaterialBlurDefaults.zenHintTextColor(isDark = true)
        val lightText = CouiMaterialBlurDefaults.zenHintTextColor(isDark = false)
        assertEquals(Color(0xFFF3F5FA), darkText)
        assertEquals(Color(0xFF1F242C), lightText)

        // Dark pill: snow ink over deep obsidian composite.
        val darkComposite = compositeOver(dark.surfaceTint, Color(0xFF10141E))
        assertTrue(
            wcagContrast(darkText, darkComposite) >= 7.0,
            "Dark zen hint text contrast ${wcagContrast(darkText, darkComposite)} must be >= 7:1",
        )

        // Light pill: dark ink over warm alabaster composite.
        val lightComposite = compositeOver(light.surfaceTint, Color(0xFFF5F2EA))
        assertTrue(
            wcagContrast(lightText, lightComposite) >= 7.0,
            "Light zen hint text contrast ${wcagContrast(lightText, lightComposite)} must be >= 7:1",
        )
    }

    @Test
    fun prebaked_backdrop_default_is_inactive_until_a_bitmap_is_cached() {
        val empty = CouiPreBakedBackdrop()
        assertFalse(empty.usePreBakedSmooth)
        assertTrue(empty.blurredBitmap == null)
        assertEquals(0, empty.viewportWidthPx)
        assertEquals(0, empty.viewportHeightPx)
        assertFalse(empty.isUsable)

        // Encoded as a pure predicate: an `ImageBitmap` cannot be constructed in headless tests.
        assertFalse(couiPreBakedIsUsable(hasBitmap = false, viewportWidthPx = 1440, viewportHeightPx = 900))
        assertFalse(couiPreBakedIsUsable(hasBitmap = true, viewportWidthPx = 0, viewportHeightPx = 900))
        assertFalse(couiPreBakedIsUsable(hasBitmap = true, viewportWidthPx = 1440, viewportHeightPx = 0))
        assertFalse(couiPreBakedIsUsable(hasBitmap = false, viewportWidthPx = 0, viewportHeightPx = 0))
        assertTrue(couiPreBakedIsUsable(hasBitmap = true, viewportWidthPx = 1440, viewportHeightPx = 900))
        assertTrue(couiPreBakedIsUsable(hasBitmap = true, viewportWidthPx = 1, viewportHeightPx = 1))
    }

    @Test
    fun prebaked_bitmap_size_is_035_scale_and_capped_at_720px_wide() {
        // 1440x900 desktop -> 504x315 (0.35x), below the 720px cap.
        assertEquals(504 to 315, couiPreBakedBitmapSize(1440, 900))
        // 390x844 mobile -> ~136px wide (0.35x rounding), below the 720px cap.
        val mobile = couiPreBakedBitmapSize(390, 844)
        assertTrue(mobile.first in 136..137, "Mobile baked width ${mobile.first} must be ~0.35x of 390")
        assertTrue(mobile.second > mobile.first, "Portrait baked height must exceed width")
        // 2560x1440 ultrawide -> 896 exceeds the cap, clamps to 720 wide (height follows aspect).
        val ultrawide = couiPreBakedBitmapSize(2560, 1440)
        assertEquals(720, ultrawide.first)
        assertTrue(ultrawide.second > 0)
        // Degenerate viewports never produce a bake.
        assertEquals(0 to 0, couiPreBakedBitmapSize(0, 900))
        assertEquals(0 to 0, couiPreBakedBitmapSize(1440, 0))
        assertEquals(0 to 0, couiPreBakedBitmapSize(-5, -5))
    }

    @Test
    fun zen_ink_sample_rect_stays_inside_source_for_desktop_and_mobile() {
        val desktop = computeZenInkSampleRect(1440, 900, isMobile = false)
        assertEquals(40, desktop.width)
        assertEquals(14, desktop.height)
        assertTrue(desktop.left >= 0 && desktop.left + desktop.width <= 1440)
        assertTrue(desktop.top >= 0 && desktop.top + desktop.height <= 900)
        // Desktop samples the lower-middle text band.
        assertTrue(desktop.top > 900 / 3)

        val mobile = computeZenInkSampleRect(390, 844, isMobile = true)
        assertEquals(40, mobile.width)
        assertEquals(14, mobile.height)
        assertTrue(mobile.top + mobile.height <= 844)
        assertTrue(mobile.top > 0)

        // Tiny wallpapers clamp the sampler inside the image.
        val tiny = computeZenInkSampleRect(12, 9, isMobile = true)
        assertTrue(tiny.width <= 12)
        assertTrue(tiny.height <= 9)
        assertTrue(tiny.left >= 0 && tiny.left + tiny.width <= 12)
        assertTrue(tiny.top >= 0 && tiny.top + tiny.height <= 9)

        // Empty sources return an empty rect instead of throwing.
        assertEquals(ZenInkSampleRect(0, 0, 0, 0), computeZenInkSampleRect(0, 0, isMobile = false))
        assertEquals(ZenInkSampleRect(0, 0, 0, 0), computeZenInkSampleRect(-4, 900, isMobile = false))
    }

    @Test
    fun cover_fit_sample_rect_tracks_the_lyric_band_not_a_fixed_fraction() {
        // 1440x900 viewport, wallpaper taller than the viewport -> cover crops vertically.
        val band = zenInkBandGeometry(isMobile = false)
        val rect = computeZenInkSampleRectCoverFit(
            sourceWidth = 1440,
            sourceHeight = 1600,
            viewportWidthPx = 1440,
            viewportHeightPx = 900,
            band = band,
        )
        assertTrue(rect.width > 0 && rect.height > 0)
        assertTrue(rect.left >= 0 && rect.left + rect.width <= 1440)
        assertTrue(rect.top >= 0 && rect.top + rect.height <= 1600)
        // The lyric band sits in the LOWER part of the screen, so the sampled source rows must be
        // well below the vertical middle (a fixed 42/52% crop would be far too high).
        assertTrue(
            rect.top > 1600 / 2,
            "Lyric band sample must be bottom-anchored, got top=${rect.top} of 1600",
        )

        // Mobile portrait: 390x844 viewport with a 1080x1920 wallpaper.
        val mobileRect = computeZenInkSampleRectCoverFit(
            sourceWidth = 1080,
            sourceHeight = 1920,
            viewportWidthPx = 390,
            viewportHeightPx = 844,
            band = zenInkBandGeometry(isMobile = true),
        )
        assertTrue(mobileRect.width > 0 && mobileRect.height > 0)
        assertTrue(mobileRect.left >= 0 && mobileRect.left + mobileRect.width <= 1080)
        assertTrue(mobileRect.top >= 0 && mobileRect.top + mobileRect.height <= 1920)

        // Degenerate inputs never throw and return an empty rect.
        assertEquals(
            ZenInkSampleRect(0, 0, 0, 0),
            computeZenInkSampleRectCoverFit(0, 0, 390, 844, band),
        )
        assertEquals(
            ZenInkSampleRect(0, 0, 0, 0),
            computeZenInkSampleRectCoverFit(1080, 1920, 0, 0, band),
        )
    }

    @Test
    fun zen_ink_shading_models_the_zen_overlay_darkening() {
        // Pure white band: in dark Zen the overlay veil must darken it substantially, so the
        // scorer stops preferring pure dark ink on a wallpaper that only LOOKS bright in source.
        val white = IntArray(40 * 14) { 0xFFFFFFFF.toInt() }
        val darkShaded = shadeZenInkPixels(white, 40, 14, isLightTheme = false)
        val lightShaded = shadeZenInkPixels(white, 40, 14, isLightTheme = true)

        val darkLum = averageLuminance(darkShaded)
        val lightLum = averageLuminance(lightShaded)
        val rawLum = averageLuminance(white)

        assertTrue(darkLum < lightLum, "Dark Zen veil must darken more than light Zen veil")
        assertTrue(lightLum < rawLum, "Light Zen veil must still darken slightly")
        assertTrue(darkLum < rawLum * 0.62f, "Dark veil must remove >=38% luminance, got $darkLum vs $rawLum")

        // Shading is monotonic downward: a mid-grey band stays darker after shading.
        val grey = IntArray(40 * 14) { 0xFF808080.toInt() }
        assertTrue(averageLuminance(shadeZenInkPixels(grey, 40, 14, false)) < averageLuminance(grey))

        // Empty / malformed inputs are safe.
        assertEquals(0, shadeZenInkPixels(IntArray(0), 40, 14, false).size)
        assertTrue(shadeZenInkPixels(white, 0, 14, false).isEmpty())
    }

    @Test
    fun bright_source_wallpaper_does_not_force_dark_ink_after_zen_shading() {
        // Bright anime wallpaper band -> after the dark Zen veil it is mid-dark, so the scorer must
        // NOT keep demanding near-black ink (the reported "chữ đen sì" bug).
        val brightBand = IntArray(40 * 14) { 0xFFF0F4FF.toInt() }
        val shaded = shadeZenInkPixels(brightBand, 40, 14, isLightTheme = false)
        val sample = dev.minkoi.app.ui.zen.scoreWallpaperInkSample(shaded)
        assertTrue(
            sample.avgLuminance in 0.18f..0.62f,
            "Dark-veiled bright wallpaper should land in a mid range, got ${sample.avgLuminance}",
        )

        // A genuinely dark night band must prefer light ink.
        val nightBand = IntArray(40 * 14) { 0xFF0A0E16.toInt() }
        val nightSample = dev.minkoi.app.ui.zen.scoreWallpaperInkSample(
            shadeZenInkPixels(nightBand, 40, 14, isLightTheme = false),
        )
        assertFalse(nightSample.preferDarkInk, "Night wallpaper must always prefer light ink")
    }

    @Test
    fun prebaked_blur_radius_quantization_is_stable_for_cache_keys() {
        assertEquals(0f, quantizePreBakedBlurRadius(0f))
        assertEquals(0f, quantizePreBakedBlurRadius(-10f))
        assertEquals(0f, quantizePreBakedBlurRadius(Float.NaN))
        assertEquals(8f, quantizePreBakedBlurRadius(8f))
        assertEquals(8f, quantizePreBakedBlurRadius(12.9f))
        assertEquals(16f, quantizePreBakedBlurRadius(16f))
        // Stability: nearby radii from frame jitter collapse onto the same cache key.
        assertEquals(quantizePreBakedBlurRadius(88f), quantizePreBakedBlurRadius(88.4f))
        assertEquals(quantizePreBakedBlurRadius(88f), quantizePreBakedBlurRadius(88.9f))
    }
}

private fun channelToLinear(channel255: Int): Double {
    val c = (channel255.coerceIn(0, 255)) / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun relativeLuminance(color: Color): Double =
    0.2126 * channelToLinear((color.red * 255f + 0.5f).toInt()) +
        0.7152 * channelToLinear((color.green * 255f + 0.5f).toInt()) +
        0.0722 * channelToLinear((color.blue * 255f + 0.5f).toInt())

private fun wcagContrast(a: Color, b: Color): Double {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    val lighter = max(la, lb)
    val darker = min(la, lb)
    return (lighter + 0.05) / (darker + 0.05)
}

private fun compositeOver(overlay: Color, background: Color): Color {
    val a = overlay.alpha.coerceIn(0f, 1f)
    return Color(
        red = overlay.red * a + background.red * (1f - a),
        green = overlay.green * a + background.green * (1f - a),
        blue = overlay.blue * a + background.blue * (1f - a),
        alpha = 1f,
    )
}

private fun averageLuminance(argb: IntArray): Float {
    if (argb.isEmpty()) return 0f
    var sum = 0.0
    for (pixel in argb) {
        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF
        val lr = channelToLinear(r)
        val lg = channelToLinear(g)
        val lb = channelToLinear(b)
        sum += 0.2126 * lr + 0.7152 * lg + 0.0722 * lb
    }
    return (sum / argb.size).toFloat()
}
