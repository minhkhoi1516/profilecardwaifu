package dev.minkoi.app.ui.zen

import androidx.compose.runtime.Immutable
import dev.minkoi.app.data.LyricsDocument
import dev.minkoi.app.data.MinkoiTrack
import kotlin.math.abs

/**
 * Contextual whole-line motion families for Zen lyrics. Each family is a restrained
 * choreography (enter/exit drift, scale, tilt and dissolve particles) inspired by the
 * imagery of the song — never a single copied effect for every track.
 */
enum class ZenLyricMotionKind(val key: String) {
    Tide("tide"),
    Breeze("breeze"),
    Bounce("bounce"),
    Prism("prism"),
    Bloom("bloom"),
    Ripple("ripple"),
    Rain("rain"),
    Ember("ember"),
    Shimmer("shimmer"),
    Mist("mist"),
    Starlight("starlight"),
    Pulse("pulse"),
    Snow("snow"),
    Drift("drift"),
}

@Immutable
data class ZenLyricMotionSpec(
    val kind: ZenLyricMotionKind,
    val seed: Int,
    val enterOffsetXDp: Float,
    val enterOffsetYDp: Float,
    val exitOffsetXDp: Float,
    val exitOffsetYDp: Float,
    val enterScale: Float,
    val exitScale: Float,
    val enterRotationDeg: Float,
    val exitRotationDeg: Float,
    val enterDurationMs: Int,
    val exitDurationMs: Int,
    val layerStaggerMs: Int,
    val particleCount: Int,
    val particleRiseDp: Float,
    val particleDriftDp: Float,
    val particleSpreadDp: Float,
    val particleSizeDp: Float,
)

@Immutable
data class ZenLyricLayerFrame(
    val alpha: Float,
    val translateXDp: Float,
    val translateYDp: Float,
    val scale: Float,
    val rotationDeg: Float,
)

/**
 * Per-layer transform for the whole-line motion. When motion is off (or reduced motion is
 * preferred) this degenerates to the original simple fade with a tiny vertical breath.
 */
fun computeZenLyricLayerFrame(
    spec: ZenLyricMotionSpec,
    layerIndex: Int,
    layerCount: Int,
    enterProgress: Float,
    exitProgress: Float,
    motionEnabled: Boolean,
    reducedMotion: Boolean,
): ZenLyricLayerFrame {
    val enter = enterProgress.coerceIn(0f, 1f)
    val exit = exitProgress.coerceIn(0f, 1f)
    if (!motionEnabled || reducedMotion) {
        val alpha = enter * (1f - exit)
        return ZenLyricLayerFrame(
            alpha = alpha.coerceIn(0f, 1f),
            translateXDp = 0f,
            translateYDp = 4f * (1f - enter) - 3f * exit,
            scale = 1f,
            rotationDeg = 0f,
        )
    }
    val count = layerCount.coerceAtLeast(1)
    val index = layerIndex.coerceIn(0, count - 1)
    val stagger = spec.layerStaggerMs.coerceAtLeast(0)
    val totalEnter = spec.enterDurationMs + stagger * (count - 1)
    val totalExit = spec.exitDurationMs + stagger * (count - 1)
    val enterStart = index * stagger
    val exitStart = (count - 1 - index) * stagger
    val layerEnter = if (totalEnter <= 0) enter
    else ((enter * totalEnter - enterStart) / spec.enterDurationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    val layerExit = if (totalExit <= 0) exit
    else ((exit * totalExit - exitStart) / spec.exitDurationMs.coerceAtLeast(1)).coerceIn(0f, 1f)

    val enterEased = easeOutCubic(layerEnter)
    val exitEased = easeInOutCubic(layerExit)
    // Hand off opacity quickly so outgoing and incoming cues never ghost over each
    // other: the old line fades first, then the new line settles in while its
    // whole-line drift, scale and tilt keep running for the full duration.
    val enterFade = smoothStep(((layerEnter - .15f) / .85f).coerceIn(0f, 1f))
    val exitFade = easeOutCubic((layerExit / .45f).coerceIn(0f, 1f))
    val enterWeight = 1f - enterEased
    val exitWeight = exitEased
    val depth = 1f + index * 0.08f
    val alpha = (enterFade * (1f - exitFade)).coerceIn(0f, 1f)
    val enterScale = 1f + (spec.enterScale - 1f) * enterWeight
    val exitScale = 1f + (spec.exitScale - 1f) * exitWeight
    return ZenLyricLayerFrame(
        alpha = alpha,
        translateXDp = (spec.enterOffsetXDp * enterWeight + spec.exitOffsetXDp * exitWeight) * depth,
        translateYDp = (spec.enterOffsetYDp * enterWeight + spec.exitOffsetYDp * exitWeight) * depth,
        scale = (enterScale * exitScale).coerceIn(0.8f, 1.12f),
        rotationDeg = (spec.enterRotationDeg * enterWeight + spec.exitRotationDeg * exitWeight) * depth,
    )
}

internal fun curatedZenMotionKind(trackId: Int): ZenLyricMotionKind? = when (trackId) {
    60 -> ZenLyricMotionKind.Tide
    61 -> ZenLyricMotionKind.Breeze
    62 -> ZenLyricMotionKind.Bounce
    63 -> ZenLyricMotionKind.Prism
    64 -> ZenLyricMotionKind.Bloom
    65 -> ZenLyricMotionKind.Ripple
    66 -> ZenLyricMotionKind.Rain
    67 -> ZenLyricMotionKind.Ember
    else -> null
}

fun resolveZenLyricMotionSpec(
    track: MinkoiTrack,
    lyricsDoc: LyricsDocument? = null,
): ZenLyricMotionSpec = resolveZenLyricMotionSpec(
    trackId = track.id,
    title = track.name,
    artist = track.artist,
    firstLine = lyricsDoc?.lines?.firstOrNull {
        !it.isInterlude && (it.jp.isNotBlank() || it.romaji.isNotBlank() || it.vi.isNotBlank())
    }?.let { listOf(it.jp, it.romaji, it.vi).filter(String::isNotBlank).joinToString(" ") },
)

fun resolveZenLyricMotionSpec(
    trackId: Int,
    title: String,
    artist: String = "",
    firstLine: String? = null,
): ZenLyricMotionSpec {
    val kind = curatedZenMotionKind(trackId)
        ?: inferZenMotionKind(title, artist, firstLine)
    val seed = stableHash("$trackId|${title.trim().lowercase()}|${artist.trim().lowercase()}") and 0x7FFFFFFF
    val base = baseMotion(kind)
    val horizontalDir = if ((seed and 1) == 0) 1f else -1f
    val rotationDir = if ((seed and 2) == 0) 1f else -1f
    fun jitter(baseValue: Float, shift: Int, spread: Float = .18f): Float {
        if (baseValue == 0f) return 0f
        val unit = ((seed ushr shift) and 0xFF) / 255f
        return baseValue * (1f + (unit * 2f - 1f) * spread)
    }
    val lateralEnter = horizontalDir * (if (base.enterX == 0f) 1.6f + ((seed ushr 8) and 0x1F) / 31f * 2.4f
        else jitter(base.enterX, 6))
    val lateralExit = -horizontalDir * (if (base.exitX == 0f) 1.2f + ((seed ushr 13) and 0x1F) / 31f * 2.0f
        else jitter(base.exitX, 11))
    val enterDuration = (base.enterMs + ((seed ushr 16) and 0x3F) - 32).coerceIn(460, 920)
    val exitDuration = (base.exitMs + ((seed ushr 22) and 0x3F) - 32).coerceIn(420, 820)
    val stagger = (base.staggerMs + (((seed ushr 27) and 0x7) - 3)).coerceIn(14, 38)
    val particles = (base.particles + (((seed ushr 8) and 0x3) - 1)).coerceIn(5, 9)
    val enterScale = (1f + (base.enterScale - 1f) * (1f + (((seed ushr 19) and 0xF) / 15f - .5f) * .24f))
        .coerceIn(0.84f, 1.08f)
    val exitScale = (1f + (base.exitScale - 1f) * (1f + (((seed ushr 23) and 0xF) / 15f - .5f) * .24f))
        .coerceIn(0.94f, 1.09f)
    return ZenLyricMotionSpec(
        kind = kind,
        seed = seed,
        enterOffsetXDp = lateralEnter,
        enterOffsetYDp = jitter(base.enterY, 2, .18f),
        exitOffsetXDp = lateralExit,
        exitOffsetYDp = jitter(base.exitY, 4, .18f),
        enterScale = enterScale,
        exitScale = exitScale,
        enterRotationDeg = rotationDir * abs(jitter(base.enterRotationDeg, 9, .22f)),
        exitRotationDeg = -rotationDir * abs(jitter(base.exitRotationDeg, 14, .22f)),
        enterDurationMs = enterDuration,
        exitDurationMs = exitDuration,
        layerStaggerMs = stagger,
        particleCount = particles,
        particleRiseDp = jitter(base.particleRiseDp, 10, .18f),
        particleDriftDp = jitter(base.particleDriftDp, 15, .18f),
        particleSpreadDp = jitter(base.particleSpreadDp, 20, .16f),
        particleSizeDp = jitter(base.particleSizeDp, 25, .16f),
    )
}

internal fun inferZenMotionKind(title: String, artist: String, firstLine: String?): ZenLyricMotionKind {
    val haystack = buildString {
        append(title)
        append(' ')
        append(artist)
        if (!firstLine.isNullOrBlank()) {
            append(' ')
            append(firstLine)
        }
    }.lowercase()
    fun has(vararg keys: String) = keys.any { haystack.contains(it) }
    // English rain keywords only match as standalone words so titles like "STAR☆T☆RAIN"
    // keep their idol/prism choreography instead of being pulled into the rain family.
    fun hasRainWord() = listOf("rain", "rainy", "storm", "raining").any { word ->
        var from = 0
        while (true) {
            val at = haystack.indexOf(word, from)
            if (at < 0) return@any false
            val before = if (at == 0) null else haystack[at - 1]
            val after = if (at + word.length >= haystack.length) null else haystack[at + word.length]
            val beforeOk = before == null || before.isWhitespace() || before in "([{\"'"
            val afterOk = after == null || after.isWhitespace() || after in ")]}\"',.!?;:-"
            if (beforeOk && afterOk) return@any true
            from = at + 1
        }
        false
    }

    return when {
        has("burn", "ember", "火", "炎", "灼", "燃", "赤", "熱", "heat", "red ") -> ZenLyricMotionKind.Ember
        has("雨", "どしゃ", "梅雨", "豪雨") || hasRainWord() -> ZenLyricMotionKind.Rain
        has("snow", "雪", "yuki", "冬", "winter", "氷", "frost", "ホワイト") -> ZenLyricMotionKind.Snow
        has("ripple", "深海", "submarine", "サブマリン", "水面", "水", "blue", "青", "蒼", "アオ", "aqua") -> ZenLyricMotionKind.Ripple
        has("tide", "潮", "波", "海", "sea", "ocean", "surf", "渚") -> ZenLyricMotionKind.Tide
        has("bloom", "flower", "花", "hana", "咲", "petal", "桜", "sakura", "garden", "蕾") -> ZenLyricMotionKind.Bloom
        has("prism", "contrast", "コントラスト", "虹", "rainbow", "spectrum", "color", "色彩", "glass", "ガラス", "idol", "アイドル", "sign is b", "star☆") -> ZenLyricMotionKind.Prism
        has("star", "starlight", "星", "hosh", "moon", "月", "流星", "夜空", "galaxy", "宇宙", "planet", "満月", "full moon", "meteor", "comet") -> ZenLyricMotionKind.Starlight
        has("shimmer", "glitter", "sparkle", "shine", "glow", "twinkle", "光", "hikari", "light", "眩", "輝") -> ZenLyricMotionKind.Shimmer
        has("breeze", "風", "kaze", "wind", "空", "sky", "雲", "cloud", "飛", "breath", "息", "翼", "wing", "春", "haru") -> ZenLyricMotionKind.Breeze
        has("bounce", "dance", "dancing", "踊", "跳", "step", "pop in", "pop ", "かわいい", "kawaii", "gomen", "うれしい", "たのしい", "happy", "fun", "calisthenics", "体操", "ピーマン", "boot", "ピヨ", "party", "crazy", "jump", "pre-parade", "プレパレード", "最上級", "ずっと") -> ZenLyricMotionKind.Bounce
        has("pulse", "heart", "恋", "love", "好き", "suki", "愛", "kiss", "キス", "鼓動", "ハート", "darling", "koi", "初恋", "hatsukoi", "valentine", "バレンタイン", "届け", "todoke", "say what", "test me", "revenge") -> ZenLyricMotionKind.Pulse
        has("mist", "fog", "霧", "霞", "おぼろ", "oboro", "夢", "dream", "yume", "物語", "fairy", "melt", "溶", "hazy", "ghost", "shadow", "影") -> ZenLyricMotionKind.Mist
        has("drift", "memories", "memory", "time", "時", "刻", "days", "日々", "sleep", "眠", "ゆら", "揺", "far", "旅", "travel", "wander", "serenade", "セレナーデ", "letter", "手紙") -> ZenLyricMotionKind.Drift
        else -> {
            val fallback = listOf(
                ZenLyricMotionKind.Breeze,
                ZenLyricMotionKind.Shimmer,
                ZenLyricMotionKind.Drift,
                ZenLyricMotionKind.Mist,
                ZenLyricMotionKind.Starlight,
                ZenLyricMotionKind.Tide,
                ZenLyricMotionKind.Pulse,
                ZenLyricMotionKind.Prism,
            )
            fallback[(stableHash("$title|$artist") and 0x7FFFFFFF) % fallback.size]
        }
    }
}

private data class BaseMotion(
    val enterX: Float,
    val enterY: Float,
    val exitX: Float,
    val exitY: Float,
    val enterScale: Float,
    val exitScale: Float,
    val enterRotationDeg: Float,
    val exitRotationDeg: Float,
    val enterMs: Int,
    val exitMs: Int,
    val staggerMs: Int,
    val particles: Int,
    val particleRiseDp: Float,
    val particleDriftDp: Float,
    val particleSpreadDp: Float,
    val particleSizeDp: Float,
)

private fun baseMotion(kind: ZenLyricMotionKind): BaseMotion = when (kind) {
    ZenLyricMotionKind.Tide -> BaseMotion(
        0f, 14f, 0f, -12f, .955f, 1.025f, 0f, .6f, 720, 560, 24, 7, 18f, 16f, 26f, 2.6f,
    )
    ZenLyricMotionKind.Breeze -> BaseMotion(
        16f, 5f, -14f, -4f, 1f, 1.015f, 1.2f, 1f, 760, 560, 28, 7, 10f, 26f, 24f, 2.4f,
    )
    ZenLyricMotionKind.Bounce -> BaseMotion(
        0f, 17f, 0f, -14f, .93f, 1.03f, 0f, .8f, 560, 480, 22, 8, 20f, 14f, 22f, 2.8f,
    )
    ZenLyricMotionKind.Prism -> BaseMotion(
        0f, 9f, 0f, -9f, .94f, 1.035f, 1.6f, 1.4f, 700, 560, 30, 8, 12f, 22f, 30f, 2.6f,
    )
    ZenLyricMotionKind.Bloom -> BaseMotion(
        0f, 12f, 0f, -16f, .88f, 1.06f, .8f, 1f, 720, 660, 32, 9, 24f, 22f, 28f, 2.9f,
    )
    ZenLyricMotionKind.Ripple -> BaseMotion(
        0f, 7f, 0f, -5f, 1.05f, .975f, .4f, .4f, 660, 540, 24, 7, -4f, 28f, 34f, 2.4f,
    )
    ZenLyricMotionKind.Rain -> BaseMotion(
        0f, -13f, 0f, 17f, 1f, 1.015f, 0f, 0f, 620, 540, 22, 9, -22f, 12f, 26f, 2.2f,
    )
    ZenLyricMotionKind.Ember -> BaseMotion(
        0f, 13f, 0f, -19f, .95f, 1.045f, .6f, .8f, 680, 640, 26, 8, 28f, 16f, 24f, 2.8f,
    )
    ZenLyricMotionKind.Shimmer -> BaseMotion(
        0f, 4f, 0f, -5f, .93f, 1.06f, .7f, .6f, 660, 520, 26, 7, 10f, 18f, 28f, 2.5f,
    )
    ZenLyricMotionKind.Mist -> BaseMotion(
        0f, 9f, 10f, -8f, 1.02f, 1.035f, 0f, 0f, 820, 700, 30, 6, 8f, 30f, 34f, 3.2f,
    )
    ZenLyricMotionKind.Starlight -> BaseMotion(
        0f, 7f, 0f, -10f, .9f, 1.05f, .8f, .7f, 740, 620, 28, 8, 14f, 20f, 32f, 2.4f,
    )
    ZenLyricMotionKind.Pulse -> BaseMotion(
        0f, 3f, 0f, -3f, .94f, 1.04f, 0f, 0f, 560, 460, 20, 6, 0f, 14f, 20f, 2.6f,
    )
    ZenLyricMotionKind.Snow -> BaseMotion(
        0f, -12f, 0f, 15f, .97f, 1.02f, .5f, .5f, 840, 720, 32, 8, -20f, 24f, 30f, 2.8f,
    )
    ZenLyricMotionKind.Drift -> BaseMotion(
        15f, 6f, -13f, -6f, .98f, 1.02f, 1.1f, .9f, 820, 640, 30, 7, 12f, 24f, 28f, 2.6f,
    )
}

private fun stableHash(text: String): Int {
    var h = 0x811C9DC5.toInt()
    for (c in text) {
        h = h xor c.code
        h *= 16777619
    }
    return h
}

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun smoothStep(t: Float): Float = t * t * (3f - 2f * t)

private fun easeInOutCubic(t: Float): Float =
    if (t < .5f) 4f * t * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) * (-2f * t + 2f) / 2f
