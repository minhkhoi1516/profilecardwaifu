package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import dev.minkoi.app.ui.zen.WallpaperInkSample
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * True pre-baked `Smooth`-tier COUI blurred+blended wallpaper record.
 *
 * On the `Smooth` tier the whole COUI glass stack samples ONE downscaled (`0.35x`, capped at
 * `<= 720px` wide) already-blurred wallpaper bitmap instead of running a Kawase blur FBO per
 * frame — TRUE 0 blur FBOs/frame.
 */
@Immutable
data class CouiPreBakedBackdrop(
    val blurredBitmap: ImageBitmap? = null,
    val viewportWidthPx: Int = 0,
    val viewportHeightPx: Int = 0,
    val usePreBakedSmooth: Boolean = false,
) {
    /** A record is only drawable when it carries a bitmap AND a non-zero captured viewport. */
    val isUsable: Boolean
        get() = couiPreBakedIsUsable(
            hasBitmap = blurredBitmap != null,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
        )
}

/**
 * Pure usability predicate so the pre-baked record contract is testable without constructing an
 * `ImageBitmap` (which requires a platform graphics implementation in headless test runs).
 */
fun couiPreBakedIsUsable(
    hasBitmap: Boolean,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
): Boolean = hasBitmap && viewportWidthPx > 0 && viewportHeightPx > 0

val LocalCouiPreBakedBackdrop = staticCompositionLocalOf<CouiPreBakedBackdrop?> { null }

/** Integer source crop inside the downscaled pre-baked wallpaper. */
@Immutable
data class CouiBackdropCrop(
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
) {
    val isEmpty: Boolean get() = width <= 0 || height <= 0
}

/**
 * Pure mapping from a draw-phase root `Rect` into the downscaled pre-baked wallpaper.
 *
 * Negative scroll / overscroll clamp into `[0, viewport]`, zero-size rects collapse to an empty
 * crop, non-finite inputs degrade to an empty crop, and the result is always clamped inside the
 * bitmap bounds so a squircle-clipped crop can never sample outside the texture.
 */
fun computeCouiBackdropCrop(
    rootLeft: Float,
    rootTop: Float,
    rootRight: Float,
    rootBottom: Float,
    bitmapWidth: Int,
    bitmapHeight: Int,
    viewportWidthPx: Float,
    viewportHeightPx: Float,
): CouiBackdropCrop {
    if (bitmapWidth <= 0 || bitmapHeight <= 0) return CouiBackdropCrop()
    if (!viewportWidthPx.isFinite() || !viewportHeightPx.isFinite()) return CouiBackdropCrop()
    if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return CouiBackdropCrop()
    if (!rootLeft.isFinite() || !rootTop.isFinite() || !rootRight.isFinite() || !rootBottom.isFinite()) {
        return CouiBackdropCrop()
    }

    val left = rootLeft.coerceIn(0f, viewportWidthPx)
    val top = rootTop.coerceIn(0f, viewportHeightPx)
    val right = rootRight.coerceIn(0f, viewportWidthPx)
    val bottom = rootBottom.coerceIn(0f, viewportHeightPx)
    if (right <= left || bottom <= top) return CouiBackdropCrop()

    val scaleX = bitmapWidth.toFloat() / viewportWidthPx
    val scaleY = bitmapHeight.toFloat() / viewportHeightPx

    val offsetX = (left * scaleX).roundToInt().coerceIn(0, bitmapWidth)
    val offsetY = (top * scaleY).roundToInt().coerceIn(0, bitmapHeight)
    val width = (((right - left) * scaleX).roundToInt()).coerceIn(0, bitmapWidth - offsetX)
    val height = (((bottom - top) * scaleY).roundToInt()).coerceIn(0, bitmapHeight - offsetY)
    if (width <= 0 || height <= 0) return CouiBackdropCrop()

    return CouiBackdropCrop(offsetX = offsetX, offsetY = offsetY, width = width, height = height)
}

/** Downscale factor applied to the viewport when baking the blurred wallpaper. */
const val COUI_PREBAKED_SCALE = 0.35f

/** Hard cap on the pre-baked wallpaper width (`<= 720px`). */
const val COUI_PREBAKED_MAX_WIDTH_PX = 720

/** Computes the pre-baked bitmap size for a viewport, capped at [COUI_PREBAKED_MAX_WIDTH_PX]. */
fun couiPreBakedBitmapSize(viewportWidthPx: Int, viewportHeightPx: Int): Pair<Int, Int> {
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return 0 to 0
    val targetWidth = (viewportWidthPx * COUI_PREBAKED_SCALE).roundToInt().coerceAtMost(COUI_PREBAKED_MAX_WIDTH_PX)
    if (targetWidth <= 0) return 0 to 0
    val aspect = viewportHeightPx.toFloat() / viewportWidthPx.toFloat()
    val targetHeight = (targetWidth * aspect).roundToInt().coerceAtLeast(1)
    return targetWidth to targetHeight
}

/** Largest viewport axis used to bucket pre-baked caches (avoids a rebuild per pixel resize). */
fun couiViewportBucketPx(viewportWidthPx: Int, viewportHeightPx: Int): Int {
    val longest = maxOf(viewportWidthPx, viewportHeightPx)
    if (longest <= 0) return 0
    return ((longest + 127) / 128) * 128
}

/**
 * Renders the wallpaper into a downscaled offscreen Skia surface in ONE pass: `ContentScale.Crop`
 * fit -> mode-specific atmospheric readability veil -> Kawase-sigma blur (`FilterTileMode.CLAMP`)
 * -> `COUIMaterialBlend` tone parity, then snapshots to an `ImageBitmap`.
 *
 * Every temporary Skia object is closed in `finally`. Returns `null` on any failure so callers
 * fall back to the solid COUI tint.
 */
expect fun createPreBlurredWallpaper(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isDark: Boolean,
    blurRadiusPx: Float,
): ImageBitmap?

/** Downscale factor used by the `40x14` Zen ink sampling crop. */
expect fun sampleWallpaperZenInk(
    source: ImageBitmap,
    viewportW: Int,
    viewportH: Int,
    isMobile: Boolean,
    isDarkTheme: Boolean,
): WallpaperInkSample?

/** Rounded rect of the `40 x 14` Zen ink sampling band in source-image coordinates. */
@Immutable
data class ZenInkSampleRect(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Normalised geometry of the on-screen Zen lyric band, expressed in viewport fractions.
 *
 * Ported from legacy `js/lyrics/zen-ink.js:58-77`: the band is BOTTOM-anchored (it sits above the
 * Zen dock), not a fixed slice of the image. Sampling the wrong region was the root cause of the
 * `preferDarkInk` mis-detection that rendered near-black lyrics over a dark backdrop.
 */
@Immutable
data class ZenInkBandGeometry(
    val leftFraction: Float,
    val topFraction: Float,
    val widthFraction: Float,
    val heightFraction: Float,
)

fun zenInkBandGeometry(isMobile: Boolean): ZenInkBandGeometry =
    if (isMobile) {
        ZenInkBandGeometry(
            leftFraction = 0.06f,
            topFraction = 0.72f,
            widthFraction = 0.88f,
            heightFraction = 0.14f,
        )
    } else {
        ZenInkBandGeometry(
            leftFraction = 0.22f,
            topFraction = 0.74f,
            widthFraction = 0.56f,
            heightFraction = 0.12f,
        )
    }

/**
 * Maps the on-screen lyric band into source-image coordinates, honouring the exact
 * `ContentScale.Crop` fit the wallpaper is drawn with (legacy vertical bias `0.22`).
 */
fun computeZenInkSampleRectCoverFit(
    sourceWidth: Int,
    sourceHeight: Int,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    band: ZenInkBandGeometry,
): ZenInkSampleRect {
    if (sourceWidth <= 0 || sourceHeight <= 0) return ZenInkSampleRect(0, 0, 0, 0)
    if (viewportWidthPx <= 0 || viewportHeightPx <= 0) return ZenInkSampleRect(0, 0, 0, 0)

    val vw = viewportWidthPx.toFloat()
    val vh = viewportHeightPx.toFloat()
    val sw = sourceWidth.toFloat()
    val sh = sourceHeight.toFloat()

    // Cover fit: the image is scaled up until both axes are filled, then cropped.
    val scale = maxOf(vw / sw, vh / sh)
    if (!scale.isFinite() || scale <= 0f) return ZenInkSampleRect(0, 0, 0, 0)
    val offsetX = (vw - sw * scale) * 0.5f
    val offsetY = (vh - sh * scale) * 0.22f

    val leftPt = band.leftFraction.coerceIn(0f, 1f) * vw
    val topPt = band.topFraction.coerceIn(0f, 1f) * vh
    val widthPt = band.widthFraction.coerceIn(0f, 1f) * vw
    val heightPt = band.heightFraction.coerceIn(0f, 1f) * vh
    if (widthPt <= 0f || heightPt <= 0f) return ZenInkSampleRect(0, 0, 0, 0)

    val srcLeft = ((leftPt - offsetX) / scale).roundToInt().coerceIn(0, sourceWidth - 1)
    val srcTop = ((topPt - offsetY) / scale).roundToInt().coerceIn(0, sourceHeight - 1)
    val srcWidth = (widthPt / scale).roundToInt().coerceIn(1, sourceWidth - srcLeft)
    val srcHeight = (heightPt / scale).roundToInt().coerceIn(1, sourceHeight - srcTop)

    return ZenInkSampleRect(left = srcLeft, top = srcTop, width = srcWidth, height = srcHeight)
}

/**
 * Applies the Zen overlay readability veil to the sampled band BEFORE scoring ink contrast.
 *
 * Ported from legacy `js/lyrics/zen-ink.js:79-88`: the wallpaper the lyrics actually sit on is
 * darkened by the Zen scrim/vignette, so contrast must be evaluated against the VEILED band. Fixes
 * the "chữ đen sì" regression where a bright source band wrongly demanded near-black ink.
 */
fun shadeZenInkPixels(
    argbPixels: IntArray,
    width: Int,
    height: Int,
    isLightTheme: Boolean,
): IntArray {
    if (argbPixels.isEmpty() || width <= 0 || height <= 0) return IntArray(0)
    if (argbPixels.size < width * height) return IntArray(0)

    val out = IntArray(width * height)
    for (row in 0 until height) {
        val py = (row + 0.5f) / height.toFloat()
        for (col in 0 until width) {
            val px = (col + 0.5f) / width.toFloat()
            val dx = px - 0.5f
            val dy = py - 0.45f
            val radial = kotlin.math.sqrt(dx * dx + dy * dy).coerceIn(0f, 1f)
            val vignette = 0.08f + 0.44f * radial
            val shade = if (isLightTheme) {
                vignette * 0.75f
            } else {
                1f - (1f - vignette) * (1f - 0.45f * ((py - 0.3f) / 0.7f).coerceIn(0f, 1f))
            }
            val pixel = argbPixels[row * width + col]
            val r = ((pixel ushr 16) and 0xFF) * 0.94f
            val g = ((pixel ushr 8) and 0xFF) * 0.94f
            val b = (pixel and 0xFF) * 0.94f
            val sr = (r + (4f - r) * shade).roundToInt().coerceIn(0, 255)
            val sg = (g + (6f - g) * shade).roundToInt().coerceIn(0, 255)
            val sb = (b + (13f - b) * shade).roundToInt().coerceIn(0, 255)
            out[row * width + col] = (0xFF shl 24) or (sr shl 16) or (sg shl 8) or sb
        }
    }
    return out
}


/**
 * Places the `40 x 14` sampler inside the wallpaper's text band (upper-middle third), clamped
 * inside the image so tiny wallpapers never sample out of bounds.
 */
fun computeZenInkSampleRect(
    sourceWidth: Int,
    sourceHeight: Int,
    isMobile: Boolean,
): ZenInkSampleRect {
    if (sourceWidth <= 0 || sourceHeight <= 0) return ZenInkSampleRect(0, 0, 0, 0)
    val width = minOf(40, sourceWidth)
    val height = minOf(14, sourceHeight)
    // Lyrics sit in the lower-middle band; sampling the vertical 42%..62% slice tracks the text.
    val topFraction = if (isMobile) 0.42f else 0.52f
    val top = (sourceHeight * topFraction).roundToInt().coerceIn(0, sourceHeight - height)
    val left = ((sourceWidth - width) / 2f).roundToInt().coerceIn(0, sourceWidth - width)
    return ZenInkSampleRect(left = left, top = top, width = width, height = height)
}

/** Rounds a blur radius into the closest supported pre-baked sigma step (stable cache key). */
fun quantizePreBakedBlurRadius(radiusPx: Float): Float {
    if (!radiusPx.isFinite() || radiusPx <= 0f) return 0f
    val steps = 8f
    return (floor(radiusPx / steps) * steps).coerceAtLeast(steps)
}
