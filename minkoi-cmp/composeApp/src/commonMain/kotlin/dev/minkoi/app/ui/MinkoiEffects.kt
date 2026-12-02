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
import androidx.compose.foundation.layout.Arrangement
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
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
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
            isVariant = Random.nextFloat() > 0.65f, // crystal snowflake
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
        else -> AmbientParticle( // twilight (Shinobu / Hinako)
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

    LaunchedEffect(particleTheme, count) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dtMs = ((now - lastNanos) / 1_000_000f).coerceIn(0f, 64f)
                    val step = dtMs * 0.06f
                    val targetZen = if (isZenMode) 1f else 0f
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
        val _tick = frameTick // read frame state to trigger redraw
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
                    drawCircle(
                        color = Color(0xFF22D3EE).copy(alpha = a * 0.22f),
                        radius = r,
                        center = Offset(px, py),
                    )
                    drawCircle(
                        color = accentColor.copy(alpha = a * 0.85f),
                        radius = r,
                        center = Offset(px, py),
                        style = Stroke(width = 0.9.dp.toPx()),
                    )
                    // Specular bubble highlight dot
                    drawCircle(
                        color = Color.White.copy(alpha = a * 0.7f),
                        radius = (r * 0.25f).coerceAtLeast(1f),
                        center = Offset(px - r * 0.32f, py - r * 0.32f),
                    )
                }
                else -> {
                    // stardust (Mahiru gold) / twilight (Shinobu/Hinako lavender)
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
// 2. EXACT MINKOI 5.5 AVATAR PRESENTATION STAGE + 4-MODE SOUNDSTAGE VISUALIZER
//    Mirrors `css/style-left.css` + `js/visualizer.js` (`crown`, `halo`, `manga`, `kinetic`)
// ============================================================================

private class VisualizerPhysicsState {
    val positions = FloatArray(48)
    val velocities = FloatArray(48)
    val crownPos = FloatArray(44)
    val crownVel = FloatArray(44)
    val mangaPos = FloatArray(16)
    val mangaVel = FloatArray(16)
    val peaks = FloatArray(48)
    val peakHold = FloatArray(48)
    var orbitPhase = 0f
    var orbitVelocity = 0.16f
    var gradientClock = 0f
    var smoothBass = 0f
    var smoothEnergy = 0f
    var idlePhase = 0f

    fun step(
        dt: Float,
        isPlaying: Boolean,
        stats: AudioFrameStats,
        bands48: FloatArray,
        wave64: FloatArray,
        reactivity: Float,
    ) {
        idlePhase += dt
        val live = isPlaying && stats.active && stats.energy > 0.005f
        val energy = if (live) stats.energy else if (isPlaying) 0.42f else 0.14f
        val bass = if (live) stats.bass else if (isPlaying) 0.35f + 0.18f * sin(idlePhase * 3.8f) else 0.10f
        smoothBass += (bass - smoothBass) * (1f - exp(-dt / 0.12f))
        smoothEnergy += (energy - smoothEnergy) * (1f - exp(-dt / 0.14f))

        val omega = 16f + energy * 7f
        val zeta = (0.90f - energy * 0.16f).coerceIn(0.65f, 0.94f)

        // Update 48 frequency springs
        for (i in 0 until 48) {
            val target = if (live) {
                (bands48[i] * reactivity).coerceIn(0f, 1.15f)
            } else if (isPlaying) {
                (0.24f + 0.32f * (0.5f + 0.5f * sin(idlePhase * 3.4f + i * 0.35f))) * reactivity
            } else {
                0.10f + 0.06f * (0.5f + 0.5f * sin(idlePhase * 1.4f + i * 0.28f))
            }
            val kickImpulse = if (live && stats.onset > 0f) stats.onset * (0.4f + (1f - i / 47f) * stats.kick) * reactivity * 4f else 0f
            val acc = omega * omega * (target - positions[i]) - 2f * zeta * omega * velocities[i]
            velocities[i] = (velocities[i] + (acc + kickImpulse) * dt).coerceIn(-12f, 12f)
            positions[i] = (positions[i] + velocities[i] * dt).coerceIn(0f, 1.25f)
            if (positions[i] >= peaks[i]) {
                peaks[i] = positions[i]
                peakHold[i] = 0.09f
            } else if (peakHold[i] > 0f) {
                peakHold[i] -= dt
            } else {
                peaks[i] = (peaks[i] - dt * 0.75f).coerceAtLeast(positions[i])
            }
        }

        // Update 44 Aurora Crown springs
        for (i in 0 until 44) {
            val dist = abs(i - 21.5f) / 21.5f
            val bandIdx = (((1f - dist) * 29f).roundToInt() + 5).coerceIn(0, 47)
            val target = positions[bandIdx]
            val acc = (omega - 1.5f) * (omega - 1.5f) * (target - crownPos[i]) - 2f * (zeta - 0.05f) * (omega - 1.5f) * crownVel[i]
            crownVel[i] = (crownVel[i] + acc * dt).coerceIn(-12f, 12f)
            crownPos[i] = (crownPos[i] + crownVel[i] * dt).coerceIn(0f, 1.25f)
        }

        // Update 16 Manga Soundwave springs
        for (i in 0 until 16) {
            val j = ((i / 15f) * 63f).roundToInt().coerceIn(0, 63)
            val target = if (live) {
                (wave64[j] * 2.2f * reactivity).coerceIn(-0.95f, 0.95f)
            } else if (isPlaying) {
                0.55f * sin(idlePhase * 5.0f + i * 0.65f)
            } else {
                0.18f * sin(idlePhase * 1.9f + i * 0.55f)
            }
            val mw = 22f + energy * 10f
            val acc = mw * mw * (target - mangaPos[i]) - 2f * 0.84f * mw * mangaVel[i]
            mangaVel[i] = (mangaVel[i] + acc * dt).coerceIn(-18f, 18f)
            mangaPos[i] = (mangaPos[i] + mangaVel[i] * dt).coerceIn(-1f, 1f)
        }

        // Orbit momentum & traveling gradient clock
        val eqVel = if (isPlaying) (0.22f + energy * 0.35f) else 0.14f
        if (live && stats.onset > 0f) {
            orbitVelocity = min(0.72f, orbitVelocity + (stats.onset * 0.14f + stats.kick * 0.24f) * reactivity)
        }
        val drag = exp(-1.6f * dt)
        orbitPhase = (orbitPhase + orbitVelocity * dt) % (2f * PI.toFloat())
        orbitVelocity = (eqVel + (orbitVelocity - eqVel) * drag).coerceIn(0.08f, 0.72f)
        gradientClock += dt * (0.10f + energy * 0.42f) + (if (live) stats.onset * 0.18f else 0f)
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

    LaunchedEffect(Unit) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
                    physics.step(dt, isPlaying, audioStats, bands48, wave64, vizReactivity)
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

    // Persona-specific optical chibi heights matching `css/style-left.css:235-261`
    val (chibiHeight, chibiOffsetY) = remember(persona.key) {
        when (persona.key) {
            "sakuramiku" -> 166.dp to (-2).dp
            "nakanomiku" -> 158.dp to (-2).dp
            "hinako", "kaoruko" -> 146.dp to (-4).dp
            else -> 144.dp to (-4).dp
        }
    }

    val stageSize = if (isDesktop) 268.dp else 252.dp

    Box(
        modifier = modifier
            .width(stageSize)
            .height(stageSize),
        contentAlignment = Alignment.Center,
    ) {
        // LAYER 1–4: Spotlight Bloom + 3 Pulsing Ripple Rings + Obsidian/Alabaster Pedestal Disc + Dual Rotating Halos + 4-Mode Soundstage Visualizer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val _t = frameTick
            val cx = size.width / 2f
            val cy = size.height * 0.44f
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

            // B. 3 Pulsing Ethereal `.ripple-ground` Waves (staggered 0 / 0.33 / 0.66)
            val rippleColors = arrayOf(colors.primary, colors.primarySecondary, Color(0xFF818CF8))
            val rippleAlphaMul = if (isPlaying) 0.72f else 0.28f
            for (rIdx in 0..2) {
                val p = (ripplePhase + rIdx / 3f) % 1f
                val eased = 1f - (1f - p).pow(3)
                val rad = discR * (0.94f + eased * 0.44f)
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
            val auraRadius = discR * (1.38f + physics.smoothBass * 0.32f)
            val auraAlpha = (0.18f + physics.smoothEnergy * 0.36f).coerceIn(0.14f, 0.56f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.primary.copy(alpha = auraAlpha), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = auraRadius,
                ),
                radius = auraRadius,
                center = Offset(cx, cy),
            )

            // D. Pedestal Disc (`avatar-backdrop-disc`: Obsidian Glass in Dark, Alabaster Ceramic in Light)
            val pedestalScale = 1f + physics.smoothBass * 0.035f
            val pRad = discR * pedestalScale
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
            // Glowing Dynamic Accent Halo Rim (`avatar-backdrop-disc::before`)
            drawCircle(
                color = colors.primary.copy(alpha = if (colors.isDark) 0.85f else 0.72f),
                radius = pRad + 1.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 1.6.dp.toPx()),
            )

            // E. Dual Counter-Rotating Celestial Halos (`122dp` & `134dp`)
            rotate(haloRotCw, pivot = Offset(cx, cy)) {
                drawArc(
                    color = colors.primary.copy(alpha = 0.36f),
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
                    color = colors.primarySecondary.copy(alpha = 0.44f),
                    startAngle = 35f,
                    sweepAngle = 260f,
                    useCenter = false,
                    topLeft = Offset(cx - 67.dp.toPx(), cy - 67.dp.toPx()),
                    size = Size(134.dp.toPx(), 134.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // F. 4-MODE SOUNDSTAGE VISUALIZER (`js/visualizer.js`)
            val primaryViz = if (colors.isDark) colors.primary else lerp(colors.primary, Color(0xFF0B1020), 0.30f)
            val secondaryViz = if (colors.isDark) colors.primarySecondary else lerp(colors.primarySecondary, Color(0xFF0B1020), 0.30f)
            val highlightViz = lerp(primaryViz, Color.White, if (colors.isDark) 0.45f else 0.30f)
            val midStop = (0.5f + sin(physics.gradientClock * 2f * PI.toFloat()) * 0.24f).coerceIn(0.2f, 0.8f)
            val vizBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.0f to highlightViz,
                    (midStop - 0.18f).coerceIn(0.05f, 0.72f) to secondaryViz,
                    midStop to primaryViz,
                    (midStop + 0.18f).coerceIn(0.28f, 0.95f) to secondaryViz,
                    1.0f to highlightViz,
                ),
                start = Offset(cx - 115.dp.toPx(), 0f),
                end = Offset(cx + 115.dp.toPx(), size.height * 0.88f),
            )
            val baseR = 68.dp.toPx()
            val extPx = (if (isDesktop) 36.dp else 30.dp).toPx() * vizIntensity
            val vizAlpha = if (isPlaying) 0.94f else 0.56f

            when (vizStyleId) {
                "crown" -> {
                    // Exact 3-segment Aurora Crown arch: [[0.91, 1.22, 14], [1.30, 1.70, 16], [1.78, 2.09, 14]]
                    val segs = arrayOf(
                        floatArrayOf(0.91f, 1.22f, 14f),
                        floatArrayOf(1.30f, 1.70f, 16f),
                        floatArrayOf(1.78f, 2.09f, 14f),
                    )
                    // Thin crown guide arcs
                    segs.forEach { seg ->
                        val startDeg = seg[0] * 180f
                        val sweepDeg = (seg[1] - seg[0]) * 180f
                        val gr = baseR - 2.dp.toPx()
                        drawArc(
                            color = highlightViz.copy(alpha = vizAlpha * (0.28f + physics.smoothEnergy * 0.12f)),
                            startAngle = startDeg,
                            sweepAngle = sweepDeg,
                            useCenter = false,
                            topLeft = Offset(cx - gr, cy - gr),
                            size = Size(gr * 2f, gr * 2f),
                            style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                    val opening = (physics.smoothBass * 5.dp.toPx()).coerceIn(0f, 8.dp.toPx())
                    var barIdx = 0
                    segs.forEach { seg ->
                        val n = seg[2].toInt()
                        for (i in 0 until n) {
                            val ang = (seg[0] + (seg[1] - seg[0]) * (i + 0.5f) / n) * PI.toFloat()
                            val dx = cos(ang)
                            val dy = sin(ang)
                            val v = physics.crownPos[barIdx.coerceIn(0, 43)]
                            val r = baseR + opening * (0.55f + abs(dx) * 0.45f)
                            val len = (3.dp.toPx() + v * extPx).coerceAtMost(size.minDimension * 0.46f - r).coerceAtLeast(2.5.dp.toPx())
                            val p0 = Offset(cx + dx * r, cy + dy * r)
                            val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                            // Translucent glow pass
                            drawLine(
                                color = highlightViz.copy(alpha = vizAlpha * (0.10f + physics.smoothEnergy * 0.12f)),
                                start = p0,
                                end = p1,
                                strokeWidth = 6.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            // Sharp gradient bar
                            drawLine(
                                brush = vizBrush,
                                start = p0,
                                end = p1,
                                strokeWidth = 2.4.dp.toPx(),
                                cap = StrokeCap.Round,
                                alpha = (vizAlpha * (0.64f + v * 0.36f)).coerceIn(0f, 1f),
                            )
                            barIdx++
                        }
                    }
                }

                "halo" -> {
                    val r = baseR + (physics.smoothBass * 3.5.dp.toPx()).coerceIn(0f, 6.dp.toPx())
                    drawCircle(
                        color = highlightViz.copy(alpha = vizAlpha * 0.38f),
                        radius = r - 2.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.1.dp.toPx()),
                    )
                    for (i in 0 until 64) {
                        val ang = -PI.toFloat() / 2f + (i / 64f) * 2f * PI.toFloat()
                        val dx = cos(ang)
                        val dy = sin(ang)
                        val bandIdx = (5 + ((i % 16) / 15f * 26f).roundToInt()).coerceIn(0, 47)
                        val v = physics.positions[bandIdx].pow(1.18f)
                        val len = (2.5.dp.toPx() + v * extPx * 0.95f).coerceAtMost(size.minDimension * 0.46f - r).coerceAtLeast(2.dp.toPx())
                        val p0 = Offset(cx + dx * r, cy + dy * r)
                        val p1 = Offset(cx + dx * (r + len), cy + dy * (r + len))
                        drawLine(
                            color = highlightViz.copy(alpha = vizAlpha * 0.12f),
                            start = p0,
                            end = p1,
                            strokeWidth = 5.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawLine(
                            brush = vizBrush,
                            start = p0,
                            end = p1,
                            strokeWidth = 2.0.dp.toPx(),
                            cap = StrokeCap.Round,
                            alpha = (vizAlpha * (0.58f + v * 0.42f)).coerceIn(0f, 1f),
                        )
                        // Held floating peak dots every 2nd bar
                        if (i % 2 == 0 && physics.peaks[bandIdx] > 0.18f) {
                            val peakR = (r + 3.dp.toPx() + physics.peaks[bandIdx] * extPx * 0.90f)
                                .coerceAtMost(size.minDimension * 0.47f)
                            drawCircle(
                                color = primaryViz.copy(alpha = vizAlpha * 0.55f),
                                radius = 1.3.dp.toPx(),
                                center = Offset(cx + dx * peakR, cy + dy * peakR),
                            )
                        }
                    }
                }

                "manga" -> {
                    val baseline = cy + 68.dp.toPx()
                    val waveW = (size.width - 24.dp.toPx()).coerceAtMost(236.dp.toPx())
                    val amp = (12.dp.toPx() + physics.smoothEnergy * 28.dp.toPx() + physics.smoothBass * 10.dp.toPx()) * vizIntensity
                    val xs = FloatArray(16) { i -> cx - waveW / 2f + (i / 15f) * waveW }
                    val ys = FloatArray(16)
                    val echoYs = FloatArray(16)
                    for (i in 0 until 16) {
                        val t = i / 15f
                        val taper = 4f * t * (1f - t)
                        val bend = (1f - taper) * (-8.dp.toPx())
                        val center = baseline + bend
                        val disp = physics.mangaPos[i] * amp * taper
                        val cap = 26.dp.toPx()
                        ys[i] = center + cap * tanh(disp / cap)
                        val eDisp = -physics.mangaPos[(i + 1).coerceAtMost(15)] * amp * 0.52f * taper
                        echoYs[i] = center + 6.dp.toPx() + cap * tanh(eDisp / cap)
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
                    drawPath(echoPath, secondaryViz.copy(alpha = vizAlpha * 0.42f), style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(mainPath, highlightViz.copy(alpha = vizAlpha * 0.18f), style = Stroke(width = 6.5.dp.toPx(), cap = StrokeCap.Round))
                    drawPath(mainPath, vizBrush, alpha = vizAlpha, style = Stroke(width = 3.0.dp.toPx(), cap = StrokeCap.Round))
                }

                else -> {
                    // kinetic orbit
                    val rx = baseR + 4.dp.toPx() + physics.smoothBass * 3.dp.toPx()
                    val ry = baseR * 0.86f + 4.dp.toPx()
                    val tilt = -0.22f
                    val cosT = cos(tilt)
                    val sinT = sin(tilt)
                    rotate(tilt * (180f / PI.toFloat()), pivot = Offset(cx, cy)) {
                        drawOval(
                            color = highlightViz.copy(alpha = vizAlpha * 0.45f),
                            topLeft = Offset(cx - rx, cy - ry),
                            size = Size(rx * 2f, ry * 2f),
                            style = Stroke(width = 1.1.dp.toPx()),
                        )
                    }
                    val offsets = floatArrayOf(0f, 2.35f, 4.75f)
                    for (cluster in 0..2) {
                        val ang = physics.orbitPhase + offsets[cluster]
                        val ox = cos(ang)
                        val oy = sin(ang)
                        val nx = cx + cosT * rx * ox - sinT * ry * oy
                        val ny = cy + sinT * rx * ox + cosT * ry * oy
                        drawCircle(
                            color = (if (cluster == 1) secondaryViz else primaryViz).copy(alpha = vizAlpha * 0.9f),
                            radius = (2.6.dp.toPx() + physics.smoothEnergy * 2.2.dp.toPx()),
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
                            val v = physics.positions[band]
                            val len = (3.dp.toPx() + v * extPx * 0.95f).coerceAtMost(28.dp.toPx())
                            val p0 = Offset(cx + x, cy + y)
                            val p1 = Offset(cx + x + dx * len, cy + y + dy * len)
                            drawLine(
                                color = highlightViz.copy(alpha = vizAlpha * 0.14f),
                                start = p0,
                                end = p1,
                                strokeWidth = 5.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                            drawLine(
                                brush = vizBrush,
                                start = p0,
                                end = p1,
                                strokeWidth = 2.2.dp.toPx(),
                                cap = StrokeCap.Round,
                                alpha = vizAlpha,
                            )
                        }
                    }
                }
            }
        }

        // LAYER 5: Unclipped Pop-Out Chibi Portrait (`avatar-portrait`, standing above canvas!)
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = persona.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(chibiHeight)
                    .width(chibiHeight)
                    .offset(y = (-14).dp + chibiOffsetY)
                    .graphicsLayer {
                        translationY = chibiBobY
                    },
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

        // Bottom-Left `AURORA CROWN` Mono Caption Pill (`#soundstage-caption`)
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

        // Bottom-Right `Visualizer` Pure AndroidLiquidGlass Button (`#viz-menu-btn`)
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
// 3. EXACT MINKOI 5.5 GROOVED VINYL PLATTER (`css/style-right.css:233-320`)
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
        // Rotating Conic Grooved Vinyl Disc + Spindle Label + Center Hole + Accent Glow
        Canvas(
            modifier = Modifier
                .size(discSize)
                .graphicsLayer {
                    val s = 1f + if (isPlaying) bassEnergy * 0.04f else 0f
                    scaleX = s
                    scaleY = s
                },
        ) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f

            // Spinning glow aura when playing
            if (isPlaying) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.34f + bassEnergy * 0.22f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = r * 1.38f,
                    ),
                    radius = r * 1.38f,
                    center = Offset(cx, cy),
                )
            }

            // Grooved vinyl platter (rotates when playing)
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
                // Concentric micro-grooves
                val grooveStep = 3.2.dp.toPx()
                var gr = r * 0.48f
                while (gr < r - 3.dp.toPx()) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.045f),
                        radius = gr,
                        center = Offset(cx, cy),
                        style = Stroke(width = 0.7.dp.toPx()),
                    )
                    gr += grooveStep
                }
                // Outer metallic bevel rim
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = r - 1.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.4.dp.toPx()),
                )
                // 36dp Center Spindle Label
                val labelR = r * 0.40f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF252B3D), Color(0xFF10121A)),
                        center = Offset(cx, cy),
                        radius = labelR,
                    ),
                    radius = labelR,
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.16f),
                    radius = labelR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
                // 8dp Center Spindle Hole
                val holeR = (r * 0.09f).coerceAtLeast(3.dp.toPx())
                drawCircle(Color(0xFF06070A), radius = holeR, center = Offset(cx, cy))
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = holeR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 0.8.dp.toPx()),
                )
            }
        }

        // Upright Pop-Out Chibi Figurine standing on top of the Vinyl Platter
        if (avatar != null) {
            Image(
                bitmap = avatar,
                contentDescription = null,
                contentScale = ContentScale.Fit,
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
// 5. LIVE 12-BAR MINI EQUALIZER (`#audio-visualizer-bars` on Desktop Now Playing)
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
                hasFft -> (0.20f + b * 0.85f).coerceIn(0.20f, 1f)
                isPlaying -> 0.24f + 0.72f * (0.5f + 0.5f * sin(t * 2f + i * 0.75f))
                else -> 0.30f + 0.14f * ((i * 2) % 3)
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
