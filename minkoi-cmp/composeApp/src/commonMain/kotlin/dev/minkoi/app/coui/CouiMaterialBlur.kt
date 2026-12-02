// Ported from suqi8/coui (coui-blur/MaterialBlur.kt) running natively on io.github.kyant0:backdrop (Skiko)
package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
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
    /** Dark-scheme overlay (`OplusBlurParam.BLUR_BLEND_MODE_OVERLAY`, mode 2). */
    Overlay,

    /** Light-scheme color dodge (`OplusBlurParam.BLUR_BLEND_MODE_COLORDODGE`, mode 3). */
    ColorDodge,

    /** Luminosity mix then overlay (`OplusBlurParam.BLUR_BLEND_MODE_GLOW_OVERLAY`, mode 4). */
    GlowOverlay,

    /** Luminosity mix then color dodge (`OplusBlurParam.BLUR_BLEND_MODE_GLOW_COLORDODGE`, mode 5). */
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
)

/**
 * Exact ColorOS 17 / COUI 17 material blur presets (`MaterialBlurDefaults`)
 * with smart Light / Dark scheme selection.
 */
object CouiMaterialBlurDefaults {
    private const val KAWASE_MAX_PASSES = 4
    private const val KAWASE_PASS_VARIANCE = 0.8f
    private const val BLUR_RADIUS_TO_SIGMA = 0.45f
    private const val MAX_BLUR_DP = 150f

    /** Main frosted studio card — crisp COUI frosted glass tuned for anime wallpaper backdrops. */
    fun studioCard(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) StudioCardDark else StudioCardLight

    /** Elevated inner card (Now Playing / Quote panel). */
    fun innerPanel(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) InnerPanelDark else InnerPanelLight

    /** COUI 17 `RoundFrameLayout` popup blur (`160px`, GlowOverlay). */
    fun popup(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) PopupDark else PopupLight

    /** COUI 17 `COUIAlertDialogBuilder` dialog blur (`200px`). */
    fun dialog(isDark: Boolean): CouiMaterialBlurStyle = if (isDark) DialogDark else DialogLight

    private val StudioCardLight = CouiMaterialBlurStyle(
        blurRadiusPx = 112f,
        mixColor = Color(0x52FFFFFF),
        blendColor = Color(0x1EE2E4EC),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x36FFFFFF),
        rimColor = Color(0xCCFFFFFF),
    )

    private val StudioCardDark = CouiMaterialBlurStyle(
        blurRadiusPx = 112f,
        mixColor = Color(0x42141824),
        blendColor = Color(0x56161B2A),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x380D101A),
        rimColor = Color(0x42FFFFFF),
    )

    private val InnerPanelLight = CouiMaterialBlurStyle(
        blurRadiusPx = 96f,
        mixColor = Color(0xA6FFFFFF),
        blendColor = Color(0x28F0F0F5),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x5CFFFFFF),
        rimColor = Color(0xB8FFFFFF),
    )

    private val InnerPanelDark = CouiMaterialBlurStyle(
        blurRadiusPx = 96f,
        mixColor = Color(0x64242836),
        blendColor = Color(0x7E181C26),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x40FFFFFF).copy(alpha = 0.08f),
        rimColor = Color(0x2BFFFFFF),
    )

    private val PopupLight = CouiMaterialBlurStyle(
        blurRadiusPx = 160f,
        mixColor = Color(0x99CDCDCD),
        blendColor = Color(0xBFEEEEEE),
        blendMode = CouiMaterialBlendMode.GlowOverlay,
        surfaceTint = Color(0x45FFFFFF),
        rimColor = Color(0xCCFFFFFF),
    )

    private val PopupDark = CouiMaterialBlurStyle(
        blurRadiusPx = 160f,
        mixColor = Color(0x99262626),
        blendColor = Color(0x99262626),
        blendMode = CouiMaterialBlendMode.GlowOverlay,
        surfaceTint = Color(0x45161820),
        rimColor = Color(0x2BFFFFFF),
    )

    private val DialogLight = CouiMaterialBlurStyle(
        blurRadiusPx = 200f,
        mixColor = Color(0xDC909090),
        blendColor = Color(0x509F9F9F),
        blendMode = CouiMaterialBlendMode.ColorDodge,
        surfaceTint = Color(0x40FFFFFF),
        rimColor = Color(0xCCFFFFFF),
    )

    private val DialogDark = CouiMaterialBlurStyle(
        blurRadiusPx = 200f,
        mixColor = Color(0x8C777777),
        blendColor = Color(0xB2292929),
        blendMode = CouiMaterialBlendMode.Overlay,
        surfaceTint = Color(0x4814161E),
        rimColor = Color(0x2EFFFFFF),
    )

    /** Exact ColorOS 17 Kawase-to-Gaussian radius conversion (`couiMaterialBlurRadius`). */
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

/**
 * Applies the authentic ColorOS 17 / COUI 17 material blur shader (`libhwui.so` Kawase +
 * `overlay` / `colorDodge` / `luminosity`) onto the shared `io.github.kyant0:backdrop` layer,
 * clipped cleanly to a COUI [CouiSquircleShape] with a delicate specular rim stroke.
 */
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
