// Ported from suqi8/coui (coui-blur/MaterialBlur.kt) running natively on io.github.kyant0:backdrop (Skiko)
// Tuned 1-to-1 to MINKOI 5.5 Warm Editorial Alabaster Light & Obsidian Aether Dark glass lighting (`css/materials.css`)
package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class CouiMaterialBlendMode {
    Overlay,
    ColorDodge,
    GlowOverlay,
    GlowColorDodge,
}

@Immutable
data class CouiMaterialBlurStyle(
    val blurRadiusPx: Float,
    val mixColor: Color,
    val blendColor: Color,
    val blendMode: CouiMaterialBlendMode,
    val surfaceTint: Color,
    val rimColor: Color,
    val topCrestColor: Color = Color.Transparent,
    val diagonalSheenColor: Color = Color.Transparent,
)

/**
 * Exact ColorOS 17 / COUI 17 material blur presets harmonized with MINKOI 5.5:
 * - Light mode: Warm Editorial Alabaster (`#F5F2EA` 74% — never harsh clinical white)
 * - Dark mode: Obsidian Aether Glass (`#191C23` 68% + top specular crest shimmer + soft diagonal sheen)
 */
object CouiMaterialBlurDefaults {
    private const val KAWASE_MAX_PASSES = 4
    private const val KAWASE_PASS_VARIANCE = 0.8f
    private const val BLUR_RADIUS_TO_SIGMA = 0.45f
    private const val MAX_BLUR_DP = 150f

    fun header(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) HeaderDark else HeaderLight
    fun card(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) CardDark else CardLight
    fun dialog(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) DialogDark else DialogLight

    private val HeaderLight = CouiMaterialBlurStyle(
        blurRadiusPx = 104f,
        mixColor = Color(0xB8F5F2EA),
        blendColor = Color(0x16EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xC2F5F2EA),
        rimColor = Color(0x2132302B),
        topCrestColor = Color(0xD0FFFFFF),
        diagonalSheenColor = Color(0x2EFFFFFF),
    )

    private val HeaderDark = CouiMaterialBlurStyle(
        blurRadiusPx = 104f,
        mixColor = Color(0x52191C23),
        blendColor = Color(0x5C14171F),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0xB8191C23),
        rimColor = Color(0x1FFFFFFF),
        topCrestColor = Color(0x54FFFFFF),
        diagonalSheenColor = Color(0x0EFFFFFF),
    )

    private val CardLight = CouiMaterialBlurStyle(
        blurRadiusPx = 128f,
        mixColor = Color(0xB8F5F2EA),         // Warm editorial alabaster veil
        blendColor = Color(0x18EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xBDF5F2EA),      // ~74% warm alabaster paper-glass
        rimColor = Color(0x2132302B),         // --color-border
        topCrestColor = Color(0xD9FFFFFF),    // crisp alabaster top specular rim
        diagonalSheenColor = Color(0x40FFFFFF),
    )

    private val CardDark = CouiMaterialBlurStyle(
        blurRadiusPx = 128f,
        mixColor = Color(0x52191C23),
        blendColor = Color(0x5E14171F),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0xAD191C23),      // obsidian aether glass (68%)
        rimColor = Color(0x1FFFFFFF),         // --color-border (12%)
        topCrestColor = Color(0x66FFFFFF),    // centered top specular crest
        diagonalSheenColor = Color(0x11FFFFFF),
    )

    private val DialogLight = CouiMaterialBlurStyle(
        blurRadiusPx = 172f,
        mixColor = Color(0xC4F8F5ED),
        blendColor = Color(0x28ECE8DF),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xD4F8F5ED),
        rimColor = Color(0x2E32302B),
        topCrestColor = Color(0xDEFFFFFF),
        diagonalSheenColor = Color(0x38FFFFFF),
    )

    private val DialogDark = CouiMaterialBlurStyle(
        blurRadiusPx = 172f,
        mixColor = Color(0x681F232C),
        blendColor = Color(0x72161922),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0xC21C2029),
        rimColor = Color(0x2EFFFFFF),
        topCrestColor = Color(0x5EFFFFFF),
        diagonalSheenColor = Color(0x14FFFFFF),
    )

    fun kawaseToBlurRadiusPx(radiusPx: Float, density: Float): Float {
        if (radiusPx <= 0f) return 0f
        val tmpRadius = radiusPx / 2f
        val passes = ceil(tmpRadius).toInt().coerceIn(1, KAWASE_MAX_PASSES)
        val step = tmpRadius / passes
        var offsetSquares = 1f
        for (i in 1 until passes) offsetSquares += (i * i).toFloat()
        val sigma = step * sqrt(KAWASE_PASS_VARIANCE * offsetSquares)
        return (sigma / BLUR_RADIUS_TO_SIGMA).coerceIn(0f, MAX_BLUR_DP * density)
    }
}

internal class CouiGeometryCache<V>(private val maxEntries: Int = 16) {
    class Entry<V>(
        val width: Float,
        val height: Float,
        val radiusPx: Float,
        val smoothing: Float,
        val value: V,
    ) {
        fun matches(w: Float, h: Float, r: Float, s: Float): Boolean =
            width == w && height == h && radiusPx == r && smoothing == s
    }

    private val entries = ArrayList<Entry<V>>(maxEntries)

    inline fun getOrCreate(
        width: Float,
        height: Float,
        radiusPx: Float,
        smoothing: Float,
        build: () -> V,
    ): Entry<V> {
        for (i in entries.lastIndex downTo 0) {
            val candidate = entries[i]
            if (candidate.matches(width, height, radiusPx, smoothing)) {
                if (i != entries.lastIndex) {
                    entries.removeAt(i)
                    entries.add(candidate)
                }
                return candidate
            }
        }
        val created = Entry(
            width = width,
            height = height,
            radiusPx = radiusPx,
            smoothing = smoothing,
            value = build(),
        )
        if (entries.size >= maxEntries) {
            entries.removeAt(0)
        }
        entries.add(created)
        return created
    }
}

private object CouiRimPathCache {
    private val cache = CouiGeometryCache<Path>(maxEntries = 16)

    fun getOrCreate(width: Float, height: Float, radiusPx: Float, smoothing: Float): CouiGeometryCache.Entry<Path> =
        cache.getOrCreate(width, height, radiusPx, smoothing) {
            Path().apply { addCouiSquircleRect(width, height, radiusPx, smoothing) }
        }
}

fun Modifier.couiMaterialBlur(
    backdrop: Backdrop,
    style: CouiMaterialBlurStyle,
    shape: Shape,
    cornerRadius: Dp = (shape as? CouiSquircleShape)?.cornerRadius ?: 26.dp,
    smoothing: Float = (shape as? CouiSquircleShape)?.smoothing ?: CouiSquircleDefaults.Weight,
    fraction: Float = 1f,
): Modifier {
    var lastRimEntry: CouiGeometryCache.Entry<Path>? = null
    return this.drawBackdrop(
        backdrop = backdrop,
        shape = { shape },
        effects = {
            val strength = fraction.coerceIn(0f, 1f)
            val couiRadiusPx = (style.blurRadiusPx * strength).roundToInt().toFloat()
            val radiusPx = CouiMaterialBlurDefaults.kawaseToBlurRadiusPx(couiRadiusPx, density)
            if (radiusPx > 0f) {
                blur(radiusPx)
            }
            runtimeShaderEffect(
                key = "COUIMaterialBlend",
                shaderString = COUI_MATERIAL_BLEND_SHADER,
                uniformShaderName = "child",
            ) {
                val mix = style.mixColor
                val blend = style.blendColor
                setFloatUniform("uMixColor", mix.red, mix.green, mix.blue, mix.alpha * strength)
                setFloatUniform("uBlendColor", blend.red, blend.green, blend.blue, blend.alpha * strength)
                val dodge = style.blendMode == CouiMaterialBlendMode.ColorDodge ||
                    style.blendMode == CouiMaterialBlendMode.GlowColorDodge
                val glow = style.blendMode == CouiMaterialBlendMode.GlowOverlay ||
                    style.blendMode == CouiMaterialBlendMode.GlowColorDodge
                setFloatUniform("uColorDodge", if (dodge) 1f else 0f)
                setFloatUniform("uLuminosity", if (glow) 1f else 0f)
            }
        },
        onDrawSurface = {
            if (style.surfaceTint.alpha > 0f) {
                drawRect(style.surfaceTint)
            }
            // Subtle 155deg diagonal Aether glass sheen
            if (style.diagonalSheenColor.alpha > 0f) {
                drawRect(
                    brush = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.0f to style.diagonalSheenColor,
                            0.38f to style.diagonalSheenColor.copy(alpha = style.diagonalSheenColor.alpha * 0.25f),
                            0.66f to Color.Transparent,
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.65f, size.height),
                    ),
                )
            }
            // Subtle centered top specular crest line
            if (style.topCrestColor.alpha > 0f && size.width > 120f) {
                val left = size.width * 0.14f
                val right = size.width * 0.86f
                drawLine(
                    brush = Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.30f to style.topCrestColor.copy(alpha = style.topCrestColor.alpha * 0.45f),
                            0.50f to style.topCrestColor,
                            0.70f to style.topCrestColor.copy(alpha = style.topCrestColor.alpha * 0.45f),
                            1.0f to Color.Transparent,
                        ),
                        startX = left,
                        endX = right,
                    ),
                    start = Offset(left, 0.75.dp.toPx()),
                    end = Offset(right, 0.75.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            if (style.rimColor.alpha > 0f && size.width > 0f && size.height > 0f) {
                val resolvedRadiusPx = when {
                    cornerRadius == Dp.Unspecified -> 0f
                    cornerRadius >= CouiSquircleDefaults.FullRadius -> min(size.width, size.height) * 0.5f
                    else -> cornerRadius.toPx().let { if (it.isFinite()) it.coerceAtLeast(0f) else 0f }
                }
                val entry = lastRimEntry?.takeIf {
                    it.matches(size.width, size.height, resolvedRadiusPx, smoothing)
                } ?: CouiRimPathCache.getOrCreate(size.width, size.height, resolvedRadiusPx, smoothing).also {
                    lastRimEntry = it
                }
                drawPath(
                    path = entry.value,
                    color = style.rimColor,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        },
    )
}

/** Exact ColorOS 17 `libhwui.so` material blend shader from `suqi8/coui/coui-blur/MaterialBlur.kt`. */
private const val COUI_MATERIAL_BLEND_SHADER = """
uniform shader child;
uniform float4 uMixColor;
uniform float4 uBlendColor;
uniform float uColorDodge;
uniform float uLuminosity;

float overlay(float s, float d) {
    return (d < 0.5) ? 2.0 * s * d : 1.0 - 2.0 * (1.0 - s) * (1.0 - d);
}

float3 overlay(float3 s, float3 d) {
    return float3(overlay(s.x, d.x), overlay(s.y, d.y), overlay(s.z, d.z));
}

float colorDodge(float s, float d) {
    return d / max(1.0 - s, 1e-4);
}

float3 colorDodge(float3 s, float3 d) {
    return float3(colorDodge(s.x, d.x), colorDodge(s.y, d.y), colorDodge(s.z, d.z));
}

float3 luminosity(float3 s, float3 d) {
    float dLum = dot(d, float3(0.3, 0.59, 0.11));
    float sLum = dot(s, float3(0.3, 0.59, 0.11));
    float3 c = d + (sLum - dLum);
    float minC = min(min(c.x, c.y), c.z);
    float maxC = max(max(c.x, c.y), c.z);
    if (minC < 0.0) {
        return sLum + ((c - sLum) * sLum) / (sLum - minC);
    } else if (maxC > 1.0) {
        return sLum + ((c - sLum) * (1.0 - sLum)) / (maxC - sLum);
    }
    return c;
}

half4 main(float2 coord) {
    half4 src = child.eval(coord);
    float a = float(src.a);
    if (a <= 0.0) {
        return src;
    }
    float3 inColor = float3(src.rgb) / a;
    float3 mixed = uLuminosity > 0.5 ? luminosity(uMixColor.rgb, inColor) : uMixColor.rgb;
    inColor = mix(inColor, mixed, uMixColor.a);
    float3 blendColor = uColorDodge > 0.5
        ? colorDodge(uBlendColor.rgb, inColor)
        : overlay(uBlendColor.rgb, inColor);
    inColor = mix(inColor, blendColor, uBlendColor.a);
    return half4(half3(clamp(inColor, 0.0, 1.0) * a), half(a));
}
"""
