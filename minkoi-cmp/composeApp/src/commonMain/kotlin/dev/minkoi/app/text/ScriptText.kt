package dev.minkoi.app.text

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import top.yukonga.miuix.kmp.basic.Text

/**
 * A maximal contiguous text slice routed to either the secondary script font (`jpFont`:
 * Japanese/CJK, CJK & fullwidth punctuation, Cyrillic, and decorative music symbols) or
 * the primary Latin/Vietnamese font (`latinFont`).
 */
@Immutable
data class ScriptRun(
    val text: String,
    val isSecondaryScript: Boolean,
)

/**
 * Returns `true` for codepoints that must be shaped by the secondary script font (`Zen Maru Gothic`):
 * - Hiragana, Katakana, and CJK Unified Ideographs (`U+3040..30FF`, `U+4E00..9FFF`, `U+3400..4DBF`, `U+3005..3007`)
 * - All CJK and fullwidth punctuation/forms (`U+3000..303F`, `U+FF00..FFEF`, including `「」`, `（）`, `？`, `！`, `・`, `〜`, `～`)
 * - Cyrillic (`U+0400..04FF`, e.g., Alya's Russian quotes)
 * - Symbols missing from Be Vietnam Pro (`♪` `U+266A`, `♫` `U+266B`, `☆` `U+2606`, `♥` `U+2665`, `✦` `U+2726`)
 */
fun isSecondaryScriptChar(ch: Char): Boolean {
    val code = ch.code
    return code in 0x3000..0x303F || // CJK Symbols & Punctuation (includes U+3005..3007)
        code in 0x3040..0x30FF ||    // Hiragana & Katakana
        code in 0x3400..0x4DBF ||    // CJK Unified Ideographs Extension A
        code in 0x4E00..0x9FFF ||    // CJK Unified Ideographs
        code in 0xFF00..0xFFEF ||    // Halfwidth & Fullwidth Forms
        code in 0x0400..0x04FF ||    // Cyrillic
        code == 0x266A ||            // ♪
        code == 0x266B ||            // ♫
        code == 0x2606 ||            // ☆
        code == 0x2665 ||            // ♥
        code == 0x2726               // ✦
}

private fun isSecondaryBridgeChar(ch: Char): Boolean =
    ch == ' ' ||
        ch == '~' ||
        ch == '-' ||
        ch == '\'' ||
        ch == '!' ||
        ch == '?' ||
        ch == ',' ||
        ch == '.'

/**
 * Splits [text] into maximal contiguous [ScriptRun] segments, keeping ASCII spaces and simple
 * ASCII punctuation strictly sandwiched between two secondary-script characters inside the
 * secondary run so Japanese and Cyrillic phrases never suffer mid-phrase line-height jitter.
 */
fun segmentScriptRuns(text: String): List<ScriptRun> {
    if (text.isEmpty()) return emptyList()

    val n = text.length
    val isSecondary = BooleanArray(n) { idx -> isSecondaryScriptChar(text[idx]) }

    var i = 0
    while (i < n) {
        if (!isSecondary[i] && isSecondaryBridgeChar(text[i])) {
            val start = i
            while (i < n && !isSecondary[i] && isSecondaryBridgeChar(text[i])) {
                i++
            }
            val precededBySecondary = start > 0 && isSecondary[start - 1]
            val followedBySecondary = i < n && isSecondary[i]
            if (precededBySecondary && followedBySecondary) {
                for (j in start until i) {
                    isSecondary[j] = true
                }
            }
        } else {
            i++
        }
    }

    val runs = ArrayList<ScriptRun>(4)
    var runStart = 0
    var currentSecondary = isSecondary[0]
    for (idx in 1 until n) {
        if (isSecondary[idx] != currentSecondary) {
            runs.add(ScriptRun(text.substring(runStart, idx), currentSecondary))
            runStart = idx
            currentSecondary = isSecondary[idx]
        }
    }
    runs.add(ScriptRun(text.substring(runStart, n), currentSecondary))
    return runs
}

/**
 * Builds an [AnnotatedString] assigning [jpFont] exclusively to secondary-script runs and
 * [latinFont] to all remaining runs, with a fast-path when [text] is empty, single-script,
 * or [latinFont] equals [jpFont].
 */
fun buildMinkoiScriptText(
    text: String,
    latinFont: FontFamily,
    jpFont: FontFamily,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")
    if (latinFont == jpFont) {
        return AnnotatedString(
            text = text,
            spanStyles = listOf(
                AnnotatedString.Range(
                    item = SpanStyle(fontFamily = latinFont),
                    start = 0,
                    end = text.length,
                ),
            ),
        )
    }

    val runs = segmentScriptRuns(text)
    if (runs.size == 1) {
        val font = if (runs[0].isSecondaryScript) jpFont else latinFont
        return AnnotatedString(
            text = text,
            spanStyles = listOf(
                AnnotatedString.Range(
                    item = SpanStyle(fontFamily = font),
                    start = 0,
                    end = text.length,
                ),
            ),
        )
    }

    val spans = ArrayList<AnnotatedString.Range<SpanStyle>>(runs.size)
    val latinSpan = SpanStyle(fontFamily = latinFont)
    val jpSpan = SpanStyle(fontFamily = jpFont)
    var cursor = 0
    for (run in runs) {
        val end = cursor + run.text.length
        spans.add(
            AnnotatedString.Range(
                item = if (run.isSecondaryScript) jpSpan else latinSpan,
                start = cursor,
                end = end,
            ),
        )
        cursor = end
    }
    return AnnotatedString(text = text, spanStyles = spans)
}

/**
 * Pure leaf composable that remembers [buildMinkoiScriptText] and delegates to Miuix [Text]
 * without depending on `coui`, `liquid`, or `ui.shared` packages.
 */
@Composable
fun ScriptText(
    text: String,
    latinFont: FontFamily,
    jpFont: FontFamily,
    color: Color,
    fontSize: TextUnit,
    fontWeight: FontWeight? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    lineHeight: TextUnit = TextUnit.Unspecified,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    softWrap: Boolean = true,
    overflow: TextOverflow = TextOverflow.Clip,
    modifier: Modifier = Modifier,
) {
    val styledText = remember(text, latinFont, jpFont) {
        buildMinkoiScriptText(text = text, latinFont = latinFont, jpFont = jpFont)
    }
    Text(
        text = styledText,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = latinFont,
        letterSpacing = letterSpacing,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
    )
}
