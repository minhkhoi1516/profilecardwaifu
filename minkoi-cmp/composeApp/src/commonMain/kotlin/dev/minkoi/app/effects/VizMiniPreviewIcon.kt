package dev.minkoi.app.effects

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/**
 * Exact 4 visualizer mini-SVG vector previews (`index.html:505-523`) for the Visualizer picker.
 */
@Composable
fun VizMiniPreviewIcon(
    styleId: String,
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val mangaPrimaryPath = remember { Path() }
    val mangaEchoPath = remember { Path() }
    val tint = if (isDark) accentColor else lerp(accentColor, Color(0xFF0B1020), 0.24f)

    Canvas(modifier = modifier.size(32.dp, 28.dp)) {
        val sx = size.width / 32f
        val sy = size.height / 28f
        val stroke = Stroke(width = 1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val thin = Stroke(width = 1.2f * sx, cap = StrokeCap.Round)
        when (normalizeVisualizerStyleId(styleId)) {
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
                drawLine(tint, Offset(3f * sx, 17f * sy), Offset(6f * sx, 18f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(5f * sx, 10f * sy), Offset(8f * sx, 12f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(11f * sx, 5f * sy), Offset(12f * sx, 9f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(16f * sx, 3f * sy), Offset(16f * sx, 8f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(21f * sx, 5f * sy), Offset(20f * sx, 9f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(27f * sx, 10f * sy), Offset(24f * sx, 12f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(29f * sx, 17f * sy), Offset(26f * sx, 18f * sy), stroke.width, StrokeCap.Round)
            }

            "halo" -> {
                drawCircle(
                    color = tint.copy(alpha = 0.42f),
                    radius = 7f * sx,
                    center = Offset(16f * sx, 14f * sy),
                    style = thin,
                )
                drawLine(tint, Offset(16f * sx, 2f * sy), Offset(16f * sx, 6f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(16f * sx, 22f * sy), Offset(16f * sx, 26f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(4f * sx, 14f * sy), Offset(8f * sx, 14f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(24f * sx, 14f * sy), Offset(28f * sx, 14f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(7f * sx, 5f * sy), Offset(10f * sx, 8f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(22f * sx, 20f * sy), Offset(25f * sx, 23f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(7f * sx, 23f * sy), Offset(10f * sx, 20f * sy), stroke.width, StrokeCap.Round)
                drawLine(tint, Offset(22f * sx, 8f * sy), Offset(25f * sx, 5f * sy), stroke.width, StrokeCap.Round)
            }

            "manga" -> {
                mangaPrimaryPath.reset()
                mangaPrimaryPath.moveTo(2f * sx, 14f * sy)
                mangaPrimaryPath.cubicTo(6f * sx, 14f * sy, 7f * sx, 4f * sy, 11f * sx, 7f * sy)
                mangaPrimaryPath.cubicTo(15f * sx, 10f * sy, 15f * sx, 24f * sy, 19f * sx, 21f * sy)
                mangaPrimaryPath.cubicTo(23f * sx, 18f * sy, 24f * sx, 9f * sy, 30f * sx, 14f * sy)

                mangaEchoPath.reset()
                mangaEchoPath.moveTo(2f * sx, 18f * sy)
                mangaEchoPath.cubicTo(8f * sx, 18f * sy, 9f * sx, 10f * sy, 13f * sx, 13f * sy)
                mangaEchoPath.cubicTo(18f * sx, 16f * sy, 22f * sx, 23f * sy, 30f * sx, 16f * sy)

                drawPath(mangaEchoPath, tint.copy(alpha = 0.42f), style = thin)
                drawPath(mangaPrimaryPath, tint, style = stroke)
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
