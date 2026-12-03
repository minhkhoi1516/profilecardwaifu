// Ported from suqi8/coui (coui-blur/MaterialBlur.kt) running natively on io.github.kyant0:backdrop (Skiko)
// Tuned 1-to-1 to MINKOI 5.5 Warm Editorial Alabaster Light & Obsidian Aether Dark glass lighting (`v5-aether.css`)
package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.runtimeShaderEffect
import kotlin.math.ceil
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
 * - Light mode: Warm Editorial Alabaster (`#F5F2EA` 74% — never harsh clinical white!)
 * - Dark mode: Obsidian Aether Glass (`#191C23` 68% + top specular crest shimmer + soft diagonal sheen)
 */
object CouiMaterialBlurDefaults {
    private const val KAWASE_MAX_PASSES = 4
    private const val KAWASE_PASS_VARIANCE = 0.8f
    private const val BLUR_RADIUS_TO_SIGMA = 0.45f
    private const val MAX_BLUR_DP = 150f

    fun studioCard(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) StudioCardDark else StudioCardLight
    fun innerPanel(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) InnerPanelDark else InnerPanelLight
    fun popup(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) PopupDark else PopupLight
    fun dialog(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) DialogDark else DialogLight

    private val StudioCardLight = CouiMaterialBlurStyle(
        blurRadiusPx = 128f,
        mixColor = Color(0xB8F5F2EA),         // Warm editorial alabaster veil
        blendColor = Color(0x18EBE6DA),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xB8F5F2EA),      // ~72% warm alabaster paper-glass
        rimColor = Color(0x2832302B),         // subtle warm border
        topCrestColor = Color(0xD9FFFFFF),    // crisp alabaster top specular rim
        diagonalSheenColor = Color(0x40FFFFFF),
    )

    private val StudioCardDark = CouiMaterialBlurStyle(
        blurRadiusPx = 128f,
        mixColor = Color(0x52191C23),
        blendColor = Color(0x5E14171F),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x9E191C23),      // obsidian aether glass
        rimColor = Color(0x24FFFFFF),         // 14% crisp edge
        topCrestColor = Color(0x66FFFFFF),    // centered top specular crest
        diagonalSheenColor = Color(0x11FFFFFF),
    )

    private val InnerPanelLight = CouiMaterialBlurStyle(
        blurRadiusPx = 96f,
        mixColor = Color(0xBFFAF7F0),
        blendColor = Color(0x18F2EFE6),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xB5FAF7F0),
        rimColor = Color(0x2432302B),
        topCrestColor = Color(0xC8FFFFFF),
    )

    private val InnerPanelDark = CouiMaterialBlurStyle(
        blurRadiusPx = 96f,
        mixColor = Color(0x5A232730),
        blendColor = Color(0x70191C24),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x99232730),
        rimColor = Color(0x22FFFFFF),
        topCrestColor = Color(0x38FFFFFF),
    )

    private val PopupLight = CouiMaterialBlurStyle(
        blurRadiusPx = 152f,
        mixColor = Color(0xB8F8F5ED),
        blendColor = Color(0x2EECE8DF),
        blendMode = CouiMaterialBlendMode.GlowOverlay,
        surfaceTint = Color(0xC8F8F5ED),
        rimColor = Color(0x3032302B),
        topCrestColor = Color(0xD6FFFFFF),
        diagonalSheenColor = Color(0x36FFFFFF),
    )

    private val PopupDark = CouiMaterialBlurStyle(
        blurRadiusPx = 152f,
        mixColor = Color(0x7020242C),
        blendColor = Color(0x6E181B24),
        blendMode = CouiMaterialBlendMode.GlowOverlay,
        surfaceTint = Color(0xB81E222C),
        rimColor = Color(0x30FFFFFF),
        topCrestColor = Color(0x5AFFFFFF),
        diagonalSheenColor = Color(0x14FFFFFF),
    )

    private val DialogLight = CouiMaterialBlurStyle(
        blurRadiusPx = 172f,
        mixColor = Color(0xC2F8F5ED),
        blendColor = Color(0x28ECE8DF),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0xCCF8F5ED),
        rimColor = Color(0x2E32302B),
        topCrestColor = Color(0xDEFFFFFF),
        diagonalSheenColor = Color(0x38FFFFFF),
    )

    private val DialogDark = CouiMaterialBlurStyle(
        blurRadiusPx = 172f,
        mixColor = Color(0x681F232C),
        blendColor = Color(0x72161922),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0xB51C2029),
        rimColor = Color(0x30FFFFFF),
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

fun Modifier.couiMaterialBlur(
    backdrop: Backdrop,
    style: CouiMaterialBlurStyle,
    shape: Shape,
    cornerRadius: Dp = 26.dp,
    squircleWeight: Float = CouiSquircleDefaults.Weight,
    fraction: Float = 1f,
): Modifier = this.drawBackdrop(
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
        // Subtle 155deg diagonal Aether glass sheen (`--aether-sheen`)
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
        // Subtle centered top specular crest line (`v5-aether.css:198-210`)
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
        if (style.rimColor.alpha > 0f) {
            val rimPath = androidx.compose.ui.graphics.Path().apply {
                addCouiSquircleRect(size.width, size.height, cornerRadius.toPx(), squircleWeight)
            }
            drawPath(
                path = rimPath,
                color = style.rimColor,
                style = Stroke(width = 1.dp.toPx()),
            )
        }
    },
)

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
