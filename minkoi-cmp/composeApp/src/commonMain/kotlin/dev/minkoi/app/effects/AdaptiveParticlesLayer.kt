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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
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

private fun spawnParticle(mode: String, w: Float, h: Float, randomY: Boolean): AmbientParticle {
    val depth = Random.nextFloat()
    val sx = Random.nextFloat() * w
    return when (mode) {
        "sakura" -> AmbientParticle(
            x = sx,
            y = if (randomY) Random.nextFloat() * h else -20f,
            size = depth * 6f + 5f,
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
            y = if (randomY) Random.nextFloat() * h else -14f,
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
            y = if (randomY) Random.nextFloat() * h else h + 10f,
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
            y = if (randomY) Random.nextFloat() * h else h + 16f,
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
                y = if (randomY) Random.nextFloat() * h else h + 12f,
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
            y = if (randomY) Random.nextFloat() * h else h + 10f,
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
                spawnParticle(particleTheme, 1440f, 900f, randomY = true)
            },
            zenEmphasis = if (isZenMode) 1f else 0f,
        )
    }
    val drawTick = remember { mutableLongStateOf(0L) }

    val latestIsZenMode by rememberUpdatedState(isZenMode)
    val latestActiveCount by rememberUpdatedState(activeCount)
    val latestAccentColor by rememberUpdatedState(accentColor)
    val latestIsDark by rememberUpdatedState(isDark)
    val latestIsDocumentHidden by rememberUpdatedState(isDocumentHidden)

    val visibilityEpoch = rememberDocumentVisibilityEpoch()

    LaunchedEffect(particleTheme, maxPoolSize, visibilityEpoch, isReducedMotion) {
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
                                p.x += (sin(p.swayAngle) * 0.75f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y > h + 20f) sim.particles[i] = spawnParticle("sakura", w, h, false)
                                if (p.x > w + 20f) p.x = -10f
                                if (p.x < -20f) p.x = w + 10f
                            }

                            "snow" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.45f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y > h + 12f) sim.particles[i] = spawnParticle("snow", w, h, false)
                                if (p.x > w + 10f) p.x = 0f
                                if (p.x < -10f) p.x = w
                            }

                            "ocean" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.50f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y < -16f) sim.particles[i] = spawnParticle("ocean", w, h, false)
                                if (p.x > w + 15f) p.x = 0f
                                if (p.x < -15f) p.x = w
                            }

                            else -> {
                                p.swayAngle += p.swaySpeed * step
                                p.alpha = (p.baseAlpha + sin(p.swayAngle) * 0.18f).coerceIn(0.05f, 0.95f)
                                p.x += p.speedX * step
                                p.y += p.speedY * step
                                if (p.y < -10f) sim.particles[i] = spawnParticle(particleTheme, w, h, false)
                                if (p.x > w + 10f) p.x = 0f
                                if (p.x < -10f) p.x = w
                            }
                        }
                    }
                    drawTick.longValue = now
                }
                lastNanos = now
            }
        }
    }

    val petalPath = remember { Path() }
    Canvas(modifier = modifier.fillMaxSize()) {
        val _tick = drawTick.longValue
        if (latestIsDocumentHidden()) return@Canvas
        if (size.width < 2f || size.height < 2f) return@Canvas

        if (!sim.boundsInitialized) {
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
        val accent = latestAccentColor
        val zen = sim.zenEmphasis
        val limit = latestActiveCount.coerceIn(0, sim.particles.size)

        for (i in 0 until limit) {
            val p = sim.particles[i]
            val px = p.x.coerceIn(-24f, size.width + 24f)
            val py = p.y.coerceIn(-24f, size.height + 24f)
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
                    val s = p.size * (1f + zen * 0.25f)
                    val flipScale = sin(p.flip).coerceIn(-1f, 1f)
                    val safeFlip = if (abs(flipScale) < 0.12f) 0.12f else flipScale
                    petalPath.reset()
                    petalPath.moveTo(0f, -s)
                    petalPath.cubicTo(s * 0.8f, -s * 0.4f, s * 0.7f, s * 0.6f, 0f, s)
                    petalPath.cubicTo(-s * 0.7f, s * 0.6f, -s * 0.8f, -s * 0.4f, 0f, -s)
                    val fillCol = lerp(accent, Color(0xFFFFD6DF), if (p.isVariant) .58f else .23f)
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation * (180f / PI.toFloat()), Offset.Zero)
                        scale(1f, safeFlip, Offset.Zero)
                    }) {
                        drawPath(petalPath, fillCol.copy(alpha = a))
                        drawPath(petalPath, Color(0xFF553444).copy(alpha = a * .26f), style = Stroke(width = 0.8.dp.toPx()))
                    }
                }

                "snow" -> {
                    val r = p.size * (1f + zen * (0.60f + p.size * 0.22f)) * density
                    val coreColor = if (p.isVariant) Color(0xFFE0F2FE) else Color.White
                    val glowR = (r * (if (p.isVariant) 2.4f else 1.8f)).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(coreColor.copy(alpha = a * 0.35f), Color.Transparent),
                            center = Offset(px, py),
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = Offset(px, py),
                    )
                    drawCircle(Color(0xFF39506D).copy(alpha = a * .28f), radius = r + .55.dp.toPx(), center = Offset(px, py))
                    drawCircle(coreColor.copy(alpha = a), radius = r, center = Offset(px, py))
                }

                "ocean" -> {
                    val r = p.size * (1f + zen * 0.45f) * density
                    drawCircle(Color(0xFF164454).copy(alpha = a * .38f), radius = r * .85f, center = Offset(px, py))
                    drawCircle(Color(0xFFACE7E9).copy(alpha = a * .6f), radius = r * .72f, center = Offset(px, py))
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.7f),
                        radius = (r * 0.25f).coerceAtLeast(1f),
                        center = Offset(px - r * 0.32f, py - r * 0.32f),
                    )
                }

                "ruby-stage", "anna-breeze" -> {
                    val margin = (abs(px / size.width - 0.5f) * 2f).coerceIn(0f, 1f)
                    val strength = a * (0.76f + margin * 0.24f)
                    val r = p.size * (1f + zen * 0.2f) * density
                    val center = Offset(px, py)
                    if (particleTheme == "ruby-stage") {
                        val gold = Color(0xFFFFD191)
                        val rose = Color(0xFFFFA5C7)
                        if (p.isVariant) {
                            val tint = gold.copy(alpha = strength)
                            drawCircle(Color(0xFF764758).copy(alpha = strength * .28f), r * .51f, center)
                            drawLine(tint, Offset(px - r * 0.7f, py), Offset(px + r * 0.7f, py), 1.05.dp.toPx())
                            drawLine(tint, Offset(px, py - r), Offset(px, py + r), 1.05.dp.toPx())
                            drawCircle(Color.White.copy(alpha = strength * 0.85f), 0.74.dp.toPx(), center)
                        } else {
                            drawCircle(rose.copy(alpha = strength), r * 0.44f, center)
                        }
                    } else {
                        val tip = Offset(px + r * 3f, py - r * 0.68f)
                        val tint = if (p.isVariant) Color(0xFFFBE0AB) else Color(0xFFB8ECFF)
                        drawLine(Color(0xFF2F566E).copy(alpha = strength * .32f), center, tip, 2.dp.toPx())
                        drawLine(tint.copy(alpha = strength * 0.88f), center, tip, 1.15.dp.toPx())
                    }
                }

                else -> {
                    val col = if (particleTheme == "stardust") Color(0xFFF8D994)
                        else lerp(accent, Color(0xFFE9DEFA), .48f)
                    val r = p.size * (1f + zen * 0.45f) * density
                    val center = Offset(px, py)
                    drawCircle(Color(0xFF342C48).copy(alpha = a * .32f), radius = r + .4.dp.toPx(), center = center)
                    drawCircle(col.copy(alpha = a), radius = r, center = center)
                    if (p.isVariant) {
                        drawCircle(Color.White.copy(alpha = a * .66f), radius = r * .44f, center = center)
                    }
                }
            }
        }
    }
}
