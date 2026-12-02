package dev.minkoi.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.coui.CouiTheme
import top.yukonga.miuix.kmp.basic.Text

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
    VolumeLow,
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
    Link,
    Share,
    Camera,
    HandPointer,
    Search,
    InfoCircle,
    Crosshairs,
    Bullseye,
    Language,
    AlignLeft,
    Check,
}

private enum class FaStyle { Solid, Regular, Brands, SparkleCanvas }

private fun faGlyph(icon: MinkoiIcon): Pair<String, FaStyle> = when (icon) {
    MinkoiIcon.Play -> "\uF04B" to FaStyle.Solid
    MinkoiIcon.Pause -> "\uF04C" to FaStyle.Solid
    MinkoiIcon.Prev -> "\uF048" to FaStyle.Solid
    MinkoiIcon.Next -> "\uF051" to FaStyle.Solid
    MinkoiIcon.Shuffle -> "\uF074" to FaStyle.Solid
    MinkoiIcon.Repeat -> "\uF363" to FaStyle.Solid
    MinkoiIcon.HeartFilled -> "\uF004" to FaStyle.Solid
    MinkoiIcon.HeartOutline -> "\uF004" to FaStyle.Regular
    MinkoiIcon.Volume -> "\uF028" to FaStyle.Solid
    MinkoiIcon.VolumeLow -> "\uF027" to FaStyle.Solid
    MinkoiIcon.Mute -> "\uF6A9" to FaStyle.Solid
    MinkoiIcon.Headphones -> "\uF025" to FaStyle.Solid
    MinkoiIcon.WaifuSparkle -> "" to FaStyle.SparkleCanvas // FA Pro `fa-sparkles` rendered crisply in Canvas
    MinkoiIcon.Lyrics -> "\uF036" to FaStyle.Solid
    MinkoiIcon.Quote -> "\uF10E" to FaStyle.Solid
    MinkoiIcon.ZenExpand -> "\uF065" to FaStyle.Solid
    MinkoiIcon.ZenCompress -> "\uF066" to FaStyle.Solid
    MinkoiIcon.MoreVert -> "\uF142" to FaStyle.Solid
    MinkoiIcon.Sun -> "\uF185" to FaStyle.Solid
    MinkoiIcon.Moon -> "\uF186" to FaStyle.Solid
    MinkoiIcon.Clock -> "\uF017" to FaStyle.Regular
    MinkoiIcon.Bolt -> "\uF0E7" to FaStyle.Solid
    MinkoiIcon.Layers -> "\uF5FD" to FaStyle.Solid
    MinkoiIcon.MusicNote -> "\uF001" to FaStyle.Solid
    MinkoiIcon.Sliders -> "\uF1DE" to FaStyle.Solid
    MinkoiIcon.Playlist -> "\uF0CA" to FaStyle.Solid
    MinkoiIcon.ClosedCaption -> "\uF20A" to FaStyle.Solid
    MinkoiIcon.Close -> "\uF00D" to FaStyle.Solid
    MinkoiIcon.Plus -> "\u002B" to FaStyle.Solid
    MinkoiIcon.ChevronDown -> "\uF078" to FaStyle.Solid
    MinkoiIcon.VerifiedCheck -> "\uF058" to FaStyle.Solid
    MinkoiIcon.ExternalLink -> "\uF08E" to FaStyle.Solid
    MinkoiIcon.Disc -> "\uF51F" to FaStyle.Solid
    MinkoiIcon.Discord -> "\uF392" to FaStyle.Brands
    MinkoiIcon.GitHub -> "\uF09B" to FaStyle.Brands
    MinkoiIcon.TikTok -> "\uE07B" to FaStyle.Brands
    MinkoiIcon.Link -> "\uF0C1" to FaStyle.Solid
    MinkoiIcon.Share -> "\uE09A" to FaStyle.Solid
    MinkoiIcon.Camera -> "\uF030" to FaStyle.Solid
    MinkoiIcon.HandPointer -> "\uF25A" to FaStyle.Solid
    MinkoiIcon.Search -> "\uF002" to FaStyle.Solid
    MinkoiIcon.InfoCircle -> "\uF05A" to FaStyle.Solid
    MinkoiIcon.Crosshairs -> "\uF05B" to FaStyle.Solid
    MinkoiIcon.Bullseye -> "\uF140" to FaStyle.Solid
    MinkoiIcon.Language -> "\uF1AB" to FaStyle.Solid
    MinkoiIcon.AlignLeft -> "\uF036" to FaStyle.Solid
    MinkoiIcon.Check -> "\uF00C" to FaStyle.Solid
}

/**
 * Renders authentic Font Awesome 6.5.1 Free glyphs (Solid / Regular / Brands) matching MINKOI 5.5
 * `index.html` 1-to-1, with crisp vector Canvas rendering for `WaifuSparkle` and zero-flash fallback.
 */
@Composable
fun MinkoiVectorIcon(
    icon: MinkoiIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
) {
    val fonts = CouiTheme.fonts
    val (glyph, style) = faGlyph(icon)
    val faFamily = when (style) {
        FaStyle.Solid -> fonts.faSolid
        FaStyle.Regular -> fonts.faRegular ?: fonts.faSolid
        FaStyle.Brands -> fonts.faBrands
        FaStyle.SparkleCanvas -> null
    }

    if (style != FaStyle.SparkleCanvas && faFamily != null && glyph.isNotEmpty()) {
        val glyphSp = (size.value * 0.88f).sp
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                color = tint,
                fontFamily = faFamily,
                fontWeight = if (style == FaStyle.Solid) FontWeight.Black else FontWeight.Normal,
                fontSize = glyphSp,
                lineHeight = glyphSp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        return
    }

    // Crisp Canvas rendering for 4-point Sparkle & instant frame-0 placeholder before FA6 loads
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.11f).coerceAtLeast(1.5f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            MinkoiIcon.WaifuSparkle -> {
                val p = Path().apply {
                    moveTo(w * 0.50f, h * 0.10f)
                    quadraticTo(w * 0.55f, h * 0.45f, w * 0.90f, h * 0.50f)
                    quadraticTo(w * 0.55f, h * 0.55f, w * 0.50f, h * 0.90f)
                    quadraticTo(w * 0.45f, h * 0.55f, w * 0.10f, h * 0.50f)
                    quadraticTo(w * 0.45f, h * 0.45f, w * 0.50f, h * 0.10f)
                    close()
                }
                drawPath(p, tint)
            }
            MinkoiIcon.Play -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f); lineTo(w * 0.82f, h * 0.50f); lineTo(w * 0.28f, h * 0.82f); close()
                }
                drawPath(p, tint)
            }
            MinkoiIcon.Close -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
            }
            else -> {
                drawCircle(tint.copy(alpha = 0.7f), w * 0.24f, Offset(w * 0.5f, h * 0.5f), style = stroke)
            }
        }
    }
}
