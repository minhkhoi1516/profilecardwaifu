package dev.minkoi.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import dev.minkoi.app.bridge.AudioFrameStats
import dev.minkoi.app.coui.CouiSquircleDefaults
import dev.minkoi.app.coui.CouiSquircleShape
import dev.minkoi.app.coui.CouiTheme
import dev.minkoi.app.data.MinkoiPersona
import dev.minkoi.app.liquid.LiquidButton
import dev.minkoi.app.liquid.LiquidButtonStyle
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

// ============================================================================
// 1. EXACT 5-MODE PER-PERSONA AMBIENT PARTICLE ENGINE (`js/stars.js`)
//    snow (Alya), stardust (Mahiru), sakura (Kaoruko/SakuraMiku/NakanoMiku),
//    twilight (Shinobu/Hinako), ocean (Umi) + smooth Zen Mode emphasis
// ============================================================================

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
            size = depth * 1.6f + 0.6f,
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
            isVariant = false,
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
        else -> AmbientParticle(
            x = sx,
            y = if (randomY) Random.nextFloat() * h else h + 10f,
            size = depth * 1.6f + 0.65f,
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
            isVariant = false,
        )
    }
}

@Composable
fun AdaptiveParticlesLayer(
    particleTheme: String,
    accentColor: Color,
    isDark: Boolean,
    isZenMode: Boolean,
    isDesktop: Boolean,
    modifier: Modifier = Modifier,
) {
    val count = remember(particleTheme, isDesktop) {
        if (!isDesktop) {
            if (particleTheme == "sakura") 20 else 28
        } else {
            if (particleTheme == "sakura") 38 else 62
        }
    }
    val particles = remember(particleTheme, count) {
        MutableList(count) { spawnParticle(particleTheme, 1440f, 900f, randomY = true) }
    }
    var zenEmphasis by remember { mutableFloatStateOf(if (isZenMode) 1f else 0f) }
    var frameTick by remember { mutableLongStateOf(0L) }
    var stageW by remember { mutableFloatStateOf(1440f) }
    var stageH by remember { mutableFloatStateOf(900f) }
    val latestIsZenMode by rememberUpdatedState(isZenMode)

    LaunchedEffect(particleTheme, count) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 64f)
                    val step = dtMs * 0.06f
                    val targetZen = if (latestIsZenMode) 1f else 0f
                    zenEmphasis += (targetZen - zenEmphasis) * (1f - exp(-dtMs / 260f))
                    val w = stageW.coerceAtLeast(320f)
                    val h = stageH.coerceAtLeast(320f)
                    for (i in particles.indices) {
                        val p = particles[i]
                        when (particleTheme) {
                            "sakura" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.rotation += p.rotSpeed * step
                                p.flip += p.flipSpeed * step
                                p.x += (sin(p.swayAngle) * 0.75f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y > h + 20f) particles[i] = spawnParticle("sakura", w, h, false)
                                if (p.x > w + 20f) p.x = -10f
                                if (p.x < -20f) p.x = w + 10f
                            }
                            "snow" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.45f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y > h + 12f) particles[i] = spawnParticle("snow", w, h, false)
                                if (p.x > w + 10f) p.x = 0f
                                if (p.x < -10f) p.x = w
                            }
                            "ocean" -> {
                                p.swayAngle += p.swaySpeed * step
                                p.x += (sin(p.swayAngle) * 0.50f + p.speedX) * step
                                p.y += p.speedY * step
                                if (p.y < -16f) particles[i] = spawnParticle("ocean", w, h, false)
                                if (p.x > w + 15f) p.x = 0f
                                if (p.x < -15f) p.x = w
                            }
                            else -> {
                                p.swayAngle += p.swaySpeed * step
                                p.alpha = (p.baseAlpha + sin(p.swayAngle) * 0.18f).coerceIn(0.05f, 0.95f)
                                p.x += p.speedX * step
                                p.y += p.speedY * step
                                if (p.y < -10f) particles[i] = spawnParticle(particleTheme, w, h, false)
                                if (p.x > w + 10f) p.x = 0f
                                if (p.x < -10f) p.x = w
                            }
                        }
                    }
                    frameTick = now
                }
                lastNanos = now
            }
        }
    }

    val petalPath = remember { Path() }
    Canvas(modifier = modifier.fillMaxSize()) {
        val _tick = frameTick
        stageW = size.width
        stageH = size.height
        val alphaBoost = if (isDark) 1f else 0.78f

        for (i in particles.indices) {
            val p = particles[i]
            val px = p.x.coerceIn(-24f, size.width + 24f)
            val py = p.y.coerceIn(-24f, size.height + 24f)
            val a = (p.alpha * alphaBoost).coerceIn(0f, 1f)

            when (particleTheme) {
                "sakura" -> {
                    val s = p.size * (1f + zenEmphasis * 0.25f)
                    val flipScale = sin(p.flip).coerceIn(-1f, 1f)
                    val safeFlip = if (abs(flipScale) < 0.12f) 0.12f else flipScale
                    petalPath.reset()
                    petalPath.moveTo(0f, -s)
                    petalPath.cubicTo(s * 0.8f, -s * 0.4f, s * 0.7f, s * 0.6f, 0f, s)
                    petalPath.cubicTo(-s * 0.7f, s * 0.6f, -s * 0.8f, -s * 0.4f, 0f, -s)
                    val fillCol = if (p.isVariant) Color(0xFFFFB7C5) else Color(0xFFFB7185)
                    withTransform({
                        translate(px, py)
                        rotate(p.rotation * (180f / PI.toFloat()), Offset.Zero)
                        scale(1f, safeFlip, Offset.Zero)
                    }) {
                        drawPath(petalPath, fillCol.copy(alpha = a))
                        drawPath(petalPath, Color.White.copy(alpha = a * 0.4f), style = Stroke(width = 0.6f))
                    }
                }
                "snow" -> {
                    val r = p.size * (1f + zenEmphasis * (0.60f + p.size * 0.22f)) * density
                    val coreColor = if (p.isVariant) Color(0xFFE0F2FE) else Color.White
                    val glowR = r * (if (p.isVariant) 3.4f else 2.2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(coreColor.copy(alpha = a * 0.55f), Color.Transparent),
                            center = Offset(px, py),
                            radius = glowR.coerceAtLeast(1f),
                        ),
                        radius = glowR,
                        center = Offset(px, py),
                    )
                    drawCircle(coreColor.copy(alpha = a), radius = r, center = Offset(px, py))
                }
                "ocean" -> {
                    val r = p.size * (1f + zenEmphasis * 0.45f) * density
                    drawCircle(color = Color(0xFF22D3EE).copy(alpha = a * 0.22f), radius = r, center = Offset(px, py))
                    drawCircle(color = accentColor.copy(alpha = a * 0.85f), radius = r, center = Offset(px, py), style = Stroke(width = 0.9.dp.toPx()))
                    drawCircle(color = Color.White.copy(alpha = a * 0.7f), radius = (r * 0.25f).coerceAtLeast(1f), center = Offset(px - r * 0.32f, py - r * 0.32f))
                }
                else -> {
                    val col = if (particleTheme == "stardust") Color(0xFFFBBF24) else accentColor
                    val r = p.size * (1f + zenEmphasis * 0.85f) * density
                    val glowR = (r * 3.8f).coerceAtLeast(2f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = a * 0.62f), Color.Transparent),
                            center = Offset(px, py),
                            radius = glowR,
                        ),
                        radius = glowR,
                        center = Offset(px, py),
                    )
                    drawCircle(col.copy(alpha = a), radius = r, center = Offset(px, py))
                }
            }
        }
    }
}

// ============================================================================
// 2. EXACT MINKOI 5.5 SOUNDSTAGE VISUALIZER (`js/visualizer.js` + `js/audio-reactivity.js`)
//    - Analytic damped harmonic oscillator (`springVector`) — 100% stable at 60/90/120Hz!
//    - Smooth fade-out when paused (NO static uniform gear ring!) & explosive organic sweep when playing!
//    - `FilterQuality.High` mipmap + cubic filtering on chibi portrait (ZERO jagged edges!)
// ============================================================================

private fun analyticSpringStep(
    pos: FloatArray,
    vel: FloatArray,
    tgt: FloatArray,
    dt: Float,
    omega: Float,
    damping: Float,
) {
    val z = damping.coerceIn(0.55f, 0.98f)
    val w = omega * sqrt(1f - z * z)
    val e = exp(-z * omega * dt)
    val c = cos(w * dt)
    val s = sin(w * dt) / w.coerceAtLeast(0.001f)
    for (i in pos.indices) {
        val x = pos[i] - tgt[i]
        val v = vel[i]
        pos[i] = tgt[i] + e * (x * c + (v + z * omega * x) * s)
        vel[i] = e * (v * c - (z * omega * v + omega * omega * x) * s)
        if (abs(pos[i] - tgt[i]) < 0.0001f && abs(vel[i]) < 0.001f) {
            pos[i] = tgt[i]
            vel[i] = 0f
        }
    }
}

private class VisualizerPhysicsState {
    val positions = FloatArray(48)
    val velocities = FloatArray(48)
    val targets = FloatArray(48)
    val crownPos = FloatArray(44)
    val crownVel = FloatArray(44)
    val crownTgt = FloatArray(44)
    val mangaPos = FloatArray(16)
    val mangaVel = FloatArray(16)
    val mangaTgt = FloatArray(16)
    val macro = FloatArray(3)
    val macroVel = FloatArray(3)
    val macroTgt = FloatArray(3)
    val peaks = FloatArray(48)
    val peakHold = FloatArray(48)
    var orbitPhase = 0f
    var orbitVelocity = 0.16f
    var gradientClock = 0f
    var sceneOpacity = 0f
    var damping = 0.85f
    var waveGain = 1f
    var idleClock = 0f

    fun step(
        dt: Float,
        isPlaying: Boolean,
        stats: AudioFrameStats,
        bands48: FloatArray,
        wave64: FloatArray,
        reactivity: Float,
    ) {
        idleClock += dt
        val live = isPlaying && stats.active && stats.energy > 0.002f
        val energy = if (live) stats.energy else if (isPlaying) 0.48f else 0f
        val bass = if (live) stats.bass else if (isPlaying) 0.42f + 0.20f * sin(idleClock * 4.2f) else 0f
        val mid = if (live) stats.mid else if (isPlaying) 0.36f else 0f
        val treble = if (live) stats.treble else if (isPlaying) 0.32f else 0f

        damping += ((0.94f - energy * 0.18f) - damping) * (1f - exp(-dt / 0.30f))
        val targetOpacity = if (isPlaying) 1f else 0f
        val fadeTau = if (isPlaying) 0.10f else 0.25f
        sceneOpacity += (targetOpacity - sceneOpacity) * (1f - exp(-dt / fadeTau))

        // 1. Update 48 logarithmic spectrum springs
        for (i in 0 until 48) {
            targets[i] = when {
                live -> (bands48[i] * reactivity).coerceIn(0f, 1.15f)
                isPlaying -> (0.28f + 0.46f * (0.5f + 0.5f * sin(idleClock * 3.8f + i * 0.32f)) * (0.6f + 0.4f * cos(idleClock * 2.1f - i * 0.19f))) * reactivity
                else -> 0f
            }
            if (live && stats.onset > 0f) {
                velocities[i] += stats.onset * (0.45f + (1f - i / 47f) * stats.kick) * reactivity * 2.2f
            }
        }
        analyticSpringStep(positions, velocities, targets, dt, 17f + energy * 7f, damping)

        // 2. Update 44 Aurora Crown springs (shoulders carry bass; high arch carries expressive mid/presence!)
        for (i in 0 until 44) {
            val dist = abs(i - 21.5f) / 21.5f
            val bandIdx = (((1f - dist) * 29f).roundToInt() + 5).coerceIn(0, 47)
            val dx = cos((0.91f + (i / 43f) * 1.18f) * PI.toFloat())
            crownTgt[i] = targets[bandIdx].coerceIn(0f, 1.15f)
            if (live && stats.onset > 0f) {
                crownVel[i] += stats.onset * (0.55f + abs(dx) * stats.kick) * reactivity * 2.4f
            }
        }
        analyticSpringStep(crownPos, crownVel, crownTgt, dt, 15f + energy * 7f, (damping - 0.06f).coerceIn(0.55f, 0.96f))

        // 3. Update 16 Manga Soundwave springs
        var wavePower = 0f
        for (i in 0 until 16) {
            val j = ((i / 15f) * 63f).roundToInt().coerceIn(0, 63)
            val filtered = if (live) {
                val prevW = wave64[(j - 1).coerceAtLeast(0)]
                val nextW = wave64[(j + 1).coerceAtMost(63)]
                wave64[j] * 0.5f + (prevW + nextW) * 0.25f
            } else if (isPlaying) {
                0.42f * sin(idleClock * 5.2f + i * 0.65f)
            } else 0f
            mangaTgt[i] = filtered
            wavePower += filtered * filtered
        }
        val wantedGain = if (isPlaying) min(3.4f, 0.30f / sqrt(wavePower / 16f).coerceAtLeast(0.08f)) else 1f
        waveGain += (wantedGain - waveGain) * (1f - exp(-dt / 0.20f))
        for (i in 0 until 16) {
            mangaTgt[i] = (mangaTgt[i] * waveGain).coerceIn(-0.95f, 0.95f)
            if (live && stats.onset > 0f) {
                mangaVel[i] += stats.onset * sign(mangaTgt[i]) * 1.6f * reactivity
            }
        }
        analyticSpringStep(mangaPos, mangaVel, mangaTgt, dt, 22f + mid * 10f, 0.84f)

        // 4. Macro bass/kick/envelope springs
        macroTgt[0] = (bass * 0.65f + energy * 0.35f).coerceIn(0f, 1.15f)
        macroTgt[1] = 0f
        macroTgt[2] = energy.coerceIn(0f, 1.15f)
        if (live && stats.onset > 0f) {
            macroVel[1] += (stats.onset * 1.2f + stats.kick * 2.6f) * reactivity
            orbitVelocity = min(0.68f, orbitVelocity + (stats.onset * 0.14f + stats.kick * 0.24f) * reactivity)
        }
        analyticSpringStep(macro, macroVel, macroTgt, dt, 13f, 0.78f)

        // 5. Peak hold markers
        for (i in 0 until 48) {
            positions[i] = positions[i].coerceIn(0f, 1.25f)
            if (positions[i] >= peaks[i]) {
                peaks[i] = positions[i]
                peakHold[i] = 0.09f
            } else if (peakHold[i] > 0f) {
                peakHold[i] -= dt
            } else {
                peaks[i] = (peaks[i] - dt * 0.75f).coerceAtLeast(positions[i])
            }
        }
        for (i in 0 until 44) crownPos[i] = crownPos[i].coerceIn(0f, 1.25f)

        val eqVel = if (isPlaying) energy * 0.26f + 0.06f else 0f
        val drag = exp(-1.6f * dt)
        orbitPhase = (orbitPhase + eqVel * dt + (orbitVelocity - eqVel) * (1f - drag) / 1.6f) % (2f * PI.toFloat())
        orbitVelocity = (eqVel + (orbitVelocity - eqVel) * drag).coerceIn(0f, 0.68f)
        gradientClock += dt * (0.10f + energy * 0.42f) + (if (live) stats.onset * 0.20f else 0f)
    }
}

@Composable
fun Minkoi55AvatarStage(
    persona: MinkoiPersona,
    avatar: ImageBitmap?,
    isPlaying: Boolean,
    audioStats: AudioFrameStats,
    bands48: FloatArray,
    wave64: FloatArray,
    vizStyleId: String,
    vizIntensity: Float,
    vizReactivity: Float,
    stageBackdrop: Backdrop,
    isDesktop: Boolean,
    onOpenVisualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = CouiTheme.colors
    val fonts = CouiTheme.fonts
    val physics = remember { VisualizerPhysicsState() }
    var frameTick by remember { mutableLongStateOf(0L) }
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestAudioStats by rememberUpdatedState(audioStats)
    val latestVizReactivity by rememberUpdatedState(vizReactivity)

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    physics.step(dt, latestIsPlaying, latestAudioStats, bands48, wave64, latestVizReactivity)
                    frameTick = now
                }
                lastNanos = now
            }
        }
    }

    val infinite = rememberInfiniteTransition(label = "avatarStageAnim")
    val haloRotCw by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing)),
        label = "haloCw",
    )
    val haloRotCcw by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(26_000, easing = LinearEasing)),
        label = "haloCcw",
    )
    val ripplePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3000, easing = LinearEasing)),
        label = "ripple",
    )
    val chibiBobY by infinite.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
        label = "chibiBob",
    )

    val vizName = remember(vizStyleId) {
        MINKOI_VIZ_STYLES.firstOrNull { it.id == vizStyleId }?.name?.uppercase() ?: "AURORA CROWN"
    }

    val (chibiHeight, chibiOffsetY) = remember(persona.key) {
        when (persona.key) {
            "sakuramiku" -> 166.dp to (-2).dp
            "nakanomiku" -> 158.dp to (-2).dp
            "hinako", "kaoruko" -> 146.dp to (-4).dp
            else -> 144.dp to (-4).dp
        }
    }

    val stageSize = if (isDesktop) 280.dp else 260.dp

    Box(
        modifier = modifier
            .width(stageSize)
            .height(stageSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _t = frameTick
            val cx = size.width / 2f
            val cy = size.height * 0.45f
            val discR = 58.dp.toPx()

            // A. Soft radial studio spotlight bloom (`v5-aether.css:251`)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (colors.isDark) Color.White.copy(alpha = 0.09f) else colors.primary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = size.minDimension * 0.48f,
                ),
                radius = size.minDimension * 0.48f,
                center = Offset(cx, cy),
            )

            // B. 3 Pulsing Ethereal `.ripple-ground` Waves
            val rippleColors = arrayOf(colors.primary, colors.primarySecondary, Color(0xFF818CF8))
            val rippleAlphaMul = if (isPlaying) 0.78f else 0.34f
            for (rIdx in 0..2) {
                val p = (ripplePhase + rIdx / 3f) % 1f
                val eased = 1f - (1f - p).pow(3)
                val rad = discR * (0.94f + eased * 0.46f)
                val a = (1f - p) * rippleAlphaMul
                if (a > 0.01f) {
                    drawCircle(
                        color = rippleColors[rIdx].copy(alpha = a),
                        radius = rad,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            }

            // C. Audio-Reactive Accent Halo Aura behind Pedestal Disc
            val bassPulse = physics.macro[0].coerceIn(0f, 1.2f)
            val envEnergy = physics.macro[2].coerceIn(0f, 1.2f)
            val auraRadius = discR * (1.38f + bassPulse * 0.38f)
            val auraAlpha = (0.18f + envEnergy * 0.42f).coerceIn(0.14f, 0.62f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.primary.copy(alpha = auraAlpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = auraRadius,
                ),
                radius = auraRadius,
                center = Offset(cx, cy),
            )

            // D. Pedestal Disc (Obsidian Glass in Dark, Alabaster Ceramic in Light)
            val pRad = discR * (1f + bassPulse * 0.045f)
            val discBrush = if (colors.isDark) {
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0x18FFFFFF),
                        0.65f to Color(0xF0121626),
                        1.0f to Color(0xFA080A12),
                    ),
                    center = Offset(cx, cy - pRad * 0.22f),
                    radius = pRad * 1.15f,
                )
            } else {
                Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFFFFFFFF),
                        0.65f to Color(0xFFEDF2F7),
                        1.0f to Color(0xFFE2E8F0),
                    ),
                    center = Offset(cx, cy - pRad * 0.25f),
                    radius = pRad * 1.15f,
                )
            }
            drawCircle(brush = discBrush, radius = pRad, center = Offset(cx, cy))
            drawCircle(
                color = colors.primary.copy(alpha = if (colors.isDark) 0.85f else 0.72f),
                radius = pRad + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // E. Dual Counter-Rotating Celestial Halos (`122dp` & `134dp`)
            rotate(haloRotCw, pivot = Offset(cx, cy)) {
                drawArc(
                    color = colors.primary.copy(alpha = 0.38f),
                    startAngle = 0f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(cx - 61.dp.toPx(), cy - 61.dp.toPx()),
                    size = Size(122.dp.toPx(), 122.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            rotate(haloRotCcw, pivot = Offset(cx, cy)) {
                drawArc(
                    color = colors.primarySecondary.copy(alpha = 0.46f),
                    startAngle = 35f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(cx - 67.dp.toPx(), cy - 67.dp.toPx()),
                    size = Size(134.dp.toPx(), 134.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // F. EXPRESSIVE 4-MODE SOUNDSTAGE VISUALIZER (`js/visualizer.js`)
            // When paused, draw ONLY delicate resting crown/orbit guide geometry (ZERO stiff static cog ring!);
            // when playing, `sceneOpacity` glides to 1.0 and bars dance dramatically up to 46dp reach!
            val primaryViz = if (colors.isDark) colors.primary else lerp(colors.primary, Color(0xFF0B1020), 0.30f)
            val secondaryViz = if (colors.isDark) colors.primarySecondary else lerp(colors.primarySecondary, Color(0xFF0B1020), 0.30f)
            val highlightViz = lerp(primaryViz, Color.White, if (colors.isDark) 0.48f else 0.30f)
            val midStop = (0.5f + sin(physics.gradientClock * 2f * PI.toFloat()) * 0.24f).coerceIn(0.2f, 0.8f)
            val vizBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to highlightViz,
                    (midStop - 0.18f).coerceIn(0.05f, 0.72f) to secondaryViz,
                    midStop to primaryViz,
                    (midStop + 0.18f).coerceIn(0.28f, 0.95f) to secondaryViz,
                    1.0f to highlightViz,
                ),
                start = Offset(cx - 125.dp.toPx(), 0f),
                end = Offset(cx + 125.dp.toPx(), size.height * 0.90f),
            )
            val baseR = 70.dp.toPx()
            val extPx = (if (isDesktop) 46.dp else 38.dp).toPx() * vizIntensity
            val alpha = physics.sceneOpacity.coerceIn(0f, 1f)
            val guideAlpha = (0.24f + alpha * 0.18f + envEnergy * 0.12f).coerceIn(0.20f, 0.56f)

            when (vizStyleId) {
                "crown" -> {
                    val segs = arrayOf(
                        floatArrayOf(0.91f, 1.22f, 14f),
                        floatArrayOf(1.30f, 1.70f, 16f),
                        floatArrayOf(1.78f, 2.09f, 14f),
                    )
                    // Delicate 3-segment crown guide arcs (always subtly present, luminous when playing)
                    segs.forEach { seg ->
                        val startDeg = seg[0] * 180f
                        val sweepDeg = (seg[1] - seg[0]) * 180f
                        val gr = baseR - 2.dp.toPx()
                        drawArc(
                            color = highlightViz.copy(alpha = guideAlpha),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(cx - gr, cy - gr),
                            size = Size(gr * 2f, gr * 2f),
                            style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    if (alpha > 0.02f) {
                        val opening = (physics.macro[0] * 5.dp.toPx() + physics.macro[1] * 3.dp.toPx()).coerceIn(0f, 9.dp.toPx())
                        var barIdx = 0
                        segs.forEach { seg ->
                            val n = seg[2].toInt()
                            for (i in 0 until n) {
                                val ang = (seg[0] + (seg[1] - seg[0]) * (i + 0.5f) / n) * PI.toFloat()
                                val dx = cos(ang)
                                val dy = sin(ang)
                                val tip = abs((i + 0.5f) / n - 0.5f) * 2f
                                val v = (physics.crownPos[barIdx.coerceIn(0, 43)] * 0.88f + audioStats.mid * 0.18f + audioStats.treble * tip * 0.12f)
                                    .coerceAtLeast(0f)
                                val r = baseR + opening * (0.55f + abs(dx) * 0.45f)
                                val maxRoom = (size.minDimension * 0.485f - r).coerceAtLeast(2.dp.toPx())
                                val len = (2.6.dp.toPx() + v * extPx + physics.macro[1] * 5.dp.toPx()).coerceIn(2.4.dp.toPx(), maxRoom)
                                val p0 = Offset(cx + dx * r, cy + dy * r)
                                val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                                drawLine(
                                    color = highlightViz.copy(alpha = alpha * (0.12f + envEnergy * 0.16f)),
                                    start = p0,
                                    end = p1,
                                    strokeWidth = 7.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    brush = vizBrush,
                                    start = p0,
                                    end = p1,
                                    strokeWidth = 2.6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    alpha = (alpha * (0.66f + v * 0.34f)).coerceIn(0f, 1f),
                                )
                                barIdx++
                            }
                        }
                    }
                }

                "halo" -> {
                    val r = baseR + (physics.macro[0] * 4.dp.toPx() + physics.macro[1] * 2.dp.toPx()).coerceIn(0f, 7.dp.toPx())
                    drawCircle(
                        color = highlightViz.copy(alpha = guideAlpha),
                        radius = r - 2.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.1.dp.toPx()),
                    )
                    if (alpha > 0.02f) {
                        val haloRanges = arrayOf(intArrayOf(5, 27), intArrayOf(16, 37), intArrayOf(5, 24), intArrayOf(20, 43))
                        for (i in 0 until 64) {
                            val ang = -PI.toFloat() / 2f + (i / 64f) * 2f * PI.toFloat()
                            val dx = cos(ang)
                            val dy = sin(ang)
                            val rng = haloRanges[i / 16]
                            val bandIdx = (rng[0] + ((rng[1] - rng[0]) * (i % 16) / 15f).roundToInt()).coerceIn(0, 47)
                            val v = (physics.positions[bandIdx].pow(1.20f) * 0.96f + audioStats.treble * 0.08f).coerceAtLeast(0f)
                            val maxRoom = (size.minDimension * 0.485f - r).coerceAtLeast(2.dp.toPx())
                            val len = (2.4.dp.toPx() + v * extPx).coerceIn(2.2.dp.toPx(), maxRoom)
                            val p0 = Offset(cx + dx * r, cy + dy * r)
                            val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                            drawLine(
                                color = highlightViz.copy(alpha = alpha * (0.10f + envEnergy * 0.14f)),
                                start = p0,
                                end = p1,
                                strokeWidth = 6.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                brush = vizBrush,
                                start = p0,
                                end = p1,
                                strokeWidth = 2.1.dp.toPx(),
                                cap = StrokeCap.Round,
                                alpha = (alpha * (0.60f + v * 0.40f)).coerceIn(0f, 1f),
                            )
                            if (i % 2 == 0 && physics.peaks[bandIdx] > 0.18f) {
                                val peakR = (r + 3.dp.toPx() + physics.peaks[bandIdx] * extPx * 0.90f)
                                    .coerceAtMost(size.minDimension * 0.49f)
                                drawCircle(
                                    color = primaryViz.copy(alpha = alpha * 0.62f),
                                    radius = 1.4.dp.toPx(),
                                    center = Offset(cx + dx * peakR, cy + dy * peakR),
                                )
                            }
                        }
                    }
                }

                "manga" -> {
                    val baseline = cy + 72.dp.toPx()
                    val waveW = (size.width - 24.dp.toPx()).coerceAtMost(244.dp.toPx())
                    if (alpha > 0.02f) {
                        val amp = (12.dp.toPx() + envEnergy * 30.dp.toPx() + bassPulse * 12.dp.toPx()) * vizIntensity
                        val xs = FloatArray(16) { i -> cx - waveW / 2f + (i / 15f) * waveW }
                        val ys = FloatArray(16)
                        val echoYs = FloatArray(16)
                        for (i in 0 until 16) {
                            val t = i / 15f
                            val taper = 4f * t * (1f - t)
                            val bend = (1f - taper) * (-10.dp.toPx())
                            val center = baseline + bend
                            val disp = physics.mangaPos[i] * amp * taper
                            val cap = 28.dp.toPx()
                            ys[i] = center + cap * tanh(disp / cap)
                            val eDisp = -physics.mangaPos[(i + 1).coerceAtMost(15)] * amp * 0.52f * taper
                            echoYs[i] = center + 7.dp.toPx() + cap * tanh(eDisp / cap)
                        }
                        fun buildSmoothPath(xArr: FloatArray, yArr: FloatArray): Path = Path().apply {
                            moveTo(xArr[0], yArr[0])
                            for (i in 0 until xArr.size - 1) {
                                val p = (i - 1).coerceAtLeast(0)
                                val n = (i + 2).coerceAtMost(xArr.size - 1)
                                cubicTo(
                                    xArr[i] + (xArr[i + 1] - xArr[p]) / 6f,
                                    yArr[i] + (yArr[i + 1] - yArr[p]) / 6f,
                                    xArr[i + 1] - (xArr[n] - xArr[i]) / 6f,
                                    yArr[i + 1] - (yArr[n] - yArr[i]) / 6f,
                                    xArr[i + 1],
                                    yArr[i + 1],
                                )
                            }
                        }
                        val echoPath = buildSmoothPath(xs, echoYs)
                        val mainPath = buildSmoothPath(xs, ys)
                        drawPath(echoPath, secondaryViz.copy(alpha = alpha * 0.44f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(mainPath, highlightViz.copy(alpha = alpha * (0.12f + envEnergy * 0.14f)), style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(mainPath, vizBrush, alpha = alpha, style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round))
                    } else {
                        drawLine(
                            color = highlightViz.copy(alpha = guideAlpha),
                            start = Offset(cx - waveW * 0.42f, baseline),
                            end = Offset(cx + waveW * 0.42f, baseline),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                else -> {
                    val rx = baseR + 5.dp.toPx() + bassPulse * 3.dp.toPx()
                    val ry = baseR * 0.88f + 5.dp.toPx()
                    val tilt = -0.22f
                    val cosT = cos(tilt)
                    val sinT = sin(tilt)
                    rotate(tilt * (180f / PI.toFloat()), pivot = Offset(cx, cy)) {
                        drawOval(
                            color = highlightViz.copy(alpha = guideAlpha),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 1.1.dp.toPx()),
                        )
                    }
                    if (alpha > 0.02f) {
                        val offsets = floatArrayOf(0f, 2.35f, 4.75f)
                        for (cluster in 0..2) {
                            val ang = physics.orbitPhase + offsets[cluster]
                            val ox = cos(ang)
                            val oy = sin(ang)
                            val nx = cx + cosT * rx * ox - sinT * ry * oy
                            val ny = cy + sinT * rx * ox + cosT * ry * oy
                            drawCircle(
                                color = (if (cluster == 1) secondaryViz else primaryViz).copy(alpha = alpha * (0.6f + audioStats.treble * 0.4f)),
                                radius = (2.4.dp.toPx() + audioStats.treble * 2.0.dp.toPx()),
                                center = Offset(nx, ny),
                            )
                            for (i in 0 until 7) {
                                val a = ang - 0.30f + i * 0.075f
                                val x = cosT * rx * cos(a) - sinT * ry * sin(a)
                                val y = sinT * rx * cos(a) + cosT * ry * sin(a)
                                val dist = sqrt(x * x + y * y).coerceAtLeast(1f)
                                val dx = x / dist
                                val dy = y / dist
                                val band = (5 + cluster * 9 + i * 2).coerceIn(0, 47)
                                val v = (physics.positions[band] * 0.85f + audioStats.mid * 0.15f).coerceAtLeast(0f)
                                val len = (2.4.dp.toPx() + v * extPx * 0.95f + physics.macro[1] * 3.dp.toPx()).coerceAtMost(36.dp.toPx())
                                val p0 = Offset(cx + x, cy + y)
                                val p1 = Offset(cx + x + dx * len, cy + y + dy * len)
                                drawLine(
                                    color = highlightViz.copy(alpha = alpha * (0.10f + envEnergy * 0.14f)),
                                    start = p0,
                                    end = p1,
                                    strokeWidth = 6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    brush = vizBrush,
                                    start = p0,
                                    end = p1,
                                    strokeWidth = 2.4.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    alpha = alpha,
                                )
                            }
                        }
                    }
                }
            }
        }

        // LAYER 5: Crisp Anti-Aliased Pop-Out Chibi Portrait (`FilterQuality.High` eliminates all jagged staircasing!)
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = persona.name,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .height(chibiHeight)
                    .width(chibiHeight)
                    .offset(y = (-14).dp + chibiOffsetY)
                    .graphicsLayer { translationY = chibiBobY },
            )
        }

        // Online Status Green Dot (`avatar-status-badge`)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = 42.dp, y = 26.dp)
                .size(16.dp)
                .clip(CircleShape)
                .background(if (colors.isDark) Color(0xFF141824) else Color.White)
                .padding(2.5.dp)
                .clip(CircleShape)
                .background(Color(0xFF10B981)),
        )

        // Bottom-Left `AURORA CROWN` Mono Caption Pill
        val capShape = remember { CouiSquircleShape(CouiSquircleDefaults.FullRadius, CouiSquircleDefaults.CapsuleWeight) }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 6.dp, bottom = 2.dp)
                .clip(capShape)
                .background(colors.secondaryButton, capShape)
                .border(0.75.dp, colors.divider, capShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = vizName,
                color = colors.labelSecondary,
                fontFamily = fonts.pickMono(vizName),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.0.sp,
                maxLines = 1,
            )
        }

        // Bottom-Right `Visualizer` Pure AndroidLiquidGlass Button
        LiquidButton(
            onClick = onOpenVisualizer,
            backdrop = stageBackdrop,
            isDark = colors.isDark,
            style = LiquidButtonStyle.Surface,
            minHeight = 32.dp,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 6.dp),
        ) {
            MinkoiVectorIcon(MinkoiIcon.Sliders, colors.labelSecondary, size = 13.dp)
            Text(
                text = "Visualizer",
                color = colors.labelPrimary,
                fontFamily = fonts.pickBody("Visualizer"),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

// ============================================================================
// 3. EXACT MINKOI 5.5 GROOVED VINYL PLATTER (`FilterQuality.High` Chibi!)
// ============================================================================

@Composable
fun Minkoi55VinylPlatter(
    avatar: ImageBitmap?,
    isPlaying: Boolean,
    bassEnergy: Float,
    accentColor: Color,
    discSize: Dp = 88.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "vinylPlatterSpin")
    val spinDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing)),
        label = "vinylDeg",
    )
    val chibiBounce by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "chibiBounce",
    )

    Box(
        modifier = modifier.size(discSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer {
                    val s = 1f + if (isPlaying) bassEnergy * 0.045f else 0f
                    scaleX = s
                    scaleY = s
                },
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f

            if (isPlaying) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f + bassEnergy * 0.24f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.40f,
                    ),
                    radius = r * 1.40f,
                    center = Offset(cx, cy),
                )
            }

            rotate(if (isPlaying) spinDeg else 0f, pivot = Offset(cx, cy)) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colorStops = arrayOf(
                            0.00f to Color(0xFF10121A),
                            0.125f to Color(0xFF212636),
                            0.25f to Color(0xFF10121A),
                            0.375f to Color(0xFF212636),
                            0.50f to Color(0xFF10121A),
                            0.625f to Color(0xFF212636),
                            0.75f to Color(0xFF10121A),
                            0.875f to Color(0xFF212636),
                            1.00f to Color(0xFF10121A),
                        ),
                        center = Offset(cx, cy),
                    ),
                    radius = r,
                    center = Offset(cx, cy),
                )
                val grooveStep = 3.2.dp.toPx()
                var gr = r * 0.48f
                while (gr < r - 3.dp.toPx()) {
                    drawCircle(color = Color.White.copy(alpha = 0.045f), radius = gr, center = Offset(cx, cy), style = Stroke(width = 0.7.dp.toPx()))
                    gr += grooveStep
                }
                drawCircle(color = Color.White.copy(alpha = 0.14f), radius = r - 1.dp.toPx(), center = Offset(cx, cy), style = Stroke(width = 1.4.dp.toPx()))
                val labelR = r * 0.40f
                drawCircle(
                    brush = Brush.radialGradient(colors = listOf(Color(0xFF252B3D), Color(0xFF10121A)), center = Offset(cx, cy), radius = labelR),
                    radius = labelR,
                    center = Offset(cx, cy),
                )
                drawCircle(color = Color.White.copy(alpha = 0.16f), radius = labelR, center = Offset(cx, cy), style = Stroke(width = 0.8.dp.toPx()))
                val holeR = (r * 0.09f).coerceAtLeast(3.dp.toPx())
                drawCircle(Color(0xFF06070A), radius = holeR, center = Offset(cx, cy))
                drawCircle(color = Color.White.copy(alpha = 0.35f), radius = holeR, center = Offset(cx, cy), style = Stroke(width = 0.8.dp.toPx()))
            }
        }

        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .size(discSize * 1.08f)
                    .offset(y = (-4).dp)
                    .graphicsLayer {
                        translationY = if (isPlaying) chibiBounce - bassEnergy * 4f else 0f
                    },
            )
        }
    }
}

// ============================================================================
// 4. EXACT 4 VISUALIZER MINI-SVG PREVIEWS (`index.html:505-523`)
// ============================================================================

@Composable
fun VizMiniPreviewIcon(
    styleId: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(32.dp, 28.dp)) {
        val sx = size.width / 32f
        val sy = size.height / 28f
        val stroke = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = 1.2f * sx, cap = StrokeCap.Round)
        when (styleId) {
            "crown" -> {
                drawArc(
                    color = tint.copy(alpha = 0.35f),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(5f * sx, 9f * sy),
                    size = Size(22f * sx, 22f * sy),
                    style = thin,
                )
                val rays = arrayOf(
                    floatArrayOf(3f, 17f, 6f, 18f),
                    floatArrayOf(5f, 10f, 8f, 12f),
                    floatArrayOf(11f, 5f, 12f, 9f),
                    floatArrayOf(16f, 3f, 16f, 8f),
                    floatArrayOf(21f, 5f, 20f, 9f),
                    floatArrayOf(27f, 10f, 24f, 12f),
                    floatArrayOf(29f, 17f, 26f, 18f),
                )
                rays.forEach { r ->
                    drawLine(tint, Offset(r[0] * sx, r[1] * sy), Offset(r[2] * sx, r[3] * sy), stroke.width, StrokeCap.Round)
                }
            }
            "halo" -> {
                drawCircle(tint.copy(alpha = 0.42f), radius = 7f * sx, center = Offset(16f * sx, 14f * sy), style = thin)
                val rays = arrayOf(
                    floatArrayOf(16f, 2f, 16f, 6f),
                    floatArrayOf(16f, 22f, 16f, 26f),
                    floatArrayOf(4f, 14f, 8f, 14f),
                    floatArrayOf(24f, 14f, 28f, 14f),
                    floatArrayOf(7f, 5f, 10f, 8f),
                    floatArrayOf(22f, 20f, 25f, 23f),
                    floatArrayOf(7f, 23f, 10f, 20f),
                    floatArrayOf(22f, 8f, 25f, 5f),
                )
                rays.forEach { r ->
                    drawLine(tint, Offset(r[0] * sx, r[1] * sy), Offset(r[2] * sx, r[3] * sy), stroke.width, StrokeCap.Round)
                }
            }
            "manga" -> {
                val p1 = Path().apply {
                    moveTo(2f * sx, 14f * sy)
                    cubicTo(6f * sx, 14f * sy, 7f * sx, 4f * sy, 11f * sx, 7f * sy)
                    cubicTo(15f * sx, 10f * sy, 15f * sx, 24f * sy, 19f * sx, 21f * sy)
                    cubicTo(23f * sx, 18f * sy, 24f * sx, 9f * sy, 30f * sx, 14f * sy)
                }
                val p2 = Path().apply {
                    moveTo(2f * sx, 18f * sy)
                    cubicTo(8f * sx, 18f * sy, 9f * sx, 10f * sy, 13f * sx, 13f * sy)
                    cubicTo(18f * sx, 16f * sy, 22f * sx, 23f * sy, 30f * sx, 16f * sy)
                }
                drawPath(p2, tint.copy(alpha = 0.42f), style = thin)
                drawPath(p1, tint, style = stroke)
            }
            else -> {
                rotate(-24f, pivot = Offset(16f * sx, 14f * sy)) {
                    drawOval(
                        color = tint.copy(alpha = 0.42f),
                        topLeft = Offset(4f * sx, 6f * sy),
                        size = Size(24f * sx, 16f * sy),
                        style = thin,
                    )
                }
                drawLine(tint, Offset(22f * sx, 7f * sy), Offset(24f * sx, 4f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(25f * sx, 10f * sy), Offset(28f * sx, 8f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(10f * sx, 20f * sy), Offset(8f * sx, 23f * sy), stroke.width, StrokeCap.Round)
                drawCircle(tint, radius = 1.8f * sx, center = Offset(7f * sx, 14f * sy))
            }
        }
    }
}

// ============================================================================
// 5. LIVE 12-BAR MINI EQUALIZER (`#audio-visualizer-bars`)
// ============================================================================

@Composable
fun LiveMiniEqBars(isPlaying: Boolean, bands48: FloatArray, color: Color) {
    val infinite = rememberInfiniteTransition(label = "eqBars")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing)),
        label = "eqT",
    )
    Canvas(modifier = Modifier.width(62.dp).height(14.dp)) {
        val bars = 12
        val gap = size.width / bars
        val barW = (gap * 0.50f).coerceAtLeast(1.8f)
        val hasFft = isPlaying && bands48.any { it > 0.02f }
        for (i in 0 until bars) {
            val b = bands48[(i * 3 + 2).coerceIn(0, 47)]
            val frac = when {
                hasFft -> (0.18f + b * 0.85f).coerceIn(0.18f, 1f)
                isPlaying -> 0.24f + 0.72f * (0.5f + 0.5f * sin(t * 2f + i * 0.75f))
                else -> 0.28f + 0.14f * ((i * 2) % 3)
            }
            val barH = (size.height * frac).coerceAtLeast(3f)
            drawRoundRect(
                color = color.copy(alpha = if (isPlaying) 0.92f else 0.58f),
                topLeft = Offset(i * gap, size.height - barH),
                size = Size(barW, barH),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f),
            )
        }
    }
}
