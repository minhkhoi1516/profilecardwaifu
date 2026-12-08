// Ported from suqi8/coui (coui-squircle) — Apache-2.0
package dev.minkoi.app.coui

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

object CouiSquircleDefaults {
    /** Default MINKOI/COUI corner smoothing (`0.6f` maps to ColorOS 17 G2 `weight_16_1_normal = 2.5`). */
    const val Weight: Float = 0.6f
    /** ColorOS full-round soft capsule (`FULL_RRECT_G2_WEIGHT`). */
    const val CapsuleWeight: Float = 1f
    /** Default Oplus G2 corner exponent (`245 / 100`). */
    const val DefaultG2Weight: Float = 2.45f
    const val WeightMin: Float = 0f
    const val WeightMax: Float = 8f
    val FullRadius: Dp = 1000.dp
}

@Immutable
class CouiSquircleShape(
    val cornerRadius: Dp,
    val smoothing: Float = CouiSquircleDefaults.Weight,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val radiusPx = when {
            cornerRadius == Dp.Unspecified -> 0f
            cornerRadius >= CouiSquircleDefaults.FullRadius -> min(size.width, size.height) * 0.5f
            else -> with(density) { cornerRadius.toPx() }.let { if (it.isFinite()) it.coerceAtLeast(0f) else 0f }
        }
        path.addCouiSquircleRect(size.width, size.height, radiusPx, smoothing)
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean =
        other is CouiSquircleShape && other.cornerRadius == cornerRadius && other.smoothing == smoothing

    override fun hashCode(): Int = 31 * cornerRadius.hashCode() + smoothing.hashCode()
}

fun Path.addCouiSquircleRect(
    width: Float,
    height: Float,
    cornerRadius: Float,
    smoothing: Float = CouiSquircleDefaults.Weight,
) {
    appendCouiSquircleRect(0f, 0f, width, height, cornerRadius, cornerRadius, cornerRadius, cornerRadius, smoothing)
}

private fun Path.appendCouiSquircleRect(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    topLeft: Float,
    topRight: Float,
    bottomRight: Float,
    bottomLeft: Float,
    smoothing: Float,
) {
    if (!(width > 0f) || !(height > 0f)) return
    val right = left + width
    val bottom = top + height
    val rTL = SuperellipseCorner.effectiveRadius(topLeft, width, height)
    val rTR = SuperellipseCorner.effectiveRadius(topRight, width, height)
    val rBR = SuperellipseCorner.effectiveRadius(bottomRight, width, height)
    val rBL = SuperellipseCorner.effectiveRadius(bottomLeft, width, height)
    if (rTL <= 0f && rTR <= 0f && rBR <= 0f && rBL <= 0f) {
        addRect(Rect(left, top, right, bottom))
        return
    }
    val fullyRounded = SoftCapsule.isFullyRounded(topLeft, topRight, bottomRight, bottomLeft, width, height)
    val clamped = SuperellipseCorner.clampSmoothing(smoothing)
    if (fullyRounded && clamped > 0f && clamped <= CouiSquircleDefaults.CapsuleWeight && min(width, height) * 0.5f >= SoftCapsule.MIN_RADIUS_PX) {
        val capsuleMix = if (clamped >= CouiSquircleDefaults.Weight) 1f else (clamped / CouiSquircleDefaults.Weight).coerceIn(0f, 1f)
        SoftCapsule.appendContour(this, left, top, width, height, capsuleMix)
        return
    }
    val resolvedWeight = SuperellipseCorner.resolveWeight(clamped, fullyRounded)
    val quarter = SuperellipseCorner.unitQuarter(resolvedWeight)
    moveTo(left + rTL, top)
    lineTo(right - rTR, top)
    if (rTR > 0f) appendCorner(quarter, right - rTR, top + rTR, 0f, -1f, 1f, 0f, rTR)
    lineTo(right, bottom - rBR)
    if (rBR > 0f) appendCorner(quarter, right - rBR, bottom - rBR, 1f, 0f, 0f, 1f, rBR)
    lineTo(left + rBL, bottom)
    if (rBL > 0f) appendCorner(quarter, left + rBL, bottom - rBL, 0f, 1f, -1f, 0f, rBL)
    lineTo(left, top + rTL)
    if (rTL > 0f) appendCorner(quarter, left + rTL, top + rTL, -1f, 0f, 0f, -1f, rTL)
    close()
}

private fun Path.appendCorner(
    quarter: FloatArray,
    cx: Float,
    cy: Float,
    ux: Float,
    uy: Float,
    vx: Float,
    vy: Float,
    r: Float,
) {
    fun x(a: Float, b: Float) = cx + r * (a * vx + b * ux)
    fun y(a: Float, b: Float) = cy + r * (a * vy + b * uy)
    var i = 0
    while (i < quarter.size) {
        cubicTo(
            x(quarter[i], quarter[i + 1]),
            y(quarter[i], quarter[i + 1]),
            x(quarter[i + 2], quarter[i + 3]),
            y(quarter[i + 2], quarter[i + 3]),
            x(quarter[i + 4], quarter[i + 5]),
            y(quarter[i + 4], quarter[i + 5]),
        )
        i += 6
    }
}

internal object SuperellipseCorner {
    const val SEGMENTS_PER_HALF = 6
    const val SEGMENTS = SEGMENTS_PER_HALF * 2

    fun clampSmoothing(smoothing: Float): Float = if (smoothing.isNaN()) {
        CouiSquircleDefaults.Weight
    } else {
        smoothing.coerceIn(CouiSquircleDefaults.WeightMin, CouiSquircleDefaults.WeightMax)
    }

    /**
     * Supports both normalized smoothing `[0f..1f]` (where `0.6f` maps to ColorOS 17 `2.5f` G2 weight)
     * and direct ColorOS superellipse exponents `(1f..8f]`.
     */
    fun resolveWeight(smoothing: Float, fullyRounded: Boolean): Float = when {
        smoothing <= 1f -> {
            if (fullyRounded && smoothing == CouiSquircleDefaults.CapsuleWeight) {
                CouiSquircleDefaults.CapsuleWeight
            } else {
                2f + smoothing.coerceIn(0f, 1f) * ((2.5f - 2f) / CouiSquircleDefaults.Weight)
            }
        }
        else -> smoothing.coerceIn(2f, CouiSquircleDefaults.WeightMax)
    }

    fun exponent(weight: Float): Float = maxOf(weight, 2f)

    fun unitQuarter(weight: Float): FloatArray {
        val n = exponent(weight).toDouble()
        val out = FloatArray(SEGMENTS * 6)
        val mid = 2.0.pow(-1.0 / n)
        val step = mid / SEGMENTS_PER_HALF
        var index = 0
        for (i in 0 until SEGMENTS_PER_HALF) {
            val a0 = step * i
            val a1 = step * (i + 1)
            val b0 = lpComplement(a0, n)
            val b1 = lpComplement(a1, n)
            val d0 = lpComplementSlope(a0, n)
            val d1 = lpComplementSlope(a1, n)
            val h = step / 3.0
            out[index++] = (a0 + h).toFloat()
            out[index++] = (b0 + h * d0).toFloat()
            out[index++] = (a1 - h).toFloat()
            out[index++] = (b1 - h * d1).toFloat()
            out[index++] = a1.toFloat()
            out[index++] = b1.toFloat()
        }
        for (i in 0 until SEGMENTS_PER_HALF) {
            val b0 = step * (SEGMENTS_PER_HALF - i)
            val b1 = step * (SEGMENTS_PER_HALF - i - 1)
            val a0 = lpComplement(b0, n)
            val a1 = lpComplement(b1, n)
            val d0 = lpComplementSlope(b0, n)
            val d1 = lpComplementSlope(b1, n)
            val h = -step / 3.0
            out[index++] = (a0 + h * d0).toFloat()
            out[index++] = (b0 + h).toFloat()
            out[index++] = (a1 - h * d1).toFloat()
            out[index++] = (b1 - h).toFloat()
            out[index++] = a1.toFloat()
            out[index++] = b1.toFloat()
        }
        out[out.size - 2] = 1f
        out[out.size - 1] = 0f
        return out
    }

    fun effectiveRadius(radius: Float, width: Float, height: Float): Float {
        val halfMin = minOf(width, height) * 0.5f
        return if (radius.isNaN()) 0f else radius.coerceIn(0f, maxOf(halfMin, 0f))
    }

    private fun lpComplement(x: Double, n: Double): Double =
        (1.0 - x.coerceAtLeast(0.0).pow(n)).coerceAtLeast(0.0).pow(1.0 / n)

    private fun lpComplementSlope(x: Double, n: Double): Double {
        if (x <= 0.0) return 0.0
        val rest = (1.0 - x.pow(n)).coerceAtLeast(1e-12)
        return -x.pow(n - 1.0) * rest.pow(1.0 / n - 1.0)
    }
}

internal object SoftCapsule {
    const val PURE_CAPSULE_WEIGHT = 1.005f
    const val MIN_RADIUS_PX = 2f

    private const val K_ABS = 1.0
    private const val K_MAX = 26.6
    private const val JUNCTION_X_BAND = 70.0
    private const val JUNCTION_Y_BAND = 60.0
    private const val SCALE_PER_RADIUS = 0.0125
    private const val EPSILON = 0.01f
    private const val ROOT_ITERATIONS = 32
    private const val GRADIENT_STEP = 1e-4
    private const val SIDE_SEGMENTS = 8
    private const val CAP_SEGMENTS = 14

    fun isFullyRounded(
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
        width: Float,
        height: Float,
    ): Boolean = abs(topRight - topLeft) <= EPSILON &&
        abs(bottomRight - topLeft) <= EPSILON &&
        abs(bottomLeft - topLeft) <= EPSILON &&
        topLeft >= min(width, height) * 0.5f

    fun distance(u: Double, v: Double, halfLong: Double, halfShort: Double, mix: Double): Double {
        val r = halfShort
        val a = max(halfLong - r, 0.0)
        val qx = sqrt(u * u + K_ABS * K_ABS)
        val qy = sqrt(v * v + K_ABS * K_ABS)
        val scale = r * SCALE_PER_RADIUS
        val kMax = max(K_MAX * scale, 1e-4)
        val xBand = max(JUNCTION_X_BAND * scale, 1e-3)
        val yBand = max(JUNCTION_Y_BAND * scale, 1e-3)
        val s = qx - a
        val xHard = max(s, 0.0)
        val xSoft = 0.5 * (s + sqrt(s * s + kMax * kMax))
        val wx = 1.0 - smoothstep(0.0, xBand, abs(s))
        val wy = smoothstep(r - yBand, r, qy)
        val w = (wx * wy).coerceIn(0.0, 1.0)
        val x = xHard + (xSoft - xHard) * w
        val capsule = sqrt(x * x + qy * qy) - r
        if (mix >= 1.0) return capsule
        val cx = abs(u) - a
        val cy = abs(v)
        val outside = sqrt(max(cx, 0.0) * max(cx, 0.0) + max(cy, 0.0) * max(cy, 0.0))
        val round = outside + min(max(cx, cy), 0.0) - r
        return round + (capsule - round) * mix
    }

    fun appendContour(path: Path, left: Float, top: Float, width: Float, height: Float, mix: Float) {
        val vertical = height > width
        val halfLong = (if (vertical) height else width) * 0.5
        val halfShort = (if (vertical) width else height) * 0.5
        val quarter = quarterSegments(halfLong, halfShort, mix.toDouble())
        val cx = left + width * 0.5
        val cy = top + height * 0.5

        fun x(u: Double, v: Double, su: Int, sv: Int): Float = (cx + if (vertical) sv * v else su * u).toFloat()
        fun y(u: Double, v: Double, su: Int, sv: Int): Float = (cy + if (vertical) su * u else -sv * v).toFloat()

        val start = quarter.start
        path.moveTo(x(start[0], start[1], 1, 1), y(start[0], start[1], 1, 1))
        val quadrants = arrayOf(intArrayOf(1, 1), intArrayOf(1, -1), intArrayOf(-1, -1), intArrayOf(-1, 1))
        for ((index, quadrant) in quadrants.withIndex()) {
            val su = quadrant[0]
            val sv = quadrant[1]
            val segments = quarter.segments
            if (index % 2 == 0) {
                for (seg in segments) {
                    path.cubicTo(
                        x(seg[0], seg[1], su, sv), y(seg[0], seg[1], su, sv),
                        x(seg[2], seg[3], su, sv), y(seg[2], seg[3], su, sv),
                        x(seg[4], seg[5], su, sv), y(seg[4], seg[5], su, sv),
                    )
                }
            } else {
                for (i in segments.indices.reversed()) {
                    val seg = segments[i]
                    val end = if (i == 0) start else segments[i - 1].let { doubleArrayOf(it[4], it[5]) }
                    path.cubicTo(
                        x(seg[2], seg[3], su, sv), y(seg[2], seg[3], su, sv),
                        x(seg[0], seg[1], su, sv), y(seg[0], seg[1], su, sv),
                        x(end[0], end[1], su, sv), y(end[0], end[1], su, sv),
                    )
                }
            }
        }
        path.close()
    }

    private class Quarter(val start: DoubleArray, val segments: List<DoubleArray>)

    private fun quarterSegments(halfLong: Double, halfShort: Double, mix: Double): Quarter {
        val r = halfShort
        val a = max(halfLong - r, 0.0)
        val xBand = max(JUNCTION_X_BAND * r * SCALE_PER_RADIUS, 1e-3)

        fun side(u: Double): DoubleArray {
            val v = root(u, 0.0, 0.0, 1.0, halfLong, halfShort, mix)
            val g = gradient(u, v, halfLong, halfShort, mix)
            return doubleArrayOf(u, v, 1.0, -g[0] / g[1])
        }

        fun cap(theta: Double): DoubleArray {
            val dx = cos(theta)
            val dy = sin(theta)
            val rho = root(a, 0.0, dx, dy, halfLong, halfShort, mix)
            val x = a + rho * dx
            val y = rho * dy
            val g = gradient(x, y, halfLong, halfShort, mix)
            val rhoPrime = -rho * (-g[0] * dy + g[1] * dx) / (g[0] * dx + g[1] * dy)
            return doubleArrayOf(x, y, rhoPrime * dx - rho * dy, rhoPrime * dy + rho * dx)
        }

        val segments = ArrayList<DoubleArray>()
        val flatEnd = max(a - xBand - K_ABS, 0.0)
        val start = side(0.0)
        if (flatEnd > 0.0) {
            val end = doubleArrayOf(flatEnd, start[1])
            segments += doubleArrayOf(
                start[0] + (end[0] - start[0]) / 3, start[1],
                start[0] + (end[0] - start[0]) * 2 / 3, start[1],
                end[0], end[1],
            )
        }
        if (a > flatEnd) {
            hermite(segments, flatEnd, a, SIDE_SEGMENTS, ::side)
        }
        hermite(segments, PI / 2, 0.0, CAP_SEGMENTS, ::cap)
        return Quarter(start, segments)
    }

    private fun hermite(out: MutableList<DoubleArray>, from: Double, to: Double, count: Int, curve: (Double) -> DoubleArray) {
        val step = (to - from) / count
        var p0 = curve(from)
        for (i in 1..count) {
            val p1 = curve(if (i == count) to else from + step * i)
            val k = step / 3
            out += doubleArrayOf(
                p0[0] + p0[2] * k, p0[1] + p0[3] * k,
                p1[0] - p1[2] * k, p1[1] - p1[3] * k,
                p1[0], p1[1],
            )
            p0 = p1
        }
    }

    private fun gradient(u: Double, v: Double, halfLong: Double, halfShort: Double, mix: Double): DoubleArray {
        val h = GRADIENT_STEP
        val du = distance(u + h, v, halfLong, halfShort, mix) - distance(u - h, v, halfLong, halfShort, mix)
        val dv = distance(u, v + h, halfLong, halfShort, mix) - distance(u, v - h, halfLong, halfShort, mix)
        return doubleArrayOf(du / (2 * h), dv / (2 * h))
    }

    private fun root(ox: Double, oy: Double, dx: Double, dy: Double, halfLong: Double, halfShort: Double, mix: Double): Double {
        var lo = 0.0
        var hi = halfShort * 1.5 + 2 * K_ABS
        repeat(ROOT_ITERATIONS) {
            val mid = (lo + hi) * 0.5
            if (distance(ox + mid * dx, oy + mid * dy, halfLong, halfShort, mix) < 0.0) lo = mid else hi = mid
        }
        return (lo + hi) * 0.5
    }

    private fun smoothstep(edge0: Double, edge1: Double, x: Double): Double {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
        return t * t * (3.0 - 2.0 * t)
    }
}
