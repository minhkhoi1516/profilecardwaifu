@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.coui

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Image
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Shader

/**
 * Single-pass COUI squircle glass.
 *
 * The layer stack matches the path-based `CouiPreBakedBackdropNode` draw exactly:
 * pre-baked blurred wallpaper -> `surfaceTint` -> diagonal sheen -> top crest -> 1dp rim stroke,
 * all clipped to the same `CouiSquircleShape` superellipse outline (exponent from smoothing).
 * Instead of letting Skia rasterize the outline into software A8 masks every frame, the coverage
 * and rim ring are evaluated per pixel from the superellipse SDF inside one RuntimeEffect, so the
 * whole glass surface is a single GPU draw call.
 */
private const val COUI_SQUIRCLE_GLASS_SKSL = """
uniform shader uBackdrop;
uniform shader uSheen;
uniform shader uCrest;
uniform float2 uHalfSize;
uniform float uRadius;
uniform float uExponent;
uniform float2 uRoot;
uniform float2 uBackdropScale;
uniform float4 uTint;
uniform float2 uCrestBand;
uniform float4 uRim;
uniform float uRimHalf;
uniform float uCapsuleHalfLong;
uniform float uCapsuleHalfShort;
uniform float uCapsuleMix;
uniform float uCapsuleVertical;

// Signed distance to the COUI squircle outline, positive inside, in local pixels.
// For q = |p| - half + r, the corner region follows (qx/r)^n + (qy/r)^n = 1 which is the exact
// superellipse the COUI path traces with cubic Hermite segments.
float squircleInsideDistance(float2 c, float2 halfSize, float r, float n) {
    float box = min(halfSize.x - abs(c.x), halfSize.y - abs(c.y));
    if (r <= 0.001) {
        return box;
    }
    float2 q = abs(c) - halfSize + r;
    // Only the rounded corner quadrant needs the superellipse pows. Along straight edges
    // and in the interior the box distance is exact, so skip 4 expensive pows for >95% pixels.
    if (q.x <= 0.0 || q.y <= 0.0) {
        return box;
    }
    float2 a = max(q, float2(0.0)) / r;
    float f = pow(a.x, n) + pow(a.y, n) - 1.0;
    float gx = (q.x > 0.0) ? pow(a.x, n - 1.0) : 0.0;
    float gy = (q.y > 0.0) ? pow(a.y, n - 1.0) : 0.0;
    float g2 = gx * gx + gy * gy;
    if (g2 <= 1e-10) {
        return box;
    }
    return (-f) * r / (n * sqrt(g2));
}

// Signed distance to the ColorOS SoftCapsule outline (same implicit zero-set as
// `SoftCapsule.distance` in CouiSquircle.kt), positive inside, in local pixels.
float softCapsuleInsideDistance(float2 c) {
    float u = (uCapsuleVertical > 0.5) ? c.y : c.x;
    float v = (uCapsuleVertical > 0.5) ? c.x : c.y;
    float r = uCapsuleHalfShort;
    float a = max(uCapsuleHalfLong - r, 0.0);
    float qx = sqrt(u * u + 1.0);
    float qy = sqrt(v * v + 1.0);
    float scale = r * 0.0125;
    float kMax = max(26.6 * scale, 1e-4);
    float xBand = max(70.0 * scale, 1e-3);
    float yBand = max(60.0 * scale, 1e-3);
    float s = qx - a;
    float xHard = max(s, 0.0);
    float xSoft = 0.5 * (s + sqrt(s * s + kMax * kMax));
    float wx = 1.0 - smoothstep(0.0, xBand, abs(s));
    float wy = smoothstep(r - yBand, r, qy);
    float w = clamp(wx * wy, 0.0, 1.0);
    float x = xHard + (xSoft - xHard) * w;
    float capsule = sqrt(x * x + qy * qy) - r;
    float mixValue = uCapsuleMix;
    if (mixValue >= 1.0) {
        return -capsule;
    }
    float cx = abs(u) - a;
    float cy = abs(v);
    float excluded = max(cx, 0.0);
    float excludedY = max(cy, 0.0);
    float outside = sqrt(excluded * excluded + excludedY * excludedY);
    float rounded = outside + min(max(cx, cy), 0.0) - r;
    return -(rounded + (capsule - rounded) * mixValue);
}

half4 main(float2 coord) {
    float2 c = coord - uHalfSize;
    float d = (uCapsuleMix > 0.0)
        ? softCapsuleInsideDistance(c)
        : squircleInsideDistance(c, uHalfSize, uRadius, uExponent);
    float cov = clamp(d + 0.5, 0.0, 1.0);
    float outer = clamp(d + uRimHalf + 0.5, 0.0, 1.0);
    float inner = clamp(d - uRimHalf + 0.5, 0.0, 1.0);
    float ring = max(outer - inner, 0.0);
    if (cov <= 0.0 && ring <= 0.0) {
        return half4(0.0);
    }

    // Shader children (bitmap + gradients) evaluate to PREMULTIPLIED colors, so every layer is
    // composited with src-over exactly like the path stack.
    float2 uv = (coord + uRoot) * uBackdropScale;
    half4 backdrop = uBackdrop.eval(uv);
    float3 col = mix(float3(backdrop.rgb), uTint.rgb, uTint.a);

    half4 sheen = uSheen.eval(coord);
    col = float3(sheen.rgb) + col * (1.0 - float(sheen.a));

    // The specular crest is a ~1dp line at the top edge: avoid sampling its gradient
    // shader on every other pixel of a large glass surface.
    float band = clamp(coord.y - uCrestBand.x + 0.5, 0.0, 1.0)
        * clamp(uCrestBand.y - coord.y + 0.5, 0.0, 1.0);
    if (band > 0.0) {
        half4 crest = uCrest.eval(coord);
        float crestA = float(crest.a) * band;
        col = float3(crest.rgb) * band + col * (1.0 - crestA);
    }

    float fillA = cov;
    float3 fillCol = col * cov;
    // The path glass draws the rim inside `clipPath`, so only the inner half of the 1dp stroke
    // survives; multiply by the clip coverage to keep the exact same rim thickness.
    float rimA = uRim.a * ring * cov;
    float3 outRgb = fillCol * (1.0 - rimA) + uRim.rgb * rimA;
    float outA = fillA * (1.0 - rimA) + rimA;
    return half4(half3(outRgb), half(outA));
}
"""

private object CouiSquircleGlassShader {
    private val effect: RuntimeEffect? = runCatching { RuntimeEffect.makeForShader(COUI_SQUIRCLE_GLASS_SKSL) }
        .onFailure { println("[CouiGlass] shader compile failed: ${it.message}") }
        .getOrNull()
    private val builder: RuntimeShaderBuilder? = effect?.let {
        runCatching { RuntimeShaderBuilder(it) }.getOrNull()
    }
    private val paint = Paint().apply { isAntiAlias = false }

    private var failed = false

    private var backdropBitmap: ImageBitmap? = null
    private var backdropImage: Image? = null
    private var backdropShader: Shader? = null

    private data class GradientKey(
        val widthPx: Float,
        val heightPx: Float,
        val sheenArgb: Long,
        val crestArgb: Long,
    )

    private class GradientPair(val sheen: Shader, val crest: Shader)

    private val gradientCache = LinkedHashMap<GradientKey, GradientPair>()

    private fun gradientShader(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        colors: List<Color>,
        positions: FloatArray,
    ): Shader? {
        val stops = colors.map { Color4f(it.red, it.green, it.blue, it.alpha) }.toTypedArray()
        return runCatching {
            Shader.makeLinearGradient(
                x0,
                y0,
                x1,
                y1,
                Gradient(
                    colors = Gradient.Colors(
                        colors = stops,
                        positions = positions,
                        tileMode = FilterTileMode.CLAMP,
                    ),
                ),
            )
        }.onFailure { println("[CouiGlass] gradient failed: ${it.message}") }.getOrNull()
    }

    private fun gradients(widthPx: Float, heightPx: Float, sheenColor: Color, crestColor: Color): GradientPair? {
        val key = GradientKey(widthPx, heightPx, sheenColor.value.toLong(), crestColor.value.toLong())
        gradientCache[key]?.let {
            gradientCache.remove(key)
            gradientCache[key] = it
            return it
        }
        // Same stops as `CouiBrushCache` used by the path-based glass.
        val sheen = gradientShader(
            x0 = 0f,
            y0 = 0f,
            x1 = widthPx * 0.65f,
            y1 = heightPx,
            colors = listOf(
                sheenColor,
                sheenColor.copy(alpha = sheenColor.alpha * 0.25f),
                Color.Transparent,
            ),
            positions = floatArrayOf(0.0f, 0.38f, 0.66f),
        ) ?: return null
        val crest = gradientShader(
            x0 = widthPx * 0.14f,
            y0 = 0f,
            x1 = widthPx * 0.86f,
            y1 = 0f,
            colors = listOf(
                Color.Transparent,
                crestColor.copy(alpha = crestColor.alpha * 0.45f),
                crestColor,
                crestColor.copy(alpha = crestColor.alpha * 0.45f),
                Color.Transparent,
            ),
            positions = floatArrayOf(0.0f, 0.30f, 0.50f, 0.70f, 1.0f),
        )
        if (crest == null) {
            sheen.close()
            return null
        }
        val pair = GradientPair(sheen = sheen, crest = crest)
        if (gradientCache.size >= 8) {
            // Kotlin/Wasm map entries reject access after their backing map changes, so copy
            // key/value out before evicting the oldest gradient pair.
            val oldest = gradientCache.entries.firstOrNull()?.let { it.key to it.value }
            if (oldest != null) {
                gradientCache.remove(oldest.first)
                oldest.second.sheen.close()
                oldest.second.crest.close()
            }
        }
        gradientCache[key] = pair
        return pair
    }

    private fun ensureBackdrop(bitmap: ImageBitmap): Shader? {
        if (backdropBitmap === bitmap && backdropShader != null) return backdropShader
        paint.shader = null
        backdropShader?.close()
        backdropShader = null
        backdropImage?.close()
        backdropImage = null
        backdropBitmap = null
        val image = runCatching { Image.makeFromBitmap(bitmap.asSkiaBitmap()) }.getOrNull() ?: return null
        val shader = runCatching {
            image.makeShader(
                FilterTileMode.CLAMP,
                FilterTileMode.CLAMP,
                SamplingMode.LINEAR,
                Matrix33.makeTranslate(0f, 0f),
            )
        }.getOrNull()
        if (shader == null) {
            image.close()
            return null
        }
        backdropBitmap = bitmap
        backdropImage = image
        backdropShader = shader
        return shader
    }

    fun draw(
        canvas: Canvas,
        widthPx: Float,
        heightPx: Float,
        radiusPx: Float,
        exponent: Float,
        capsuleHalfLongPx: Float,
        capsuleHalfShortPx: Float,
        capsuleMix: Float,
        capsuleVertical: Boolean,
        rimHalfWidthPx: Float,
        crestBandTopPx: Float,
        crestBandBottomPx: Float,
        rootLeft: Float,
        rootTop: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        bitmap: ImageBitmap,
        tint: Color,
        sheenColor: Color,
        crestColor: Color,
        rimColor: Color,
    ): Boolean {
        if (failed) return false
        val builder = builder ?: return false
        val bitmapWidth = bitmap.width
        val bitmapHeight = bitmap.height
        if (bitmapWidth <= 0 || bitmapHeight <= 0 || viewportWidthPx <= 0 || viewportHeightPx <= 0) return false
        val backdrop = ensureBackdrop(bitmap) ?: return false
        val gradients = gradients(widthPx, heightPx, sheenColor, crestColor) ?: return false
        return try {
            builder.child("uBackdrop", backdrop)
            builder.child("uSheen", gradients.sheen)
            builder.child("uCrest", gradients.crest)
            builder.uniform("uHalfSize", widthPx * 0.5f, heightPx * 0.5f)
            builder.uniform("uRadius", radiusPx)
            builder.uniform("uExponent", exponent)
            builder.uniform("uCapsuleHalfLong", capsuleHalfLongPx)
            builder.uniform("uCapsuleHalfShort", capsuleHalfShortPx)
            builder.uniform("uCapsuleMix", capsuleMix)
            builder.uniform("uCapsuleVertical", if (capsuleVertical) 1f else 0f)
            builder.uniform("uRoot", rootLeft, rootTop)
            builder.uniform(
                "uBackdropScale",
                bitmapWidth.toFloat() / viewportWidthPx,
                bitmapHeight.toFloat() / viewportHeightPx,
            )
            builder.uniform("uTint", tint.red, tint.green, tint.blue, tint.alpha)
            builder.uniform("uCrestBand", crestBandTopPx, crestBandBottomPx)
            builder.uniform("uRim", rimColor.red, rimColor.green, rimColor.blue, rimColor.alpha)
            builder.uniform("uRimHalf", rimHalfWidthPx)
            val shader = builder.makeShader()
            try {
                paint.shader = shader
                canvas.skiaCanvas.drawRect(SkiaRect.makeWH(widthPx, heightPx), paint)
            } finally {
                paint.shader = null
                shader.close()
            }
            true
        } catch (t: Throwable) {
            failed = true
            println("[CouiGlass] draw failed: ${t.message}")
            false
        }
    }
}

internal actual fun drawCouiPreBakedSquircleGlass(
    canvas: Canvas,
    widthPx: Float,
    heightPx: Float,
    radiusPx: Float,
    exponent: Float,
    capsuleHalfLongPx: Float,
    capsuleHalfShortPx: Float,
    capsuleMix: Float,
    capsuleVertical: Boolean,
    rimHalfWidthPx: Float,
    crestBandTopPx: Float,
    crestBandBottomPx: Float,
    rootLeft: Float,
    rootTop: Float,
    viewportWidthPx: Int,
    viewportHeightPx: Int,
    bitmap: ImageBitmap,
    tint: Color,
    sheenColor: Color,
    crestColor: Color,
    rimColor: Color,
): Boolean = CouiSquircleGlassShader.draw(
    canvas = canvas,
    widthPx = widthPx,
    heightPx = heightPx,
    radiusPx = radiusPx,
    exponent = exponent,
    capsuleHalfLongPx = capsuleHalfLongPx,
    capsuleHalfShortPx = capsuleHalfShortPx,
    capsuleMix = capsuleMix,
    capsuleVertical = capsuleVertical,
    rimHalfWidthPx = rimHalfWidthPx,
    crestBandTopPx = crestBandTopPx,
    crestBandBottomPx = crestBandBottomPx,
    rootLeft = rootLeft,
    rootTop = rootTop,
    viewportWidthPx = viewportWidthPx,
    viewportHeightPx = viewportHeightPx,
    bitmap = bitmap,
    tint = tint,
    sheenColor = sheenColor,
    crestColor = crestColor,
    rimColor = rimColor,
)
