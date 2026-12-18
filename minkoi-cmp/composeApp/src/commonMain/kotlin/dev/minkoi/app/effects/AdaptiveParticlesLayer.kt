package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

private class AmbientParticle(
    var x: Float,
    var y: Float,
    var size: Float,
    var speedX: Float,
    var speedY: Float,
    var swaySpeed: Float,
    var swayAngle: Float,
    var rotation: Float,
    var rotSpeed: Float,
    var flip: Float,
    var flipSpeed: Float,
    var baseAlpha: Float,
    var alpha: Float,
    var isVariant: Boolean,
)

private class ParticleSimulationState(
    val particles: MutableList<AmbientParticle>,
    var zenEmphasis: Float,
    var stageW: Float = 1440f,
    var stageH: Float = 900f,
    var boundsInitialized: Boolean = false,
)

// Normalized silhouettes: one set of control points for all depths and screen densities.
private class BannerShapes {
    val blossom = Path().apply {
        moveTo(0f, 1f)
        cubicTo(-.88f, .26f, -.81f, -.94f, -.21f, -1f)
        lineTo(-.02f, -.71f)
        cubicTo(.38f, -1.43f, 1.03f, -.26f, 0f, 1f)
        close()
    }
    val fold = Path().apply {
        moveTo(0f, 1f)
        cubicTo(.32f, .16f, .18f, -.22f, -.02f, -.71f)
        cubicTo(.38f, -1.43f, 1.03f, -.26f, 0f, 1f)
        close()
    }
    val flare = Path().apply {
        moveTo(0f, -1f)
        cubicTo(.09f, -.24f, .16f, -.11f, .78f, 0f)
        cubicTo(.16f, .09f, .09f, .21f, 0f, 1f)
        cubicTo(-.09f, .21f, -.16f, .09f, -.78f, 0f)
        cubicTo(-.16f, -.11f, -.09f, -.24f, 0f, -1f)
        close()
    }
    val breeze = Path().apply {
        moveTo(-2.6f, .15f)
        cubicTo(-.8f, .65f, .31f, -.82f, 1.8f, -.22f)
        cubicTo(.44f, -.42f, -.54f, .96f, -2.6f, .15f)
        close()
    }
    val rim = Stroke(.15f, cap = StrokeCap.Round)
    val edge = Stroke(.1f)
}

private inline fun DrawScope.atParticle(
    x: Float,
    y: Float,
    radius: Float,
    angle: Float = 0f,
    scaleX: Float = radius,
    draw: DrawScope.() -> Unit,
) {
    // Paths are centered on the local origin. Canvas avoids the extra pivot
    // translations that DrawTransform emits even for Offset.Zero on Wasm.
    val canvas = drawContext.canvas
    canvas.save()
    try {
        canvas.translate(x, y)
        if (angle != 0f) canvas.rotate(angle)
        canvas.scale(scaleX, radius)
        draw()
    } finally {
        canvas.restore()
    }
}

private fun spawnParticle(mode: String, w: Float, h: Float, entryY: Float? = null): AmbientParticle {
    val depth = Random.nextFloat()
    val sx = Random.nextFloat() * w
    val sy = entryY ?: Random.nextFloat() * h
    return when (mode) {
        "sakura" -> AmbientParticle(
            x = sx,
            y = sy,
            size = depth * 7f + 6f,
            speedX = (Random.nextFloat() - 0.3f) * 0.8f,
            speedY = depth * 0.9f + 0.6f,
            swaySpeed = 0.015f + Random.nextFloat() * 0.02f,
            swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
            rotation = Random.nextFloat() * (2f * PI.toFloat()),
            rotSpeed = (Random.nextFloat() - 0.5f) * 0.025f,
            flip = Random.nextFloat() * PI.toFloat(),
            flipSpeed = 0.02f + Random.nextFloat() * 0.03f,
            baseAlpha = depth * 0.45f + 0.35f,
            alpha = depth * 0.45f + 0.35f,
            isVariant = Random.nextFloat() > 0.4f,
        )

        "snow" -> AmbientParticle(
            x = sx,
            y = sy,
            size = depth * 2.2f + 0.8f,
            speedX = (Random.nextFloat() - 0.5f) * 0.4f,
            speedY = depth * 0.85f + 0.45f,
            swaySpeed = 0.01f + Random.nextFloat() * 0.015f,
            swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
            rotation = 0f,
            rotSpeed = 0f,
            flip = 0f,
            flipSpeed = 0f,
            baseAlpha = depth * 0.55f + 0.25f,
            alpha = depth * 0.55f + 0.25f,
            isVariant = Random.nextFloat() > 0.65f,
        )

        "stardust" -> AmbientParticle(
            x = sx,
            y = sy,
            size = depth * 2.5f + 1.1f,
            speedX = (Random.nextFloat() - 0.5f) * 0.08f,
            speedY = -(depth * 0.25f + 0.10f),
            swaySpeed = 0.02f + Random.nextFloat() * 0.03f,
            swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
            rotation = 0f,
            rotSpeed = 0f,
            flip = 0f,
            flipSpeed = 0f,
            baseAlpha = depth * 0.45f + 0.22f,
            alpha = depth * 0.45f + 0.22f,
            isVariant = depth > 0.66f,
        )

        "ocean" -> AmbientParticle(
            x = sx,
            y = sy,
            size = depth * 2.6f + 1.2f,
            speedX = (Random.nextFloat() - 0.5f) * 0.3f,
            speedY = -(depth * 0.55f + 0.25f),
            swaySpeed = 0.015f + Random.nextFloat() * 0.02f,
            swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
            rotation = 0f,
            rotSpeed = 0f,
            flip = 0f,
            flipSpeed = 0f,
            baseAlpha = depth * 0.50f + 0.30f,
            alpha = depth * 0.50f + 0.30f,
            isVariant = false,
        )

        "ruby-stage", "anna-breeze" -> {
            val ruby = mode == "ruby-stage"
            val alpha = 0.42f + depth * 0.34f
            AmbientParticle(
                x = sx,
                y = sy,
                size = 2.2f + depth * 4.0f,
                speedX = if (ruby) (Random.nextFloat() - 0.5f) * 0.34f else 0.55f + depth * 1.1f,
                speedY = if (ruby) -0.24f - depth * 0.44f else -0.10f - depth * 0.26f,
                swaySpeed = 0.012f + depth * 0.035f,
                swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
                rotation = 0f,
                rotSpeed = 0f,
                flip = 0f,
                flipSpeed = 0f,
                baseAlpha = alpha,
                alpha = alpha,
                isVariant = depth > 0.63f,
            )
        }

        else -> AmbientParticle(
            x = sx,
            y = sy,
            size = depth * 2.4f + 1.1f,
            speedX = (Random.nextFloat() - 0.5f) * 0.10f,
            speedY = -(depth * 0.35f + 0.15f),
            swaySpeed = 0.025f + Random.nextFloat() * 0.035f,
            swayAngle = Random.nextFloat() * (2f * PI.toFloat()),
            rotation = 0f,
            rotSpeed = 0f,
            flip = 0f,
            flipSpeed = 0f,
            baseAlpha = depth * 0.48f + 0.25f,
            alpha = depth * 0.48f + 0.25f,
            isVariant = depth > 0.70f,
        )
    }
}

/**
 * Adaptive ambient particles with mobile and desktop particle budgets
 * and clean loop parking when the host document is hidden.
 */
@Composable
fun AdaptiveParticlesLayer(
    particleTheme: String,
    accentColor: Color,
    isDark: Boolean,
    isZenMode: Boolean,
    isMobile: Boolean,
    isDocumentHidden: () -> Boolean,
    modifier: Modifier = Modifier,
    maxCountOverride: Int? = null,
    isReducedMotion: Boolean = false,
    subject: Rect? = null,
) {
    val maxPoolSize = maxCountOverride?.coerceIn(1, 64) ?: if (isMobile) 24 else 42
    val activeCount = when {
        // `prefers-reduced-motion`: render a calm ambient constellation instead of drifting motes.
        isReducedMotion -> (maxPoolSize / 3).coerceAtLeast(4)
        maxCountOverride != null -> maxCountOverride.coerceIn(1, maxPoolSize)
        isMobile -> if (isZenMode) 24 else 16
        else -> if (isZenMode) 42 else 28
    }.coerceIn(0, maxPoolSize)

    val sim = remember(particleTheme, maxPoolSize) {
        ParticleSimulationState(
            particles = MutableList(maxPoolSize) {
                spawnParticle(particleTheme, 1440f, 900f)
            },
            zenEmphasis = if (isZenMode) 1f else 0f,
        )
    }
    val drawTick = remember { mutableLongStateOf(0L) }

    val latestIsZenMode by rememberUpdatedState(isZenMode)
    val latestActiveCount by rememberUpdatedState(activeCount)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)

    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    val pixelScale = LocalDensity.current.density
    LaunchedEffect(particleTheme, maxPoolSize, visibilityEpoch, isReducedMotion, pixelScale) {
        if (isReducedMotion || latestIsDocumentHidden()) return@LaunchedEffect
        var lastNanos = 0L
        var keepRunning = true
        while (keepRunning) {
            withFrameNanos { now ->
                if (latestIsDocumentHidden()) {
                    keepRunning = false
                    lastNanos = 0L
                    return@withFrameNanos
                }
                if (lastNanos != 0L) {
                    val dtSec = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.002f, 0.05f)
                    val step = dtSec * 60f
                    val travel = step * pixelScale
                    val margin = 24f * pixelScale
                    val targetZen = if (latestIsZenMode) 1f else 0f
                    sim.zenEmphasis += (targetZen - sim.zenEmphasis) * (1f - exp(-dtSec / 0.26f))
                    val w = sim.stageW.coerceAtLeast(320f)
                    val h = sim.stageH.coerceAtLeast(320f)
                    val limit = latestActiveCount.coerceIn(0, sim.particles.size)
                    for (i in 0 until limit) {
                        val p = sim.particles[i]
                        when (particleTheme) {
                            "sakura" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.rotation += p.rotSpeed * step
                                p.flip += p.flipSpeed * step
                                p.x += (sin(p.swayAngle) * 0.75f + p.speedX) * travel
                                p.y += p.speedY * travel
                            }

                            "snow" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.45f + p.speedX) * step
                                p.y += p.speedY * step
                            }

                            "ocean" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.50f + p.speedX) * travel
                                p.y += p.speedY * travel
                            }

                            else -> {
                                p.swayAngle += p.swaySpeed * step
                                val sway = sin(p.swayAngle)
                                p.alpha = (p.baseAlpha + sway * 0.18f).coerceIn(0.05f, 0.95f)
                                p.x += (p.speedX + sway * .13f) * travel
                                p.y += (p.speedY + if (particleTheme == "anna-breeze") sway * .28f else 0f) * travel
                            }
                        }
                        if (p.x > w + margin) p.x = -margin
                        if (p.x < -margin) p.x = w + margin
                        val falling = p.speedY > 0f
                        if ((falling && p.y > h + margin) || (!falling && p.y < -margin)) {
                            sim.particles[i] = spawnParticle(particleTheme, w, h, if (falling) -margin else h + margin)
                        }
                    }
                    drawTick.longValue = now
                }
                lastNanos = now
            }
        }
    }

    val shapes = remember { BannerShapes() }
    val petalLight = remember(accentColor) { lerp(accentColor, Color(0xFFFFD6DF), .58f) }
    val petalDeep = remember(accentColor) { lerp(accentColor, Color(0xFFFFD6DF), .23f) }
    val twilight = remember(accentColor) { lerp(accentColor, Color.White, .55f) }
    val glow = remember(particleTheme, accentColor) {
        val light = when (particleTheme) {
            "stardust" -> Color(0xFFFFCE72)
            "ruby-stage" -> Color(0xFFFF9DAF)
            else -> accentColor
        }
        Brush.radialGradient(listOf(light.copy(alpha = .68f), light.copy(alpha = 0f)), Offset.Zero, 1f)
    }
    val snowGlow = remember {
        listOf(Color.White, Color(0xFFE0F2FE)).map { color ->
            Brush.radialGradient(listOf(color.copy(alpha = .35f), Color.Transparent), Offset.Zero, 1f)
        }
    }
    Canvas(modifier = modifier.fillMaxSize()) {
        val _tick = drawTick.longValue
        if (latestIsDocumentHidden()) return@Canvas
        if (size.width < 2f || size.height < 2f) return@Canvas

        if (!sim.boundsInitialized || sim.stageW != size.width || sim.stageH != size.height) {
            val scaleX = size.width / sim.stageW.coerceAtLeast(1f)
            val scaleY = size.height / sim.stageH.coerceAtLeast(1f)
            for (p in sim.particles) {
                p.x = (p.x * scaleX).coerceIn(0f, size.width)
                p.y = (p.y * scaleY).coerceIn(0f, size.height)
            }
            sim.boundsInitialized = true
        }
        sim.stageW = size.width
        sim.stageH = size.height

        val alphaBoost = if (latestIsDark) 1f else 0.78f
        val zen = sim.zenEmphasis
        val limit = latestActiveCount.coerceIn(0, sim.particles.size)

        for (i in 0 until limit) {
            val p = sim.particles[i]
            val px = p.x
            val py = p.y
            val x = px / size.width
            val y = py / size.height
            val subjectAlpha = if (subject == null) 1f else {
                val distance = maxOf(subject.left - x, x - subject.right, subject.top - y, y - subject.bottom)
                val fade = (distance / .08f).coerceIn(0f, 1f)
                .22f + .78f * fade * fade * (3f - 2f * fade)
            }
            val lyricX = ((.35f - abs(x - .5f)) / .12f).coerceIn(0f, 1f)
            val lyricY = ((.13f - abs(y - .815f)) / .065f).coerceIn(0f, 1f)
            val attenuation = minOf(subjectAlpha, 1f - .58f * zen * lyricX * lyricY)
            val a = (p.alpha * alphaBoost * attenuation).coerceIn(0f, 1f)

            when (particleTheme) {
                "sakura" -> {
                    val s = p.size * density * (1f + zen * 0.25f)
                    val flipScale = sin(p.flip).coerceIn(-1f, 1f)
                    val safeFlip = .18f + abs(flipScale) * .82f
                    val fillCol = if (p.isVariant) petalLight else petalDeep
                    atParticle(px, py, s, p.rotation * (180f / PI.toFloat()), s * safeFlip) {
                        drawPath(shapes.blossom, fillCol.copy(alpha = a))
                        val fold = if (flipScale > 0f) Color.White else accentColor
                        drawPath(shapes.fold, fold.copy(alpha = a * .53f))
                        drawPath(shapes.blossom, Color(0xFF553444).copy(alpha = a * .36f), style = shapes.edge)
                    }
                }

                "snow" -> {
                    val r = p.size * (1f + zen * (0.60f + p.size * 0.22f)) * density
                    val coreColor = if (p.isVariant) Color(0xFFE0F2FE) else Color.White
                    val glowR = (r * (if (p.isVariant) 2.4f else 1.8f)).coerceAtLeast(1f)
                    atParticle(px, py, glowR) {
                        drawCircle(snowGlow[if (p.isVariant) 1 else 0], radius = 1f, center = Offset.Zero, alpha = a)
                    }
                    drawCircle(Color(0xFF39506D).copy(alpha = a * .28f), radius = r + .55.dp.toPx(), center = Offset(px, py))
                    drawCircle(coreColor.copy(alpha = a), radius = r, center = Offset(px, py))
                }

                "ocean" -> {
                    val r = p.size * (2.1f + zen * .55f) * density
                    atParticle(px, py, r) {
                        drawCircle(Color(0xFF8DE7FF).copy(alpha = a * .14f), 1f, Offset.Zero)
                        drawCircle(Color(0xFF225570).copy(alpha = a * .52f), 1f, Offset.Zero, style = shapes.rim)
                        drawArc(Color(0xFFACF5FF).copy(alpha = a), 14f, 136f, false,
                            Offset(-.9f, -.9f), Size(1.8f, 1.8f), style = shapes.rim)
                        drawArc(Color.White.copy(alpha = a), 199f, 58f, false,
                            Offset(-.79f, -.79f), Size(1.58f, 1.58f), style = shapes.rim)
                        drawCircle(Color.White.copy(alpha = a), .12f, Offset(.13f, -.74f))
                    }
                }

                "ruby-stage", "anna-breeze" -> {
                    val margin = (abs(x - 0.5f) * 2f).coerceIn(0f, 1f)
                    val strength = a * (0.76f + margin * 0.24f)
                    val r = p.size * (1f + zen * 0.2f) * density
                    if (particleTheme == "ruby-stage") {
                        val tint = if (p.isVariant) Color(0xFFFFDB92) else Color(0xFFFF93BA)
                        atParticle(px, py, r * 1.85f, 19f * cos(p.swayAngle)) {
                            drawCircle(glow, 1f, Offset.Zero, alpha = strength)
                            drawPath(shapes.flare, tint.copy(alpha = strength))
                            drawCircle(Color.White.copy(alpha = strength), .15f, Offset.Zero)
                        }
                    } else {
                        val tint = if (p.isVariant) Color(0xFFFBE0AB) else Color(0xFFB8ECFF)
                        atParticle(px, py, r * 1.35f, -8f + 15f * sin(p.swayAngle)) {
                            drawPath(shapes.breeze, Color(0xFF2F566E).copy(alpha = strength * .45f), style = shapes.edge)
                            drawPath(shapes.breeze, tint.copy(alpha = strength))
                        }
                    }
                }

                else -> {
                    val stardust = particleTheme == "stardust"
                    val col = if (stardust) Color(0xFFFFE49B) else twilight
                    val r = p.size * (3.2f + zen * .85f) * density
                    atParticle(px, py, r) {
                        drawCircle(glow, 1f, Offset.Zero, alpha = a)
                        if (stardust && p.isVariant) {
                            drawPath(shapes.flare, col.copy(alpha = a))
                        } else {
                            drawCircle(col.copy(alpha = a), .34f, Offset.Zero)
                        }
                        drawCircle(Color.White.copy(alpha = a * .9f), .16f, Offset.Zero)
                    }
                }
            }
        }
    }
}
