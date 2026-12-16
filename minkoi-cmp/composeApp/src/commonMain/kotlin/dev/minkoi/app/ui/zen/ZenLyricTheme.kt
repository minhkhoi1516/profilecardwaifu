package dev.minkoi.app.ui.zen

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt

@Immutable
data class WallpaperInkSample(
    val preferDarkInk: Boolean,
    val lightP10Contrast: Float,
    val darkP10Contrast: Float,
    val avgLuminance: Float,
    val stdDev: Float,
    val sceneTint: Color? = null,
) {
    companion object {
        val DefaultDarkScene = WallpaperInkSample(
            preferDarkInk = false,
            lightP10Contrast = 12.0f,
            darkP10Contrast = 1.8f,
            avgLuminance = 0.14f,
            stdDev = 0.12f,
        )
    }
}

private val LIGHT_INK_LUM: Double = srgbRelativeLuminance(0xFA, 0xFB, 0xFF)
private val DARK_INK_LUM: Double = srgbRelativeLuminance(0x15, 0x19, 0x24)

private fun linearizeSrgbChannel(channel255: Int): Double {
    val c = (channel255.coerceIn(0, 255)) / 255.0
    return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
}

private fun srgbRelativeLuminance(r: Int, g: Int, b: Int): Double =
    0.2126 * linearizeSrgbChannel(r) +
        0.7152 * linearizeSrgbChannel(g) +
        0.0722 * linearizeSrgbChannel(b)

private fun srgbRelativeLuminance(color: Color): Double =
    srgbRelativeLuminance(
        r = (color.red * 255f + 0.5f).toInt(),
        g = (color.green * 255f + 0.5f).toInt(),
        b = (color.blue * 255f + 0.5f).toInt(),
    )

private fun wcagContrast(l1: Double, l2: Double): Double {
    val lighter = if (l1 >= l2) l1 else l2
    val darker = if (l1 >= l2) l2 else l1
    return (lighter + 0.05) / (darker + 0.05)
}

/**
 * Pure Kotlin WCAG 2.1 10th-percentile wallpaper contrast scorer mirroring `js/lyrics/zen-ink.js:34-46`.
 */
fun scoreWallpaperInkSample(argbPixels: IntArray): WallpaperInkSample {
    val n = argbPixels.size
    if (n == 0) return WallpaperInkSample.DefaultDarkScene

    val luminances = DoubleArray(n)
    val lightRatios = DoubleArray(n)
    val darkRatios = DoubleArray(n)

    var lumSum = 0.0
    var lightPassCount = 0
    var darkPassCount = 0
    var tintWeight = 0f
    var tintRed = 0f
    var tintGreen = 0f
    var tintBlue = 0f

    for (i in 0 until n) {
        val argb = argbPixels[i]
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        val chroma = (maxOf(r, g, b) - minOf(r, g, b)) / 255f
        val weight = chroma * chroma
        tintWeight += weight
        tintRed += r * weight
        tintGreen += g * weight
        tintBlue += b * weight
        val lum = srgbRelativeLuminance(r, g, b)
        luminances[i] = lum
        lumSum += lum

        val lr = wcagContrast(LIGHT_INK_LUM, lum)
        val dr = wcagContrast(DARK_INK_LUM, lum)
        lightRatios[i] = lr
        darkRatios[i] = dr
        if (lr >= 4.5) lightPassCount++
        if (dr >= 4.5) darkPassCount++
    }

    val avgLum = lumSum / n.toDouble()
    var varianceSum = 0.0
    for (i in 0 until n) {
        val diff = luminances[i] - avgLum
        varianceSum += diff * diff
    }
    val stdDev = sqrt((varianceSum / n.toDouble()).coerceAtLeast(0.0)).toFloat()

    lightRatios.sort()
    darkRatios.sort()
    val p10Idx = floor(n * 0.10).toInt().coerceIn(0, n - 1)
    val lightP10 = lightRatios[p10Idx].toFloat()
    val darkP10 = darkRatios[p10Idx].toFloat()

    val lightPass = lightPassCount.toFloat() / n.toFloat()
    val darkPass = darkPassCount.toFloat() / n.toFloat()
    val preferDarkInk = (darkPass > lightPass + 0.06f) ||
        (abs(darkPass - lightPass) <= 0.06f && darkP10 > lightP10 + 0.4f)

    return WallpaperInkSample(
        preferDarkInk = preferDarkInk,
        lightP10Contrast = lightP10,
        darkP10Contrast = darkP10,
        avgLuminance = avgLum.toFloat(),
        stdDev = stdDev,
        sceneTint = if (tintWeight / n >= .006f) {
            val scale = 255f * tintWeight
            Color(tintRed / scale, tintGreen / scale, tintBlue / scale)
        } else null,
    )
}

enum class ZenLyricColorPreset(
    val key: String,
    val labelVi: String,
    val swatchHex: Long,
) {
    Auto("auto", "Theo ảnh", 0xFFB9DBF0L),
    Duet("duet", "Hai tông", 0xFFD8CCFFL),
    Waifu("waifu", "Theo Waifu", 0xFF38BDF8L),
    NeonCyan("neon_cyan", "Neon Cyan", 0xFF64F4FFL),
    NeonSakura("neon_sakura", "Neon Sakura", 0xFFFF82DDL),
    NeonGold("neon_gold", "Neon Vàng nắng", 0xFFFFDC73L),
    NeonMint("neon_mint", "Neon Mint", 0xFF6BFFBFL),
    Ivory("ivory", "Điện ảnh", 0xFFFAF6ECL),
    Custom("custom", "Tùy chỉnh", 0xFFC084FCL);

    companion object {
        fun fromKey(raw: String?): ZenLyricColorPreset {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.key == normalized } ?: Auto
        }
    }
}

internal val zenLyricPercentRange = 75..175

enum class ZenLyricLayerHarmony(
    val key: String,
    val labelVi: String,
) {
    Unified("unified", "Đồng bộ"),
    Layered("layered", "Phân tầng dịu");

    companion object {
        fun fromKey(raw: String?): ZenLyricLayerHarmony {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.key == normalized } ?: Unified
        }

        fun toggle(current: ZenLyricLayerHarmony): ZenLyricLayerHarmony =
            if (current == Unified) Layered else Unified
    }
}

/** 12 curated high-readability luminous swatches for Zen custom lyric color picking. */
val ZEN_CUSTOM_SWATCHES: List<Long> = listOf(
    0xFF64F4FFL, // Cyan
    0xFF7DD3FCL, // Sky
    0xFFC4B5FDL, // Indigo-Lavender
    0xFFFF8CE0L, // Sakura
    0xFFFF8FA3L, // Coral
    0xFFFFB58AL, // Peach
    0xFFFFDF73L, // Amber-Gold
    0xFFB6F78AL, // Lime-Mint
    0xFF6BFFBFL, // Emerald
    0xFF5EEAD4L, // Aqua
    0xFFF4F7FFL, // Pearl
    0xFFFFF4DCL, // Warm Cream
)

@Immutable
data class ZenLyricResolvedColors(
    val jpSung: Color,
    val jpUnsung: Color,
    val romajiColor: Color,
    val viColor: Color,
    val outlineColor: Color,
    val outlineWidthDp: Float,
    val groundingShadowColor: Color,
    val groundingShadowBlurDp: Float,
    val neonGlowColor: Color,
    val neonGlowBlurDp: Float,
    val leadTint: Color? = null,
)

/**
 * Resolves borderless Zen Mode lyric ink colors, adaptive contrast outer stroke width (`2.4..3.4dp`),
 * grounding shadow, and optional neon glow per Spec §5.
 *
 * Guarantees 100% opaque (`alpha == 1.0f`) foreground fills across ALL presets and custom hex inputs
 * so centered Compose `Stroke` passes never bleed through translucent glyphs.
 */
fun resolveZenLyricColors(
    preset: ZenLyricColorPreset,
    customHex: Long,
    harmony: ZenLyricLayerHarmony,
    personaAccent: Color,
    sample: WallpaperInkSample,
    personaAccentSecondary: Color = personaAccent,
): ZenLyricResolvedColors {
    val safeStdDev = if (sample.stdDev.isFinite()) sample.stdDev else WallpaperInkSample.DefaultDarkScene.stdDev
    val busyT = (safeStdDev / 0.32f).coerceIn(0f, 1f)
    val opaqueAccent = personaAccent.copy(alpha = 1f)
    val autoAccent = sample.sceneTint?.let { blendOpaque(opaqueAccent, it, .20f) } ?: opaqueAccent
    val secondaryAccent = sample.sceneTint?.let { blendOpaque(personaAccentSecondary, it, .16f) }
        ?: personaAccentSecondary
    val duet = preset == ZenLyricColorPreset.Duet
    val autoDarkSung = if (duet) duetInk(opaqueAccent, dark = true) else editorialInk(autoAccent, dark = true)
    val autoDarkTint = if (duet) duetInk(personaAccentSecondary, dark = true, secondary = true)
        else editorialInk(secondaryAccent, dark = true)

    val jpSung: Color
    val jpUnsung: Color
    val outlineColor: Color
    val outlineWidthDp: Float
    val groundingShadowColor: Color
    val groundingShadowBlurDp: Float
    val neonGlowColor: Color
    val neonGlowBlurDp: Float
    // A bright average can hide a dark silhouette crossing the lyrics. Require
    // sufficient contrast in the darker part of the band as well.
    val adaptive = preset == ZenLyricColorPreset.Auto || duet
    val autoUsesDarkInk = adaptive &&
        sample.preferDarkInk &&
        sample.avgLuminance.isFinite() &&
        sample.avgLuminance >= 0.45f &&
        sample.darkP10Contrast * (DARK_INK_LUM + 0.05) /
        (maxOf(srgbRelativeLuminance(autoDarkSung), srgbRelativeLuminance(autoDarkTint)) + 0.05) >= 4.5
    val isDarkInkMode = autoUsesDarkInk
    var leadTint: Color? = null

    when (preset) {
        ZenLyricColorPreset.Auto, ZenLyricColorPreset.Duet -> {
            val baseUnsung = if (autoUsesDarkInk) Color(0xFF556074) else Color(0xFFB4BCCB)
            jpSung = when {
                autoUsesDarkInk -> autoDarkSung
                duet -> duetInk(opaqueAccent, dark = false)
                else -> editorialInk(autoAccent, dark = false)
            }
            val secondary = when {
                autoUsesDarkInk -> autoDarkTint
                duet -> duetInk(personaAccentSecondary, dark = false, secondary = true)
                else -> editorialInk(secondaryAccent, dark = false)
            }
            leadTint = if (duet) secondary else blendOpaque(jpSung, secondary, .68f)
            jpUnsung = blendOpaque(baseUnsung, jpSung, .24f)
            val weakestInk = minOf(srgbRelativeLuminance(jpSung), srgbRelativeLuminance(secondary))
            val p10Contrast = if (autoUsesDarkInk) sample.darkP10Contrast else
                (sample.lightP10Contrast * (weakestInk + .05) / (LIGHT_INK_LUM + .05)).toFloat()
            // Mixed or mid-tone backgrounds can be hard to read even when the scene is
            // smooth. Strengthen the edge and shadow without washing out the wallpaper.
            val contrastNeed = if (p10Contrast.isFinite()) ((4.5f - p10Contrast) / 3.5f).coerceIn(0f, 1f) else 0f
            val edgeStrength = maxOf(busyT, contrastNeed)
            if (autoUsesDarkInk) {
                outlineColor = Color(0xFFFAF8F2)
                outlineWidthDp = lerpFloat(2.6f, 3.4f, edgeStrength)
                groundingShadowColor = Color(0xB8FAF8F2)
                groundingShadowBlurDp = lerpFloat(6.0f, 8.5f, edgeStrength)
            } else {
                outlineColor = Color(0xFF0F131D)
                outlineWidthDp = lerpFloat(2.5f, 3.3f, edgeStrength)
                groundingShadowColor = Color(0xCC060910)
                groundingShadowBlurDp = lerpFloat(7.0f, 10.0f, edgeStrength)
            }
            neonGlowColor = Color.Transparent
            neonGlowBlurDp = 0f
        }
        ZenLyricColorPreset.Waifu -> {
            val hsl = rgbToHsl(opaqueAccent)
            val hue = hsl[0]
            val sat = if (hsl[1] > 0.08f) hsl[1].coerceIn(0.45f, 0.96f) else hsl[1]
            val sungL = maxOf(hsl[2], 0.76f).coerceAtMost(0.88f)
            jpSung = hslToColor(hue, sat, sungL)
            jpUnsung = hslToColor(hue, (sat * 0.56f).coerceIn(0f, 1f), 0.58f)
            outlineColor = Color(0xFF0E121B)
            outlineWidthDp = lerpFloat(2.6f, 3.4f, busyT)
            groundingShadowColor = Color(0xCC060910)
            groundingShadowBlurDp = lerpFloat(7.0f, 10.0f, busyT)
            neonGlowColor = jpSung.copy(alpha = 0.42f)
            neonGlowBlurDp = 12f
        }
        ZenLyricColorPreset.NeonCyan -> {
            jpSung = Color(0xFF64F4FF)
            jpUnsung = Color(0xFF72B4C2)
            outlineColor = Color(0xFF07141F)
            outlineWidthDp = lerpFloat(2.6f, 3.4f, busyT)
            groundingShadowColor = Color(0xD4040C14)
            groundingShadowBlurDp = lerpFloat(8.0f, 11.0f, busyT)
            neonGlowColor = Color(0x8864F4FF)
            neonGlowBlurDp = 15f
        }
        ZenLyricColorPreset.NeonSakura -> {
            jpSung = Color(0xFFFF82DD)
            jpUnsung = Color(0xFFC78BB8)
            outlineColor = Color(0xFF1C0818)
            outlineWidthDp = lerpFloat(2.6f, 3.4f, busyT)
            groundingShadowColor = Color(0xD4120510)
            groundingShadowBlurDp = lerpFloat(8.0f, 11.0f, busyT)
            neonGlowColor = Color(0x88FF82DD)
            neonGlowBlurDp = 15f
        }
        ZenLyricColorPreset.NeonGold -> {
            jpSung = Color(0xFFFFDC73)
            jpUnsung = Color(0xFFCBB577)
            outlineColor = Color(0xFF1B1205)
            outlineWidthDp = lerpFloat(2.7f, 3.4f, busyT)
            groundingShadowColor = Color(0xD4120B03)
            groundingShadowBlurDp = lerpFloat(8.0f, 11.0f, busyT)
            neonGlowColor = Color(0x84FFDC73)
            neonGlowBlurDp = 14f
        }
        ZenLyricColorPreset.NeonMint -> {
            jpSung = Color(0xFF6BFFBF)
            jpUnsung = Color(0xFF77BF9F)
            outlineColor = Color(0xFF061B13)
            outlineWidthDp = lerpFloat(2.6f, 3.4f, busyT)
            groundingShadowColor = Color(0xD403100B)
            groundingShadowBlurDp = lerpFloat(8.0f, 11.0f, busyT)
            neonGlowColor = Color(0x846BFFBF)
            neonGlowBlurDp = 15f
        }
        ZenLyricColorPreset.Ivory -> {
            jpSung = Color(0xFFFAF6EC)
            jpUnsung = Color(0xFFC2BEB4)
            outlineColor = Color(0xFF0D1017)
            outlineWidthDp = lerpFloat(2.5f, 3.2f, busyT)
            groundingShadowColor = Color(0xCC06080E)
            groundingShadowBlurDp = lerpFloat(7.0f, 9.5f, busyT)
            neonGlowColor = Color.Transparent
            neonGlowBlurDp = 0f
        }
        ZenLyricColorPreset.Custom -> {
            val opaqueRaw = Color((customHex and 0x00FFFFFFL) or 0xFF000000L)
            val hsl = rgbToHsl(opaqueRaw)
            val hue = hsl[0]
            val sat = hsl[1]
            var sungL = hsl[2].coerceIn(0.70f, 0.94f)
            var candidate = hslToColor(hue, sat, sungL)
            // Lift dark blue/indigo hues further if linear relative luminance is still low.
            while (srgbRelativeLuminance(candidate) < 0.28 && sungL < 0.92f) {
                sungL = (sungL + 0.04f).coerceAtMost(0.92f)
                candidate = hslToColor(hue, sat, sungL)
            }
            jpSung = candidate
            val unsungS = (sat * 0.52f).coerceIn(0f, 1f)
            val unsungL = (sungL * 0.76f).coerceIn(0.46f, 0.74f)
            jpUnsung = hslToColor(hue, unsungS, unsungL)
            outlineColor = hslToColor(hue, (sat * 0.45f).coerceAtMost(0.55f), 0.07f)
            outlineWidthDp = lerpFloat(2.6f, 3.4f, busyT)
            groundingShadowColor = Color(0xD0060910)
            groundingShadowBlurDp = lerpFloat(7.5f, 10.5f, busyT)
            neonGlowColor = jpSung.copy(alpha = 0.48f)
            neonGlowBlurDp = 14f
        }
    }

    val romajiColor: Color
    val viColor: Color
    when (harmony) {
        ZenLyricLayerHarmony.Unified -> {
            if (isDarkInkMode) {
                romajiColor = Color(0xFF2D3546)
                viColor = Color(0xFF1E2433)
            } else {
                romajiColor = blendOpaque(jpSung, Color(0xFFE8EEF8), 0.38f)
                viColor = Color(0xFFF4F6FA)
            }
        }
        ZenLyricLayerHarmony.Layered -> {
            if (isDarkInkMode) {
                val accentHsl = rgbToHsl(autoAccent)
                val deepSat = accentHsl[1].coerceIn(0.45f, 0.78f)
                romajiColor = hslToColor(accentHsl[0], deepSat, 0.28f)
                viColor = Color(0xFF242D42)
            } else {
                val sungHsl = rgbToHsl(jpSung)
                romajiColor = if (sungHsl[1] < 0.08f) {
                    val accentHsl = rgbToHsl(opaqueAccent)
                    val pastelSat = if (accentHsl[1] > 0.08f) accentHsl[1].coerceIn(0.45f, 0.75f) else 0.55f
                    val pastelHue = if (accentHsl[1] > 0.08f) accentHsl[0] else 205f
                    hslToColor(pastelHue, pastelSat, 0.80f)
                } else {
                    // Keep the romaji hue anchored to the main ink (±12°): a wide shift read as
                    // random stray colours ("chữ linh tinh màu") rather than a soft layer harmony.
                    val shiftedHue = (sungHsl[0] + 12f) % 360f
                    hslToColor(shiftedHue, sungHsl[1].coerceIn(0.32f, 0.70f), 0.82f)
                }
                viColor = Color(0xFFF7FAFF)
            }
        }
    }

    return ZenLyricResolvedColors(
        jpSung = jpSung.copy(alpha = 1f),
        jpUnsung = jpUnsung.copy(alpha = 1f),
        romajiColor = romajiColor.copy(alpha = 1f),
        viColor = viColor.copy(alpha = 1f),
        outlineColor = outlineColor,
        outlineWidthDp = outlineWidthDp.coerceIn(2.4f, 3.4f),
        groundingShadowColor = groundingShadowColor,
        groundingShadowBlurDp = groundingShadowBlurDp,
        neonGlowColor = neonGlowColor,
        neonGlowBlurDp = neonGlowBlurDp,
        leadTint = leadTint,
    )
}

/** Briefly lifts the fill within the selected contrast polarity, keeping the outline unchanged. */
internal fun ZenLyricResolvedColors.withCueTint(step: Int): ZenLyricResolvedColors {
    if (step !in 1..7) return this
    val amount = (8 - abs(step * 2 - 8)) / 8f
    val neutral = if (srgbRelativeLuminance(outlineColor) > .45) Color(0xFF111521) else Color(0xFFFCFDFF)
    return copy(
        jpSung = blendOpaque(jpSung, neutral, amount * .46f),
        romajiColor = blendOpaque(romajiColor, neutral, amount * .32f),
        viColor = blendOpaque(viColor, neutral, amount * .20f),
        leadTint = leadTint?.let { blendOpaque(it, neutral, amount * .22f) },
    )
}

private fun editorialInk(color: Color, dark: Boolean): Color {
    val (hue, saturation) = rgbToHsl(color)
    return hslToColor(hue, (saturation * .82f).coerceAtMost(.68f), if (dark) .19f else .83f)
}

private fun duetInk(color: Color, dark: Boolean, secondary: Boolean = false): Color {
    val (hue, saturation) = rgbToHsl(color)
    val chroma = (saturation * .92f).coerceAtMost(.85f)
    val lightness = if (dark) {
        if (secondary) .23f else .16f
    } else {
        if (secondary) .83f else .88f
    }
    val tint = hslToColor(hue, chroma, lightness)
    val lum = srgbRelativeLuminance(tint)
    return when {
        dark && lum > .10 -> blendOpaque(tint, Color.Black, .22f)
        !dark && lum < .58 -> blendOpaque(tint, Color.White, .22f)
        else -> tint
    }
}

private fun lerpFloat(start: Float, end: Float, t: Float): Float =
    start + (end - start) * t.coerceIn(0f, 1f)

private fun blendOpaque(a: Color, b: Color, t: Float): Color {
    val f = t.coerceIn(0f, 1f)
    return Color(
        red = (a.red + (b.red - a.red) * f).coerceIn(0f, 1f),
        green = (a.green + (b.green - a.green) * f).coerceIn(0f, 1f),
        blue = (a.blue + (b.blue - a.blue) * f).coerceIn(0f, 1f),
        alpha = 1f,
    )
}

private fun rgbToHsl(color: Color): FloatArray {
    val r = color.red.coerceIn(0f, 1f)
    val g = color.green.coerceIn(0f, 1f)
    val b = color.blue.coerceIn(0f, 1f)
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val l = (max + min) * 0.5f

    if (delta <= 1e-6f) {
        return floatArrayOf(0f, 0f, l)
    }

    val s = if (l > 0.5f) {
        delta / (2f - max - min)
    } else {
        delta / (max + min)
    }
    var h = when (max) {
        r -> ((g - b) / delta) + (if (g < b) 6f else 0f)
        g -> ((b - r) / delta) + 2f
        else -> ((r - g) / delta) + 4f
    } * 60f
    if (h < 0f) h += 360f
    return floatArrayOf(h % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

private fun hslToColor(hueDeg: Float, saturation: Float, lightness: Float): Color {
    val h = ((hueDeg % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    if (s <= 1e-6f) {
        return Color(l, l, l, 1f)
    }
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    val hk = h / 360f
    val r = hueToRgb(p, q, hk + 1f / 3f)
    val g = hueToRgb(p, q, hk)
    val b = hueToRgb(p, q, hk - 1f / 3f)
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

private fun hueToRgb(p: Float, q: Float, tRaw: Float): Float {
    var t = tRaw
    if (t < 0f) t += 1f
    if (t > 1f) t -= 1f
    return when {
        t < 1f / 6f -> p + (q - p) * 6f * t
        t < 0.5f -> q
        t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
        else -> p
    }
}
