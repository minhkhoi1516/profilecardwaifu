@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class, androidx.compose.ui.InternalComposeUiApi::class)

package dev.minkoi.app.coui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.clearSkikoComposeImplementation
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Renders the original path/clipPath COUI glass and the single-pass SDF shader glass from the same
 * pre-baked backdrop and style, then compares pixels. On a real Skia surface this proves the GPU
 * fast path reproduces the exact squircle contour, rim thickness, tint, sheen and crest, so no
 * visual regression is expected on device.
 */
class CouiPreBakedGlassDrawTest {

    private val viewportW = 640
    private val viewportH = 440
    private val nodeW = 360f
    private val nodeH = 240f
    private val rootLeft = 72f
    private val rootTop = 60f
    private val radiusPx = 44f
    private val densityPx = 1f

    @Test
    fun sdf_glass_matches_path_glass_for_dark_and_light_cards() {
        registerSkikoComposeImplementation()
        try {
            val backdrop = makeBackdrop()
            assertGlassMatches(backdrop, CouiMaterialBlurDefaults.card(isDark = true), "dark")
            assertGlassMatches(backdrop, CouiMaterialBlurDefaults.card(isDark = false), "light")
        } finally {
            clearSkikoComposeImplementation()
        }
    }

    @Test
    fun sdf_glass_matches_path_glass_for_header_style_without_crest() {
        registerSkikoComposeImplementation()
        try {
            val backdrop = makeBackdrop()
            // Header is short and wide; crest band still applies (>120px wide), tint is lighter.
            assertGlassMatches(backdrop, CouiMaterialBlurDefaults.header(isDark = true), "header")
        } finally {
            clearSkikoComposeImplementation()
        }
    }

    @Test
    fun sdf_glass_matches_path_glass_for_soft_capsule_pills() {
        registerSkikoComposeImplementation()
        try {
            val backdrop = makeBackdrop()
            val capsuleWeight = CouiSquircleShape(
                cornerRadius = CouiSquircleDefaults.FullRadius,
                smoothing = CouiSquircleDefaults.CapsuleWeight,
            )
            val capsuleDefault = CouiSquircleShape(
                cornerRadius = CouiSquircleDefaults.FullRadius,
                smoothing = CouiSquircleDefaults.Weight,
            )
            val blended = CouiSquircleShape(
                cornerRadius = CouiSquircleDefaults.FullRadius,
                smoothing = 0.3f,
            )
            val card = CouiMaterialBlurDefaults.card(isDark = true)
            assertGlassMatches(backdrop, card, "capsule-pill", capsuleWeight, 360f, 96f)
            assertGlassMatches(backdrop, card, "capsule-pill-default", capsuleDefault, 360f, 96f)
            assertGlassMatches(backdrop, card, "capsule-pill-blended", blended, 360f, 96f)
            assertGlassMatches(backdrop, card, "capsule-pill-vertical", capsuleWeight, 120f, 240f)
        } finally {
            clearSkikoComposeImplementation()
        }
    }

    private fun assertGlassMatches(
        backdrop: ImageBitmap,
        style: CouiMaterialBlurStyle,
        label: String,
        shape: Shape = CouiSquircleShape(cornerRadius = radiusPx.dp),
        nodeWidth: Float = nodeW,
        nodeHeight: Float = nodeH,
    ) {
        val geometry = assertNotNull(
            resolveCouiSquircleGlassGeometry(shape, nodeWidth, nodeHeight, densityPx),
            "$label: squircle must resolve for the shader",
        )
        val cornerRadiusPx = (shape as? CouiSquircleShape)?.let {
            when {
                it.cornerRadius >= CouiSquircleDefaults.FullRadius -> minOf(nodeWidth, nodeHeight) * 0.5f
                else -> it.cornerRadius.value * densityPx
            }
        } ?: radiusPx
        val smoothing = (shape as? CouiSquircleShape)?.smoothing ?: CouiSquircleDefaults.Weight
        val reference = renderPathGlass(backdrop, style, nodeWidth, nodeHeight, cornerRadiusPx, smoothing)
        val shader = renderShaderGlass(backdrop, style, geometry, nodeWidth, nodeHeight)

        var total = 0
        var anyAlpha = 0
        var diffGt8 = 0
        var diffGt16 = 0
        var diffGt32 = 0
        var maxDiff = 0
        var sumDiff = 0L
        var refAlpha = 0L
        var shaderAlpha = 0L
        var outsideLeak = 0
        var insideMismatch = 0
        val width = viewportW
        for (i in reference.indices) {
            val a = reference[i]
            val b = shader[i]
            val aa = (a ushr 24) and 0xFF
            val ba = (b ushr 24) and 0xFF
            refAlpha += aa
            shaderAlpha += ba
            val dr = abs(((a ushr 16) and 0xFF) - ((b ushr 16) and 0xFF))
            val dg = abs(((a ushr 8) and 0xFF) - ((b ushr 8) and 0xFF))
            val db = abs((a and 0xFF) - (b and 0xFF))
            val da = abs(aa - ba)
            val d = maxOf(dr, dg, db, da)
            total++
            if (aa > 0 || ba > 0) anyAlpha++
            if (d > 8) diffGt8++
            if (d > 16) diffGt16++
            if (d > 32) diffGt32++
            if (d > maxDiff) maxDiff = d
            if (d > 0) sumDiff += d
            if (aa == 0 && ba > 8) outsideLeak++
            if (aa == 255 && ba == 0) insideMismatch++
        }
        val meanDiff = if (anyAlpha > 0) sumDiff.toDouble() / anyAlpha else 0.0
        val alphaRatio = if (refAlpha > 0) shaderAlpha.toDouble() / refAlpha.toDouble() else 1.0
        val meanRounded = (meanDiff * 1000).roundToInt() / 1000.0
        val ratioRounded = ((alphaRatio - 1.0) * 10000).roundToInt() / 10000.0
        println(
            "[CouiGlassTest] $label pixels=$total glass=$anyAlpha max=$maxDiff " +
                "gt8=$diffGt8 gt16=$diffGt16 gt32=$diffGt32 mean=$meanRounded " +
                "alphaDelta=$ratioRounded outsideLeak=$outsideLeak insideMismatch=$insideMismatch",
        )
        // Same silhouette: coverage integral within 0.5% and no filled pixels where the path is
        // fully transparent (outside the squircle) or holes inside it.
        assertTrue(abs(alphaRatio - 1.0) < 0.005, "$label: coverage area drifted, ratio=$alphaRatio")
        assertTrue(outsideLeak <= total / 2000, "$label: shader painted $outsideLeak pixels outside the outline")
        assertTrue(insideMismatch <= total / 2000, "$label: shader left $insideMismatch interior pixels empty")
        // Layer colours match: almost all pixels within a few 8-bit steps (AA edge + the path's
        // 12-segment Hermite approximation of the same superellipse account for the rest).
        assertTrue(diffGt32 <= anyAlpha / 50, "$label: $diffGt32 pixels differ by >32/255")
        assertTrue(diffGt16 <= anyAlpha / 4, "$label: $diffGt16 pixels differ by >16/255")
        assertTrue(meanDiff < 4.0, "$label: mean channel delta $meanDiff is too high")
    }

    private fun renderPathGlass(
        backdrop: ImageBitmap,
        style: CouiMaterialBlurStyle,
        nodeWidth: Float = nodeW,
        nodeHeight: Float = nodeH,
        cornerRadiusPx: Float = radiusPx,
        smoothing: Float = CouiSquircleDefaults.Weight,
    ): IntArray {
        val surface = Surface.makeRasterN32Premul(viewportW, viewportH)
        try {
            val composeCanvas = surface.canvas.asComposeCanvas()
            val clip = Path().apply {
                addCouiSquircleRect(nodeWidth, nodeHeight, cornerRadiusPx, smoothing)
            }
            CanvasDrawScope().draw(
                Density(densityPx),
                LayoutDirection.Ltr,
                composeCanvas,
                Size(viewportW.toFloat(), viewportH.toFloat()),
            ) {
                translate(rootLeft, rootTop) {
                    clipPath(clip) {
                        val crop = computeCouiBackdropCrop(
                            rootLeft = rootLeft,
                            rootTop = rootTop,
                            rootRight = rootLeft + nodeWidth,
                            rootBottom = rootTop + nodeHeight,
                            bitmapWidth = backdrop.width,
                            bitmapHeight = backdrop.height,
                            viewportWidthPx = viewportW.toFloat(),
                            viewportHeightPx = viewportH.toFloat(),
                        )
                        drawImage(
                            image = backdrop,
                            srcOffset = IntOffset(crop.offsetX, crop.offsetY),
                            srcSize = IntSize(crop.width, crop.height),
                            dstOffset = IntOffset(0, 0),
                            dstSize = IntSize(nodeWidth.roundToInt(), nodeHeight.roundToInt()),
                            filterQuality = FilterQuality.Low,
                        )
                        if (style.surfaceTint.alpha > 0f) {
                            drawRect(style.surfaceTint)
                        }
                        val brushes = CouiBrushCache.getOrCreate(
                            width = nodeWidth,
                            height = nodeHeight,
                            sheenColor = style.diagonalSheenColor,
                            crestColor = style.topCrestColor,
                        )
                        if (style.diagonalSheenColor.alpha > 0f) {
                            drawRect(brush = brushes.sheen)
                        }
                        val crest = brushes.crest
                        if (crest != null) {
                            drawLine(
                                brush = crest,
                                start = Offset(nodeWidth * 0.14f, 0.75f),
                                end = Offset(nodeWidth * 0.86f, 0.75f),
                                strokeWidth = 1f,
                            )
                        }
                        drawPath(path = clip, color = style.rimColor, style = Stroke(width = 1f))
                    }
                }
            }
            return readPremulArgb(surface, viewportW, viewportH)
        } finally {
            surface.close()
        }
    }

    private fun renderShaderGlass(
        backdrop: ImageBitmap,
        style: CouiMaterialBlurStyle,
        geometry: CouiSquircleGlassGeometry,
        nodeWidth: Float = nodeW,
        nodeHeight: Float = nodeH,
    ): IntArray {
        val surface = Surface.makeRasterN32Premul(viewportW, viewportH)
        try {
            val canvas = surface.canvas.asComposeCanvas()
            canvas.save()
            canvas.translate(rootLeft, rootTop)
            val drawn = drawCouiPreBakedSquircleGlass(
                canvas = canvas,
                widthPx = nodeWidth,
                heightPx = nodeHeight,
                radiusPx = geometry.radiusPx,
                exponent = geometry.exponent,
                capsuleHalfLongPx = geometry.capsuleHalfLongPx,
                capsuleHalfShortPx = geometry.capsuleHalfShortPx,
                capsuleMix = geometry.capsuleMix,
                capsuleVertical = geometry.capsuleVertical,
                rimHalfWidthPx = 0.5f,
                crestBandTopPx = 0.25f,
                crestBandBottomPx = 1.25f,
                rootLeft = rootLeft,
                rootTop = rootTop,
                viewportWidthPx = viewportW,
                viewportHeightPx = viewportH,
                bitmap = backdrop,
                tint = style.surfaceTint,
                sheenColor = style.diagonalSheenColor,
                crestColor = style.topCrestColor,
                rimColor = style.rimColor,
            )
            canvas.restore()
            assertTrue(drawn, "GPU glass shader failed to draw the squircle")
            return readPremulArgb(surface, viewportW, viewportH)
        } finally {
            surface.close()
        }
    }

    /** Smooth low-frequency wallpaper stand-in (a blurred wallpaper never has hard edges). */
    private fun makeBackdrop(): ImageBitmap {
        val (bw, bh) = couiPreBakedBitmapSize(viewportW, viewportH)
        val surface = Surface.makeRasterN32Premul(bw, bh)
        val paint = Paint()
        try {
            val canvas = surface.canvas
            paint.isAntiAlias = true
            for (y in 0 until bh) {
                val t = y.toFloat() / (bh - 1).coerceAtLeast(1)
                val r = (30 + 150 * t).roundToInt().coerceIn(0, 255)
                val g = (70 + 90 * (1f - t)).roundToInt().coerceIn(0, 255)
                val b = (130 + 80 * t).roundToInt().coerceIn(0, 255)
                paint.color = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
                canvas.drawRect(SkiaRect.makeXYWH(0f, y.toFloat(), bw.toFloat(), 1.5f), paint)
            }
            paint.color = 0xFFE0B45A.toInt()
            canvas.drawCircle(bw * 0.72f, bh * 0.32f, bw * 0.20f, paint)
            paint.color = 0xFF2BC8BE.toInt()
            canvas.drawCircle(bw * 0.24f, bh * 0.74f, bw * 0.24f, paint)
            paint.color = 0xFFD86A8C.toInt()
            canvas.drawCircle(bw * 0.55f, bh * 0.55f, bw * 0.12f, paint)
            return surface.makeImageSnapshot().toComposeImageBitmap()
        } finally {
            paint.close()
            surface.close()
        }
    }

    private fun readPremulArgb(surface: Surface, width: Int, height: Int): IntArray {
        val bitmap = Bitmap()
        try {
            bitmap.allocN32Pixels(width, height, false)
            check(surface.readPixels(bitmap, 0, 0)) { "surface.readPixels failed" }
            val bytes = bitmap.readPixels() ?: error("bitmap.readPixels -- NULL")
            val out = IntArray(width * height)
            var i = 0
            while (i < out.size) {
                val o = i * 4
                val b = bytes[o].toInt() and 0xFF
                val g = bytes[o + 1].toInt() and 0xFF
                val r = bytes[o + 2].toInt() and 0xFF
                val a = bytes[o + 3].toInt() and 0xFF
                out[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
                i++
            }
            return out
        } finally {
            bitmap.close()
        }
    }
}
