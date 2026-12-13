package dev.minkoi.app.coui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import dev.minkoi.app.data.BannerFace
import dev.minkoi.app.data.protectedBannerFrame
import dev.minkoi.app.ui.zen.WallpaperInkSample
import dev.minkoi.app.ui.zen.scoreWallpaperInkSample
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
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
internal actual fun createPreBlurredWallpaper(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isDark: Boolean,
    blurRadiusPx: Float,
    face: BannerFace?,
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
        if (face == null) {
            drawWallpaperCrop(baseCanvas, image, srcW, srcH, targetW.toFloat(), targetH.toFloat(), SamplingMode.MITCHELL, null)
        } else {
            val frame = protectedBannerFrame(srcW, srcH, targetW.toFloat(), targetH.toFloat(), face)
            drawClampedWallpaper(
                baseCanvas, image, Rect.makeXYWH(frame.left, frame.top, frame.width, frame.height),
                targetW.toFloat(), targetH.toFloat(), SamplingMode.MITCHELL,
            )
        }
        drawAtmosphericVeil(baseCanvas, targetW.toFloat(), targetH.toFloat(), isDark)

        val preBlur = base.makeImageSnapshot()
        baseSnapshot = preBlur

        // --- Pass 2: Kawase-sigma blur with CLAMP tiling (zero dark border vignettes) ---------
        val blurred = Surface.makeRasterN32Premul(targetW, targetH)
        blurSurface = blurred
        val viewportToRasterScale = targetW.toFloat() / viewportW
        val sigma = CouiMaterialBlurDefaults.kawaseToBlurRadiusPx(blurRadiusPx, 1f) * viewportToRasterScale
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
 * Samples the wallpaper above the Zen dock into a small offscreen crop.
 *
 * 560 pixels are read back, matching `js/lyrics/zen-ink.js` sampling density.
 */
internal actual fun sampleWallpaperZenInk(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isMobile: Boolean,
    bannerScale: Float,
    face: BannerFace?,
): WallpaperInkSample? {
    var sourceImage: Image? = null
    var surface: Surface? = null

    return try {
        val image = Image.makeFromBitmap(source.asSkiaBitmap())
        sourceImage = image
        val srcW = image.width
        val srcH = image.height
        if (srcW <= 0 || srcH <= 0) return null

        if (viewportW <= 0 || viewportH <= 0) return null
        val band = zenInkBandGeometry(isMobile)
        val target = Surface.makeRasterN32Premul(ZEN_SAMPLE_W, ZEN_SAMPLE_H)
        surface = target
        if (face == null) {
            val rect = computeZenInkSampleRectCoverFit(srcW, srcH, viewportW, viewportH, band, bannerScale)
            if (rect.width <= 0 || rect.height <= 0) return null
            target.canvas.drawImageRect(
                image,
                Rect.makeXYWH(rect.left.toFloat(), rect.top.toFloat(), rect.width.toFloat(), rect.height.toFloat()),
                Rect.makeWH(ZEN_SAMPLE_W.toFloat(), ZEN_SAMPLE_H.toFloat()),
                SamplingMode.LINEAR, null, true,
            )
        } else {
            val frame = protectedBannerFrame(srcW.toFloat(), srcH.toFloat(), viewportW.toFloat(), viewportH.toFloat(), face)
            val sx = ZEN_SAMPLE_W / (viewportW * band.widthFraction)
            val sy = ZEN_SAMPLE_H / (viewportH * band.heightFraction)
            drawClampedWallpaper(
                target.canvas, image,
                Rect.makeXYWH(
                    (frame.left - viewportW * band.leftFraction) * sx,
                    (frame.top - viewportH * band.topFraction) * sy,
                    frame.width * sx, frame.height * sy,
                ),
                ZEN_SAMPLE_W.toFloat(), ZEN_SAMPLE_H.toFloat(), SamplingMode.LINEAR,
            )
        }

        val pixels = readSurfaceArgb(target, ZEN_SAMPLE_W, ZEN_SAMPLE_H) ?: return null
        // The player's readability veil fades out as Zen settles.
        scoreWallpaperInkSample(pixels)
    } catch (_: Throwable) {
        null
    } finally {
        try { surface?.close() } catch (_: Throwable) {}
        try { sourceImage?.close() } catch (_: Throwable) {}
    }
}

private const val ZEN_SAMPLE_W = 40
private const val ZEN_SAMPLE_H = 14

/** Match the banner mesh's clamped photo edges on an unusually narrow or wide viewport. */
private fun drawClampedWallpaper(
    canvas: org.jetbrains.skia.Canvas,
    image: Image,
    frame: Rect,
    width: Float,
    height: Float,
    sampling: SamplingMode,
) {
    val transform = Matrix33.makeTranslate(frame.left, frame.top)
        .makeConcat(Matrix33.makeScale(frame.width / image.width, frame.height / image.height))
    val shader = image.makeShader(sampling = sampling, localMatrix = transform)
    val paint = Paint()
    try {
        paint.shader = shader
        canvas.drawRect(Rect.makeWH(width, height), paint)
    } finally {
        paint.close()
        shader.close()
    }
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
