package dev.minkoi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.BlendMode as SkiaBlendMode
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import kotlin.math.exp

private const val FLUID_BG_SKSL = """
uniform float2 u_resolution;
uniform float u_time;
uniform float u_bass;
uniform float3 u_accent;

float hash(float2 p) {
    float3 p3 = fract(float3(p.x, p.y, p.x) * 0.1031);
    p3 = fract(p3 + dot(p3, float3(p3.y, p3.z, p3.x) + 19.19));
    return fract((p3.x + p3.y) * p3.z * 7.31);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash(i), hash(i + float2(1.0, 0.0)), f.x),
        mix(hash(i + float2(0.0, 1.0)), hash(i + float2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm2(float2 p) {
    float2x2 rot = float2x2(0.87758, 0.47942, -0.47942, 0.87758);
    return 0.6 * noise(p) + 0.3 * noise(rot * p * 2.04 + float2(13.4, 1.7));
}

float fbm3(float2 p) {
    float2x2 rot = float2x2(0.87758, 0.47942, -0.47942, 0.87758);
    float v = 0.5 * noise(p);
    p = rot * p * 2.04 + float2(13.4, 1.7);
    v += 0.25 * noise(p);
    p = rot * p * 2.04 + float2(13.4, 1.7);
    v += 0.125 * noise(p);
    return v;
}

half4 main(float2 fragCoord) {
    float2 p = (fragCoord * 2.0 - u_resolution) / max(1.0, min(u_resolution.x, u_resolution.y));
    float t = u_time * 0.12;
    float bassImpact = u_bass * 0.65;

    float2 q = float2(
        fbm2(p + float2(0.0, t * 0.8)),
        fbm2(p + float2(t * 0.6, 0.0))
    );

    float2 r = float2(
        fbm2(p + 2.2 * q + float2(1.7, 9.2) + 0.15 * t + bassImpact * 0.3),
        fbm2(p + 2.2 * q + float2(8.3, 2.8) + 0.12 * t - bassImpact * 0.2)
    );

    float f = fbm3(p + 3.0 * r + bassImpact * 0.5);

    float3 colDeep = float3(0.02, 0.03, 0.07);
    float3 colAccent = u_accent;
    float3 colGlow = float3(0.9, 0.75, 1.0);

    float3 color = mix(colDeep, colAccent, clamp(f * f * 2.2, 0.0, 1.0));
    color = mix(color, colGlow, clamp(length(q) * bassImpact * 1.8, 0.0, 1.0));

    float alpha = clamp((f * 0.45) + (bassImpact * 0.4) + 0.12, 0.0, 0.75);
    return half4(half3(color * alpha), half(alpha));
}
"""

@Composable
actual fun FluidBackgroundShaderLayer(
    accentColor: Color,
    bassEnergy: Float,
    isDark: Boolean,
    isZenMode: Boolean,
    modifier: Modifier,
) {
    if (isZenMode) return

    val effect = remember { runCatching { RuntimeEffect.makeForShader(FLUID_BG_SKSL) }.getOrNull() }
    val skiaPaint = remember { SkiaPaint() }
    var elapsedSec by remember { mutableFloatStateOf(0f) }
    var smoothBass by remember { mutableFloatStateOf(0f) }
    val latestBassEnergy by rememberUpdatedState(bassEnergy)

    LaunchedEffect(isZenMode) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.064f)
                    elapsedSec += dtSec
                    val alpha = 1f - exp(-dtSec / 0.11f)
                    smoothBass += (latestBassEnergy - smoothBass) * alpha
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        if (size.width < 2f || size.height < 2f) return@Canvas
        val layerAlpha = if (isDark) 0.42f else 0.16f
        if (effect != null) {
            val builder = RuntimeShaderBuilder(effect).apply {
                uniform("u_resolution", size.width, size.height)
                uniform("u_time", elapsedSec)
                uniform("u_bass", smoothBass)
                uniform("u_accent", accentColor.red, accentColor.green, accentColor.blue)
            }
            val skiaShader = builder.makeShader()
            drawIntoCanvas { canvas ->
                skiaPaint.shader = skiaShader
                skiaPaint.alpha = (layerAlpha * 255f).toInt().coerceIn(0, 255)
                skiaPaint.blendMode = if (isDark) SkiaBlendMode.SCREEN else SkiaBlendMode.SRC_OVER
                canvas.skiaCanvas.drawRect(SkiaRect.makeWH(size.width, size.height), skiaPaint)
                skiaPaint.shader = null
            }
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = layerAlpha * 0.65f), Color.Transparent),
                ),
            )
        }
    }
}
