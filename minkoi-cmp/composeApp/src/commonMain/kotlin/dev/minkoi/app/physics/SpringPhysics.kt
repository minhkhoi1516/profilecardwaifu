package dev.minkoi.app.physics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.ceil

enum class MotionProfile(
    val id: String,
    val displayName: String,
    val tagline: String,
    val stiffness: Float,
    val damping: Float
) {
    MIUIX(
        id = "miuix",
        displayName = "Miuix",
        tagline = "Nhanh · Cứng · Dứt khoát",
        stiffness = 420f,
        damping = 34f
    ),
    COUI(
        id = "coui",
        displayName = "COUI",
        tagline = "Mềm · Bật lâu · Đàn hồi sâu",
        stiffness = 210f,
        damping = 18f
    );

    companion object {
        fun fromId(raw: String): MotionProfile {
            return if (raw.equals("coui", ignoreCase = true)) COUI else MIUIX
        }
    }
}

data class SpringStep1D(
    val position: Float,
    val velocity: Float,
    val force: Float,
    val settled: Boolean
)

/**
 * Bộ giải lò xo vật lý thuần toán học (Hooke's Law):
 *   force = -stiffness * (current - target) - damping * velocity
 * Tích phân bán ẩn (semi-implicit Euler) chia nhỏ bước con <= 1/240s để ổn định tuyệt đối ở mọi mức FPS.
 */
object HookeSpringSolver {
    private const val MAX_SUBSTEP_SEC = 1f / 240f
    private const val POSITION_EPSILON = 0.25f
    private const val VELOCITY_EPSILON = 1.2f

    fun step(
        current: Float,
        target: Float,
        velocity: Float,
        dtSec: Float,
        stiffness: Float,
        damping: Float
    ): SpringStep1D {
        val safeDt = dtSec.coerceIn(0.0005f, 0.05f)
        val substeps = ceil((safeDt / MAX_SUBSTEP_SEC).toDouble()).toInt().coerceIn(1, 16)
        val h = safeDt / substeps.toFloat()

        var pos = current
        var vel = velocity
        var lastForce = 0f

        for (i in 0 until substeps) {
            val force = -stiffness * (pos - target) - damping * vel
            vel += force * h
            pos += vel * h
            lastForce = force
        }

        val isSettled = abs(pos - target) < POSITION_EPSILON && abs(vel) < VELOCITY_EPSILON
        return if (isSettled) {
            SpringStep1D(position = target, velocity = 0f, force = 0f, settled = true)
        } else {
            SpringStep1D(position = pos, velocity = vel, force = lastForce, settled = false)
        }
    }
}

@Stable
class MinkoiSpring2DState(initialOffset: Offset = Offset.Zero) {
    var offset by mutableStateOf(initialOffset)
        private set
    var target by mutableStateOf(initialOffset)
        private set
    var velocityX by mutableFloatStateOf(0f)
        private set
    var velocityY by mutableFloatStateOf(0f)
        private set
    var lastForceMagnitude by mutableFloatStateOf(0f)
        private set
    var isDragging by mutableStateOf(false)
        private set
    var isAnimating by mutableStateOf(false)
        private set

    fun startDrag() {
        isDragging = true
        isAnimating = false
        velocityX = 0f
        velocityY = 0f
        lastForceMagnitude = 0f
    }

    fun dragBy(delta: Offset, maxRadiusPx: Float) {
        val rawX = offset.x + delta.x
        val rawY = offset.y + delta.y
        offset = Offset(
            x = rawX.coerceIn(-maxRadiusPx, maxRadiusPx),
            y = rawY.coerceIn(-maxRadiusPx, maxRadiusPx)
        )
    }

    fun releaseTo(destination: Offset = Offset.Zero, extraVelocity: Offset = Offset.Zero) {
        isDragging = false
        target = destination
        velocityX += extraVelocity.x
        velocityY += extraVelocity.y
        isAnimating = true
    }

    fun impulse(vx: Float, vy: Float) {
        isDragging = false
        target = Offset.Zero
        velocityX += vx
        velocityY += vy
        isAnimating = true
    }

    fun stepFrame(dtSec: Float, profile: MotionProfile) {
        if (isDragging || !isAnimating) return
        val rx = HookeSpringSolver.step(
            current = offset.x,
            target = target.x,
            velocity = velocityX,
            dtSec = dtSec,
            stiffness = profile.stiffness,
            damping = profile.damping
        )
        val ry = HookeSpringSolver.step(
            current = offset.y,
            target = target.y,
            velocity = velocityY,
            dtSec = dtSec,
            stiffness = profile.stiffness,
            damping = profile.damping
        )
        offset = Offset(rx.position, ry.position)
        velocityX = rx.velocity
        velocityY = ry.velocity
        lastForceMagnitude = kotlin.math.sqrt(rx.force * rx.force + ry.force * ry.force)
        if (rx.settled && ry.settled) {
            isAnimating = false
            lastForceMagnitude = 0f
        }
    }
}

@Composable
fun rememberMinkoiSpring2D(profile: MotionProfile): MinkoiSpring2DState {
    val state = remember { MinkoiSpring2DState() }
    LaunchedEffect(state.isAnimating, profile) {
        if (!state.isAnimating) return@LaunchedEffect
        var prevNanos = withFrameNanos { it }
        while (state.isAnimating) {
            val nowNanos = withFrameNanos { it }
            val dtSec = (nowNanos - prevNanos) / 1_000_000_000f
            prevNanos = nowNanos
            state.stepFrame(dtSec, profile)
        }
    }
    return state
}
