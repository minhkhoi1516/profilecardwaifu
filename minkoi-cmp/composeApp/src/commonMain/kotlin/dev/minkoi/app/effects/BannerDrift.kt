package dev.minkoi.app.effects

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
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
    zenProgress: Float = 0f,
): BannerDriftTransform {
    val angle = phase * (2f * PI.toFloat())
    val zen = zenProgress.coerceIn(0f, 1f)
    val scale = 1.012f + .006f * zen + (.012f + .007f * zen) * (1f - cos(angle))
    val panX = sin(angle) * (.009f + .008f * zen)
    val panY = sin(angle + 1.2f) * (.006f + .006f * zen)
    return BannerDriftTransform(
        scale = scale,
        x = driftAxis(frame.left, frame.width, viewportWidth, face.left, face.right, scale, panX),
        y = driftAxis(frame.top, frame.height, viewportHeight, face.top, face.bottom, scale, panY),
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
    zenProgress: () -> Float,
    modifier: Modifier = Modifier,
) {
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val viewportWidth = viewport.width.coerceAtLeast(1).toFloat()
    val viewportHeight = viewport.height.coerceAtLeast(1).toFloat()
    val frame = remember(bitmap, face, viewport) {
        val framing = protectedBannerFrame(bitmap.width.toFloat(), bitmap.height.toFloat(), viewportWidth, viewportHeight, face)
        BannerFrame(
            framing.left.roundToInt().toFloat(),
            framing.top.roundToInt().toFloat(),
            framing.width.roundToInt().coerceAtLeast(1).toFloat(),
            framing.height.roundToInt().coerceAtLeast(1).toFloat(),
        )
    }
    Spacer(
        modifier.onSizeChanged { viewport = it }.clipToBounds()
            .graphicsLayer {
                val motion = phase?.let { bannerDriftTransform(frame, face, viewportWidth, viewportHeight, it(), zenProgress()) }
                scaleX = motion?.scale ?: 1f
                scaleY = scaleX
                translationX = motion?.x ?: 0f
                translationY = motion?.y ?: 0f
            }
            .drawWithCache {
                val offset = IntOffset(frame.left.toInt(), frame.top.toInt())
                val extent = IntSize(frame.width.toInt(), frame.height.toInt())
                onDrawBehind {
                    if (viewport != IntSize.Zero) {
                        drawImage(bitmap, dstOffset = offset, dstSize = extent, filterQuality = FilterQuality.Low)
                    }
                }
            },
    )
}
