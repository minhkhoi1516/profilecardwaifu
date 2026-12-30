package dev.minkoi.app.perf

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable

enum class PerfMode(
    val storageKey: String,
    val labelVi: String,
) {
    Auto("auto", "Tự động"),
    High("high", "Cao"),
    Smooth("smooth", "Mượt");

    companion object {
        fun fromStorageKey(raw: String?): PerfMode {
            val normalized = raw?.trim()?.lowercase()
            return entries.firstOrNull { it.storageKey == normalized } ?: Auto
        }

        fun next(current: PerfMode): PerfMode = when (current) {
            Auto -> High
            High -> Smooth
            Smooth -> Auto
        }
    }
}

enum class PerfTier {
    High,
    Smooth,
}

@Immutable
data class HardwareCapabilityProfile(
    val isLegacyOrWeakGpu: Boolean = false,
    val hardwareConcurrency: Int = 4,
    val deviceMemoryGb: Float = 8f,
    val saveData: Boolean = false,
    val slowNetwork: Boolean = false,
    val reducedMotion: Boolean = false,
) {
    fun allowPrefetch(): Boolean = !saveData && !slowNetwork

    companion object {
        fun classifyLegacyOrWeakGpu(
            renderer: String?,
            shadingLangVersion: String?,
        ): Boolean = dev.minkoi.app.perf.classifyLegacyOrWeakGpu(
            renderer = renderer,
            shadingLangVersion = shadingLangVersion,
        )

        fun recommendedBannerCacheLimit(
            deviceMemoryGb: Float,
            isMobile: Boolean,
        ): Int = dev.minkoi.app.perf.recommendedBannerCacheLimit(
            deviceMemoryGb = deviceMemoryGb,
            isMobile = isMobile,
        )
    }
}

private val LEGACY_INTEL_HD_RE = Regex("""intel(?:\(r\))?\s+hd\s+graphics\s+(?:[23]\d{3}|4000)\b""")
private val LEGACY_SM4_RE = Regex("""\bsm\s*4(?:\.\d)?\b|shader\s+model\s*4""")
private val LEGACY_ADRENO_3XX_RE = Regex("""adreno\s*(?:\(tm\)\s*)?3(?:\d{0,2}\b|\b)""")
private val LEGACY_POWERVR_RE = Regex("""powervr\s+(?:rogue\s+)?ge8[123]\d{2}\b""")
private val SOFTWARE_RASTERIZER_HINTS = arrayOf(
    "swiftshader",
    "llvmpipe",
    "softpipe",
    "basic render driver",
    "microsoft basic display",
)

/**
 * Strictly internal hardware classifier for silent Auto tier selection.
 * Hardware / GPU strings MUST NEVER be surfaced in user-facing UI labels.
 */
fun classifyLegacyOrWeakGpu(
    renderer: String?,
    shadingLangVersion: String?,
): Boolean {
    // Browsers can bucket RAM and hide GPU details. Unknown hardware starts at
    // full quality; only positive renderer evidence or measured load lowers it.
    val combined = buildString {
        if (!renderer.isNullOrBlank()) append(renderer.lowercase())
        if (!shadingLangVersion.isNullOrBlank()) {
            if (isNotEmpty()) append(' ')
            append(shadingLangVersion.lowercase())
        }
    }
    if ("vs_4_" in combined || "ps_4_" in combined || "vs_3_" in combined || "ps_3_" in combined) return true
    if (LEGACY_SM4_RE.containsMatchIn(combined)) return true
    if (LEGACY_INTEL_HD_RE.containsMatchIn(combined)) return true
    if (SOFTWARE_RASTERIZER_HINTS.any { it in combined }) return true
    if ("mali-4" in combined) return true
    if (LEGACY_ADRENO_3XX_RE.containsMatchIn(combined)) return true
    if (LEGACY_POWERVR_RE.containsMatchIn(combined)) return true

    return false
}

fun recommendedBannerCacheLimit(deviceMemoryGb: Float, isMobile: Boolean): Int = when {
    isMobile || !deviceMemoryGb.isFinite() || deviceMemoryGb <= 4f -> 4
    deviceMemoryGb <= 8f -> 6
    else -> 8
}

@Immutable
data class PerfTierConfig(
    val tier: PerfTier,
    val usePreBakedCouiBlur: Boolean,
    val fluidMaxPixels: Int,
    val fluidTargetFps: Int,
    val preferLightRestingLiquidGlass: Boolean,
    val alwaysLiveHeroButtons: Boolean,
    val maxDesktopParticles: Int,
    val maxMobileParticles: Int,
    val haloRayCount: Int,
) {
    companion object {
        val High = PerfTierConfig(
            tier = PerfTier.High,
            usePreBakedCouiBlur = false,
            fluidMaxPixels = 240_000,
            fluidTargetFps = 60,
            preferLightRestingLiquidGlass = false,
            alwaysLiveHeroButtons = true,
            maxDesktopParticles = 42,
            maxMobileParticles = 24,
            haloRayCount = 64,
        )

        val Smooth = PerfTierConfig(
            tier = PerfTier.Smooth,
            usePreBakedCouiBlur = true,
            fluidMaxPixels = 100_000,
            fluidTargetFps = 24,
            preferLightRestingLiquidGlass = true,
            alwaysLiveHeroButtons = false,
            maxDesktopParticles = High.maxDesktopParticles,
            maxMobileParticles = High.maxMobileParticles,
            haloRayCount = High.haloRayCount,
        )

        fun forTier(tier: PerfTier): PerfTierConfig = when (tier) {
            PerfTier.High -> High
            PerfTier.Smooth -> Smooth
        }
    }
}

@Stable
class PerfTierEngine(
    val hardware: HardwareCapabilityProfile,
    initialMode: PerfMode = PerfMode.Auto,
) {
    var userMode: PerfMode = initialMode
        private set

    // Browser-delivered cadence, not a hardware refresh-rate claim. A slower
    // window can be caused by the workload, so keep the best observed baseline.
    private var bestFrameIntervalMs = Float.POSITIVE_INFINITY
    val detectedHighHz: Boolean get() = bestFrameIntervalMs < 10f

    private val initialRecoveryWindows = if (hardware.isLegacyOrWeakGpu) 5 else 2

    var autoTier: PerfTier = if (hardware.isLegacyOrWeakGpu) PerfTier.Smooth else PerfTier.High
        private set

    var sessionDemotionCount: Int = 0
        private set

    var idleProbesRemaining: Int = 2
        private set

    private var heavyStreak: Int = 0
    private var healthyStreak: Int = 0

    val effectiveTier: PerfTier
        get() = when (userMode) {
            PerfMode.High -> PerfTier.High
            PerfMode.Smooth -> PerfTier.Smooth
            PerfMode.Auto -> autoTier
        }

    val config: PerfTierConfig
        get() = PerfTierConfig.forTier(effectiveTier)

    /** Returns strictly `"Tự động"`, `"Cao"`, or `"Mượt"` — never hardware/GPU strings. */
    fun userModeLabel(): String = userMode.labelVi

    fun setUserMode(mode: PerfMode) {
        if (userMode == mode) return
        userMode = mode
        resetFrameStreaks()
    }

    fun resetFrameStreaks() {
        heavyStreak = 0
        healthyStreak = 0
    }

    fun resetCadence() {
        bestFrameIntervalMs = Float.POSITIVE_INFINITY
        resetFrameStreaks()
    }

    fun consumeIdleProbe(): Boolean {
        if (idleProbesRemaining <= 0) return false
        idleProbesRemaining -= 1
        return true
    }

    fun recordFrameWindow(avgMs: Float, p95Ms: Float, p10Ms: Float): PerfTier {
        if (!avgMs.isFinite() || !p95Ms.isFinite() || !p10Ms.isFinite() ||
            avgMs <= 0f || p95Ms <= 0f || p10Ms <= 0f
        ) {
            return effectiveTier
        }

        // Only a genuinely snappy frame interval is treated as the display cadence.
        // A device stuck at 30 fps from the very first measured window must not
        // latch ~33 ms as "the refresh rate", otherwise the relative heavy/healthy
        // thresholds can never demote it to Smooth.
        if (p10Ms >= 2.5f && p10Ms <= 20f) {
            bestFrameIntervalMs = minOf(bestFrameIntervalMs, p10Ms)
        }

        if (userMode != PerfMode.Auto) {
            return effectiveTier
        }

        val base = bestFrameIntervalMs
        val cadenceKnown = base.isFinite()
        // A page can be slow from its very first frame. Without a cadence
        // baseline, sustained sub-36 fps windows are still direct evidence of load.
        val isHeavy = if (cadenceKnown) avgMs > base * 1.55f || p95Ms > base * 2.5f
            else avgMs >= 28f || p95Ms >= 40f
        val isHealthy = cadenceKnown && avgMs < base * 1.16f && p95Ms < base * 1.9f

        when {
            isHeavy -> {
                heavyStreak += 1
                healthyStreak = 0
                if (heavyStreak >= 2 && autoTier == PerfTier.High) {
                    autoTier = PerfTier.Smooth
                    sessionDemotionCount += 1
                    heavyStreak = 0
                    healthyStreak = 0
                }
            }
            isHealthy -> {
                healthyStreak += 1
                heavyStreak = 0
                // A failed upgrade needs a longer proving period. A transient
                // load can no longer pin a capable device to Smooth for the session.
                val recoveryWindows = if (sessionDemotionCount == 0) {
                    initialRecoveryWindows
                } else {
                    2 shl (sessionDemotionCount - 1).coerceIn(0, 3)
                }
                if (healthyStreak >= recoveryWindows && autoTier == PerfTier.Smooth) {
                    autoTier = PerfTier.High
                    heavyStreak = 0
                    healthyStreak = 0
                }
            }
            else -> {
                heavyStreak = 0
                healthyStreak = 0
            }
        }

        return effectiveTier
    }
}
