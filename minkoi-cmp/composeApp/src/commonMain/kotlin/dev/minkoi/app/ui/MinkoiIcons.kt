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
    Quote,
    ZenExpand,
    ZenCompress,
    MoreVert,
    Sun,
    Moon,
    Clock,
    Bolt,
    Layers,
    MusicNote,
    Sliders,
    Playlist,
    ClosedCaption,
    Close,
    Plus,
    ChevronDown,
    VerifiedCheck,
    ExternalLink,
    Disc,
    Discord,
    GitHub,
    TikTok,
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

            MinkoiIcon.Quote -> {
                val r = w * 0.14f
                drawCircle(tint, r, Offset(w * 0.34f, h * 0.40f))
                drawCircle(tint, r, Offset(w * 0.68f, h * 0.40f))
                val q1 = Path().apply {
                    moveTo(w * 0.47f, h * 0.42f)
                    quadraticTo(w * 0.46f, h * 0.68f, w * 0.26f, h * 0.74f)
                }
                val q2 = Path().apply {
                    moveTo(w * 0.81f, h * 0.42f)
                    quadraticTo(w * 0.80f, h * 0.68f, w * 0.60f, h * 0.74f)
                }
                drawPath(q1, tint, style = stroke)
                drawPath(q2, tint, style = stroke)
            }

            MinkoiIcon.ZenExpand -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.36f); lineTo(w * 0.20f, h * 0.20f); lineTo(w * 0.36f, h * 0.20f)
                    moveTo(w * 0.64f, h * 0.20f); lineTo(w * 0.80f, h * 0.20f); lineTo(w * 0.80f, h * 0.36f)
                    moveTo(w * 0.80f, h * 0.64f); lineTo(w * 0.80f, h * 0.80f); lineTo(w * 0.64f, h * 0.80f)
                    moveTo(w * 0.36f, h * 0.80f); lineTo(w * 0.20f, h * 0.80f); lineTo(w * 0.20f, h * 0.64f)
                }
                drawPath(p, tint, style = stroke)
            }

            MinkoiIcon.ZenCompress -> {
                val p = Path().apply {
                    moveTo(w * 0.36f, h * 0.20f); lineTo(w * 0.36f, h * 0.36f); lineTo(w * 0.20f, h * 0.36f)
                    moveTo(w * 0.80f, h * 0.36f); lineTo(w * 0.64f, h * 0.36f); lineTo(w * 0.64f, h * 0.20f)
                    moveTo(w * 0.64f, h * 0.80f); lineTo(w * 0.64f, h * 0.64f); lineTo(w * 0.80f, h * 0.64f)
                    moveTo(w * 0.20f, h * 0.64f); lineTo(w * 0.36f, h * 0.64f); lineTo(w * 0.36f, h * 0.80f)
                }
                drawPath(p, tint, style = stroke)
            }

            MinkoiIcon.MoreVert -> {
                val r = w * 0.085f
                drawCircle(tint, r, Offset(w * 0.50f, h * 0.25f))
                drawCircle(tint, r, Offset(w * 0.50f, h * 0.50f))
                drawCircle(tint, r, Offset(w * 0.50f, h * 0.75f))
            }

            MinkoiIcon.Sun -> {
                drawCircle(tint, w * 0.20f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.20f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.80f), Offset(w * 0.50f, h * 0.88f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.20f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.88f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.23f, h * 0.23f), Offset(w * 0.29f, h * 0.29f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.71f, h * 0.71f), Offset(w * 0.77f, h * 0.77f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.77f, h * 0.23f), Offset(w * 0.71f, h * 0.29f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.29f, h * 0.71f), Offset(w * 0.23f, h * 0.77f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Moon -> {
                val p = Path().apply {
                    moveTo(w * 0.62f, h * 0.18f)
                    cubicTo(w * 0.34f, h * 0.20f, w * 0.20f, h * 0.44f, w * 0.28f, h * 0.66f)
                    cubicTo(w * 0.36f, h * 0.84f, w * 0.62f, h * 0.88f, w * 0.78f, h * 0.72f)
                    cubicTo(w * 0.54f, h * 0.74f, w * 0.42f, h * 0.50f, w * 0.62f, h * 0.18f)
                    close()
                }
                drawPath(p, tint)
            }

            MinkoiIcon.Clock -> {
                drawCircle(tint, w * 0.36f, Offset(w * 0.50f, h * 0.50f), style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.50f, h * 0.30f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.50f), Offset(w * 0.66f, h * 0.56f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Bolt -> {
                val p = Path().apply {
                    moveTo(w * 0.56f, h * 0.12f)
                    lineTo(w * 0.24f, h * 0.54f)
                    lineTo(w * 0.49f, h * 0.54f)
                    lineTo(w * 0.43f, h * 0.88f)
                    lineTo(w * 0.76f, h * 0.46f)
                    lineTo(w * 0.51f, h * 0.46f)
                    close()
                }
                drawPath(p, tint)
            }

            MinkoiIcon.Layers -> {
                val p1 = Path().apply {
                    moveTo(w * 0.50f, h * 0.18f); lineTo(w * 0.84f, h * 0.36f)
                    lineTo(w * 0.50f, h * 0.54f); lineTo(w * 0.16f, h * 0.36f); close()
                }
                val p2 = Path().apply {
                    moveTo(w * 0.18f, h * 0.54f); lineTo(w * 0.50f, h * 0.70f); lineTo(w * 0.82f, h * 0.54f)
                }
                val p3 = Path().apply {
                    moveTo(w * 0.18f, h * 0.70f); lineTo(w * 0.50f, h * 0.86f); lineTo(w * 0.82f, h * 0.70f)
                }
                drawPath(p1, tint)
                drawPath(p2, tint, style = stroke)
                drawPath(p3, tint, style = stroke)
            }

            MinkoiIcon.MusicNote -> {
                drawCircle(tint, w * 0.13f, Offset(w * 0.30f, h * 0.74f))
                drawCircle(tint, w * 0.13f, Offset(w * 0.72f, h * 0.66f))
                drawLine(tint, Offset(w * 0.41f, h * 0.72f), Offset(w * 0.41f, h * 0.24f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.83f, h * 0.64f), Offset(w * 0.83f, h * 0.18f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.41f, h * 0.26f), Offset(w * 0.83f, h * 0.18f), sw * 1.4f, StrokeCap.Round)
            }

            MinkoiIcon.Sliders -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.28f), Offset(w * 0.84f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.72f), Offset(w * 0.84f, h * 0.72f), sw, StrokeCap.Round)
                drawCircle(tint, w * 0.09f, Offset(w * 0.36f, h * 0.28f))
                drawCircle(tint, w * 0.09f, Offset(w * 0.66f, h * 0.50f))
                drawCircle(tint, w * 0.09f, Offset(w * 0.44f, h * 0.72f))
            }

            MinkoiIcon.Playlist -> {
                drawCircle(tint, w * 0.06f, Offset(w * 0.20f, h * 0.28f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.20f, h * 0.50f))
                drawCircle(tint, w * 0.06f, Offset(w * 0.20f, h * 0.72f))
                drawLine(tint, Offset(w * 0.36f, h * 0.28f), Offset(w * 0.84f, h * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.36f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.36f, h * 0.72f), Offset(w * 0.84f, h * 0.72f), sw, StrokeCap.Round)
            }

            MinkoiIcon.ClosedCaption -> {
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.24f), Size(w * 0.72f, h * 0.52f), CornerRadius(w * 0.14f), style = stroke)
                drawArc(tint, 45f, 270f, false, Offset(w * 0.25f, h * 0.38f), Size(w * 0.20f, h * 0.24f), style = stroke)
                drawArc(tint, 45f, 270f, false, Offset(w * 0.54f, h * 0.38f), Size(w * 0.20f, h * 0.24f), style = stroke)
            }

            MinkoiIcon.Close -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Plus -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.78f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw, StrokeCap.Round)
            }

            MinkoiIcon.ChevronDown -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.36f); lineTo(w * 0.50f, h * 0.64f); lineTo(w * 0.76f, h * 0.36f)
                }
                drawPath(p, tint, style = stroke)
            }

            MinkoiIcon.VerifiedCheck -> {
                drawCircle(tint, w * 0.44f, Offset(w * 0.50f, h * 0.50f))
                val check = Path().apply {
                    moveTo(w * 0.31f, h * 0.51f); lineTo(w * 0.45f, h * 0.65f); lineTo(w * 0.70f, h * 0.37f)
                }
                drawPath(check, Color.White, style = Stroke(width = sw * 1.15f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }

            MinkoiIcon.ExternalLink -> {
                drawRoundRect(tint, Offset(w * 0.18f, h * 0.30f), Size(w * 0.50f, h * 0.52f), CornerRadius(w * 0.10f), style = stroke)
                drawLine(tint, Offset(w * 0.48f, h * 0.52f), Offset(w * 0.80f, h * 0.20f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.56f, h * 0.20f), Offset(w * 0.80f, h * 0.20f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.20f), Offset(w * 0.80f, h * 0.44f), sw, StrokeCap.Round)
            }

            MinkoiIcon.Disc -> {
                drawCircle(tint, w * 0.42f, Offset(w * 0.50f, h * 0.50f), style = Stroke(width = w * 0.20f))
                drawCircle(tint, w * 0.10f, Offset(w * 0.50f, h * 0.50f))
            }

            MinkoiIcon.Discord -> {
                drawRoundRect(tint, Offset(w * 0.14f, h * 0.24f), Size(w * 0.72f, h * 0.50f), CornerRadius(w * 0.22f))
                drawCircle(Color(0xFF141824), w * 0.08f, Offset(w * 0.38f, h * 0.50f))
                drawCircle(Color(0xFF141824), w * 0.08f, Offset(w * 0.62f, h * 0.50f))
            }

            MinkoiIcon.GitHub -> {
                drawCircle(tint, w * 0.38f, Offset(w * 0.50f, h * 0.50f))
                drawCircle(Color(0xFF141824), w * 0.16f, Offset(w * 0.50f, h * 0.58f))
            }

            MinkoiIcon.TikTok -> {
                drawArc(tint, 20f, 260f, false, Offset(w * 0.24f, h * 0.48f), Size(w * 0.34f, h * 0.34f), style = stroke)
                drawLine(tint, Offset(w * 0.56f, h * 0.64f), Offset(w * 0.56f, h * 0.18f), sw, StrokeCap.Round)
                drawArc(tint, 180f, -110f, false, Offset(w * 0.56f, h * 0.16f), Size(w * 0.30f, h * 0.30f), style = stroke)
            }
        }
    }
}
