package dev.minkoi.app.ui.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.minkoi.app.coui.CouiTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * Exact Font Awesome 6.5.1 Free Solid / Regular / Brands Unicode codepoints matching
 * MINKOI 5.5 (`index.html` + `js/music.js` + `js/features.js` + `js/lyrics/`).
 */
object MinkoiIcons {
    // Playback & Audio Suite (faSolid, plus Heart with faRegular for outline)
    const val Play: String = "\uF04B"
    const val Pause: String = "\uF04C"
    const val BackwardStep: String = "\uF048"
    const val ForwardStep: String = "\uF051"
    const val Shuffle: String = "\uF074"
    const val Repeat: String = "\uF363"
    const val Heart: String = "\uF004"
    const val VolumeHigh: String = "\uF028"
    const val VolumeLow: String = "\uF027"
    const val VolumeXmark: String = "\uF6A9"
    const val CompactDisc: String = "\uF51F"
    const val RecordVinyl: String = "\uF8D9"
    const val Headphones: String = "\uF025"
    const val Microphone: String = "\uF130"
    const val Guitar: String = "\uF7A6"
    const val Music: String = "\uF001"
    const val Sliders: String = "\uF1DE"
    const val ListUl: String = "\uF0CA"
    const val Bolt: String = "\uF0E7"

    // Lyrics & Zen Mode
    const val QuoteRight: String = "\uF10E"
    const val ClosedCaptioning: String = "\uF20A"
    const val Expand: String = "\uF065"
    const val Compress: String = "\uF066"
    const val AlignLeft: String = "\uF036"
    const val Language: String = "\uF1AB"
    const val Crosshairs: String = "\uF05B"
    const val Bullseye: String = "\uF140"
    const val ArrowPointer: String = "\uF245"

    // Header, Menus & Common Actions
    const val Clock: String = "\uF017"
    const val EllipsisVertical: String = "\uF142"
    const val Sun: String = "\uF185"
    const val Moon: String = "\uF186"
    const val Link: String = "\uF0C1"
    const val ArrowUpFromBracket: String = "\uE09A"
    const val Camera: String = "\uF030"
    const val HandPointer: String = "\uF25A"
    const val Droplet: String = "\uF043"
    const val Layers: String = "\uF5FD"
    const val MagnifyingGlass: String = "\uF002"
    const val Xmark: String = "\uF00D"
    const val Plus: String = "\u002B"
    const val ChevronDown: String = "\uF078"
    const val Check: String = "\uF00C"
    const val CircleCheck: String = "\uF058"
    const val CircleInfo: String = "\uF05A"
    const val ArrowUpRightFromSquare: String = "\uF08E"
    const val Download: String = "\uF019"
    const val Upload: String = "\uF093"
    const val Trash: String = "\uF1F8"
    const val RotateLeft: String = "\uF2EA"
    const val WandMagicSparkles: String = "\uE2CA"
    const val FaceSmile: String = "\uF118"

    /**
     * Sentinel for MINKOI 5.5's `fa-sparkles` (FA Pro glyph): rendered directly as a crisp
     * 4-point vector sparkle in [FaIcon] so it never renders as a missing-glyph rectangle.
     */
    const val Sparkles: String = "\u2726"

    // Brands (use CouiTheme.fonts.faBrands)
    const val Discord: String = "\uF392"
    const val GitHub: String = "\uF09B"
    const val TikTok: String = "\uE07B"
    const val Spotify: String = "\uF1BC"

    /** Maps `MinkoiCatalog.eqPresets` CSS class names to FA 6.5.1 Unicode codepoints. */
    fun eqPresetGlyph(faClassName: String): String = when (faClassName) {
        "fa-headphones" -> Headphones
        "fa-bolt" -> Bolt
        "fa-microphone" -> Microphone
        "fa-guitar" -> Guitar
        "fa-sparkles" -> Sparkles
        "fa-record-vinyl" -> RecordVinyl
        else -> Sliders
    }
}

/**
 * Renders a Font Awesome 6.5.1 Free glyph using the provided [family] (`faSolid`, `faRegular`,
 * or `faBrands`), with crisp vector Canvas rendering for [MinkoiIcons.Sparkles] and zero-flash
 * fallback shapes while TTF font packs are still loading on frame 0.
 */
@Composable
fun FaIcon(
    glyph: String,
    family: FontFamily,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts

    if (glyph == MinkoiIcons.Sparkles) {
        SparkleVectorIcon(size = size, tint = tint, modifier = modifier)
        return
    }

    if (family != FontFamily.Default && glyph.isNotEmpty()) {
        val glyphSp = (size.value * 0.88f).sp
        val weight = if (family == fonts.faSolid) FontWeight.Black else FontWeight.Normal
        Box(
            modifier = modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = glyph,
                color = tint,
                fontFamily = family,
                fontWeight = weight,
                fontSize = glyphSp,
                lineHeight = glyphSp,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        return
    }

    // Crisp vector fallback on frame 0 before async FA 6.5.1 TTFs complete loading.
    FallbackVectorGlyph(glyph = glyph, size = size, tint = tint, modifier = modifier)
}

/**
 * Exact MINKOI 5.5 creator verified badge (`index.html:177`, `css/style-left.css:346`).
 */
@Composable
fun VerifiedCheckBadge(
    size: Dp = 18.dp,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts
    val verifiedBlue = Color(0xFF38BDF8)
    if (fonts.faSolid != FontFamily.Default) {
        FaIcon(
            glyph = MinkoiIcons.CircleCheck,
            family = fonts.faSolid,
            size = size,
            tint = verifiedBlue,
            modifier = modifier,
        )
    } else {
        Canvas(modifier = modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val r = minOf(w, h) * 0.46f
            drawCircle(color = verifiedBlue, radius = r, center = Offset(w * 0.5f, h * 0.5f))
            val checkPath = Path().apply {
                moveTo(w * 0.30f, h * 0.52f)
                lineTo(w * 0.44f, h * 0.66f)
                lineTo(w * 0.72f, h * 0.36f)
            }
            drawPath(
                path = checkPath,
                color = Color.White,
                style = Stroke(
                    width = (minOf(w, h) * 0.13f).coerceAtLeast(1.5f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }
    }
}

/**
 * Exact MINKOI 5.5 repeat-one indicator (`js/music.js:1554`, `css/style-right.css:790`):
 * Font Awesome repeat glyph with a crisp superscript `1` badge.
 */
@Composable
fun RepeatOneBadge(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val fonts = CouiTheme.fonts
    Box(
        modifier = modifier.size(22.dp),
        contentAlignment = Alignment.Center,
    ) {
        FaIcon(
            glyph = MinkoiIcons.Repeat,
            family = fonts.faSolid,
            size = 15.dp,
            tint = tint,
        )
        Text(
            text = "1",
            color = tint,
            fontFamily = fonts.mono,
            fontSize = 8.sp,
            lineHeight = 8.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 1.dp, y = (-1).dp),
        )
    }
}

@Composable
private fun SparkleVectorIcon(
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val star = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            quadraticTo(w * 0.56f, h * 0.44f, w * 0.92f, h * 0.50f)
            quadraticTo(w * 0.56f, h * 0.56f, w * 0.50f, h * 0.92f)
            quadraticTo(w * 0.44f, h * 0.56f, w * 0.08f, h * 0.50f)
            quadraticTo(w * 0.44f, h * 0.44f, w * 0.50f, h * 0.08f)
            close()
        }
        drawPath(star, tint)
    }
}

@Composable
private fun FallbackVectorGlyph(
    glyph: String,
    size: Dp,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (minOf(w, h) * 0.12f).coerceAtLeast(1.5f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            MinkoiIcons.Play -> {
                val p = Path().apply {
                    moveTo(w * 0.28f, h * 0.18f)
                    lineTo(w * 0.82f, h * 0.50f)
                    lineTo(w * 0.28f, h * 0.82f)
                    close()
                }
                drawPath(p, tint)
            }
            MinkoiIcons.Pause -> {
                drawLine(tint, Offset(w * 0.34f, h * 0.22f), Offset(w * 0.34f, h * 0.78f), sw * 1.4f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.66f, h * 0.22f), Offset(w * 0.66f, h * 0.78f), sw * 1.4f, StrokeCap.Round)
            }
            MinkoiIcons.BackwardStep -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw * 1.2f, StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.76f, h * 0.22f)
                    lineTo(w * 0.34f, h * 0.50f)
                    lineTo(w * 0.76f, h * 0.78f)
                    close()
                }
                drawPath(p, tint)
            }
            MinkoiIcons.ForwardStep -> {
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw * 1.2f, StrokeCap.Round)
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.50f)
                    lineTo(w * 0.24f, h * 0.78f)
                    close()
                }
                drawPath(p, tint)
            }
            MinkoiIcons.Xmark -> {
                drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
            }
            MinkoiIcons.Plus -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.22f), Offset(w * 0.50f, h * 0.78f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.50f), Offset(w * 0.78f, h * 0.50f), sw, StrokeCap.Round)
            }
            MinkoiIcons.Check -> {
                val p = Path().apply {
                    moveTo(w * 0.20f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.74f)
                    lineTo(w * 0.80f, h * 0.28f)
                }
                drawPath(p, tint, style = stroke)
            }
            MinkoiIcons.CompactDisc -> {
                drawCircle(tint, radius = minOf(w, h) * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(tint, radius = minOf(w, h) * 0.12f, center = Offset(w * 0.5f, h * 0.5f))
            }
            MinkoiIcons.FaceSmile -> {
                drawCircle(tint, radius = minOf(w, h) * 0.40f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                val eyeR = (minOf(w, h) * 0.06f).coerceAtLeast(1.0f)
                drawCircle(tint, radius = eyeR, center = Offset(w * 0.37f, h * 0.42f))
                drawCircle(tint, radius = eyeR, center = Offset(w * 0.63f, h * 0.42f))
                val smile = Path().apply {
                    moveTo(w * 0.32f, h * 0.57f)
                    quadraticTo(w * 0.50f, h * 0.72f, w * 0.68f, h * 0.57f)
                }
                drawPath(smile, tint, style = stroke)
            }
            MinkoiIcons.Spotify -> {
                drawCircle(tint, radius = minOf(w, h) * 0.42f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                val waveStroke = Stroke(width = (sw * 0.85f).coerceAtLeast(1.2f), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val wave1 = Path().apply {
                    moveTo(w * 0.27f, h * 0.40f)
                    quadraticTo(w * 0.50f, h * 0.32f, w * 0.73f, h * 0.42f)
                }
                val wave2 = Path().apply {
                    moveTo(w * 0.31f, h * 0.53f)
                    quadraticTo(w * 0.50f, h * 0.47f, w * 0.69f, h * 0.55f)
                }
                val wave3 = Path().apply {
                    moveTo(w * 0.35f, h * 0.65f)
                    quadraticTo(w * 0.50f, h * 0.60f, w * 0.65f, h * 0.66f)
                }
                drawPath(wave1, tint, style = waveStroke)
                drawPath(wave2, tint, style = waveStroke)
                drawPath(wave3, tint, style = waveStroke)
            }
            else -> {
                drawCircle(
                    color = tint.copy(alpha = 0.78f),
                    radius = minOf(w, h) * 0.26f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = stroke,
                )
            }
        }
    }
}
