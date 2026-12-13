package dev.minkoi.app.effects

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import dev.minkoi.app.data.BannerFace
import dev.minkoi.app.data.BannerFrame
import dev.minkoi.app.data.protectedBannerFrame
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class BannerDriftTransform(val scale: Float, val x: Float, val y: Float)

internal fun bannerDriftTransform(
    frame: BannerFrame,
    face: BannerFace,
    viewportWidth: Float,
    viewportHeight: Float,
    phase: Float,
): BannerDriftTransform {
    val angle = phase * (2f * PI.toFloat())
    val scale = 1.012f + .012f * (1f - cos(angle))
    return BannerDriftTransform(
        scale = scale,
        x = driftAxis(frame.left, frame.width, viewportWidth, face.left, face.right, scale, sin(angle) * .009f),
        y = driftAxis(frame.top, frame.height, viewportHeight, face.top, face.bottom, scale, sin(angle + 1.2f) * .006f),
    )
}

private fun driftAxis(
    origin: Float,
    extent: Float,
    viewport: Float,
    faceStart: Int,
    faceEnd: Int,
    scale: Float,
    pan: Float,
): Float {
    val start = (origin - viewport * .5f) * scale + viewport * .5f
    val scaledExtent = extent * scale
    val faceMin = start + scaledExtent * faceStart / 1000f
    val faceMax = start + scaledExtent * faceEnd / 1000f
    if (scaledExtent <= viewport) {
        // Preserve the matte on this axis when full coverage would clip the subject.
        return (pan * viewport).coerceIn(-start, viewport - scaledExtent - start)
    }
    val minPan = maxOf(-faceMin, viewport - scaledExtent - start)
    val maxPan = minOf(viewport - faceMax, -start).coerceAtLeast(minPan)
    return (pan * viewport).coerceIn(minPan, maxPan)
}

/** Uniform camera motion: every point on the illustration moves with the same transform. */
@Composable
internal fun BannerDrift(
    bitmap: ImageBitmap,
    face: BannerFace,
    phase: (() -> Float)?,
    modifier: Modifier = Modifier,
) {
    Spacer(modifier.clipToBounds().drawWithCache {
        val viewportWidth = size.width.coerceAtLeast(1f)
        val viewportHeight = size.height.coerceAtLeast(1f)
        val framing = protectedBannerFrame(bitmap.width.toFloat(), bitmap.height.toFloat(), viewportWidth, viewportHeight, face)
        val frame = BannerFrame(
            framing.left.roundToInt().toFloat(),
            framing.top.roundToInt().toFloat(),
            framing.width.roundToInt().coerceAtLeast(1).toFloat(),
            framing.height.roundToInt().coerceAtLeast(1).toFloat(),
        )
        val dstOffset = IntOffset(frame.left.toInt(), frame.top.toInt())
        val dstSize = IntSize(frame.width.toInt(), frame.height.toInt())
        onDrawBehind {
            val motion = phase?.let { bannerDriftTransform(frame, face, viewportWidth, viewportHeight, it()) }
            withTransform({
                if (motion != null) {
                    translate(motion.x, motion.y)
                    scale(motion.scale, motion.scale, center)
                }
            }) {
                drawImage(bitmap, dstOffset = dstOffset, dstSize = dstSize, filterQuality = FilterQuality.Low)
            }
        }
    })
}
