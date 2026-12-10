@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.skiaCanvas
import dev.minkoi.app.bridge.AudioReactivityStore
import org.jetbrains.skia.BlendMode as SkiaBlendMode
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val FLUID_RENDER_SCALE = 0.28f

private const val FLUID_BG_SKSL = """
uniform float2 u_resolution;
uniform float u_time;
uniform float u_bass;
uniform float3 u_accent;
uniform float3 u_accentSecondary;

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
    float3 colAccent = mix(u_accent, u_accentSecondary, clamp(length(r) * 0.48, 0.0, 0.55));
    float3 colGlow = mix(float3(0.9, 0.75, 1.0), u_accentSecondary, 0.30);

    float3 color = mix(colDeep, colAccent, clamp(f * f * 2.2, 0.0, 1.0));
    color = mix(color, colGlow, clamp(length(q) * bassImpact * 1.8, 0.0, 1.0));

    float alpha = clamp((f * 0.45) + (bassImpact * 0.4) + 0.12, 0.0, 0.75);
    return half4(half3(color * alpha), half(alpha));
}
"""

private class FluidShaderAnimState {
    var elapsedSec: Float = 0f
    var smoothBass: Float = 0f
}

private class FluidOffscreenSurfaceCache {
    private var surface: Surface? = null
    private var width: Int = 0
    private var height: Int = 0

    fun obtain(canvas: SkiaCanvas, targetW: Int, targetH: Int): Surface? {
        val recCtx = canvas.recordingContext ?: return null
        val existing = surface
        if (existing != null && width == targetW && height == targetH && !existing.isClosed) {
            return existing
        }
        existing?.close()
        val created = runCatching {
            canvas.surface?.makeSurface(targetW, targetH)
                ?: Surface.makeRenderTarget(
                    context = recCtx,
                    budgeted = false,
                    imageInfo = ImageInfo.makeN32Premul(targetW, targetH),
                )
        }.getOrNull()
        surface = created
        width = if (created != null) targetW else 0
        height = if (created != null) targetH else 0
        return created
    }

    fun dispose() {
        surface?.close()
        surface = null
        width = 0
        height = 0
    }
}

@Composable
actual fun FluidBackgroundShaderLayer(
    accentPrimary: Color,
    accentSecondary: Color,
    isDark: Boolean,
    isZenMode: Boolean,
    reactivityStore: AudioReactivityStore,
    isDocumentHidden: () -> Boolean,
    modifier: Modifier,
    maxPixelBudget: Int,
    targetFps: Int,
    isReducedMotion: Boolean,
) {
    // NOTE: no early `return` here — the RuntimeEffect / offscreen cache MUST stay alive in this
    // one stable composition slot across Zen toggles and tier switches (zero recompile, zero
    // re-allocation). The draw/advance loops below simply skip while Zen Mode is active.

    val effect = remember { runCatching { RuntimeEffect.makeForShader(FLUID_BG_SKSL) }.getOrNull() }
    val skiaPaint = remember { SkiaPaint() }
    val offscreenPaint = remember { SkiaPaint() }
    val surfaceCache = remember { FluidOffscreenSurfaceCache() }
    val animState = remember { FluidShaderAnimState() }
    val drawTick = remember { mutableLongStateOf(0L) }

    val latestAccentPrimary by rememberUpdatedState(accentPrimary)
    val latestAccentSecondary by rememberUpdatedState(accentSecondary)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestIsZenMode by rememberUpdatedState(isZenMode)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)
    val latestIsReducedMotion by rememberUpdatedState(isReducedMotion)

    val visibilityResumeEpoch = rememberDocumentVisibilityEpoch()
    val shaderBuilder = remember(effect) {
        effect?.let { runCatching { RuntimeShaderBuilder(it) }.getOrNull() }
    }

    DisposableEffect(effect, shaderBuilder) {
        onDispose {
            shaderBuilder?.close()
            effect?.close()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            surfaceCache.dispose()
            offscreenPaint.close()
            skiaPaint.close()
        }
    }

    LaunchedEffect(isZenMode, visibilityResumeEpoch, reactivityStore, targetFps) {
        if (latestIsZenMode || latestIsDocumentHidden()) return@LaunchedEffect
        val minFrameNs = 1_000_000_000L / targetFps.coerceIn(12, 240).toLong()
        var lastNanos = 0L
        var lastAdvanceNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (latestIsZenMode || latestIsDocumentHidden()) {
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                // Throttle the shader clock to the tier budget (`Smooth` = 24fps) instead of
                // re-uploading uniforms on every vsync of a 60-240Hz display.
                val due = lastAdvanceNanos == 0L || now - lastAdvanceNanos >= minFrameNs
                if (lastNanos != 0L && due) {
                    lastAdvanceNanos = now
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                    // `prefers-reduced-motion` keeps a calm static ambient gradient instead of a
                    // continuously drifting shader.
                    if (!latestIsReducedMotion) {
                        animState.elapsedSec += dtSec
                    }
                    val rawBass = reactivityStore.bass
                    val targetBass = if (reactivityStore.isPlaying && rawBass.isFinite()) {
                        rawBass.coerceIn(0f, 1.2f)
                    } else {
                        0f
                    }
                    val alpha = 1f - exp(-dtSec / 0.11f)
                    animState.smoothBass += (targetBass - animState.smoothBass) * alpha
                    drawTick.longValue = now
                }
                lastNanos = now
            }
        }
    }

    Canvas(modifier = modifier) {
        val _frame = drawTick.longValue
        val _audio = reactivityStore.frameTick
        if (latestIsZenMode || latestIsDocumentHidden()) return@Canvas
        if (size.width < 2f || size.height < 2f) return@Canvas

        val dark = latestIsDark
        val layerAlpha = if (dark) 0.42f else 0.16f
        // Viewport-capped offscreen budget: `High` 240,000 px / `Smooth` 100,000 px.
        val pixelArea = (size.width * size.height).coerceAtLeast(1f)
        val budgetScale = sqrt(maxPixelBudget.coerceAtLeast(256).toFloat() / pixelArea)
        val renderScale = FLUID_RENDER_SCALE.coerceAtMost(budgetScale).coerceAtLeast(0.08f)
        val scaledW = (size.width * renderScale).roundToInt().coerceAtLeast(2)
        val scaledH = (size.height * renderScale).roundToInt().coerceAtLeast(2)

        if (effect != null && shaderBuilder != null) {
            val primary = latestAccentPrimary
            val secondary = latestAccentSecondary
            shaderBuilder.apply {
                uniform("u_resolution", scaledW.toFloat(), scaledH.toFloat())
                uniform("u_time", animState.elapsedSec)
                uniform("u_bass", animState.smoothBass)
                uniform("u_accent", primary.red, primary.green, primary.blue)
                uniform("u_accentSecondary", secondary.red, secondary.green, secondary.blue)
            }
            val skiaShader = shaderBuilder.makeShader()
            try {
                drawIntoCanvas { canvas ->
                    val skCanvas = canvas.skiaCanvas
                    val targetSurface = surfaceCache.obtain(skCanvas, scaledW, scaledH)
                    if (targetSurface != null) {
                        val offscreenCanvas = targetSurface.canvas
                        offscreenCanvas.clear(0)
                        offscreenPaint.shader = skiaShader
                        offscreenPaint.alpha = 255
                        offscreenPaint.blendMode = SkiaBlendMode.SRC
                        offscreenCanvas.drawRect(
                            SkiaRect.makeWH(scaledW.toFloat(), scaledH.toFloat()),
                            offscreenPaint,
                        )
                        offscreenPaint.shader = null

                        val snapshot = targetSurface.makeImageSnapshot()
                        try {
                            skiaPaint.shader = null
                            skiaPaint.alpha = (layerAlpha * 255f).toInt().coerceIn(0, 255)
                            skiaPaint.blendMode = if (dark) SkiaBlendMode.SCREEN else SkiaBlendMode.SRC_OVER
                            skCanvas.drawImageRect(
                                snapshot,
                                SkiaRect.makeWH(scaledW.toFloat(), scaledH.toFloat()),
                                SkiaRect.makeWH(size.width, size.height),
                                SamplingMode.LINEAR,
                                skiaPaint,
                                false,
                            )
                        } finally {
                            snapshot.close()
                        }
                    } else {
                        skiaPaint.shader = skiaShader
                        skiaPaint.alpha = (layerAlpha * 255f).toInt().coerceIn(0, 255)
                        skiaPaint.blendMode = if (dark) SkiaBlendMode.SCREEN else SkiaBlendMode.SRC_OVER
                        skCanvas.save()
                        skCanvas.scale(size.width / scaledW.toFloat(), size.height / scaledH.toFloat())
                        skCanvas.drawRect(
                            SkiaRect.makeWH(scaledW.toFloat(), scaledH.toFloat()),
                            skiaPaint,
                        )
                        skCanvas.restore()
                        skiaPaint.shader = null
                    }
                }
            } finally {
                skiaShader.close()
            }
        } else {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(latestAccentPrimary.copy(alpha = layerAlpha * 0.65f), Color.Transparent),
                ),
            )
        }
    }
}
