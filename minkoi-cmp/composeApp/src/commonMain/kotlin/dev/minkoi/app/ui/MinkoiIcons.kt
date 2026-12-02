package dev.minkoi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class MinkoiIcon {
    Play,
    Pause,
    Prev,
    Next,
    Shuffle,
    Repeat,
    HeartFilled,
    HeartOutline,
    Volume,
    Mute,
    Headphones,
    WaifuSparkle,
    Lyrics,
    Zen,
    Sliders,
    Timer,
    Playlist,
    ChevronDown,
    VerifiedCheck,
    ExternalLink,
}

@Composable
fun MinkoiVectorIcon(
    icon: MinkoiIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.11f).coerceAtLeast(1.5f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (icon) {
            MinkoiIcon.Play -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.50f)
                    lineTo(w * 0.28f, h * 0.82f)
                    close()
                }
                drawPath(p, color = tint)
            }

            MinkoiIcon.Pause -> {
                val barW = w * 0.20f
                val r = CornerRadius(barW * 0.45f)
                drawRoundRect(tint, Offset(w * 0.24f, h * 0.20f), Size(barW, h * 0.60f), r)
                drawRoundRect(tint, Offset(w * 0.56f, h * 0.20f), Size(barW, h * 0.60f), r)
            }

            MinkoiIcon.Prev -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw * 1.15f, StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.78f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.78f, h * 0.78f)
                    close()
                }
                drawPath(p, color = tint)
            }

            MinkoiIcon.Next -> {
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw * 1.15f, StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.22f, h * 0.78f)
                    close()
                }
                drawPath(p, color = tint)
            }

            MinkoiIcon.Shuffle -> {
                val p1 = Path().apply {
                    moveTo(w * 0.16f, h * 0.70f)
                    cubicTo(w * 0.42f, h * 0.70f, w * 0.52f, h * 0.30f, w * 0.80f, h * 0.30f)
                }
                val p2 = Path().apply {
                    moveTo(w * 0.16f, h * 0.30f)
                    cubicTo(w * 0.42f, h * 0.30f, w * 0.52f, h * 0.70f, w * 0.80f, h * 0.70f)
                }
                drawPath(p1, tint, style = stroke)
                drawPath(p2, tint, style = stroke)
                drawLine(tint, Offset(w * 0.70f, h * 0.20f), Offset(w * 0.82f, h * 0.30f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.70f, h * 0.40f), Offset(w * 0.82f, h * 0.30f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.70f, h * 0.60f), Offset(w * 0.82f, h * 0.70f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.70f, h * 0.80f), Offset(w * 0.82f, h * 0.70f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Repeat -> {
                val p = Path().apply {
                    moveTo(w * 0.18f, h * 0.44f)
                    lineTo(w * 0.18f, h * 0.34f)
                    quadraticTo(w * 0.18f, h * 0.24f, w * 0.30f, h * 0.24f)
                    lineTo(w * 0.78f, h * 0.24f)
                    moveTo(w * 0.82f, h * 0.56f)
                    lineTo(w * 0.82f, h * 0.66f)
                    quadraticTo(w * 0.82f, h * 0.76f, w * 0.70f, h * 0.76f)
                    lineTo(w * 0.22f, h * 0.76f)
                }
                drawPath(p, tint, style = stroke)
                drawLine(tint, Offset(w * 0.68f, h * 0.15f), Offset(w * 0.79f, h * 0.24f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.68f, h * 0.33f), Offset(w * 0.79f, h * 0.24f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.67f), Offset(w * 0.21f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.85f), Offset(w * 0.21f, h * 0.76f), sw, StrokeCap.Round)
            }

            MinkoiIcon.HeartFilled, MinkoiIcon.HeartOutline -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.82f)
                    cubicTo(w * 0.15f, h * 0.58f, w * 0.12f, h * 0.28f, w * 0.32f, h * 0.22f)
                    cubicTo(w * 0.43f, h * 0.19f, w * 0.50f, h * 0.29f, w * 0.50f, h * 0.33f)
                    cubicTo(w * 0.50f, h * 0.29f, w * 0.57f, h * 0.19f, w * 0.68f, h * 0.22f)
                    cubicTo(w * 0.88f, h * 0.28f, w * 0.85f, h * 0.58f, w * 0.50f, h * 0.82f)
                    close()
                }
                if (icon == MinkoiIcon.HeartFilled) drawPath(p, tint) else drawPath(p, tint, style = stroke)
            }

            MinkoiIcon.Volume, MinkoiIcon.Mute -> {
                val speaker = Path().apply {
                    moveTo(w * 0.16f, h * 0.40f)
                    lineTo(w * 0.34f, h * 0.40f)
                    lineTo(w * 0.52f, h * 0.24f)
                    lineTo(w * 0.52f, h * 0.76f)
                    lineTo(w * 0.34f, h * 0.60f)
                    lineTo(w * 0.16f, h * 0.60f)
                    close()
                }
                drawPath(speaker, tint)
                if (icon == MinkoiIcon.Volume) {
                    drawArc(tint, -42f, 84f, false, Offset(w * 0.48f, h * 0.32f), Size(w * 0.24f, h * 0.36f), style = stroke)
                    drawArc(tint, -46f, 92f, false, Offset(w * 0.50f, h * 0.20f), Size(w * 0.38f, h * 0.60f), style = stroke)
                } else {
                    drawLine(tint, Offset(w * 0.66f, h * 0.38f), Offset(w * 0.86f, h * 0.62f), sw, StrokeCap.Round)
                    drawLine(tint, Offset(w * 0.86f, h * 0.38f), Offset(w * 0.66f, h * 0.62f), sw, StrokeCap.Round)
                }
            }

            MinkoiIcon.Headphones -> {
                drawArc(tint, 180f, 180f, false, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), style = stroke)
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.50f), Size(w * 0.18f, h * 0.32f), CornerRadius(w * 0.08f))
                drawRoundRect(tint, Offset(w * 0.68f, h * 0.50f), Size(w * 0.18f, h * 0.32f), CornerRadius(w * 0.08f))
            }

            MinkoiIcon.WaifuSparkle -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    quadraticTo(w * 0.54f, h * 0.46f, w * 0.88f, h * 0.50f)
                    quadraticTo(w * 0.54f, h * 0.54f, w * 0.50f, h * 0.88f)
                    quadraticTo(w * 0.46f, h * 0.54f, w * 0.12f, h * 0.50f)
                    quadraticTo(w * 0.46f, h * 0.46f, w * 0.50f, h * 0.12f)
                    close()
                }
                drawPath(p, tint)
            }

            MinkoiIcon.Lyrics -> {
                drawLine(tint, Offset(w * 0.22f, h * 0.28f), Offset(w * 0.78f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.28f, h * 0.72f), Offset(w * 0.72f, h * 0.72f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Zen -> {
                drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawCircle(tint, w * 0.12f, Offset(w * 0.50f, h * 0.50f))
            }

            MinkoiIcon.Sliders -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.28f), Offset(w * 0.84f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.72f), Offset(w * 0.84f, h * 0.72f), sw, StrokeCap.Round)
                drawCircle(tint, w * 0.09f, Offset(w * 0.36f, h * 0.28f))
                drawCircle(tint, w * 0.09f, Offset(w * 0.66f, h * 0.50f))
                drawCircle(tint, w * 0.09f, Offset(w * 0.44f, h * 0.72f))
            }

            MinkoiIcon.Timer -> {
                drawCircle(tint, w * 0.34f, Offset(w * 0.50f, h * 0.54f), style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.36f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.64f, h * 0.54f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.38f, h * 0.14f), Offset(w * 0.62f, h * 0.14f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Playlist -> {
                drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.78f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.68f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.54f, h * 0.72f), sw, StrokeCap.Round)
                drawCircle(tint, w * 0.09f, Offset(w * 0.74f, h * 0.70f))
            }

            MinkoiIcon.ChevronDown -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.64f)
                    lineTo(w * 0.76f, h * 0.36f)
                }
                drawPath(p, tint, style = stroke)
            }

            MinkoiIcon.VerifiedCheck -> {
                drawCircle(tint, w * 0.44f, Offset(w * 0.50f, h * 0.50f))
                val check = Path().apply {
                    moveTo(w * 0.31f, h * 0.51f)
                    lineTo(w * 0.45f, h * 0.65f)
                    lineTo(w * 0.70f, h * 0.37f)
                }
                drawPath(check, Color.White, style = Stroke(width = sw * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            MinkoiIcon.ExternalLink -> {
                drawLine(tint, Offset(w * 0.30f, h * 0.70f), Offset(w * 0.74f, h * 0.26f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.44f, h * 0.26f), Offset(w * 0.74f, h * 0.26f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.74f, h * 0.56f), sw, StrokeCap.Round)
            }
        }
    }
}
