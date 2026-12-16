package dev.minkoi.app.data

import androidx.compose.runtime.Immutable
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class LyricsLayerMode(
    val key: String,
    val label: String,
    val showJp: Boolean,
    val showRomaji: Boolean,
    val showVi: Boolean,
) {
    All("jp,romaji,vi", "Nhật + Romaji + Việt", true, true, true),
    JpVi("jp,vi", "Nhật + Việt", true, false, true),
    JpRomaji("jp,romaji", "Nhật + Romaji", true, true, false),
    JpOnly("jp", "Chỉ Nhật", true, false, false),
    RomajiOnly("romaji", "Chỉ Romaji", false, true, false),
    ViOnly("vi", "Chỉ Việt", false, false, true);

    companion object {
        fun fromKey(key: String?): LyricsLayerMode =
            entries.firstOrNull { it.key == key } ?: All
    }
}

enum class LyricsSyncLevel(val wireName: String) {
    Syllable("syllable"),
    Word("word"),
    Line("line"),
    Plain("plain"),
    Instrumental("instrumental"),
    Unavailable("unavailable"),
    Restricted("restricted");

    companion object {
        fun fromWire(value: String?): LyricsSyncLevel? =
            entries.firstOrNull { it.wireName.equals(value?.trim(), ignoreCase = true) }
    }
}

data class LyricToken(
    val text: String,
    val startMs: Long?,
    val endMs: Long?,
    val isWhitespace: Boolean = false,
)

data class LyricLine(
    val startMs: Long,
    val endMs: Long?,
    val jp: String,
    val romaji: String,
    val vi: String,
    val tokens: List<LyricToken> = emptyList(),
    val isInterlude: Boolean = false,
    val hasExplicitEnd: Boolean = false,
    val endTimingSource: String = "",
)

data class LyricsDocument(
    val trackId: Int,
    val title: String,
    val artist: String,
    val syncLevel: LyricsSyncLevel,
    val source: String,
    val confidence: String,
    val offsetMs: Long = 0L,
    val durationMs: Long? = null,
    val isInstrumental: Boolean = false,
    val isCustomImported: Boolean = false,
    val lines: List<LyricLine> = emptyList(),
    val status: String = if (confidence == "draft") "draft" else "verified",
    val timingStatus: String = "source-unverified",
    val reviewNotes: List<String> = emptyList(),
    val isRepositoryLyrics: Boolean = false,
)

@Immutable
data class LyricsInterludeGap(
    val afterLineIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val durationMs: Long,
)

@Immutable
data class ActiveLyricsInterlude(
    val afterLineIndex: Int,
    val startMs: Long,
    val endMs: Long,
    val progress: Float,
)

sealed interface LyricsPresentationRow {
    @Immutable
    data class LineRow(
        val lineIndex: Int,
        val line: LyricLine,
    ) : LyricsPresentationRow

    @Immutable
    data class InterludeRow(
        val gap: LyricsInterludeGap,
    ) : LyricsPresentationRow
}

data class LyricsDiagnosticsResult(
    val status: String,
    val errors: List<String>,
    val warnings: List<String>,
    val lineCount: Int,
    val timedTokenCount: Int,
    val missingJp: Int,
    val missingRomaji: Int,
    val missingVi: Int,
    val durationCoverage: Float,
    val longGaps: List<LyricsInterludeGap> = emptyList(),
)

enum class ZenBreathingPhase {
    Hidden,
    Visible,
    TailHold,
    BreathingOut,
}

data class ZenBreathingState(
    val lineIndex: Int,
    val phase: ZenBreathingPhase,
    val gapMs: Long,
)

object LyricsEngine {
    const val MIN_OFFSET_SEC: Float = -15f
    const val MAX_OFFSET_SEC: Float = 15f
    const val LONG_INTERLUDE_GAP_MS: Long = 14_000L
    const val ACTIVE_INTERLUDE_MIN_GAP_MS: Long = 6_000L
    const val ZEN_BREATHE_MIN_GAP_MS: Long = 1000L
    const val ZEN_TAIL_HOLD_MS: Long = 240L

    private val JAPANESE_CHAR_RE = Regex("[\\u3040-\\u309F\\u30A0-\\u30FF\\u4E00-\\u9FFF\\u3005\\u3006\\uFF66-\\uFF9F]")
    private val TRANSCRIPT_LINE_RE = Regex("^(\\d+:\\d+:\\d+(?:\\.\\d+)?)\\s*->\\s*(\\d+:\\d+:\\d+(?:\\.\\d+)?):\\s?(.*)$", RegexOption.MULTILINE)
    private val INLINE_TS_RE = Regex("\\((\\d+:\\d{2}(?:\\.\\d+)?)\\)\\s*")
    private val TTML_HINT_RE = Regex("<\\s*(?:tt|tt:tt)\\b|xmlns(?::tt)?\\s*=\\s*[\"']http://www\\.w3\\.org/ns/ttml", RegexOption.IGNORE_CASE)
    private val LRC_TAG_RE = Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?\\]")
    private val ELRC_TAG_RE = Regex("<(\\d{1,3}:\\d{2}(?:[.:]\\d{1,4})?)>")
    private val LRC_META_RE = Regex("^\\[(ti|ar|al|by|re|ve|offset|length)\\s*:\\s*(.*?)\\]$", RegexOption.IGNORE_CASE)
    private val LRC_LINE_RE = Regex("^((?:\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,4})?\\])+)(.*)$")
    private val LRC_SINGLE_TS_RE = Regex("\\[(\\d{1,3}:\\d{2}(?:[.:]\\d{1,4})?)\\]")
    private val SPEAKER_PREFIX_RE = Regex("^(v\\d+|duet|all)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val BG_PREFIX_RE = Regex("^\\[(?:bg|background)\\]\\s*(.*)$", RegexOption.IGNORE_CASE)
    private val CLOCK_TIMECODE_RE = Regex("^(?:(\\d{1,3}):)?(\\d{1,3}):(\\d{1,2})(?:[.:](\\d{1,9}))?$")
    private val MS_TIMECODE_RE = Regex("^\\d+(?:\\.\\d+)?ms$", RegexOption.IGNORE_CASE)
    private val SEC_TIMECODE_RE = Regex("^\\d+(?:\\.\\d+)?s$", RegexOption.IGNORE_CASE)
    private val PLAIN_NUM_RE = Regex("^\\d+(?:\\.\\d+)?$")
    private val WHITESPACE_ONLY_RE = Regex("^\\s+$")
    private val TOKEN_SPLIT_RE = Regex("\\S+|\\s+")
    private val WHITESPACE_COLLAPSE_RE = Regex("\\s+")
    private val XML_NEWLINE_INDENT_RE = Regex("\\r?\\n\\s*")

    fun containsJapanese(text: String): Boolean = JAPANESE_CHAR_RE.containsMatchIn(text)

    fun parseTimecodeToMs(value: String?): Long? {
        if (value == null) return null
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return null
        if (MS_TIMECODE_RE.matches(trimmed)) {
            val num = trimmed.dropLast(2).toDoubleOrNull() ?: return null
            return num.roundToLong().coerceAtLeast(0L)
        }
        if (SEC_TIMECODE_RE.matches(trimmed)) {
            val num = trimmed.dropLast(1).toDoubleOrNull() ?: return null
            return (num * 1000.0).roundToLong().coerceAtLeast(0L)
        }
        val clock = CLOCK_TIMECODE_RE.matchEntire(trimmed)
        if (clock != null) {
            val hours = clock.groupValues[1].takeIf { it.isNotEmpty() }?.toLongOrNull() ?: 0L
            val mins = clock.groupValues[2].toLongOrNull() ?: return null
            val secs = clock.groupValues[3].toLongOrNull() ?: return null
            val frac = clock.groupValues[4]
            val subMs = if (frac.isNotEmpty()) {
                val capped = if (frac.length <= 3) frac else frac.substring(0, 3)
                (("0.$capped").toDoubleOrNull() ?: 0.0) * 1000.0
            } else {
                0.0
            }
            return (((hours * 3600L) + (mins * 60L) + secs) * 1000L + subMs.roundToLong()).coerceAtLeast(0L)
        }
        if (PLAIN_NUM_RE.matches(trimmed)) {
            val sec = trimmed.toDoubleOrNull() ?: return null
            return (sec * 1000.0).roundToLong().coerceAtLeast(0L)
        }
        return null
    }

    fun detectFormat(raw: String): String {
        val trimmed = raw.removePrefix("\uFEFF").trim()
        if (trimmed.isEmpty()) return "plain"
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            val parsed = runCatching { JsonReader(trimmed).readDocument() }.getOrNull()
            if (parsed is List<*> || (parsed is Map<*, *> && parsed["lines"] is List<*>)) {
                return "json"
            }
        }
        if (TRANSCRIPT_LINE_RE.containsMatchIn(trimmed)) return "transcript"
        if (INLINE_TS_RE.containsMatchIn(trimmed)) return "inline"
        if (TTML_HINT_RE.containsMatchIn(trimmed)) return "ttml"
        val hasLrcTs = LRC_TAG_RE.containsMatchIn(trimmed)
        if (hasLrcTs && ELRC_TAG_RE.containsMatchIn(trimmed)) return "elrc"
        if (hasLrcTs) return "lrc"
        return "plain"
    }

    fun parseAuto(raw: String, track: MinkoiTrack, source: String): LyricsDocument {
        val cleaned = raw.removePrefix("\uFEFF")
        return when (detectFormat(cleaned)) {
            "json" -> parseJsonDocument(cleaned, track, sourceOverride = source)
            "ttml" -> parseTtml(cleaned, track, source)
            "elrc", "lrc" -> parseLrc(cleaned, track, source)
            "transcript" -> parseTranscript(cleaned, track, source)
            "inline" -> parseInlineTranscript(cleaned, track, source)
            else -> parsePlainText(cleaned, track, source)
        }
    }

    fun parseRepositoryTrackJson(rawJson: String, track: MinkoiTrack): LyricsDocument {
        val doc = parseJsonDocument(rawJson, track, sourceOverride = null).copy(isRepositoryLyrics = true)
        return applyTrack14PolicyGuard(track, doc)
    }

    fun applyTrack14PolicyGuard(track: MinkoiTrack, doc: LyricsDocument): LyricsDocument {
        val isInstrumentalTrack = track.id == 14 || track.version.equals("instrumental", ignoreCase = true)
        if (!isInstrumentalTrack || doc.isCustomImported) return doc
        val safeSource = if (doc.source == "user-supplied" || doc.source.isBlank()) {
            "minkoi-curated-meta"
        } else {
            doc.source
        }
        return doc.copy(
            syncLevel = LyricsSyncLevel.Instrumental,
            isInstrumental = true,
            source = safeSource,
            lines = emptyList(),
        )
    }

    fun exportLrc(doc: LyricsDocument): String {
        if (doc.lines.isEmpty()) return ""
        val out = ArrayList<String>(doc.lines.size + 4)
        if (doc.title.isNotBlank()) out.add("[ti:${doc.title}]")
        if (doc.artist.isNotBlank()) out.add("[ar:${doc.artist}]")
        if (doc.offsetMs != 0L) out.add("[offset:${doc.offsetMs}]")

        val isTokenSynced = doc.syncLevel == LyricsSyncLevel.Word || doc.syncLevel == LyricsSyncLevel.Syllable
        for (line in doc.lines) {
            val primary = line.jp.ifBlank { line.romaji }
            if (line.startMs < 0L) {
                out.add(primary.ifBlank { line.vi })
                continue
            }
            val head = "[${formatLrcTimestamp(line.startMs)}]"
            if (line.tokens.isNotEmpty() && isTokenSynced) {
                val body = StringBuilder()
                var lastEndMs: Long? = null
                var lastEmittedStartMs: Long? = null
                for (tok in line.tokens) {
                    if (tok.isWhitespace) {
                        body.append(tok.text)
                    } else if (tok.startMs != null) {
                        if (tok.startMs != lastEmittedStartMs) {
                            body.append('<').append(formatLrcTimestamp(tok.startMs)).append('>')
                            lastEmittedStartMs = tok.startMs
                        }
                        body.append(tok.text)
                        if (tok.endMs != null) lastEndMs = tok.endMs
                    } else {
                        body.append(tok.text)
                    }
                }
                if (lastEndMs != null) {
                    body.append('<').append(formatLrcTimestamp(lastEndMs)).append('>')
                }
                out.add("$head$body")
            } else {
                val suffix = if (line.vi.isNotBlank()) " || ${line.vi}" else ""
                out.add("$head$primary$suffix")
            }
        }
        return out.joinToString("\n")
    }

    fun exportJson(doc: LyricsDocument): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"trackId\": ").append(doc.trackId).append(",\n")
        sb.append("  \"title\": ").append(quoteJson(doc.title)).append(",\n")
        sb.append("  \"artist\": ").append(quoteJson(doc.artist)).append(",\n")
        sb.append("  \"syncLevel\": ").append(quoteJson(doc.syncLevel.wireName)).append(",\n")
        sb.append("  \"source\": ").append(quoteJson(doc.source)).append(",\n")
        sb.append("  \"confidence\": ").append(quoteJson(doc.confidence)).append(",\n")
        sb.append("  \"status\": ").append(quoteJson(doc.status)).append(",\n")
        sb.append("  \"timingStatus\": ").append(quoteJson(doc.timingStatus)).append(",\n")
        sb.append("  \"offsetMs\": ").append(doc.offsetMs).append(",\n")
        sb.append("  \"durationMs\": ").append(doc.durationMs?.toString() ?: "null").append(",\n")
        sb.append("  \"isInstrumental\": ").append(doc.isInstrumental).append(",\n")
        sb.append("  \"isCustomImported\": ").append(doc.isCustomImported).append(",\n")
        sb.append("  \"reviewNotes\": [")
        doc.reviewNotes.forEachIndexed { idx, note ->
            if (idx > 0) sb.append(", ")
            sb.append(quoteJson(note))
        }
        sb.append("],\n")
        sb.append("  \"lines\": [")
        if (doc.lines.isNotEmpty()) sb.append('\n')
        doc.lines.forEachIndexed { idx, line ->
            sb.append("    {\n")
            val startJson = if (line.startMs >= 0L) line.startMs.toString() else "null"
            sb.append("      \"startMs\": ").append(startJson).append(",\n")
            sb.append("      \"endMs\": ").append(line.endMs?.toString() ?: "null").append(",\n")
            sb.append("      \"jp\": ").append(quoteJson(line.jp)).append(",\n")
            sb.append("      \"romaji\": ").append(quoteJson(line.romaji)).append(",\n")
            sb.append("      \"vi\": ").append(quoteJson(line.vi)).append(",\n")
            sb.append("      \"isInterlude\": ").append(line.isInterlude).append(",\n")
            sb.append("      \"hasExplicitEnd\": ").append(line.hasExplicitEnd).append(",\n")
            sb.append("      \"endTimingSource\": ").append(quoteJson(line.endTimingSource)).append(",\n")
            sb.append("      \"tokens\": [")
            line.tokens.forEachIndexed { tIdx, tok ->
                if (tIdx > 0) sb.append(", ")
                sb.append("{")
                    .append("\"text\": ").append(quoteJson(tok.text)).append(", ")
                    .append("\"startMs\": ").append(tok.startMs?.toString() ?: "null").append(", ")
                    .append("\"endMs\": ").append(tok.endMs?.toString() ?: "null").append(", ")
                    .append("\"isWhitespace\": ").append(tok.isWhitespace)
                    .append("}")
            }
            sb.append("]\n")
            sb.append("    }")
            if (idx < doc.lines.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append("  ]\n")
        sb.append("}")
        return sb.toString()
    }

    fun analyzeDiagnostics(
        doc: LyricsDocument,
        track: MinkoiTrack,
        audioDurationSec: Double?,
    ): LyricsDiagnosticsResult {
        val warnings = mutableListOf<String>()
        val errors = mutableListOf<String>()
        val longGaps = mutableListOf<LyricsInterludeGap>()

        var timedTokenCount = 0
        var maxTimestampMs = 0L

        val effectiveDurMs: Long? = when {
            audioDurationSec != null && audioDurationSec.isFinite() && audioDurationSec > 0.0 ->
                (audioDurationSec * 1000.0).roundToLong()
            track.durationMs > 0L -> track.durationMs
            else -> doc.durationMs
        }

        val isPlain = doc.syncLevel == LyricsSyncLevel.Plain
        for (i in doc.lines.indices) {
            val line = doc.lines[i]
            if (!isPlain) {
                if (line.endMs != null) {
                    if (line.endMs > maxTimestampMs) maxTimestampMs = line.endMs
                    if (line.startMs >= 0L && line.endMs < line.startMs) {
                        errors += "Dòng #${i + 1}: endMs < startMs"
                    }
                }
                if (line.startMs < 0L) {
                    errors += "Dòng #${i + 1} có timestamp âm (${line.startMs}ms)"
                } else {
                    if (line.startMs > maxTimestampMs) maxTimestampMs = line.startMs
                    if (i > 0 && doc.lines[i - 1].startMs >= 0L && line.startMs < doc.lines[i - 1].startMs) {
                        errors += "Dòng #${i + 1} (${line.startMs}ms) nhỏ hơn dòng trước (${doc.lines[i - 1].startMs}ms)"
                    }
                    if (i > 0) {
                        val prev = doc.lines[i - 1]
                        if (prev.startMs >= 0L && !prev.isInterlude && !line.isInterlude) {
                            val prevEnd = prev.endMs
                            val gapStart = if (prevEnd != null && prevEnd > 0L && prevEnd >= prev.startMs) {
                                prevEnd
                            } else {
                                prev.startMs
                            }
                            val gapEnd = line.startMs
                            val durationMs = gapEnd - gapStart
                            if (durationMs >= LONG_INTERLUDE_GAP_MS) {
                                longGaps += LyricsInterludeGap(
                                    afterLineIndex = i - 1,
                                    startMs = gapStart,
                                    endMs = gapEnd,
                                    durationMs = durationMs,
                                )
                            }
                        }
                    }
                }
            }

            var prevTokStart = -1L
            for (tok in line.tokens) {
                if (tok.isWhitespace) continue
                val tStart = tok.startMs ?: continue
                timedTokenCount++
                if (tStart > maxTimestampMs) maxTimestampMs = tStart
                if (prevTokStart >= 0L && tStart < prevTokStart) {
                    warnings += "Token \"${tok.text}\" ở dòng #${i + 1} có timestamp không đơn điệu"
                }
                val tEnd = tok.endMs
                if (tEnd != null) {
                    if (tEnd < tStart) {
                        errors += "Token \"${tok.text}\" ở dòng #${i + 1} có endMs < startMs"
                    }
                    if (tEnd > maxTimestampMs) maxTimestampMs = tEnd
                }
                prevTokStart = tStart
            }
        }

        if (effectiveDurMs != null && effectiveDurMs > 0L && maxTimestampMs > effectiveDurMs + 5000L) {
            warnings += "Lyrics kết thúc muộn hơn độ dài audio (${(maxTimestampMs / 1000.0).roundToLong()}s > ${(effectiveDurMs / 1000.0).roundToLong()}s)"
        }

        when (doc.syncLevel) {
            LyricsSyncLevel.Unavailable -> warnings += "Chưa có nguồn lyrics hợp lệ cho bài hát này"
            LyricsSyncLevel.Restricted -> warnings += "Nguồn phát bị giới hạn quyền đồng bộ karaoke"
            LyricsSyncLevel.Line -> warnings += "Chỉ có timing theo dòng (line-level) — chưa có word/syllable timing gốc"
            else -> Unit
        }

        val missingJp = doc.lines.count { !it.isInterlude && it.jp.isBlank() }
        val missingRomaji = doc.lines.count { !it.isInterlude && it.romaji.isBlank() }
        val missingVi = doc.lines.count { !it.isInterlude && it.vi.isBlank() }

        if (doc.status == "draft") {
            warnings += "Bản nháp: văn bản/phiên âm/bản dịch và thời gian chưa được kiểm chứng bằng nghe đối chiếu."
        }
        warnings.addAll(doc.reviewNotes)
        if (missingJp > 0 || missingRomaji > 0 || missingVi > 0) {
            warnings += "Tầng còn thiếu: Nhật $missingJp, Romaji $missingRomaji, Việt $missingVi"
        }

        val durationCoverage = if (effectiveDurMs != null && effectiveDurMs > 0L && maxTimestampMs > 0L) {
            val pct = ((maxTimestampMs.toDouble() / effectiveDurMs.toDouble()) * 100.0).roundToInt() / 100f
            pct.coerceIn(0f, 1f)
        } else {
            0f
        }

        val status = when {
            errors.isNotEmpty() -> "error"
            warnings.isNotEmpty() -> "warning"
            else -> "ok"
        }

        return LyricsDiagnosticsResult(
            status = status,
            errors = errors,
            warnings = warnings,
            lineCount = doc.lines.size,
            timedTokenCount = timedTokenCount,
            missingJp = missingJp,
            missingRomaji = missingRomaji,
            missingVi = missingVi,
            durationCoverage = durationCoverage,
            longGaps = longGaps,
        )
    }

    fun findActiveLineIndex(lines: List<LyricLine>, timeMs: Long): Int {
        if (lines.isEmpty() || timeMs < 0L) return -1
        if (lines[0].startMs < 0L || timeMs < lines[0].startMs) return -1

        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val lineStart = lines[mid].startMs
            if (lineStart < 0L) return -1
            if (lineStart <= timeMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }

        if (ans >= 0) {
            val active = lines[ans]
            val next = lines.getOrNull(ans + 1)
            val gapEnd = active.endMs
            if (gapEnd != null && timeMs > gapEnd + 500L && (next == null || (next.startMs >= 0L && next.startMs > timeMs))) {
                return -1
            }
        }
        return ans
    }

    fun peekLineAt(
        doc: LyricsDocument?,
        previewSec: Double,
        userOffsetSec: Float,
        layerMode: LyricsLayerMode,
    ): String? {
        if (doc == null || !previewSec.isFinite() || doc.isInstrumental) return null
        if (doc.syncLevel == LyricsSyncLevel.Plain ||
            doc.syncLevel == LyricsSyncLevel.Unavailable ||
            doc.syncLevel == LyricsSyncLevel.Restricted ||
            doc.syncLevel == LyricsSyncLevel.Instrumental
        ) {
            return null
        }
        val lines = doc.lines
        if (lines.isEmpty() || lines[0].startMs < 0L) return null

        val userOffMs = (userOffsetSec.toDouble() * 1000.0).roundToLong()
        val effectiveMs = maxOf(0L, (previewSec * 1000.0).roundToLong() + doc.offsetMs + userOffMs)
        val idx = computeZenBreathing(doc, effectiveMs).lineIndex
        if (idx !in lines.indices) return null

        val line = lines[idx]
        val enabled = buildList {
            if (layerMode.showJp) add("jp")
            if (layerMode.showRomaji) add("romaji")
            if (layerMode.showVi) add("vi")
        }
        val pref = if ("jp" in enabled) enabled else enabled + "jp"
        var raw = ""
        for (layer in pref) {
            raw = when (layer) {
                "jp" -> line.jp.trim()
                "romaji" -> line.romaji.trim()
                "vi" -> line.vi.trim()
                else -> ""
            }
            if (raw.isNotEmpty()) break
        }
        if (raw.isEmpty()) {
            raw = line.jp.trim().ifEmpty { line.romaji.trim() }.ifEmpty { line.vi.trim() }
        }
        return raw.takeIf { it.isNotEmpty() }?.replace(WHITESPACE_COLLAPSE_RE, " ")
    }

    fun computeZenBreathing(
        doc: LyricsDocument?,
        currentTimeMs: Long,
        estimateLongGaps: Boolean = doc?.isRepositoryLyrics == true && !doc.isCustomImported,
    ): ZenBreathingState {
        if (doc == null || doc.isInstrumental) {
            return ZenBreathingState(-1, ZenBreathingPhase.Hidden, 0L)
        }
        if (doc.syncLevel == LyricsSyncLevel.Instrumental ||
            doc.syncLevel == LyricsSyncLevel.Unavailable ||
            doc.syncLevel == LyricsSyncLevel.Restricted ||
            doc.syncLevel == LyricsSyncLevel.Plain
        ) {
            return ZenBreathingState(-1, ZenBreathingPhase.Hidden, 0L)
        }
        val lines = doc.lines
        if (lines.isEmpty() || currentTimeMs < 0L || lines[0].startMs < 0L || currentTimeMs < lines[0].startMs ||
            (doc.durationMs != null && doc.durationMs > 0L && currentTimeMs >= doc.durationMs)
        ) {
            return ZenBreathingState(-1, ZenBreathingPhase.Hidden, 0L)
        }

        var lo = 0
        var hi = lines.lastIndex
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val lineStart = lines[mid].startMs
            if (lineStart < 0L) return ZenBreathingState(-1, ZenBreathingPhase.Hidden, 0L)
            if (lineStart <= currentTimeMs) {
                ans = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        if (ans < 0) return ZenBreathingState(-1, ZenBreathingPhase.Hidden, 0L)

        val active = lines[ans]
        val nextStart = lines.getOrNull(ans + 1)?.startMs ?: doc.durationMs
        val bundled = doc.isRepositoryLyrics && !doc.isCustomImported
        val hints = if (bundled) catalogLyricGaps[doc.trackId] else null
        val displayFor = hints?.get(active.startMs)
        val silent = active.isInterlude || displayFor == 0L
        val verifiedEnd = active.verifiedZenVocalEnd()
        val activeEnd = when {
            silent -> active.startMs
            // Some imported "ends" are just the next line's start. Respect
            // independent ends and word timing, even on a reviewed recording.
            estimateLongGaps && displayFor != null && active.tokens.isEmpty() &&
                (verifiedEnd == null || verifiedEnd == nextStart) -> active.startMs + displayFor
            verifiedEnd != null -> verifiedEnd
            estimateLongGaps && !bundled -> active.estimatedZenVocalEnd(nextStart)
            else -> null
        }
        if (activeEnd == null || (!silent && currentTimeMs <= activeEnd)) {
            return ZenBreathingState(ans, ZenBreathingPhase.Visible, 0L)
        }

        // Overlapping vocals can outlast the most recently started cue. Use
        // the last audible line for both display and the final tail hold.
        var lastVocalIndex = if (silent) -1 else ans
        var vocalsEnd: Long = activeEnd
        for (i in ans - 1 downTo 0) {
            val other = lines[i]
            if (other.isInterlude || hints?.get(other.startMs) == 0L) continue
            val otherEnd = other.verifiedZenVocalEnd() ?: continue
            if (currentTimeMs <= otherEnd && otherEnd > active.startMs) {
                return ZenBreathingState(i, ZenBreathingPhase.Visible, 0L)
            }
            if (otherEnd > vocalsEnd) {
                vocalsEnd = otherEnd
                lastVocalIndex = i
            }
        }

        val next = lines.getOrNull(ans + 1)
        val gapMs = when {
            next != null -> {
                next.startMs - vocalsEnd
            }
            doc.durationMs != null && doc.durationMs > vocalsEnd -> doc.durationMs - vocalsEnd
            else -> Long.MAX_VALUE
        }

        // An explicit instrumental cue is authoritative even for start-only
        // files. Do not try to display its label as if it were sung text.
        if (lastVocalIndex < 0) return ZenBreathingState(-1, ZenBreathingPhase.BreathingOut, gapMs)
        if (next != null && gapMs < ZEN_BREATHE_MIN_GAP_MS) {
            return ZenBreathingState(lastVocalIndex, ZenBreathingPhase.Visible, gapMs)
        }

        val pastEndMs = currentTimeMs - vocalsEnd
        if (pastEndMs < ZEN_TAIL_HOLD_MS) {
            return ZenBreathingState(lastVocalIndex, ZenBreathingPhase.TailHold, gapMs)
        }
        return ZenBreathingState(-1, ZenBreathingPhase.BreathingOut, gapMs)
    }

    private fun LyricLine.verifiedZenVocalEnd(): Long? {
        val lineEnd = endMs ?: return null
        if (!hasExplicitEnd || startMs < 0L || lineEnd <= startMs ||
            endTimingSource == "estimated" || endTimingSource == "next-line-boundary"
        ) return null

        var end = lineEnd
        for (token in tokens) {
            if (token.isWhitespace || token.text.isBlank()) continue
            val tokenStart = token.startMs ?: continue
            val tokenEnd = token.endMs
            if (tokenStart >= lineEnd && (tokenEnd == null || tokenEnd <= tokenStart)) return null
            if (tokenEnd != null && tokenEnd > tokenStart) end = maxOf(end, tokenEnd)
        }
        return end
    }

    private fun LyricLine.estimatedZenVocalEnd(nextStart: Long?): Long? {
        if (nextStart == null || hasExplicitEnd || tokens.isNotEmpty() || nextStart - startMs < 7_500L) return null
        // This opt-in timing is display-only. Leave more room for a long phrase,
        // and don't flash the text off just before the next line.
        val displayMs = if (jp.isNotBlank()) {
            jp.count { it.isLetterOrDigit() } * 320L + 1_500L
        } else {
            val text = romaji.ifBlank { vi }
            text.count { it.isLetterOrDigit() } * 150L + 1_500L
        }
        val estimatedEnd = startMs + displayMs.coerceAtLeast(5_000L)
        return estimatedEnd.takeIf { nextStart - it >= 2_000L }
    }

    fun computeTapToSyncOffsetSec(
        lineStartMs: Long,
        audioCurrentSec: Double,
        docOffsetMs: Long,
    ): Float {
        val curAudioMs = if (audioCurrentSec.isFinite()) {
            (audioCurrentSec * 1000.0).let { if (it.isFinite()) it else 0.0 }
        } else {
            0.0
        }
        val diffSec = (lineStartMs.toDouble() - curAudioMs - docOffsetMs.toDouble()) / 1000.0
        return if (diffSec.isFinite()) {
            diffSec.toFloat().coerceIn(MIN_OFFSET_SEC, MAX_OFFSET_SEC)
        } else {
            0f
        }
    }

    /**
     * Matches legacy `js/lyrics/sync-engine.js:233-249`:
     * when no lyric line is active (`activeLineIndex == -1`), checks whether `currentTimeMs`
     * falls strictly inside an adjacent interlude gap of at least `6_000L` ms.
     */
    fun findActiveInterlude(doc: LyricsDocument?, currentTimeMs: Long): ActiveLyricsInterlude? {
        if (doc == null || doc.isInstrumental || currentTimeMs < 0L) return null
        if (doc.syncLevel == LyricsSyncLevel.Plain ||
            doc.syncLevel == LyricsSyncLevel.Instrumental ||
            doc.syncLevel == LyricsSyncLevel.Unavailable ||
            doc.syncLevel == LyricsSyncLevel.Restricted
        ) {
            return null
        }
        val lines = doc.lines
        if (lines.size < 2 || lines[0].startMs < 0L) return null
        if (findActiveLineIndex(lines, currentTimeMs) != -1) return null

        for (i in 0 until lines.lastIndex) {
            val cur = lines[i]
            val nxt = lines[i + 1]
            if (cur.startMs < 0L || nxt.startMs < 0L) continue
            val curEnd = cur.endMs
            val gapStart = if (curEnd != null && curEnd > 0L && curEnd >= cur.startMs) {
                curEnd
            } else {
                cur.startMs
            }
            val gapEnd = nxt.startMs
            val durationMs = gapEnd - gapStart
            if (durationMs >= ACTIVE_INTERLUDE_MIN_GAP_MS && currentTimeMs > gapStart && currentTimeMs < gapEnd) {
                val progress = ((currentTimeMs - gapStart).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                return ActiveLyricsInterlude(
                    afterLineIndex = i,
                    startMs = gapStart,
                    endMs = gapEnd,
                    progress = progress,
                )
            }
        }
        return null
    }

    /**
     * Builds UI-only presentation rows by interleaving `InterludeRow` entries immediately after
     * their corresponding `LineRow(afterLineIndex)` without mutating `doc.lines`.
     */
    fun buildPresentationRows(
        doc: LyricsDocument,
        longGaps: List<LyricsInterludeGap>,
    ): List<LyricsPresentationRow> {
        if (doc.lines.isEmpty()) return emptyList()
        val gapsByAfterIndex = if (longGaps.isEmpty()) {
            emptyMap()
        } else {
            longGaps.associateBy { it.afterLineIndex }
        }
        val rows = ArrayList<LyricsPresentationRow>(doc.lines.size + longGaps.size)
        for (idx in doc.lines.indices) {
            rows += LyricsPresentationRow.LineRow(lineIndex = idx, line = doc.lines[idx])
            gapsByAfterIndex[idx]?.let { gap ->
                rows += LyricsPresentationRow.InterludeRow(gap = gap)
            }
        }
        return rows
    }

    fun lineIndexToPresentationRow(
        rows: List<LyricsPresentationRow>,
        activeLineIndex: Int,
    ): Int {
        if (activeLineIndex < 0) return -1
        for (i in rows.indices) {
            val row = rows[i]
            if (row is LyricsPresentationRow.LineRow && row.lineIndex == activeLineIndex) {
                return i
            }
        }
        return -1
    }

    fun findOverlappingLineIndices(
        doc: LyricsDocument?,
        currentTimeMs: Long,
        activeLineIndex: Int,
    ): Set<Int> {
        if (doc == null || doc.isInstrumental || currentTimeMs < 0L) return emptySet()
        if (doc.syncLevel == LyricsSyncLevel.Plain ||
            doc.syncLevel == LyricsSyncLevel.Instrumental ||
            doc.syncLevel == LyricsSyncLevel.Unavailable ||
            doc.syncLevel == LyricsSyncLevel.Restricted
        ) {
            return emptySet()
        }
        val lines = doc.lines
        if (lines.isEmpty()) return emptySet()
        val result = LinkedHashSet<Int>()
        for (idx in lines.indices) {
            if (idx == activeLineIndex) continue
            val line = lines[idx]
            val endMs = line.endMs ?: continue
            if (line.startMs >= 0L && endMs > line.startMs && currentTimeMs in line.startMs..endMs) {
                result += idx
            }
        }
        return result
    }

    fun exportExtensionFor(doc: LyricsDocument): String =
        if (doc.syncLevel == LyricsSyncLevel.Word || doc.syncLevel == LyricsSyncLevel.Syllable) {
            "elrc"
        } else {
            "lrc"
        }

    fun legacyV2TrackKey(track: MinkoiTrack): String =
        "v2::${track.id}::${track.version}::${track.filePath}"

    /**
     * Parses legacy 5.5 `minkoi_lyrics_offsets_v2` JSON map (`js/lyrics/cache.js:108-117`),
     * preferring the composite `v2::id::version::filePath` key before falling back to `track.id`.
     */
    fun parseLegacyV2Offset(rawJson: String?, track: MinkoiTrack): Float? {
        if (rawJson.isNullOrBlank()) return null
        val root = runCatching {
            JsonReader(rawJson.removePrefix("\uFEFF")).readDocument()
        }.getOrNull() as? Map<*, *> ?: return null
        val compositeKey = legacyV2TrackKey(track)
        val rawValue = if (root.containsKey(compositeKey)) {
            root[compositeKey]
        } else {
            root[track.id.toString()]
        } ?: return null
        val numeric = when (rawValue) {
            is Number -> rawValue.toDouble()
            is String -> rawValue.trim().toDoubleOrNull()
            else -> null
        } ?: return null
        if (!numeric.isFinite()) return null
        return numeric.toFloat().coerceIn(MIN_OFFSET_SEC, MAX_OFFSET_SEC)
    }

    /**
     * Parses legacy 5.5 `minkoi_lyrics_custom_v2` JSON map (`js/lyrics/cache.js:131-155`),
     * preferring the composite `v2::id::version::filePath` key before falling back to `track.id`.
     * Extracts non-blank `rawText` from stored objects or raw strings; never throws on malformed JSON.
     */
    fun parseLegacyV2Custom(rawJson: String?, track: MinkoiTrack): String? {
        if (rawJson.isNullOrBlank()) return null
        val root = runCatching {
            JsonReader(rawJson.removePrefix("\uFEFF")).readDocument()
        }.getOrNull() as? Map<*, *> ?: return null
        val compositeKey = legacyV2TrackKey(track)
        val entry = if (root.containsKey(compositeKey)) {
            root[compositeKey]
        } else {
            root[track.id.toString()]
        } ?: return null
        val extracted = when (entry) {
            is String -> entry
            is Map<*, *> -> entry["rawText"] as? String
            else -> null
        }
        return extracted?.takeIf { it.isNotBlank() }
    }

    // ------------------------------------------------------------------
    // Format Parsers & Normalization
    // ------------------------------------------------------------------

    private fun parseLrc(rawText: String, track: MinkoiTrack, source: String): LyricsDocument {
        var title = track.name
        var artist = track.artist
        var durationMs: Long? = track.durationMs
        var offsetMs = 0L
        var hasInlineWordTags = false

        val rawEntries = mutableListOf<RawLine>()
        for (rawLine in rawText.split(Regex("\\r?\\n"))) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue

            val metaMatch = LRC_META_RE.matchEntire(line)
            if (metaMatch != null) {
                val tag = metaMatch.groupValues[1].lowercase()
                val value = metaMatch.groupValues[2].trim()
                when (tag) {
                    "ti" -> if (value.isNotEmpty()) title = value
                    "ar" -> if (value.isNotEmpty()) artist = value
                    "offset" -> value.toLongOrNull()?.let { offsetMs = it }
                    "length" -> parseTimecodeToMs(value)?.let { durationMs = it }
                }
                continue
            }

            val lineMatch = LRC_LINE_RE.matchEntire(line) ?: continue
            val tsBlock = lineMatch.groupValues[1]
            val bodyRaw = lineMatch.groupValues[2]
            val timestamps = LRC_SINGLE_TS_RE.findAll(tsBlock)
                .mapNotNull { parseTimecodeToMs(it.groupValues[1]) }
                .toList()
            if (timestamps.isEmpty()) continue

            for (startMs in timestamps) {
                var body = bodyRaw.trim()
                body = stripSpeakerMarkers(body)

                var primaryBody = body
                var translation = ""
                val sepIdx = body.indexOf(" || ")
                if (sepIdx >= 0) {
                    primaryBody = body.substring(0, sepIdx).trim()
                    translation = body.substring(sepIdx + 4).trim()
                }

                val elrc = parseInlineElrcTokens(primaryBody, startMs)
                if (elrc != null) {
                    hasInlineWordTags = true
                    val combinedText = elrc.tokens.joinToString(separator = "") { it.text }
                    rawEntries += RawLine(
                        startMs = startMs,
                        endMs = elrc.explicitEndMs,
                        text = combinedText,
                        jp = if (containsJapanese(combinedText)) combinedText else "",
                        romaji = if (!containsJapanese(combinedText)) combinedText else "",
                        vi = translation,
                        tokens = elrc.tokens,
                        endTimingSource = if (elrc.explicitEndMs != null) "explicit" else "",
                    )
                } else if (primaryBody.isNotEmpty()) {
                    rawEntries += RawLine(
                        startMs = startMs,
                        endMs = null,
                        text = primaryBody,
                        jp = if (containsJapanese(primaryBody)) primaryBody else "",
                        romaji = if (!containsJapanese(primaryBody)) primaryBody else "",
                        vi = translation,
                    )
                }
            }
        }

        val syncLevel = if (hasInlineWordTags) LyricsSyncLevel.Word else LyricsSyncLevel.Line
        val confidence = if (hasInlineWordTags) "explicit-elrc" else "explicit-lrc"
        return buildNormalizedDocument(
            track = track,
            title = title,
            artist = artist,
            source = source.ifBlank { if (hasInlineWordTags) "elrc-import" else "lrc-import" },
            confidence = confidence,
            requestedSyncLevel = syncLevel,
            offsetMs = offsetMs,
            durationMs = durationMs,
            isInstrumental = false,
            isCustomImported = source.startsWith("custom-"),
            rawLines = rawEntries,
            status = "verified",
            timingStatus = "source-unverified",
            reviewNotes = emptyList(),
        )
    }

    private data class ElrcParseResult(
        val tokens: List<LyricToken>,
        val explicitEndMs: Long?,
    )

    private fun parseInlineElrcTokens(bodyText: String, lineStartMs: Long): ElrcParseResult? {
        val matches = ELRC_TAG_RE.findAll(bodyText).mapNotNull { m ->
            val ms = parseTimecodeToMs(m.groupValues[1]) ?: return@mapNotNull null
            Triple(m.range.first, m.range.last + 1, ms)
        }.toList()
        if (matches.isEmpty()) return null

        val tokens = mutableListOf<LyricToken>()
        if (matches[0].first > 0) {
            val lead = bodyText.substring(0, matches[0].first)
            appendTimedSliceTokens(tokens, lead, lineStartMs, matches[0].third)
        }

        var explicitEndMs: Long? = null
        for (i in matches.indices) {
            val cur = matches[i]
            val next = matches.getOrNull(i + 1)
            val sliceEnd = next?.first ?: bodyText.length
            val textSlice = bodyText.substring(cur.second, sliceEnd)

            if (textSlice.isEmpty()) {
                if (next == null && tokens.isNotEmpty()) {
                    explicitEndMs = cur.third
                    for (j in tokens.lastIndex downTo 0) {
                        if (!tokens[j].isWhitespace) {
                            tokens[j] = tokens[j].copy(endMs = cur.third)
                            break
                        }
                    }
                }
                continue
            }

            appendTimedSliceTokens(tokens, textSlice, cur.third, next?.third)
        }

        if (tokens.none { !it.isWhitespace && it.startMs != null }) return null
        return ElrcParseResult(tokens = tokens, explicitEndMs = explicitEndMs)
    }

    private fun appendTimedSliceTokens(
        tokens: MutableList<LyricToken>,
        slice: String,
        startMs: Long,
        endMs: Long?,
    ) {
        if (slice.isEmpty()) return
        val parts = TOKEN_SPLIT_RE.findAll(slice).map { it.value }.toList().ifEmpty { listOf(slice) }
        for (part in parts) {
            if (WHITESPACE_ONLY_RE.matches(part)) {
                tokens += LyricToken(text = part, startMs = null, endMs = null, isWhitespace = true)
            } else {
                tokens += LyricToken(text = part, startMs = startMs, endMs = endMs, isWhitespace = false)
            }
        }
    }

    private fun parseTtml(xmlString: String, track: MinkoiTrack, source: String): LyricsDocument {
        val root = XmlElementParser(xmlString).parseRoot()
            ?: return parsePlainText(xmlString, track, source)

        val timingMode = root.attrLocal("timing")?.lowercase().orEmpty()
        val title = root.findFirstDescendant("title")?.textContent()?.trim()?.takeIf { it.isNotEmpty() } ?: track.name
        val pNodes = root.collectParagraphs()

        val rawLines = mutableListOf<RawLine>()
        var syllableCount = 0
        var timedWordCount = 0

        for ((pEl, divBeginMs) in pNodes) {
            val collected = collectTtmlParagraph(pEl, divBeginMs)
            val mainTimed = collected.tokens.filter { !it.isWhitespace && it.startMs != null }
            val leadText = collected.tokens.joinToString(separator = "") { it.text }.trim()

            if (mainTimed.isNotEmpty()) {
                timedWordCount += mainTimed.size
                if (timingMode == "syllable") {
                    syllableCount++
                } else {
                    for (k in 1 until collected.tokens.size) {
                        val prev = collected.tokens[k - 1]
                        val cur = collected.tokens[k]
                        if (!cur.isWhitespace && !prev.isWhitespace && cur.startMs != null && prev.startMs != null) {
                            syllableCount++
                            break
                        }
                    }
                }
            }

            if (leadText.isNotEmpty() || mainTimed.isNotEmpty()) {
                rawLines += RawLine(
                    startMs = collected.pStartMs,
                    endMs = collected.pEndMs,
                    text = leadText,
                    jp = if (containsJapanese(leadText)) leadText else "",
                    romaji = if (!containsJapanese(leadText)) leadText else "",
                    vi = collected.inlineTranslation,
                    tokens = if (mainTimed.isNotEmpty()) collected.tokens else emptyList(),
                    endTimingSource = if (collected.pEndMs != null) "explicit" else "",
                )
            }

            val bgTimed = collected.bgTokens.filter { !it.isWhitespace && it.startMs != null }
            val bgText = collected.bgTokens.joinToString(separator = "") { it.text }.trim()
            if (bgText.isNotEmpty()) {
                val bgStart = bgTimed.firstOrNull()?.startMs ?: collected.pStartMs
                val bgEnd = bgTimed.lastOrNull()?.endMs ?: collected.pEndMs
                rawLines += RawLine(
                    startMs = bgStart,
                    endMs = bgEnd,
                    text = bgText,
                    jp = if (containsJapanese(bgText)) bgText else "",
                    romaji = if (!containsJapanese(bgText)) bgText else "",
                    vi = "",
                    tokens = if (bgTimed.isNotEmpty()) collected.bgTokens else emptyList(),
                    endTimingSource = if (bgEnd != null) "explicit" else "",
                )
            }
        }

        val syncLevel = when {
            timedWordCount > 0 -> if (timingMode == "syllable" || syllableCount > 0) LyricsSyncLevel.Syllable else LyricsSyncLevel.Word
            rawLines.any { it.startMs != null } -> LyricsSyncLevel.Line
            else -> LyricsSyncLevel.Plain
        }

        return buildNormalizedDocument(
            track = track,
            title = title,
            artist = track.artist,
            source = source.ifBlank { "ttml-import" },
            confidence = "explicit-ttml",
            requestedSyncLevel = syncLevel,
            offsetMs = 0L,
            durationMs = track.durationMs,
            isInstrumental = false,
            isCustomImported = source.startsWith("custom-"),
            rawLines = rawLines,
            status = "verified",
            timingStatus = "source-unverified",
            reviewNotes = emptyList(),
        )
    }

    private data class CollectedTtmlParagraph(
        val pStartMs: Long?,
        val pEndMs: Long?,
        val tokens: List<LyricToken>,
        val bgTokens: List<LyricToken>,
        val inlineTranslation: String,
    )

    private fun collectTtmlParagraph(pEl: XmlNode.Element, divBeginMs: Long?): CollectedTtmlParagraph {
        val tokens = mutableListOf<LyricToken>()
        val bgTokens = mutableListOf<LyricToken>()
        val inlineTranslation = StringBuilder()

        fun walk(
            node: XmlNode,
            activeBg: Boolean,
            activeStartMs: Long?,
            activeEndMs: Long?,
            explicitToken: Boolean,
        ) {
            when (node) {
                is XmlNode.Text -> {
                    val clean = node.value.replace(XML_NEWLINE_INDENT_RE, "")
                    if (clean.isEmpty()) return
                    val tok = LyricToken(
                        text = clean,
                        startMs = if (explicitToken) activeStartMs else null,
                        endMs = if (explicitToken) activeEndMs else null,
                        isWhitespace = WHITESPACE_ONLY_RE.matches(clean),
                    )
                    if (activeBg) bgTokens += tok else tokens += tok
                }
                is XmlNode.Element -> {
                    val localName = node.localName.lowercase()
                    val role = node.attrLocal("role").orEmpty()
                    if (role == "x-translation") {
                        inlineTranslation.append(node.textContent().trim())
                        return
                    }
                    if (localName == "br") {
                        val tok = LyricToken(" ", null, null, isWhitespace = true)
                        if (activeBg) bgTokens += tok else tokens += tok
                        return
                    }

                    val beginAttr = node.attrLocal("begin")
                    val endAttr = node.attrLocal("end")
                    val durAttr = node.attrLocal("dur")
                    val tokenTimed = explicitToken || (localName == "span" && (beginAttr != null || endAttr != null))

                    val nodeStart = beginAttr?.let(::parseTimecodeToMs) ?: activeStartMs
                    var nodeEnd = endAttr?.let(::parseTimecodeToMs) ?: activeEndMs
                    if (nodeStart != null && nodeEnd == null && durAttr != null) {
                        val durMs = parseTimecodeToMs(durAttr)
                        if (durMs != null) nodeEnd = nodeStart + durMs
                    }

                    val isBgNode = activeBg || role == "x-bg"
                    val hasChildElements = node.children.any { it is XmlNode.Element && it.attrLocal("role") != "x-translation" }
                    if (!hasChildElements && localName == "span") {
                        val text = node.textContent().replace(XML_NEWLINE_INDENT_RE, "")
                        if (text.isNotEmpty()) {
                            val tok = LyricToken(
                                text = text,
                                startMs = if (tokenTimed) nodeStart else null,
                                endMs = if (tokenTimed) nodeEnd else null,
                                isWhitespace = WHITESPACE_ONLY_RE.matches(text),
                            )
                            if (isBgNode) bgTokens += tok else tokens += tok
                        }
                        return
                    }

                    for (child in node.children) {
                        walk(child, isBgNode, nodeStart, nodeEnd, tokenTimed)
                    }
                }
            }
        }

        val pBeginAttr = pEl.attrLocal("begin")
        val pEndAttr = pEl.attrLocal("end")
        val pDurAttr = pEl.attrLocal("dur")
        val pStart = pBeginAttr?.let(::parseTimecodeToMs) ?: divBeginMs
        var pEnd = pEndAttr?.let(::parseTimecodeToMs)
        if (pStart != null && pEnd == null && pDurAttr != null) {
            val durMs = parseTimecodeToMs(pDurAttr)
            if (durMs != null) pEnd = pStart + durMs
        }

        for (child in pEl.children) {
            walk(child, activeBg = false, activeStartMs = pStart, activeEndMs = pEnd, explicitToken = false)
        }
        return CollectedTtmlParagraph(pStart, pEnd, tokens, bgTokens, inlineTranslation.toString())
    }

    private fun parseTranscript(rawText: String, track: MinkoiTrack, source: String): LyricsDocument {
        val rawLines = TRANSCRIPT_LINE_RE.findAll(rawText).map { m ->
            val text = m.groupValues[3].trim()
            RawLine(
                startMs = parseTimecodeToMs(m.groupValues[1]),
                endMs = parseTimecodeToMs(m.groupValues[2]),
                text = text,
                jp = if (containsJapanese(text)) text else "",
                romaji = if (!containsJapanese(text)) text else "",
                vi = "",
                endTimingSource = "explicit",
            )
        }.toList()
        return buildNormalizedDocument(
            track = track,
            title = track.name,
            artist = track.artist,
            source = source.ifBlank { "transcript-import" },
            confidence = "draft",
            requestedSyncLevel = LyricsSyncLevel.Line,
            offsetMs = 0L,
            durationMs = track.durationMs,
            isInstrumental = false,
            isCustomImported = source.startsWith("custom-"),
            rawLines = rawLines,
            status = "draft",
            timingStatus = "source-unverified",
            reviewNotes = emptyList(),
        )
    }

    private fun parseInlineTranscript(rawText: String, track: MinkoiTrack, source: String): LyricsDocument {
        val matches = INLINE_TS_RE.findAll(rawText).toList()
        val rawLines = matches.mapIndexedNotNull { idx, m ->
            val start = parseTimecodeToMs(m.groupValues[1]) ?: return@mapIndexedNotNull null
            val bodyStart = m.range.last + 1
            val bodyEnd = matches.getOrNull(idx + 1)?.range?.first ?: rawText.length
            val text = rawText.substring(bodyStart, bodyEnd).trim()
            if (text.isEmpty()) return@mapIndexedNotNull null
            RawLine(
                startMs = start,
                endMs = null,
                text = text,
                jp = if (containsJapanese(text)) text else "",
                romaji = if (!containsJapanese(text)) text else "",
                vi = "",
            )
        }
        return buildNormalizedDocument(
            track = track,
            title = track.name,
            artist = track.artist,
            source = source.ifBlank { "inline-import" },
            confidence = "draft",
            requestedSyncLevel = LyricsSyncLevel.Line,
            offsetMs = 0L,
            durationMs = track.durationMs,
            isInstrumental = false,
            isCustomImported = source.startsWith("custom-"),
            rawLines = rawLines,
            status = "draft",
            timingStatus = "source-unverified",
            reviewNotes = emptyList(),
        )
    }

    private fun parsePlainText(rawText: String, track: MinkoiTrack, source: String): LyricsDocument {
        val rawLines = rawText.split(Regex("\\r?\\n"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { text ->
                RawLine(
                    startMs = null,
                    endMs = null,
                    text = text,
                    jp = if (containsJapanese(text)) text else "",
                    romaji = if (!containsJapanese(text)) text else "",
                    vi = "",
                )
            }
        return buildNormalizedDocument(
            track = track,
            title = track.name,
            artist = track.artist,
            source = source.ifBlank { "plain-import" },
            confidence = "plain-text",
            requestedSyncLevel = LyricsSyncLevel.Plain,
            offsetMs = 0L,
            durationMs = track.durationMs,
            isInstrumental = false,
            isCustomImported = source.startsWith("custom-"),
            rawLines = rawLines,
            status = "verified",
            timingStatus = "source-unverified",
            reviewNotes = emptyList(),
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseJsonDocument(
        rawJson: String,
        track: MinkoiTrack,
        sourceOverride: String?,
    ): LyricsDocument {
        val rootVal = JsonReader(rawJson).readDocument()
        val obj: Map<String, Any?> = when (rootVal) {
            is List<*> -> mapOf("lines" to rootVal)
            is Map<*, *> -> rootVal as Map<String, Any?>
            else -> throw IllegalArgumentException("Invalid lyrics JSON root")
        }
        val linesRaw = obj["lines"] as? List<*> ?: throw IllegalArgumentException("JSON cần có mảng lines")

        val trackId = (obj["trackId"] as? Number)?.toInt() ?: track.id
        val title = (obj["title"] as? String)?.takeIf { it.isNotBlank() } ?: track.name
        val artist = (obj["artist"] as? String)?.takeIf { it.isNotBlank() } ?: track.artist
        val jsonSource = (obj["source"] as? String).orEmpty()
        val resolvedSource = sourceOverride?.takeIf { it.isNotBlank() } ?: jsonSource.ifBlank { "json-import" }
        val confidence = (obj["confidence"] as? String)?.takeIf { it.isNotBlank() } ?: "draft"
        val status = (obj["status"] as? String)?.takeIf { it.isNotBlank() }
            ?: if (confidence == "draft") "draft" else "verified"
        val timingStatus = (obj["timingStatus"] as? String)?.takeIf { it.isNotBlank() } ?: "source-unverified"
        val offsetMs = (obj["offsetMs"] as? Number)?.toLong() ?: 0L
        val durationMs = (obj["durationMs"] as? Number)?.toLong() ?: track.durationMs
        val isInstrumental = (obj["isInstrumental"] as? Boolean) ?: false
        val isCustomImported = (sourceOverride?.startsWith("custom-") == true) ||
            ((obj["isCustomImported"] as? Boolean) ?: false)
        val requestedSyncLevel = LyricsSyncLevel.fromWire(obj["syncLevel"] as? String)
        val reviewNotes = (obj["reviewNotes"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        val rawLines = linesRaw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val correctedStart = (m["correctedStartMs"] as? Number)?.toLong()
            val correctedEnd = (m["correctedEndMs"] as? Number)?.toLong()
            val startMs = correctedStart
                ?: (m["startMs"] as? Number)?.toLong()
                ?: (m["sourceStartMs"] as? Number)?.toLong()
                ?: (m["time"] as? Number)?.let { (it.toDouble() * 1000.0).roundToLong() }
                ?: parseTimecodeToMs(m["begin"] as? String)
            val hasCorrectedEnd = correctedEnd != null && startMs != null && correctedEnd > startMs
            val endMs = correctedEnd.takeIf { hasCorrectedEnd }
                ?: (m["endMs"] as? Number)?.toLong()
                ?: (m["sourceEndMs"] as? Number)?.toLong()
                ?: (m["endTime"] as? Number)?.let { (it.toDouble() * 1000.0).roundToLong() }
                ?: parseTimecodeToMs(m["end"] as? String)

            val rawTokens = (m["tokens"] as? List<*>)?.mapNotNull { tItem ->
                val tm = tItem as? Map<*, *> ?: return@mapNotNull null
                val tText = tm["text"] as? String ?: return@mapNotNull null
                val tStart = (tm["startMs"] as? Number)?.toLong()
                val tEnd = (tm["endMs"] as? Number)?.toLong()
                val tWs = (tm["isWhitespace"] as? Boolean) ?: WHITESPACE_ONLY_RE.matches(tText)
                LyricToken(text = tText, startMs = tStart, endMs = tEnd, isWhitespace = tWs)
            } ?: emptyList()

            val jpRaw = (m["jp"] as? String).orEmpty()
            val textRaw = (m["text"] as? String).orEmpty()
            val romajiRaw = (m["romaji"] as? String).orEmpty()
            val viRaw = (m["vi"] as? String) ?: (m["translation"] as? String).orEmpty()
            val displayText = when {
                jpRaw.isNotEmpty() -> jpRaw
                textRaw.isNotEmpty() -> textRaw
                romajiRaw.isNotEmpty() -> romajiRaw
                rawTokens.isNotEmpty() -> rawTokens.joinToString(separator = "") { it.text }
                else -> ""
            }
            val jp = if (jpRaw.isNotEmpty()) jpRaw else if (containsJapanese(displayText)) displayText else ""
            val romaji = when {
                romajiRaw.isNotEmpty() && !containsJapanese(romajiRaw) -> romajiRaw
                !containsJapanese(displayText) -> displayText
                else -> ""
            }
            val isInterlude = (m["isInterlude"] as? Boolean) ?: false
            val endTimingSource = if (hasCorrectedEnd) "corrected" else (m["endTimingSource"] as? String).orEmpty()
            val explicitEndFlag = if (hasCorrectedEnd) true else m["hasExplicitEnd"] as? Boolean

            RawLine(
                startMs = startMs,
                endMs = endMs,
                text = displayText,
                jp = jp,
                romaji = romaji,
                vi = viRaw,
                tokens = rawTokens,
                isInterlude = isInterlude,
                hasExplicitEnd = explicitEndFlag,
                endTimingSource = endTimingSource,
            )
        }

        return buildNormalizedDocument(
            track = track,
            trackIdOverride = trackId,
            title = title,
            artist = artist,
            source = resolvedSource,
            confidence = confidence,
            requestedSyncLevel = requestedSyncLevel,
            offsetMs = offsetMs,
            durationMs = durationMs,
            isInstrumental = isInstrumental,
            isCustomImported = isCustomImported,
            rawLines = rawLines,
            status = status,
            timingStatus = timingStatus,
            reviewNotes = reviewNotes,
        )
    }

    private data class RawLine(
        val startMs: Long?,
        val endMs: Long?,
        val text: String,
        val jp: String,
        val romaji: String,
        val vi: String,
        val tokens: List<LyricToken> = emptyList(),
        val isInterlude: Boolean = false,
        val hasExplicitEnd: Boolean? = null,
        val endTimingSource: String = "",
    )

    private data class Stage1Line(
        val startMs: Long?,
        val endMs: Long?,
        val jp: String,
        val romaji: String,
        val vi: String,
        val tokens: List<LyricToken>,
        val isInterlude: Boolean,
        val hasExplicitEnd: Boolean,
        val endTimingSource: String,
    )

    private fun buildNormalizedDocument(
        track: MinkoiTrack,
        trackIdOverride: Int = track.id,
        title: String,
        artist: String,
        source: String,
        confidence: String,
        requestedSyncLevel: LyricsSyncLevel?,
        offsetMs: Long,
        durationMs: Long?,
        isInstrumental: Boolean,
        isCustomImported: Boolean,
        rawLines: List<RawLine>,
        status: String,
        timingStatus: String,
        reviewNotes: List<String>,
    ): LyricsDocument {
        // Phase 1: normalize tokens and infer line startMs/endMs from timed tokens when line-level timestamps are absent.
        val stage1 = rawLines.map { raw ->
            var lineEnd = raw.endMs?.coerceAtLeast(0L)
            val normalizedTokens = normalizeTokens(raw.tokens, lineEnd)
            val lineStart = raw.startMs?.coerceAtLeast(0L)
                ?: normalizedTokens.firstOrNull { !it.isWhitespace && it.startMs != null }?.startMs
            if (lineEnd == null) {
                lineEnd = normalizedTokens.lastOrNull { !it.isWhitespace && it.startMs != null }?.endMs
            }

            var endSrc = raw.endTimingSource
            val explicitEnd = if (lineStart != null && lineEnd != null) {
                raw.hasExplicitEnd ?: (lineEnd > lineStart && endSrc != "estimated" && endSrc != "next-line-boundary")
            } else {
                false
            }
            if (explicitEnd && endSrc.isEmpty()) endSrc = "explicit"

            Stage1Line(
                startMs = lineStart,
                endMs = lineEnd,
                jp = raw.jp,
                romaji = raw.romaji,
                vi = raw.vi,
                tokens = normalizedTokens,
                isInterlude = raw.isInterlude,
                hasExplicitEnd = explicitEnd,
                endTimingSource = endSrc,
            )
        }

        // Phase 2: determine allTimed after token-derived inference, sort monotonically,
        // propagate next-line-boundary/estimated endMs, and backfill trailing token endMs.
        val allTimed = stage1.isNotEmpty() && stage1.all { it.startMs != null && it.startMs >= 0L }
        val ordered = if (allTimed) stage1.sortedBy { it.startMs ?: 0L } else stage1

        val prepared = ArrayList<LyricLine>(ordered.size)
        for (i in ordered.indices) {
            val item = ordered[i]
            val start = item.startMs
            var end = item.endMs
            var endSrc = item.endTimingSource
            var explicitEnd = item.hasExplicitEnd

            if (allTimed && start != null && end == null) {
                explicitEnd = false
                val nextStart = (i + 1 until ordered.size)
                    .firstNotNullOfOrNull { j -> ordered[j].startMs?.takeIf { it > start } }
                if (nextStart != null) {
                    end = nextStart
                    if (endSrc.isEmpty()) endSrc = "next-line-boundary"
                } else if (track.durationMs > start) {
                    end = track.durationMs
                    if (endSrc.isEmpty()) endSrc = "estimated"
                } else {
                    end = start + 4000L
                    if (endSrc.isEmpty()) endSrc = "estimated"
                }
            }

            val finalTokens = normalizeTokens(item.tokens, end)
            prepared += LyricLine(
                startMs = start ?: -1L,
                endMs = end,
                jp = item.jp,
                romaji = item.romaji,
                vi = item.vi,
                tokens = finalTokens,
                isInterlude = item.isInterlude,
                hasExplicitEnd = explicitEnd,
                endTimingSource = endSrc,
            )
        }

        val finalSyncLevel = when {
            requestedSyncLevel == LyricsSyncLevel.Restricted -> LyricsSyncLevel.Restricted
            isInstrumental -> LyricsSyncLevel.Instrumental
            prepared.isEmpty() -> LyricsSyncLevel.Unavailable
            prepared.any { line -> line.tokens.any { !it.isWhitespace && it.startMs != null } } ->
                if (requestedSyncLevel == LyricsSyncLevel.Syllable) LyricsSyncLevel.Syllable else LyricsSyncLevel.Word
            allTimed -> LyricsSyncLevel.Line
            else -> LyricsSyncLevel.Plain
        }

        return LyricsDocument(
            trackId = trackIdOverride,
            title = title,
            artist = artist,
            syncLevel = finalSyncLevel,
            source = source,
            confidence = if (finalSyncLevel == LyricsSyncLevel.Unavailable) "none" else confidence,
            offsetMs = offsetMs,
            durationMs = durationMs ?: track.durationMs,
            isInstrumental = isInstrumental,
            isCustomImported = isCustomImported,
            lines = prepared,
            status = status,
            timingStatus = timingStatus,
            reviewNotes = reviewNotes,
        )
    }

    private fun normalizeTokens(tokens: List<LyricToken>, lineEndMs: Long?): List<LyricToken> {
        if (tokens.isEmpty()) return emptyList()
        val hasAnyTimed = tokens.any { !it.isWhitespace && it.startMs != null }
        if (!hasAnyTimed) return emptyList()

        val out = tokens.toMutableList()
        for (i in out.indices) {
            val tok = out[i]
            if (tok.isWhitespace || tok.startMs == null) continue
            var tEnd = tok.endMs
            if (tEnd == null) {
                val nextStart = (i + 1 until out.size).firstNotNullOfOrNull { idx ->
                    out[idx].startMs?.takeIf { s -> s > tok.startMs }
                }
                tEnd = when {
                    nextStart != null -> nextStart
                    lineEndMs != null && lineEndMs >= tok.startMs -> lineEndMs
                    else -> null
                }
            } else if (tEnd < tok.startMs) {
                tEnd = tok.startMs
            }
            out[i] = tok.copy(endMs = tEnd)
        }
        return out
    }

    private fun stripSpeakerMarkers(text: String): String {
        var out = text
        val sp = SPEAKER_PREFIX_RE.matchEntire(out)
        if (sp != null) out = sp.groupValues[2]
        val bg = BG_PREFIX_RE.matchEntire(out)
        if (bg != null) out = bg.groupValues[1]
        return out
    }

    private fun formatLrcTimestamp(ms: Long): String {
        val clamped = ms.coerceAtLeast(0L)
        val mins = clamped / 60000L
        val secs = (clamped % 60000L) / 1000L
        val cs = (clamped % 1000L) / 10L
        return "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.${cs.toString().padStart(2, '0')}"
    }

    private fun quoteJson(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

// ----------------------------------------------------------------------
// Minimal Pure-Kotlin RFC-8259 JSON Reader (stdlib only)
// ----------------------------------------------------------------------
private class JsonReader(private val input: String) {
    private var pos = 0

    fun readDocument(): Any? {
        val value = readValue()
        skipWs()
        if (pos < input.length) {
            throw IllegalArgumentException("Unexpected trailing char '${input[pos]}' at $pos")
        }
        return value
    }

    private fun readValue(): Any? {
        skipWs()
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (val ch = input[pos]) {
            '{' -> readObject()
            '[' -> readArray()
            '"' -> readString()
            't' -> readLiteral("true", true)
            'f' -> readLiteral("false", false)
            'n' -> readLiteral("null", null)
            '-', in '0'..'9' -> readNumber()
            else -> throw IllegalArgumentException("Unexpected char '$ch' at $pos")
        }
    }

    private fun readObject(): Map<String, Any?> {
        pos++ // '{'
        val map = LinkedHashMap<String, Any?>()
        skipWs()
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            skipWs()
            if (peek() != '"') throw IllegalArgumentException("Expected string key at $pos")
            val key = readString()
            skipWs()
            expect(':')
            val value = readValue()
            map[key] = value
            skipWs()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun readArray(): List<Any?> {
        pos++ // '['
        val list = ArrayList<Any?>()
        skipWs()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            list += readValue()
            skipWs()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun readString(): String {
        pos++ // '"'
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) throw IllegalArgumentException("Invalid \\u escape")
                            val code = input.substring(pos, pos + 4).toInt(16)
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Unknown escape \\$esc")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun readNumber(): Number {
        val start = pos
        if (peek() == '-') pos++
        while (pos < input.length && input[pos] in '0'..'9') pos++
        var isFloat = false
        if (pos < input.length && input[pos] == '.') {
            isFloat = true
            pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        val token = input.substring(start, pos)
        return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun readLiteral(expected: String, value: Any?): Any? {
        if (!input.startsWith(expected, pos)) throw IllegalArgumentException("Expected $expected at $pos")
        pos += expected.length
        return value
    }

    private fun skipWs() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun peek(): Char = if (pos < input.length) input[pos] else '\u0000'

    private fun expect(ch: Char) {
        if (pos >= input.length || input[pos] != ch) throw IllegalArgumentException("Expected '$ch' at $pos")
        pos++
    }
}

// ----------------------------------------------------------------------
// Minimal Pure-Kotlin TTML XML Tree Parser (stdlib only)
// ----------------------------------------------------------------------
private sealed interface XmlNode {
    data class Text(val value: String) : XmlNode
    data class Element(
        val rawName: String,
        val attrs: Map<String, String>,
        val children: MutableList<XmlNode> = mutableListOf(),
    ) : XmlNode {
        val localName: String
            get() = rawName.substringAfter(':')

        fun attrLocal(name: String): String? =
            attrs[name] ?: attrs.entries.firstOrNull { it.key.substringAfter(':') == name }?.value

        fun textContent(): String {
            val sb = StringBuilder()
            fun collect(n: XmlNode) {
                when (n) {
                    is Text -> sb.append(n.value)
                    is Element -> n.children.forEach(::collect)
                }
            }
            collect(this)
            return sb.toString()
        }

        fun findFirstDescendant(local: String): Element? {
            for (child in children) {
                if (child is Element) {
                    if (child.localName.equals(local, ignoreCase = true)) return child
                    child.findFirstDescendant(local)?.let { return it }
                }
            }
            return null
        }

        fun collectParagraphs(divBeginMs: Long? = null): List<Pair<Element, Long?>> {
            val out = mutableListOf<Pair<Element, Long?>>()
            val nextDivBegin = if (localName.equals("div", ignoreCase = true)) {
                attrLocal("begin")?.let(LyricsEngine::parseTimecodeToMs) ?: divBeginMs
            } else {
                divBeginMs
            }
            for (child in children) {
                if (child is Element) {
                    if (child.localName.equals("p", ignoreCase = true)) {
                        out += child to nextDivBegin
                    } else {
                        out += child.collectParagraphs(nextDivBegin)
                    }
                }
            }
            return out
        }
    }
}

private class XmlElementParser(private val src: String) {
    private var pos = 0

    fun parseRoot(): XmlNode.Element? {
        val stack = mutableListOf<XmlNode.Element>()
        var root: XmlNode.Element? = null

        while (pos < src.length) {
            val lt = src.indexOf('<', pos)
            if (lt < 0) break
            if (lt > pos) {
                val text = decodeEntities(src.substring(pos, lt))
                stack.lastOrNull()?.children?.add(XmlNode.Text(text))
            }
            pos = lt
            when {
                src.startsWith("<!--", pos) -> {
                    val end = src.indexOf("-->", pos + 4)
                    pos = if (end < 0) src.length else end + 3
                }
                src.startsWith("<?", pos) -> {
                    val end = src.indexOf("?>", pos + 2)
                    pos = if (end < 0) src.length else end + 2
                }
                src.startsWith("<![CDATA[", pos) -> {
                    val end = src.indexOf("]]>", pos + 9)
                    val content = if (end < 0) src.substring(pos + 9) else src.substring(pos + 9, end)
                    stack.lastOrNull()?.children?.add(XmlNode.Text(content))
                    pos = if (end < 0) src.length else end + 3
                }
                src.startsWith("</", pos) -> {
                    val gt = src.indexOf('>', pos + 2)
                    val tagName = if (gt < 0) "" else src.substring(pos + 2, gt).trim()
                    pos = if (gt < 0) src.length else gt + 1
                    val idx = stack.indexOfLast { it.rawName == tagName || it.localName == tagName.substringAfter(':') }
                    if (idx >= 0) {
                        while (stack.size > idx) stack.removeAt(stack.lastIndex)
                    }
                }
                else -> {
                    val parsed = readStartTag() ?: break
                    val (el, selfClosing) = parsed
                    if (root == null) root = el
                    stack.lastOrNull()?.children?.add(el)
                    if (!selfClosing) stack.add(el)
                }
            }
        }
        return root
    }

    private fun readStartTag(): Pair<XmlNode.Element, Boolean>? {
        pos++ // '<'
        while (pos < src.length && src[pos].isWhitespace()) pos++
        val nameStart = pos
        while (pos < src.length && !src[pos].isWhitespace() && src[pos] != '>' && src[pos] != '/') pos++
        if (pos == nameStart) return null
        val tagName = src.substring(nameStart, pos)
        val attrs = LinkedHashMap<String, String>()
        var selfClosing = false

        while (pos < src.length) {
            while (pos < src.length && src[pos].isWhitespace()) pos++
            if (pos >= src.length) break
            if (src[pos] == '/') {
                selfClosing = true
                pos++
                if (pos < src.length && src[pos] == '>') pos++
                break
            }
            if (src[pos] == '>') {
                pos++
                break
            }
            val attrStart = pos
            while (pos < src.length && !src[pos].isWhitespace() && src[pos] != '=' && src[pos] != '>' && src[pos] != '/') pos++
            val attrName = src.substring(attrStart, pos)
            while (pos < src.length && src[pos].isWhitespace()) pos++
            var attrVal = ""
            if (pos < src.length && src[pos] == '=') {
                pos++
                while (pos < src.length && src[pos].isWhitespace()) pos++
                if (pos < src.length && (src[pos] == '"' || src[pos] == '\'')) {
                    val quote = src[pos++]
                    val vStart = pos
                    while (pos < src.length && src[pos] != quote) pos++
                    attrVal = decodeEntities(src.substring(vStart, pos))
                    if (pos < src.length && src[pos] == quote) pos++
                }
            }
            if (attrName.isNotEmpty()) attrs[attrName] = attrVal
        }
        return XmlNode.Element(tagName, attrs) to selfClosing
    }

    private fun decodeEntities(text: String): String {
        if ('&' !in text) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            if (text[i] == '&') {
                val semi = text.indexOf(';', i + 1)
                if (semi > i) {
                    val ent = text.substring(i + 1, semi)
                    val decoded = when {
                        ent == "amp" -> "&"
                        ent == "lt" -> "<"
                        ent == "gt" -> ">"
                        ent == "quot" -> "\""
                        ent == "apos" -> "'"
                        ent.startsWith("#x", ignoreCase = true) ->
                            ent.substring(2).toIntOrNull(16)?.toChar()?.toString()
                        ent.startsWith("#") ->
                            ent.substring(1).toIntOrNull()?.toChar()?.toString()
                        else -> null
                    }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(text[i])
            i++
        }
        return sb.toString()
    }
}
