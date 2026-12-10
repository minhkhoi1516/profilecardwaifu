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
