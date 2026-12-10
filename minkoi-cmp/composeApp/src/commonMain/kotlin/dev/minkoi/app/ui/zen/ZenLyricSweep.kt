package dev.minkoi.app.ui.zen

import androidx.compose.runtime.Immutable
import dev.minkoi.app.data.LyricsSyncLevel

/**
 * Borderless fallback ink copy shown when a track has no renderable synced lyric line.
 *
 * Every branch returns NON-BLANK Vietnamese copy so Zen Mode never renders an empty stage
 * (`Instrumental` / `Plain` / `Unavailable` / empty-layer docs).
 */
@Immutable
data class ZenFallbackCopy(
    val title: String,
    val subtitle: String,
)

fun zenFallbackCopyFor(
    syncLevel: LyricsSyncLevel?,
    hasLines: Boolean,
    isInstrumental: Boolean = false,
): ZenFallbackCopy {
    if (isInstrumental || syncLevel == LyricsSyncLevel.Instrumental) {
        return ZenFallbackCopy(
            title = "Nhạc không lời",
            subtitle = "Giai điệu đang ngân nga · bản này không có lời",
        )
    }
    return when (syncLevel) {
        LyricsSyncLevel.Plain -> ZenFallbackCopy(
            title = "Lời bài hát chưa có mốc thời gian",
            subtitle = "Bật đồng bộ để lời chạy theo nhạc",
        )
        LyricsSyncLevel.Unavailable, LyricsSyncLevel.Restricted -> ZenFallbackCopy(
            title = "Chưa có lời cho bài này",
            subtitle = "Bạn có thể dán lời hoặc nhập tệp LRC trong trình chỉnh sửa",
        )
        else -> if (hasLines) {
            ZenFallbackCopy(
                title = "♪ ~ ♫",
                subtitle = "Đang chờ câu hát tiếp theo",
            )
        } else {
            ZenFallbackCopy(
                title = "Chưa có lời cho bài này",
                subtitle = "Bạn có thể dán lời hoặc nhập tệp LRC trong trình chỉnh sửa",
            )
        }
    }
}

/**
 * Progress `0..1` of the 60fps word sweep for one lyric line.
 *
 * `Line`-sync tracks render the FULL sung color (`1f`) — the sweep must never fabricate fake
 * sub-word timing. Word/Syllable tracks interpolate linearly across the line's timed span and
 * clamp out-of-range values cleanly.
 */
fun zenWordSweepProgress(
    lineStartMs: Long,
    lineEndMs: Long?,
    currentTimeMs: Long,
    wordSynced: Boolean,
): Float {
    if (!wordSynced) return 1f
    val end = lineEndMs ?: return 0f
    // Inverted span is unusable data: render nothing swept rather than a fake full sweep.
    if (end < lineStartMs) return 0f
    // Zero-length span is already complete.
    if (end == lineStartMs) return 1f
    if (currentTimeMs <= lineStartMs) return 0f
    if (currentTimeMs >= end) return 1f
    return ((currentTimeMs - lineStartMs).toFloat() / (end - lineStartMs).toFloat()).coerceIn(0f, 1f)
}

/**
 * Character window swept at [progress] for a multi-line lyric block.
 *
 * Clamped to `0 until textLength` so empty / whitespace strings never produce an out-of-bounds
 * character offset (which would crash `MultiParagraph.getBoundingBox`).
 */
fun zenSweepCharRange(textLength: Int, progress: Float): IntRange {
    if (textLength <= 0) return IntRange.EMPTY
    if (!progress.isFinite()) return IntRange.EMPTY
    val clamped = progress.coerceIn(0f, 1f)
    if (clamped <= 0f) return IntRange.EMPTY
    val swept = (textLength * clamped).toInt().coerceIn(0, textLength)
    if (swept <= 0) return IntRange.EMPTY
    return 0 until swept
}

/** True when a `Word`/`Syllable` synced document should run the geometric sweep. */
fun isZenWordSynced(syncLevel: LyricsSyncLevel?): Boolean =
    syncLevel == LyricsSyncLevel.Word || syncLevel == LyricsSyncLevel.Syllable

/**
 * Resolves the visible lyric stage kind for the borderless fallback path.
 * `true` => render a synced line, `false` => render [zenFallbackCopyFor] ink text instead.
 */
fun zenShouldRenderSyncedInkLine(
    syncLevel: LyricsSyncLevel?,
    hasLines: Boolean,
    hasActiveLine: Boolean,
    isInstrumental: Boolean,
): Boolean {
    if (isInstrumental) return false
    if (!hasLines || !hasActiveLine) return false
    if (syncLevel == LyricsSyncLevel.Instrumental ||
        syncLevel == LyricsSyncLevel.Plain ||
        syncLevel == LyricsSyncLevel.Unavailable ||
        syncLevel == LyricsSyncLevel.Restricted
    ) {
        return false
    }
    return true
}
