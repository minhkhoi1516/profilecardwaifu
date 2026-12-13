package dev.minkoi.app.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.skiaCanvas
import org.jetbrains.skia.BlendMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.VertexMode

@Composable
internal actual fun rememberBannerSampler(bitmap: ImageBitmap): ((Canvas, Vertices) -> Unit)? {
    val shader = remember(bitmap) {
        runCatching {
            val image = Image.makeFromBitmap(bitmap.asSkiaBitmap())
            try {
                // ImageShader's default sampler can expose stair-stepping when the mesh moves.
                image.makeShader(sampling = SamplingMode.LINEAR)
            } finally {
                image.close()
            }
        }.getOrNull()
    } ?: return null
    val paint = remember(shader) { Paint().apply { this.shader = shader; isAntiAlias = true } }
    DisposableEffect(shader, paint) {
        onDispose {
            paint.close()
            shader.close()
        }
    }
    return remember(paint) {
        { canvas, vertices ->
            canvas.skiaCanvas.drawVertices(
                vertexMode = VertexMode.TRIANGLES,
                positions = vertices.positions,
                texCoords = vertices.textureCoordinates,
                indices = vertices.indices,
                blendMode = BlendMode.SRC,
                paint = paint,
            )
        }
    }
}
