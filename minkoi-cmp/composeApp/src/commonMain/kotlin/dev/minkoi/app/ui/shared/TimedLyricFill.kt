package dev.minkoi.app.ui.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import dev.minkoi.app.data.LyricLine
import top.yukonga.miuix.kmp.basic.Text

internal data class TimedRange(val start: Long, val end: Long, val characters: IntRange) {
    fun progressAt(now: Long): Float {
        if (now < start) return 0f
        if (end <= start || now >= end) return 1f
        return (now - start).toFloat() / (end - start)
    }
}

private data class MeasuredRange(val time: TimedRange, val boxes: List<Rect>, val width: Float)

internal fun mapTimedRanges(text: String, line: LyricLine): List<TimedRange> {
    var offset = 0
    return line.tokens.mapIndexedNotNull { index, token ->
        if (token.text.isBlank()) return@mapIndexedNotNull null
        val startChar = text.indexOf(token.text, startIndex = offset)
        // Tokenization can describe a different lyric layer. Don't sweep unrelated text.
        if (startChar < 0) return emptyList()
        offset = startChar + token.text.length
        val start = token.startMs ?: return@mapIndexedNotNull null
        val end = token.endMs ?: line.tokens.getOrNull(index + 1)?.startMs ?: line.endMs ?: start
        TimedRange(start, end.coerceAtLeast(start), startChar until offset)
    }
}

private fun TimedRange.measure(layout: TextLayoutResult): MeasuredRange {
    val boxes = characters.groupBy { layout.getLineForOffset(it) }.values.mapNotNull { offsets ->
        val glyphs = offsets.map(layout::getBoundingBox)
        val rect = Rect(
            left = glyphs.minOf { it.left },
            top = glyphs.minOf { it.top },
            right = glyphs.maxOf { it.right },
            bottom = glyphs.maxOf { it.bottom },
        )
        rect.takeIf { it.width > 0f }
    }
    return MeasuredRange(this, boxes, boxes.sumOf { it.width.toDouble() }.toFloat())
}

/** Reuses paragraph layouts and moves only the painted sung region as the playhead advances. */
@Composable
internal fun TimedLyricFill(
    text: String,
    line: LyricLine,
    style: TextStyle,
    unsung: Color,
    nowMs: () -> Long,
    modifier: Modifier = Modifier,
    sungBrush: Brush? = null,
) {
    val ranges = remember(text, line) { mapTimedRanges(text, line) }
    val sungStyle = if (sungBrush != null) style.copy(brush = sungBrush) else style
    if (ranges.isEmpty()) {
        Text(text = text, style = sungStyle, modifier = modifier)
        return
    }

    val measured = remember(ranges) { mutableStateOf(emptyList<MeasuredRange>()) }
    val clip = remember { Path() }
    Box(modifier) {
        Text(text = text, style = style.copy(color = unsung))
        Text(
            text = text,
            style = sungStyle,
            onTextLayout = { layout -> measured.value = ranges.map { it.measure(layout) } },
            modifier = Modifier
                .clearAndSetSemantics {}
                .drawWithContent {
                    val now = nowMs()
                    clip.reset()
                    for (range in measured.value) {
                        var remaining = range.width * range.time.progressAt(now)
                        for (box in range.boxes) {
                            if (remaining <= 0f) break
                            val paintedRight = box.left + remaining.coerceAtMost(box.width)
                            clip.addRect(Rect(box.left, box.top, paintedRight, box.bottom))
                            remaining -= box.width
                        }
                    }
                    if (!clip.isEmpty) clipPath(clip) { this@drawWithContent.drawContent() }
                },
        )
    }
}
