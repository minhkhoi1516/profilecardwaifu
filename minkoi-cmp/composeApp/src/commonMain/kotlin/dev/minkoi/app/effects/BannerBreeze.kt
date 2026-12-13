package dev.minkoi.app.effects

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.minkoi.app.data.BannerFace
import dev.minkoi.app.data.BannerFrame
import dev.minkoi.app.data.protectedBannerFrame
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class BannerMotion(
    val period: Float,
    val sweepX: Float,
    val sweepY: Float,
    val windX: Float,
    val windY: Float,
)

/** Persona segment of `banners-4k/<persona>/<pool>/..` or `assets/banners/<persona>/<pool>/..`. */
internal fun bannerMotionForUrl(url: String): BannerMotion {
    val parts = url.split('/')
    return bannerMotion(parts.getOrNull(parts.lastIndex - 2).orEmpty())
}

internal fun bannerMotion(persona: String): BannerMotion = when (persona) {
    "alya" -> BannerMotion(8.5f, .026f, .013f, -2f, 5f)
    "mahiru" -> BannerMotion(10f, .021f, .016f, 2f, 4f)
    "kaoruko" -> BannerMotion(9f, .025f, .022f, 3f, 4f)
    "sakuramiku" -> BannerMotion(7.5f, .029f, .021f, 3f, -4f)
    "shinobu" -> BannerMotion(10.5f, .028f, .015f, 3f, 5f)
    "hinako" -> BannerMotion(11f, .025f, .023f, -4f, 4f)
    "umi" -> BannerMotion(8f, .030f, .024f, 5f, -3f)
    "nakanomiku" -> BannerMotion(9.5f, .025f, .016f, -3f, 4f)
    "hoshinoruby" -> BannerMotion(8.5f, .025f, .025f, 3f, 3.5f)
    "yanamianna" -> BannerMotion(7f, .032f, .016f, -2.8f, 5f)
    else -> BannerMotion(9f, .024f, .017f, 3f, 4f)
}

@Composable
internal expect fun rememberBannerSampler(bitmap: ImageBitmap): ((Canvas, Vertices) -> Unit)?

/**
 * A fixed screen mesh samples slightly different parts of the original bitmap. Edges and
 * the annotated face stay pinned; neighboring areas sway at different phases.
 */
@Composable
internal fun BannerBreeze(
    bitmap: ImageBitmap,
    face: BannerFace,
    matte: Color,
    phase: (() -> Float)?,
    motion: BannerMotion,
    modifier: Modifier = Modifier,
) {
    val sampler = rememberBannerSampler(bitmap)
    Spacer(modifier.clipToBounds().drawWithCache {
        val frame = protectedBannerFrame(
            bitmap.width.toFloat(), bitmap.height.toFloat(), size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f), face,
        )
        val hasGap = frame.width < size.width - .5f || frame.height < size.height - .5f
        val mesh = if (sampler != null && (phase != null || hasGap)) {
            BannerBreezeMesh(frame, face, bitmap.width, bitmap.height, motion, size.width, size.height)
        } else {
            null
        }
        onDrawBehind {
            if (size.width <= 0f || size.height <= 0f) return@onDrawBehind
            if (mesh != null && sampler != null) {
                drawIntoCanvas { sampler(it, mesh.vertices(phase?.invoke())) }
            } else {
                if (hasGap) drawRect(matte)
                drawImage(
                    image = bitmap,
                    dstOffset = IntOffset(frame.left.roundToInt(), frame.top.roundToInt()),
                    dstSize = IntSize(frame.width.roundToInt().coerceAtLeast(1), frame.height.roundToInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.High,
                )
            }
        }
    })
}

internal class BannerBreezeMesh(
    frame: BannerFrame,
    face: BannerFace,
    private val bitmapWidth: Int,
    private val bitmapHeight: Int,
    private val motion: BannerMotion,
    viewportWidth: Float = frame.left + frame.width,
    viewportHeight: Float = frame.top + frame.height,
) {
    // Make the pinned rectangle a mesh boundary so no triangle over the face can deform.
    private val left = (face.left / 1000f - .025f).coerceAtLeast(0f)
    private val right = (face.right / 1000f + .025f).coerceAtMost(1f)
    private val top = (face.top / 1000f - .025f).coerceAtLeast(0f)
    private val bottom = (face.bottom / 1000f + .025f).coerceAtMost(1f)
    private val xs = knots(left, right, frame.left, frame.width, viewportWidth)
    private val ys = knots(top, bottom, frame.top, frame.height, viewportHeight)
    private val count = xs.size * ys.size
    private val positions = FloatArray(count * 2)
    private val weights = FloatArray(count)
    private val colors = IntArray(count) { -1 }
    private val indices = ShortArray((xs.size - 1) * (ys.size - 1) * 6)
    private val scale = minOf(frame.width, frame.height)
    private val amplitudeX = scale * motion.sweepX / frame.width
    private val amplitudeY = scale * motion.sweepY / frame.height

    init {
        var index = 0
        for ((row, y) in ys.withIndex()) {
            for ((column, x) in xs.withIndex()) {
                val i = row * xs.size + column
                positions[i * 2] = frame.left + x * frame.width
                positions[i * 2 + 1] = frame.top + y * frame.height
                val fromFace = maxOf(left - x, x - right, top - y, y - bottom, 0f)
                val fromEdge = minOf(x, 1f - x, y, 1f - y)
                weights[i] = smoothStep(fromFace / .16f) * smoothStep(fromEdge / .15f)
                if (column < xs.lastIndex && row < ys.lastIndex) {
                    val next = i + xs.size
                    indices[index++] = i.toShort()
                    indices[index++] = (i + 1).toShort()
                    indices[index++] = next.toShort()
                    indices[index++] = (i + 1).toShort()
                    indices[index++] = (next + 1).toShort()
                    indices[index++] = next.toShort()
                }
            }
        }
    }

    fun vertices(cycle: Float?): Vertices {
        val angle = (cycle ?: 0f) * (2f * PI.toFloat())
        val uv = FloatArray(count * 2)
        for (i in 0 until count) {
            val x = xs[i % xs.size]
            val y = ys[i / xs.size]
            val flow = motion.windX * x + motion.windY * y
            val w = if (cycle == null) 0f else weights[i]
            uv[i * 2] = (x + w * amplitudeX * sin(angle + flow)) * bitmapWidth
            uv[i * 2 + 1] = (y + w * amplitudeY * sin(angle + flow + 1.6f)) * bitmapHeight
        }
        return Vertices(VertexMode.Triangles, positions, uv, colors, indices)
    }

    private fun knots(start: Float, end: Float, origin: Float, image: Float, viewport: Float): List<Float> =
        ((0..10).map { it / 10f } + listOf(start, end, minOf(0f, -origin / image), maxOf(1f, (viewport - origin) / image)))
            .distinct().sorted()

    private fun smoothStep(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
