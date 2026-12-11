package dev.minkoi.app.coui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.minkoi.app.ui.zen.WallpaperInkSample
import dev.minkoi.app.ui.zen.scoreWallpaperInkSample
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Bakes the blurred + veiled + COUI-tone-matched wallpaper in ONE offscreen pass at
 * `0.35x` viewport (capped at `<= 720px` wide).
 *
 * `Smooth`-tier glass then samples this single bitmap inside a squircle clip, so the live frame
 * issues ZERO blur FBOs. All temporary Skia objects (`Image`, `Surface`, `Paint`, `ImageFilter`)
 * are closed in `finally`; any failure returns `null` so callers fall back to the solid tint.
 */
actual fun createPreBlurredWallpaper(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isDark: Boolean,
    blurRadiusPx: Float,
): ImageBitmap? {
    val (targetW, targetH) = couiPreBakedBitmapSize(viewportW, viewportH)
    if (targetW <= 0 || targetH <= 0) return null

    var sourceImage: Image? = null
    var baseSurface: Surface? = null
    var baseSnapshot: Image? = null
    var blurSurface: Surface? = null
    var blurSnapshot: Image? = null
    var blurPaint: Paint? = null
    var blurFilter: ImageFilter? = null

    return try {
        val image = Image.makeFromBitmap(source.asSkiaBitmap())
        sourceImage = image
        val srcW = image.width.toFloat()
        val srcH = image.height.toFloat()
        if (srcW <= 0f || srcH <= 0f) return null

        // --- Pass 1: ContentScale.Crop wallpaper fill + atmospheric readability veil -----------
        val base = Surface.makeRasterN32Premul(targetW, targetH)
        baseSurface = base
        val baseCanvas = base.canvas
        drawWallpaperCrop(baseCanvas, image, srcW, srcH, targetW.toFloat(), targetH.toFloat(), SamplingMode.MITCHELL, null)
        drawAtmosphericVeil(baseCanvas, targetW.toFloat(), targetH.toFloat(), isDark)

        val preBlur = base.makeImageSnapshot()
        baseSnapshot = preBlur

        // --- Pass 2: Kawase-sigma blur with CLAMP tiling (zero dark border vignettes) ---------
        val blurred = Surface.makeRasterN32Premul(targetW, targetH)
        blurSurface = blurred
        val sigma = couiBlurRadiusToSigma(blurRadiusPx)
        val paint = if (sigma > 0.25f) {
            val filter = ImageFilter.makeBlur(sigma, sigma, FilterTileMode.CLAMP)
            blurFilter = filter
            Paint().apply { imageFilter = filter }.also { blurPaint = it }
        } else {
            Paint().also { blurPaint = it }
        }
        blurred.canvas.drawImageRect(
            preBlur,
            Rect.makeWH(targetW.toFloat(), targetH.toFloat()),
            Rect.makeWH(targetW.toFloat(), targetH.toFloat()),
            SamplingMode.LINEAR,
            paint,
            true,
        )

        // --- Pass 3: COUIMaterialBlend tone parity (mix veil, calibrated to High tier) -------
        drawMaterialToneParity(blurred.canvas, targetW.toFloat(), targetH.toFloat(), isDark)

        val out = blurred.makeImageSnapshot()
        blurSnapshot = out
        out.toComposeImageBitmap()
    } catch (_: Throwable) {
        null
    } finally {
        try { blurFilter?.close() } catch (_: Throwable) {}
        try { blurPaint?.close() } catch (_: Throwable) {}
        try { blurSnapshot?.close() } catch (_: Throwable) {}
        try { blurSurface?.close() } catch (_: Throwable) {}
        try { baseSnapshot?.close() } catch (_: Throwable) {}
        try { baseSurface?.close() } catch (_: Throwable) {}
        try { sourceImage?.close() } catch (_: Throwable) {}
    }
}

/**
 * Renders the exact `40 x 14` Zen readability band (upper-middle third on desktop, lower-middle on
 * mobile) into a tiny offscreen Skia crop and scores it with the pure WCAG 10th-percentile scorer.
 *
 * 560 pixels are read back, matching `js/lyrics/zen-ink.js` sampling density.
 */
actual fun sampleWallpaperZenInk(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isMobile: Boolean,
    isDarkTheme: Boolean,
): WallpaperInkSample? {
    var sourceImage: Image? = null
    var surface: Surface? = null
    var readback: Bitmap? = null

    return try {
        val image = Image.makeFromBitmap(source.asSkiaBitmap())
        sourceImage = image
        val srcW = image.width
        val srcH = image.height
        if (srcW <= 0 || srcH <= 0) return null

        // Bottom-anchored lyric band mapped through the EXACT cover fit (legacy zen-ink parity).
        val rect = computeZenInkSampleRectCoverFit(
            sourceWidth = srcW,
            sourceHeight = srcH,
            viewportWidthPx = viewportW,
            viewportHeightPx = viewportH,
            band = zenInkBandGeometry(isMobile),
        )
        if (rect.width <= 0 || rect.height <= 0) return null

        val target = Surface.makeRasterN32Premul(ZEN_SAMPLE_W, ZEN_SAMPLE_H)
        surface = target
        target.canvas.drawImageRect(
            image,
            Rect.makeXYWH(rect.left.toFloat(), rect.top.toFloat(), rect.width.toFloat(), rect.height.toFloat()),
            Rect.makeWH(ZEN_SAMPLE_W.toFloat(), ZEN_SAMPLE_H.toFloat()),
            SamplingMode.LINEAR,
            null,
            true,
        )

        val pixels = readSurfaceArgb(target, ZEN_SAMPLE_W, ZEN_SAMPLE_H) ?: return null
        // Score against the VEILED band (the wallpaper the lyrics actually sit on), not raw pixels.
        val shaded = shadeZenInkPixels(
            argbPixels = pixels,
            width = ZEN_SAMPLE_W,
            height = ZEN_SAMPLE_H,
            isLightTheme = !isDarkTheme,
        )
        if (shaded.isEmpty()) return null
        scoreWallpaperInkSample(shaded)
    } catch (_: Throwable) {
        null
    } finally {
        try { readback?.close() } catch (_: Throwable) {}
        try { surface?.close() } catch (_: Throwable) {}
        try { sourceImage?.close() } catch (_: Throwable) {}
    }
}

private const val ZEN_SAMPLE_W = 40
private const val ZEN_SAMPLE_H = 14

/** Matches `CouiMaterialBlurDefaults.BLUR_RADIUS_TO_SIGMA` so pre-baked and live blur agree. */
private const val PREBAKED_BLUR_RADIUS_TO_SIGMA = 0.45f

private fun couiBlurRadiusToSigma(blurRadiusPx: Float): Float {
    if (!blurRadiusPx.isFinite() || blurRadiusPx <= 0f) return 0f
    return (blurRadiusPx / PREBAKED_BLUR_RADIUS_TO_SIGMA).coerceIn(0f, 260f)
}

/** `ContentScale.Crop` fit: fills the target, cropping the overflowing axis symmetrically. */
private fun drawWallpaperCrop(
    surfaceCanvas: org.jetbrains.skia.Canvas,
    image: Image,
    srcW: Float,
    srcH: Float,
    targetW: Float,
    targetH: Float,
    sampling: SamplingMode,
    paint: Paint?,
) {
    val scale = max(targetW / srcW, targetH / srcH)
    val drawW = srcW * scale
    val drawH = srcH * scale
    val left = (targetW - drawW) * 0.5f
    val top = (targetH - drawH) * 0.5f
    surfaceCanvas.drawImageRect(
        image,
        Rect.makeWH(srcW, srcH),
        Rect.makeXYWH(left, top, drawW, drawH),
        sampling,
        paint,
        true,
    )
}

/**
 * Mode-specific atmospheric readability veil baked into the bitmap (Spec §3), so the live frame
 * does not need an extra full-screen gradient pass on the `Smooth` tier.
 *
 * Rendered as 24 interpolated horizontal bands (no Skia gradient shader allocation, so this pass
 * stays allocation-free apart from one reusable `Paint`).
 */
private fun drawAtmosphericVeil(
    surfaceCanvas: org.jetbrains.skia.Canvas,
    width: Float,
    height: Float,
    isDark: Boolean,
) {
    val paint = Paint()
    try {
        val topAlpha = if (isDark) 0x34 else 0x2C
        val midAlpha = if (isDark) 0x1C else 0x16
        val bottomAlpha = if (isDark) 0x28 else 0x24
        val baseRgb = if (isDark) 0x090B12 else 0xF4F1E8

        val bands = 24
        val bandHeight = (height / bands).coerceAtLeast(1f)
        for (i in 0 until bands) {
            val t = (i + 0.5f) / bands
            val alpha = if (t < 0.55f) {
                lerpInt(topAlpha, midAlpha, t / 0.55f)
            } else {
                lerpInt(midAlpha, bottomAlpha, (t - 0.55f) / 0.45f)
            }
            paint.color = withAlpha(baseRgb, alpha)
            surfaceCanvas.drawRect(
                Rect.makeXYWH(0f, i * bandHeight, width, bandHeight + 1f),
                paint,
            )
        }
    } finally {
        try { paint.close() } catch (_: Throwable) {}
    }
}

/** ColorOS 17 `COUIMaterialBlend` card tone parity, calibrated to the `High` tier look. */
private fun drawMaterialToneParity(
    surfaceCanvas: org.jetbrains.skia.Canvas,
    width: Float,
    height: Float,
    isDark: Boolean,
) {
    val paint = Paint()
    try {
        val mixArgb = if (isDark) withAlpha(0x141822, 0x24) else withAlpha(0xF5F2EA, 0x40)
        paint.color = mixArgb
        surfaceCanvas.drawRect(Rect.makeWH(width, height), paint)

        // Subtle 155-degree diagonal Aether sheen approximated by an upper shading band so the
        // pre-baked pass allocates zero gradient shaders.
        val sheenAlpha = if (isDark) 0x11 else 0x40
        paint.color = withAlpha(0xFFFFFF, sheenAlpha / 3)
        surfaceCanvas.drawRect(Rect.makeWH(width, (height * 0.55f).coerceAtLeast(1f)), paint)
    } finally {
        try { paint.close() } catch (_: Throwable) {}
    }
}

private fun lerpInt(start: Int, end: Int, t: Float): Int {
    val clamped = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
    return (start + (end - start) * clamped).roundToInt().coerceIn(0, 255)
}

/** Builds a premultiplied-free ARGB int for the Skia paint API (`0xAARRGGBB`). */
private fun withAlpha(rgb: Int, alpha: Int): Int =
    ((alpha.coerceIn(0, 255) shl 24) or (rgb and 0xFFFFFF))

/** Reads `argbPixels` back from a surface as opaque ARGB ints (alpha forced to `0xFF`). */
private fun readSurfaceArgb(surface: Surface, width: Int, height: Int): IntArray? {
    val bitmap = Bitmap()
    return try {
        bitmap.allocN32Pixels(width, height, false)
        if (!surface.readPixels(bitmap, 0, 0)) return null
        val bytes = bitmap.readPixels() ?: return null
        val out = IntArray(width * height)
        // Skia N32 on little-endian is BGRA in memory.
        var i = 0
        while (i < out.size) {
            val o = i * 4
            val b = bytes[o].toInt() and 0xFF
            val g = bytes[o + 1].toInt() and 0xFF
            val r = bytes[o + 2].toInt() and 0xFF
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            i++
        }
        out
    } catch (_: Throwable) {
        null
    } finally {
        try { bitmap.close() } catch (_: Throwable) {}
    }
}

/** Rounds a value into an `Int` without ever producing a non-finite result. */
internal fun safeRoundToInt(value: Float, fallback: Int = 0): Int =
    if (value.isFinite()) value.roundToInt() else fallback
